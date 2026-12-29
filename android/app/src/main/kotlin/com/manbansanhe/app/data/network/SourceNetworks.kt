package com.manbansanhe.app.data.network

import android.content.Context
import android.util.Log
import coil3.ImageLoader
import coil3.memory.MemoryCache
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.auth.SourceAuthVault
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.prefs.validateSourcePrefs
import com.manbansanhe.app.data.source.pica.RealPicaSource
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.Proxy
import java.net.ProxySelector
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private class VaultBackedCookieJar(
    private val key: ChannelKey,
    private val vault: SourceAuthVault?,
) : CookieJar {
    private val memory = mutableListOf<Cookie>()

    @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (vault != null) {
            vault.saveCookies(key, cookies)
            return
        }
        for (cookie in cookies) {
            memory.removeAll { it.name == cookie.name && it.path == cookie.path && it.domain == cookie.domain }
            if (cookie.expiresAt > System.currentTimeMillis()) memory.add(cookie)
        }
    }

    @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (vault != null) return vault.loadCookiesFor(key, url)
        memory.removeAll { it.expiresAt <= System.currentTimeMillis() }
        return memory.filter { it.matches(url) }
    }

    @Synchronized fun clear() {
        memory.clear()
    }
}

internal class Channel(
    val key: ChannelKey,
    val prefs: SourcePrefs,
    private val baseClient: OkHttpClient,
    private val configStore: SourceConfigStore?,
    private val authVault: SourceAuthVault?,
    val transform: ImageTransform?,
) {
    init {
        require(key.realm != Realm.EX || key.source == Source.EH)
        validateSourcePrefs(key.source, prefs)
    }

    private val cookies = VaultBackedCookieJar(key, authVault)
    private val permits = Semaphore(prefs.parallel)
    private val jobs = mutableSetOf<Job>()
    private val activeCalls = Collections.newSetFromMap(ConcurrentHashMap<Call, Boolean>())
    private var retired = false
    private var nextStart = 0L

    val client = baseClient.newBuilder().apply {
        cookieJar(cookies)
        when (val policy = prefs.proxy) {
            ProxyPolicy.FollowSystem -> ProxySelector.getDefault()?.let { proxySelector(it) }
            ProxyPolicy.Direct -> proxy(Proxy.NO_PROXY)
            is ProxyPolicy.Http -> proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(policy.host, policy.port)))
        }
        addInterceptor { chain ->
            val call = chain.call()
            activeCalls.add(call)
            try {
            val origReq = chain.request()
            val cfg = configStore
            if (cfg == null || !cfg.isRealMode(key.source)) {
                throw IOException("当前源处于离线演示模式，禁止外部网络连接")
            }

            // 1. 兼容修复数据库旧缓存里的哔咔 /static/tobeimg/ 与 /static/tobs/ 路径
            var req = origReq
            if (key.source == Source.PICA) {
                val p = req.url.encodedPath
                val rewritten = when {
                    p.startsWith("/static/tobeimg/") ->
                        "https://img.picacomic.com/${p.removePrefix("/static/tobeimg/")}"
                    p.startsWith("/static/tobs/") ->
                        "https://storage-b.picacomic.com/static/${p.removePrefix("/static/tobs/")}"
                    else -> null
                }?.toHttpUrlOrNull()
                if (rewritten != null) {
                    req = req.newBuilder().url(rewritten).build()
                }
            }

            val host = req.url.host
            if (!cfg.isHostAllowed(key, host)) {
                throw IOException("已拦截非 ${key.source.name} 白名单主机: $host")
            }

            val nextReq = req.newBuilder().apply {
                if (req.header("User-Agent") == null) {
                    header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                    )
                }
                if (key.source == Source.JM && req.url.encodedPath.startsWith("/media/")) {
                    if (req.header("Referer") == null) {
                        header("Referer", "https://${cfg.resolveJmApiDomain(prefs.apiRoute)}/")
                    }
                    if (req.header("X-Requested-With") == null) {
                        header("X-Requested-With", "com.JMComic3.app")
                    }
                    if (req.header("Accept") == null) {
                        header("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
                    }
                }
            }.build()

            // 2. 执行请求 + 代理瞬断自愈重试（GET 遇 connection closed/reset 自动新建连接重试 1 次）+ 图床节点智能回退
            val fallbacks = buildImageFallbackUrls(key, nextReq.url, cfg)
            var lastErr: IOException? = null
            var resp: Response? = null
            val maxPrimaryAttempts = if (nextReq.method.equals("GET", ignoreCase = true) && fallbacks.isEmpty()) 2 else 1
            for (attempt in 1..maxPrimaryAttempts) {
                if (chain.call().isCanceled()) throw (lastErr ?: IOException("Canceled"))
                val attemptReq = if (attempt == 1) {
                    nextReq
                } else {
                    // 二次重试强制建全新连接，绕开已被代理掐断的僵尸连接
                    nextReq.newBuilder().header("Connection", "close").build()
                }
                try {
                    resp = chain.proceed(attemptReq)
                    if (resp.isSuccessful || fallbacks.isEmpty()) {
                        if (!resp.isSuccessful) {
                            logNetWarn("[${key.source}] HTTP ${resp.code} ${attemptReq.url}")
                        }
                        return@addInterceptor resp
                    }
                    logNetWarn("[${key.source}] HTTP ${resp.code} ${attemptReq.url}, trying ${fallbacks.size} fallback(s)")
                    break
                } catch (e: IOException) {
                    if (chain.call().isCanceled()) throw e
                    lastErr = e
                    logNetWarn("[${key.source}] IOException(try=$attempt) ${attemptReq.url}: ${e.message}")
                    // SocketTimeoutException / InterruptedIOException 不再无脑重试一整轮，避免把 24s 超时翻倍
                    if (attempt < maxPrimaryAttempts && isTransientProxyDrop(e) && !isTimeoutFailure(e)) {
                        try { Thread.sleep(220L) } catch (_: InterruptedException) {}
                        continue
                    }
                    if (fallbacks.isEmpty()) throw e
                    break
                }
            }

            for (altUrl in fallbacks) {
                if (chain.call().isCanceled()) throw (lastErr ?: IOException("Canceled"))
                if (!cfg.isHostAllowed(key, altUrl.host)) continue
                resp?.close()
                resp = null
                try {
                    val altReq = nextReq.newBuilder().url(altUrl).build()
                    val altResp = chain.proceed(altReq)
                    if (altResp.isSuccessful) return@addInterceptor altResp
                    logNetWarn("[${key.source}] fallback HTTP ${altResp.code} $altUrl")
                    resp = altResp
                } catch (e: IOException) {
                    lastErr = e
                    logNetWarn("[${key.source}] fallback IOException $altUrl: ${e.message}")
                }
            }
            resp ?: throw (lastErr ?: IOException("图片加载失败: ${nextReq.url}"))
            } finally {
                activeCalls.remove(call)
            }
        }
    }.build()

    suspend fun <T> limited(block: suspend () -> T): T = coroutineScope {
        val job = coroutineContext.job
        synchronized(jobs) {
            if (retired) throw CancellationException()
            jobs.add(job)
        }
        try {
            // 先计算错峰槽位并在申请并发名额之前完成等待，避免空等错峰时白占 permit
            val wait = synchronized(jobs) {
                val now = System.nanoTime()
                val start = maxOf(now, nextStart)
                // E站严格错峰间隔防封 IP（320ms），其余源轻节奏错峰（25ms）
                val stepNs = if (key.source == Source.EH) 320_000_000L else 25_000_000L
                nextStart = start + stepNs
                (start - now) / 1_000_000L
            }
            if (wait > 0) delay(wait)
            permits.withPermit {
                ensureActive()
                block().also { ensureActive() }
            }
        } finally {
            synchronized(jobs) { jobs.remove(job) }
        }
    }

    fun retire() {
        val active = synchronized(jobs) { retired = true; jobs.toList() }
        active.forEach { it.cancel() }
        // 仅取消本源在途请求，不影响共享 OkHttpClient 连接池中其他平台正在加载的图片
        activeCalls.toList().forEach { runCatching { it.cancel() } }
        activeCalls.clear()
        cookies.clear()
    }
}

