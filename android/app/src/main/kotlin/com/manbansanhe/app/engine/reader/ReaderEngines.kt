package com.manbansanhe.app.engine.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import android.view.KeyEvent
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.DecoderFactory
import com.manbansanhe.app.contract.LongImageTileDecoder
import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.contract.ReaderEngine
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.Tile
import com.manbansanhe.app.contract.TileSpec
import com.manbansanhe.app.contract.Turn
import com.manbansanhe.app.contract.Viewport
import com.manbansanhe.app.contract.VolumeInterceptor
import com.manbansanhe.app.contract.VolumeState
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private const val MAX_TILE_EDGE = 2048
private const val MAX_TILE_BYTES = 4L * 1024L * 1024L

/**
 * Hardware-safe BitmapRegionDecoder wrapper (ARCHITECTURE_CONTRACT §3.4):
 * - Serializes decodeRegion per file on IO dispatcher;
 * - Validates left-closed/right-open source rect within bounds;
 * - Enforces power-of-2 sample size, ARGB_8888, output edge <= 2048px, single tile <= 4 MiB;
 * - Waits for in-flight decode before recycling underlying region decoder in close().
 */
class AndroidLongImageTileDecoder(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : LongImageTileDecoder {
    private val mutex = Mutex()
    private val decoder: BitmapRegionDecoder
    override val width: Int
    override val height: Int
    private val closeRequested = AtomicBoolean(false)

    init {
        require(file.isFile) { "图片文件不存在: ${file.name}" }
        decoder = if (Build.VERSION.SDK_INT >= 31) {
            BitmapRegionDecoder.newInstance(file.absolutePath)
        } else {
            @Suppress("DEPRECATION")
            BitmapRegionDecoder.newInstance(file.absolutePath, false)
        }
        width = decoder.width
        height = decoder.height
        require(width > 0 && height > 0) { "无效图片尺寸" }
    }

    override suspend fun decode(spec: TileSpec): Bitmap = withContext(io) {
        require(spec.left >= 0 && spec.top >= 0 && spec.right > spec.left && spec.bottom > spec.top) {
            "非法瓦片区域"
        }
        require(spec.right <= width && spec.bottom <= height) {
            "瓦片区域越界 (${spec.right}x${spec.bottom} > ${width}x$height)"
        }
        require(spec.sample >= 1 && (spec.sample and (spec.sample - 1)) == 0) {
            "sample 必须为 2 的幂"
        }
        val outW = (spec.right - spec.left + spec.sample - 1) / spec.sample
        val outH = (spec.bottom - spec.top + spec.sample - 1) / spec.sample
        require(outW in 1..MAX_TILE_EDGE && outH in 1..MAX_TILE_EDGE) {
            "瓦片输出边长超限: ${outW}x$outH"
        }
        require(outW.toLong() * outH.toLong() * 4L <= MAX_TILE_BYTES) {
            "单块瓦片超出 4 MiB 预算"
        }

        mutex.withLock {
            if (closeRequested.get() || decoder.isRecycled) {
                if (!decoder.isRecycled) decoder.recycle()
                throw CancellationException("Decoder closed")
            }
            ensureActive()
            val opts = BitmapFactory.Options().apply {
                inSampleSize = spec.sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = decoder.decodeRegion(Rect(spec.left, spec.top, spec.right, spec.bottom), opts)
                ?: error("无法解码图像区域")
            if (closeRequested.get()) {
                bmp.recycle()
                if (!decoder.isRecycled) decoder.recycle()
                throw CancellationException("Decoder closed")
            }
            try {
                ensureActive()
            } catch (e: CancellationException) {
                bmp.recycle()
                throw e
            }
            bmp
        }
    }

    override fun close() {
        closeRequested.set(true)
        if (mutex.tryLock()) {
            try {
                if (!decoder.isRecycled) decoder.recycle()
            } finally {
                mutex.unlock()
            }
        }
        // If decode() currently holds mutex, it recycles the native decoder cleanly on exit without blocking Main.
    }

    companion object {
        val factory: DecoderFactory = DecoderFactory { file ->
            withContext(Dispatchers.IO) {
                val created = AndroidLongImageTileDecoder(file)
                if (!currentCoroutineContext().isActive) {
                    created.close()
                    throw CancellationException("Decoder open cancelled")
                }
                created
            }
        }
    }
}

/**
 * Computes safe tile specs for tall webtoon pages (height > 2048px or exceeding single tile budget).
 */
fun splitLongPageIntoTileSpecs(
    page: PageRef,
    width: Int,
    height: Int,
    targetSample: Int = 1,
): List<TileSpec> {
    if (width <= 0 || height <= 0) return emptyList()
    var sample = 1
    while (sample < targetSample) sample = sample shl 1
    while ((width + sample - 1) / sample > MAX_TILE_EDGE) sample = sample shl 1

    val outW = ((width + sample - 1) / sample).coerceAtLeast(1)
    val maxOutH = minOf(MAX_TILE_EDGE, (MAX_TILE_BYTES / (outW.toLong() * 4L)).toInt().coerceAtLeast(1))
    val sliceSrcH = (maxOutH * sample).coerceAtLeast(sample)
    val specs = mutableListOf<TileSpec>()
    var top = 0
    while (top < height) {
        val bottom = (top + sliceSrcH).coerceAtMost(height)
        specs.add(TileSpec(page = page, left = 0, top = top, right = width, bottom = bottom, sample = sample))
        top = bottom
    }
    return specs
}

/**
 * Generation-safe ReaderEngine managing long-image tile decoding, 32 MiB LRU budget,
 * viewport prefetching, and immediate cancellation on fast jump / source switch.
 */
class DefaultReaderEngine(
    private val resolvePages: suspend (ReadingAnchor) -> List<PageRef>,
    private val resolveFile: suspend (PageRef) -> File,
    private val decoderFactory: DecoderFactory = AndroidLongImageTileDecoder.factory,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val memoryBudgetBytes: Long = minOf(Runtime.getRuntime().maxMemory() / 8L, 32L * 1024L * 1024L),
) : ReaderEngine {
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val stateMutex = Mutex()
    private val decoders = LinkedHashMap<PageRef, LongImageTileDecoder>(4, 0.75f, true)
    private val tileCache = LinkedHashMap<TileSpec, CachedTile>(16, 0.75f, true)
    private var usedBytes: Long = 0L
    @Volatile
    private var currentGeneration: Long = 0L
    @Volatile
    private var viewportToken: Long = 0L
    private var activeJob: Job? = null
    @Volatile
    private var closed = false

    private val _tiles = MutableStateFlow<List<Tile>>(emptyList())
    override val tiles: StateFlow<List<Tile>> = _tiles.asStateFlow()

    private data class CachedTile(val tile: Tile, val bytes: Long)

    override suspend fun resolve(anchor: ReadingAnchor): List<PageRef> = resolvePages(anchor)

    override fun viewport(value: Viewport) {
        if (closed) return
        synchronized(this) {
            if (closed || value.generation < currentGeneration) return
            val generationChanged = value.generation > currentGeneration
            currentGeneration = value.generation
            val myToken = ++viewportToken
            activeJob?.cancel()
            if (generationChanged || value.visible.isEmpty()) {
                _tiles.value = emptyList()
            }
            if (value.visible.isEmpty() && value.ahead.isEmpty()) {
                activeJob = null
                return
            }
            activeJob = scope.launch {
                processViewport(value, myToken)
            }
        }
    }

    private suspend fun processViewport(vp: Viewport, myToken: Long) {
        currentCoroutineContext().ensureActive()
        if (closed || viewportToken != myToken || currentGeneration != vp.generation) return
        val visibleSet = vp.visible.toSet()
        val ordered = (vp.visible + vp.ahead).distinct()

        // Publish any already-cached tiles for this viewport immediately
        publishVisible(vp.generation, myToken, visibleSet)

        for (spec in ordered) {
            currentCoroutineContext().ensureActive()
            if (closed || viewportToken != myToken || currentGeneration != vp.generation) return

            val existing = stateMutex.withLock { tileCache[spec] }
            if (existing != null && !existing.tile.bitmap.isRecycled) {
                if (spec in visibleSet) publishVisible(vp.generation, myToken, visibleSet)
                continue
            }

            val estBytes = estimateBytes(spec)
            val isVisible = spec in visibleSet
            val hasRoom = stateMutex.withLock {
                evictIfNeeded(estBytes, visibleSet)
                usedBytes + estBytes <= memoryBudgetBytes
            }
            if (!hasRoom && !isVisible) continue

            val decoder = try {
                getOrOpenDecoder(spec.page)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                continue
            }

            val bmp = try {
                decoder.decode(spec)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                continue
            }

            if (closed || viewportToken != myToken || currentGeneration != vp.generation) {
                if (!bmp.isRecycled) bmp.recycle()
                return
            }

            val actualBytes = bmp.allocationByteCount.toLong().coerceAtLeast(estBytes)
            var transferred = false
            try {
                stateMutex.withLock {
                    if (closed || viewportToken != myToken || currentGeneration != vp.generation) {
                        return
                    }
                    evictIfNeeded(actualBytes, visibleSet)
                    val tile = Tile(spec = spec, bitmap = bmp, generation = vp.generation)
                    tileCache.remove(spec)?.let { usedBytes = (usedBytes - it.bytes).coerceAtLeast(0L) }
                    tileCache[spec] = CachedTile(tile, actualBytes)
                    usedBytes += actualBytes
                    transferred = true
                }
            } finally {
                if (!transferred && !bmp.isRecycled) {
                    bmp.recycle()
                }
            }
            if (isVisible) publishVisible(vp.generation, myToken, visibleSet)
        }
    }

    private suspend fun publishVisible(generation: Long, myToken: Long, visibleSet: Set<TileSpec>) {
        currentCoroutineContext().ensureActive()
        val snapshot = stateMutex.withLock {
            if (closed || viewportToken != myToken || currentGeneration != generation) return
            tileCache.values
                .filter { it.tile.spec in visibleSet && !it.tile.bitmap.isRecycled }
                .map { it.tile.copy(generation = generation) }
        }
        synchronized(this) {
            if (!closed && viewportToken == myToken && currentGeneration == generation) {
                _tiles.value = snapshot
            }
        }
    }

    private suspend fun getOrOpenDecoder(page: PageRef): LongImageTileDecoder {
        stateMutex.withLock { decoders[page] }?.let { return it }
        val file = resolveFile(page)
        val created = decoderFactory.open(file)
        var accepted = false
        try {
            return stateMutex.withLock {
                if (closed) {
                    throw CancellationException("ReaderEngine closed")
                }
                val existing = decoders[page]
                if (existing != null) {
                    existing
                } else {
                    decoders[page] = created
                    accepted = true
                    if (decoders.size > 4) {
                        val eldestKey = decoders.keys.first()
                        if (eldestKey != page) {
                            decoders.remove(eldestKey)?.close()
                        }
                    }
                    created
                }
            }
        } finally {
            if (!accepted) {
                runCatching { created.close() }
            }
        }
    }

    private fun evictIfNeeded(incomingBytes: Long, protectedVisible: Set<TileSpec>) {
        val iter = tileCache.entries.iterator()
        while (usedBytes + incomingBytes > memoryBudgetBytes && iter.hasNext()) {
            val entry = iter.next()
            if (entry.key in protectedVisible) continue
            usedBytes = (usedBytes - entry.value.bytes).coerceAtLeast(0L)
            iter.remove()
            // NOTE: Never recycle a Bitmap that UI may still be rendering; let GC collect detached frames safely.
        }
    }

    private fun estimateBytes(spec: TileSpec): Long {
        val w = ((spec.right - spec.left + spec.sample - 1) / spec.sample).coerceAtLeast(1)
        val h = ((spec.bottom - spec.top + spec.sample - 1) / spec.sample).coerceAtLeast(1)
        return w.toLong() * h.toLong() * 4L
    }

    override fun cancel() {
        synchronized(this) {
            currentGeneration++
            viewportToken++
            activeJob?.cancel()
            activeJob = null
            _tiles.value = emptyList()
        }
    }

    override fun close() {
        synchronized(this) {
            if (closed) return
            closed = true
            currentGeneration++
            viewportToken++
            activeJob?.cancel()
            activeJob = null
            _tiles.value = emptyList()
        }
        scope.cancel()
        if (stateMutex.tryLock()) {
            try {
                decoders.values.forEach { runCatching { it.close() } }
                decoders.clear()
                tileCache.clear()
                usedBytes = 0L
            } finally {
                stateMutex.unlock()
            }
        } else {
            CoroutineScope(Dispatchers.IO).launch {
                stateMutex.withLock {
                    decoders.values.forEach { runCatching { it.close() } }
                    decoders.clear()
                    tileCache.clear()
                    usedBytes = 0L
                }
            }
        }
    }
}

/**
 * Hardware volume-key page-turn interceptor (§3.4.5):
 * - Intercepts ONLY when resumed && unlocked && readerVisible && !dialogOpen && enabled;
 * - Triggers Turn on first ACTION_DOWN (repeatCount == 0): VolumeDown -> NEXT, VolumeUp -> PREVIOUS;
 * - Consumes repeat DOWN and paired UP so system volume HUD never appears;
 * - Clears pressed state whenever state deactivates or focus is lost.
 */
class DefaultVolumeInterceptor : VolumeInterceptor {
    private var state = VolumeState(
        resumed = false,
        unlocked = false,
        readerVisible = false,
        dialogOpen = false,
        enabled = false,
    )
    private val capturedDownKeys = mutableSetOf<Int>()

    private fun isActive(s: VolumeState): Boolean =
        s.resumed && s.unlocked && s.readerVisible && !s.dialogOpen && s.enabled

    @Synchronized
    override fun update(state: VolumeState) {
        this.state = state
        if (!isActive(state)) {
            capturedDownKeys.clear()
        }
    }

    @Synchronized
    override fun dispatch(event: KeyEvent, turn: (Turn) -> Unit): Boolean =
        dispatchKey(event.keyCode, event.action, event.repeatCount, turn)

    @Synchronized
    internal fun dispatchKey(
        code: Int,
        action: Int,
        repeatCount: Int,
        turn: (Turn) -> Unit,
    ): Boolean {
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        val active = isActive(state)
        return when (action) {
            KeyEvent.ACTION_DOWN -> {
                if (!active) return false
                if (repeatCount == 0) {
                    capturedDownKeys.add(code)
                    turn(if (code == KeyEvent.KEYCODE_VOLUME_DOWN) Turn.NEXT else Turn.PREVIOUS)
                }
                true
            }
            KeyEvent.ACTION_UP -> {
                if (capturedDownKeys.remove(code)) {
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }
}
