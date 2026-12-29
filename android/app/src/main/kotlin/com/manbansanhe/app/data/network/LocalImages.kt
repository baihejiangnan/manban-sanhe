package com.manbansanhe.app.data.network

import android.content.Context
import android.graphics.BitmapFactory
import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

data class ResolvedImageRequest(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

private fun Channel.cacheKey(page: PageRef): String {
    val transformTag = transform?.version?.let { "transform:$it" } ?: "transform:none"
    val identity = listOf(
        key.source,
        key.realm,
        page.editionId,
        page.chapterId,
        page.pageIndex,
        page.locator,
        page.revision,
        prefs.quality,
        prefs.original,
        transformTag,
    ).joinToString { "${it.toString().length}:$it" }
    return MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it) }
}

internal class PrivateImages(
    private val context: Context,
    private val db: AppDatabase,
    private val pageLocatorResolver: suspend (ChannelKey, PageRef, Boolean) -> ResolvedImageRequest = { _, page, _ ->
        ResolvedImageRequest(url = page.locator)
    },
) {
    private val mock = Regex("""mock://images/([a-zA-Z0-9_-]+\.(?:png|jpg|jpeg))""")
    private val offline = File(context.filesDir, "offline")
    private val reloadOnceKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun invalidateCachedPage(directory: File, channel: Channel, page: PageRef) {
        val cacheBase = channel.cacheKey(page)
        reloadOnceKeys.add(cacheBase)
        val root = File(directory, "originals")
        listOf("jpg", "webp", "png", "gif").forEach { ext ->
            val f = File(root, "$cacheBase.$ext")
            if (f.isFile) runCatching { f.delete() }
        }
    }

    suspend fun findExistingFile(directory: File, channel: Channel, page: PageRef): File? {
        if (page.editionId != 0L) {
            val row = runCatching {
                db.downloads().offlinePage(page.editionId, page.chapterId.orEmpty(), page.pageIndex)
            }.getOrNull()
            if (row != null) {
                val file = File(offline, row.relativePath).canonicalFile
                if (file.isFile && file.length() == row.bytes) return file
            }
        }
        val root = File(directory, "originals")
        val cacheBase = channel.cacheKey(page)
        return listOf("jpg", "webp", "png", "gif").firstNotNullOfOrNull { ext ->
            File(root, "$cacheBase.$ext").takeIf { it.isFile && it.length() > 0L }
        }
    }

    suspend fun resolve(directory: File, channel: Channel, page: PageRef): File = withContext(Dispatchers.IO) {
        require(page.chapterId != "" && page.pageIndex >= 0)
        // 1. 优先命中本地离线已落盘页面（若文件缺失或截断损坏，优雅降级回退在线拉取自愈）
        if (page.editionId != 0L) {
            require(db.library().edition(page.editionId).source == channel.key.source)
            val row = db.downloads().offlinePage(page.editionId, page.chapterId.orEmpty(), page.pageIndex)
            if (row != null) {
                val file = File(offline, row.relativePath).canonicalFile
                val safePath = file.toPath().startsWith(offline.canonicalFile.toPath())
                if (safePath && file.isFile && file.length() == row.bytes) {
                    return@withContext file
                }
                runCatching {
                    android.util.Log.w(
                        "PetaloImg",
                        "[${channel.key.source}] 离线文件缺失或损坏，自动回退在线加载: ${row.relativePath}",
                    )
                }
            }
        }

        val root = File(directory, "originals")
        check(root.mkdirs() || root.isDirectory)

        // 2. Mock 样图路径（保留 100% 兼容离线演示与既有单测）
        val mockMatch = mock.matchEntire(page.locator)
        if (mockMatch != null) {
            val name = mockMatch.groupValues[1]
            val target = File(root, channel.cacheKey(page) + "." + name.substringAfterLast('.'))
            if (target.isFile) return@withContext target
            val temp = File.createTempFile("page", ".part", root)
            try {
                val coroutine = currentCoroutineContext()
                context.assets.open("mock/images/$name").use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(16384)
                        while (true) {
                            coroutine.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                        }
                    }
                }
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temp.path, options)
                check(
                    options.outWidth > 0 && options.outHeight > 0 &&
                        (page.width == null || page.width == options.outWidth) &&
                        (page.height == null || page.height == options.outHeight),
                ) { "样图尺寸错误" }
                coroutine.ensureActive()
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                return@withContext target
            } finally {
                if (temp.exists()) temp.delete()
            }
        }

        // 3. 真实网络拉图路径（支持二级解析如 E 站跳图页 -> 原图 + JM 反混淆 ImageTransform 原子落盘）
        val cacheBase = channel.cacheKey(page)
        val forceReload = reloadOnceKeys.remove(cacheBase)
        if (!forceReload) {
            val cached = listOf("jpg", "webp", "png", "gif").firstNotNullOfOrNull { ext ->
                File(root, "$cacheBase.$ext").takeIf { it.isFile && it.length() > 0L }
            }
            if (cached != null) return@withContext cached
        }

        val resolved = pageLocatorResolver(channel.key, page, forceReload)
        val url = resolved.url
        require(url.startsWith("http://") || url.startsWith("https://")) { "不支持的图片地址: $url" }
        if (channel.key.source == Source.EH && url.contains("509.gif", ignoreCase = true)) {
            throw IOException("E站图片配额已达上限(509)，请关闭原图或切换代理节点后重试")
        }

        val rawTemp = File.createTempFile("raw", ".part", root)
        val finalTemp = File.createTempFile("out", ".part", root)
        try {
            val coroutine = currentCoroutineContext()
            val reqBuilder = Request.Builder().url(url)
            resolved.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            val call = channel.client.newCall(reqBuilder.build())
            val contentType = call.execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("图片请求失败 HTTP ${resp.code}")
                val body = resp.body ?: throw IOException("图片响应体为空")
                body.byteStream().use { input ->
                    rawTemp.outputStream().use { output ->
                        val buffer = ByteArray(16384)
                        while (true) {
                            coroutine.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                        }
                    }
                }
                resp.header("Content-Type").orEmpty().lowercase()
            }

            val ext = when {
                contentType.contains("webp") || url.contains(".webp", ignoreCase = true) -> "webp"
                contentType.contains("png") || url.contains(".png", ignoreCase = true) -> "png"
                contentType.contains("gif") || url.contains(".gif", ignoreCase = true) -> "gif"
                else -> "jpg"
            }
            val target = File(root, "$cacheBase.$ext")

            val transform = channel.transform
            val readyFile = if (transform != null && ext != "gif") {
                transform.apply(page, rawTemp, finalTemp)
                if (finalTemp.isFile && finalTemp.length() > 0L) finalTemp else rawTemp
            } else {
                rawTemp
            }

            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(readyFile.path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                throw IOException("无效图片数据")
            }
            if (channel.key.source == Source.EH && ext == "gif" && readyFile.length() < 16_384L && opts.outWidth == 500 && opts.outHeight == 400) {
                throw IOException("E站返回 509 配额限制图，请关闭原图或稍后换节点重试")
            }
            coroutine.ensureActive()
            Files.move(readyFile.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            target
        } finally {
            if (rawTemp.exists()) rawTemp.delete()
            if (finalTemp.exists()) finalTemp.delete()
        }
    }
}