class SourceNetworks(
    context: Context,
    db: AppDatabase,
    private val store: SettingsStore,
    initial: Settings,
    private val configStore: SourceConfigStore? = null,
    private val authVault: SourceAuthVault? = null,
    private val transformProvider: (ChannelKey) -> ImageTransform? = { null },
    pageLocatorResolver: suspend (ChannelKey, PageRef, Boolean) -> ResolvedImageRequest = { _, page, _ ->
        ResolvedImageRequest(url = page.locator)
    },
) : SourceNetworkRegistry {
    private val app = context.applicationContext
    private val images = PrivateImages(app, db, pageLocatorResolver)
    private val prefs = initial.sources.toMutableMap()
    private val mutex = Mutex()
    private val channels = mutableMapOf<ChannelKey, Entry>()

    // 全局共享基础 OkHttpClient（复用统一线程池与连接池，缩短空闲保活至 30s 防 VPN 静默掐断）
    private val sharedBaseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(SmartIpv4Dns)
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(24, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .dispatcher(Dispatcher().apply {
                maxRequests = 24
                maxRequestsPerHost = 6
            })
            .connectionPool(ConnectionPool(8, 30, TimeUnit.SECONDS))
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    // 全局共享 Coil 内存缓存（配合 largeHeap 统一控制在 14% 堆内存，后台/低内存时自动裁剪释放）
    private val sharedMemoryCache: MemoryCache by lazy {
        MemoryCache.Builder().maxSizePercent(app, 0.14).build()
    }

    @Volatile
    private var memoryCacheInitialized: Boolean = false

    fun trimMemory(level: Int) {
        if (!memoryCacheInitialized) return
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        ) {
            runCatching { sharedMemoryCache.clear() }
        }
    }

    private inner class Entry(val channel: Channel) {
        val directory = File(app.cacheDir, "images/${channel.key.source}/${channel.key.realm}")
        val loader = lazy {
            memoryCacheInitialized = true
            LocalImageLoaderFactory(app, images, channel, sharedMemoryCache)
                .create(channel.key, channel.client, directory)
        }

        fun close(deleteDiskCache: Boolean) {
            channel.retire()
            if (loader.isInitialized()) {
                if (deleteDiskCache) {
                    runCatching { loader.value.diskCache?.clear() }
                    runCatching { sharedMemoryCache.clear() }
                }
                runCatching { loader.value.shutdown() }
            }
            if (deleteDiskCache && directory.exists()) {
                runCatching {
                    if (!directory.deleteRecursively()) {
                        logNetWarn("分源磁盘缓存部分文件占用，稍后自动回收: ${directory.name}")
                    }
                }.onFailure { err ->
                    logNetWarn("分源缓存清理异常: ${err.message}")
                }
            }
        }
    }

    @Synchronized private fun entry(key: ChannelKey) =
        channels.getOrPut(key) {
            Entry(Channel(key, prefs.getValue(key.source), sharedBaseClient, configStore, authVault, transformProvider(key)))
        }

    override fun client(key: ChannelKey) = entry(key).channel.client
    @Synchronized override fun loader(key: ChannelKey): ImageLoader = entry(key).loader.value
    override fun transform(key: ChannelKey): ImageTransform? {
        require(key.source == Source.EH || key.realm == Realm.STANDARD)
        return transformProvider(key)
    }

    override suspend fun <T> limited(key: ChannelKey, block: suspend () -> T) = entry(key).channel.limited(block)

    suspend fun file(key: ChannelKey, page: PageRef): File {
        val e = entry(key)
        return e.channel.limited { images.resolve(e.directory, e.channel, page) }
    }

    /**
     * 失效指定页面的本地磁盘/内存缓存并标记下一次拉取走强制重载（E站自动切换 nl 节点）。
     */
    suspend fun invalidatePage(key: ChannelKey, page: PageRef) = withContext(Dispatchers.IO) {
        val e = entry(key)
        images.invalidateCachedPage(e.directory, e.channel, page)
        if (e.loader.isInitialized()) {
            e.loader.value.memoryCache?.clear()
        }
    }

    /**
     * 获取已落盘（含离线/已反混淆）的页面文件，供长按保存到相册零重复下载复用；
     * 若尚未缓存则拉取落盘后返回。
     */
    suspend fun existingOrFetchPageFile(key: ChannelKey, page: PageRef): File {
        val e = entry(key)
        val cached = withContext(Dispatchers.IO) { images.findExistingFile(e.directory, e.channel, page) }
        return cached ?: e.channel.limited { images.resolve(e.directory, e.channel, page) }
    }

    override suspend fun configure(key: ChannelKey, prefs: SourcePrefs): Unit = mutex.withLock {
        require(key.source == Source.EH || key.realm == Realm.STANDARD)
        validateSourcePrefs(key.source, prefs)
        store.update { it.copy(sources = it.sources + (key.source to prefs)) }
        withContext(NonCancellable + Dispatchers.IO) {
            synchronized(this@SourceNetworks) {
                this@SourceNetworks.prefs[key.source] = prefs
                // 修改并发/线路/画质等配置时保留磁盘已缓存图片，避免重新下载卡顿
                channels.remove(key)?.close(deleteDiskCache = false)
            }
        }
    }

    override suspend fun clear(key: ChannelKey) = mutex.withLock {
        withContext(Dispatchers.IO) {
            synchronized(this@SourceNetworks) {
                val old = entry(key)
                channels.remove(key)
                old.close(deleteDiskCache = true)
            }
        }
    }
}

