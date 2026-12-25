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
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

private fun Channel.cacheKey(page: PageRef): String {
    val identity = listOf(key.source, key.realm, page.editionId, page.chapterId, page.pageIndex,
        page.locator, page.revision, prefs.quality, prefs.original, "transform:none")
        .joinToString { "${it.toString().length}:$it" }
    return MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it) }
}

internal class PrivateImages(private val context: Context, private val db: AppDatabase) {
    private val mock = Regex("""mock://images/([a-zA-Z0-9_-]+\.(?:png|jpg|jpeg))""")
    private val offline = File(context.filesDir, "offline")

    suspend fun resolve(directory: File, channel: Channel, page: PageRef): File = withContext(Dispatchers.IO) {
        require(page.chapterId != "" && page.pageIndex >= 0)
        if (page.editionId != 0L) {
            require(db.library().edition(page.editionId).source == channel.key.source)
            val row = db.downloads().offlinePage(page.editionId, page.chapterId.orEmpty(), page.pageIndex)
            if (row != null) {
                val file = File(offline, row.relativePath).canonicalFile
                require(file.toPath().startsWith(offline.canonicalFile.toPath()))
                check(file.isFile && file.length() == row.bytes) { "离线文件缺失或损坏" }
                return@withContext file
            }
        }
        val name = requireNotNull(mock.matchEntire(page.locator)) { "非法图片标识" }.groupValues[1]
        val root = File(directory, "originals")
        val target = File(root, channel.cacheKey(page) + "." + name.substringAfterLast('.'))
        if (target.isFile) return@withContext target
        check(root.mkdirs() || root.isDirectory)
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
            check(options.outWidth > 0 && options.outHeight > 0 &&
                (page.width == null || page.width == options.outWidth) &&
                (page.height == null || page.height == options.outHeight)) { "样图尺寸错误" }
            coroutine.ensureActive()
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            target
        } finally {
            if (temp.exists()) check(temp.delete())
        }
    }
}

internal class LocalImageLoaderFactory(
    private val context: Context, private val images: PrivateImages, private val channel: Channel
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
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.05).build() }
            .diskCache { DiskCache.Builder().directory(File(directory, "coil").toOkioPath()).build() }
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