internal class LocalImageLoaderFactory(
    private val context: Context,
    private val images: PrivateImages,
    private val channel: Channel,
    private val sharedMemoryCache: MemoryCache? = null,
) : SourceImageLoaderFactory {
    override fun create(key: ChannelKey, client: OkHttpClient, directory: File): ImageLoader {
        require(key == channel.key && client === channel.client)
        fun fetch(page: PageRef) = Fetcher {
            channel.limited {
                val file = images.resolve(directory, channel, page)
                SourceFetchResult(ImageSource(file.toOkioPath(), FileSystem.SYSTEM), null, DataSource.DISK)
            }
        }
        fun cover(uri: Uri) = PageRef(0, null, 0, uri.toString(), null, null, "1")
        return ImageLoader.Builder(context)
            .memoryCache { sharedMemoryCache ?: MemoryCache.Builder().maxSizePercent(context, 0.10).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(directory, "coil").toOkioPath())
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .eventListener(object : coil3.EventListener() {
                override fun onError(request: coil3.request.ImageRequest, result: coil3.request.ErrorResult) {
                    runCatching {
                        android.util.Log.w(
                            "PetaloImg",
                            "[${channel.key.source}] load failed data=${request.data} err=${result.throwable.javaClass.simpleName}: ${result.throwable.message}",
                        )
                    }
                }
            })
            .components {
                add(Keyer<PageRef> { page, _ -> channel.cacheKey(page) })
                add(Keyer<Uri> { uri, _ -> channel.cacheKey(cover(uri)) })
                add(Fetcher.Factory<PageRef> { page, _, _ -> fetch(page) })
                add(Fetcher.Factory<Uri> { uri, _, _ ->
                    if (uri.scheme == "http" || uri.scheme == "https") null else fetch(cover(uri))
                })
                add(OkHttpNetworkFetcherFactory(callFactory = { client }))
            }.build()
    }
}