private fun logNetWarn(msg: String) {
    runCatching { Log.w("PetaloNet", msg) }
}

/**
 * 温和 LRU 清理 `cacheDir/images/<source>/<realm>/originals/` 下的过期在线缓存图：
 * - 仅在总大小超出 `maxBytes` 时，按最后修改时间从旧到新逐一删至 `maxBytes * 85%` 水位线；
 * - 严格只扫描 `originals` 目录，永不触碰 `filesDir/offline` 的用户离线下载漫画。
 */
fun pruneImageOriginalsCacheByLru(cacheImagesRoot: File, maxBytes: Long): Int {
    if (maxBytes <= 0L || !cacheImagesRoot.isDirectory) return 0
    val files = mutableListOf<File>()
    cacheImagesRoot.walkTopDown().forEach { f ->
        if (f.isFile && f.parentFile?.name == "originals") {
            files.add(f)
        }
    }
    var total = files.sumOf { it.length() }
    if (total <= maxBytes) return 0
    val targetBytes = (maxBytes * 85L) / 100L
    files.sortBy { it.lastModified() }
    var removed = 0
    for (f in files) {
        if (total <= targetBytes) break
        val len = f.length()
        if (runCatching { f.delete() }.getOrDefault(false)) {
            total -= len
            removed++
        }
    }
    return removed
}

private fun isTimeoutFailure(e: IOException): Boolean =
    generateSequence<Throwable>(e) { it.cause }.any {
        it is SocketTimeoutException || it is InterruptedIOException
    }

private fun isTransientProxyDrop(e: IOException): Boolean {
    val msg = e.message.orEmpty().lowercase()
    return msg.contains("connection closed") ||
        msg.contains("unexpected end of stream") ||
        msg.contains("reset") ||
        msg.contains("eof") ||
        msg.contains("broken pipe")
}

private fun buildImageFallbackUrls(
    key: ChannelKey,
    url: HttpUrl,
    cfg: SourceConfigStore,
): List<HttpUrl> {
    val result = mutableListOf<HttpUrl>()
    when (key.source) {
        Source.PICA -> {
            // 仅对图片资源启用兜底（跳过 API 域名）
            val apiHost = cfg.current().pica.apiBaseUrl
                .removePrefix("https://").removePrefix("http://").substringBefore('/').lowercase()
            if (url.host.equals(apiHost, ignoreCase = true)) return emptyList()

            // 1. 如果是 imgproxy 路径（img.picacomic.com/.../aHR0cHM6...jpg），解码原始源图直链作为兜底
            RealPicaSource.decodeImgProxyOriginUrl(url.toString())?.toHttpUrlOrNull()?.let { decoded ->
                if (decoded != url) result.add(decoded)
            }
            // 2. storage1 / storage-b 失败时尝试 s3.picacomic.com 及对端存储节点
            val altHosts = listOf("s3.picacomic.com", "storage-b.picacomic.com", "storage1.picacomic.com")
            for (altHost in altHosts) {
                if (!altHost.equals(url.host, ignoreCase = true)) {
                    // 若是 imgproxy 路径，不对 s3 复用 imgproxy 路径；只对 /static/... 复用
                    if (url.encodedPath.startsWith("/static/")) {
                        result.add(url.newBuilder().host(altHost).build())
                    }
                }
            }
            // 对解出来的原始直链也补一个 s3 兜底
            result.firstOrNull()?.let { decoded ->
                if (decoded.encodedPath.startsWith("/static/") && !decoded.host.equals("s3.picacomic.com", ignoreCase = true)) {
                    result.add(decoded.newBuilder().host("s3.picacomic.com").build())
                }
            }
        }
        Source.JM -> {
            if (!url.encodedPath.startsWith("/media/")) return emptyList()
            for (imgDomain in cfg.current().jm.imageDomains) {
                if (!imgDomain.equals(url.host, ignoreCase = true)) {
                    result.add(url.newBuilder().host(imgDomain).build())
                }
            }
        }
        Source.EH -> Unit
    }
    return result.distinctBy { it.toString() }.take(2)
}
