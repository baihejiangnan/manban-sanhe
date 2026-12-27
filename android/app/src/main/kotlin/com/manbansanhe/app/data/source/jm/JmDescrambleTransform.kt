package com.manbansanhe.app.data.source.jm

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import com.manbansanhe.app.contract.ImageTransform
import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.data.config.SourceConfigStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * JM 切图反混淆处理器（实现冻结契约 ImageTransform）：
 * - 在线阅读、离线下载、CBZ 导出三条链路共用同一套零损坏重组落盘逻辑；
 * - 若 photoId < scrambleId 或无需切分，直接快速拷贝直通。
 */
class JmDescrambleTransform(
    private val configStore: SourceConfigStore,
) : ImageTransform {

    override val version: String = "jm-descramble-v2"

    override suspend fun apply(page: PageRef, input: File, output: File): Unit = withContext(Dispatchers.Default) {
        val parsed = JmCrypto.extractPhotoIdAndImageName(page.locator)
        if (parsed == null) {
            input.copyTo(output, overwrite = true)
            return@withContext
        }
        val (photoId, baseName) = parsed
        val slices = JmCrypto.calculateSliceCount(photoId, baseName, configStore.current().jm)
        if (slices <= 1) {
            input.copyTo(output, overwrite = true)
            return@withContext
        }

        val src = BitmapFactory.decodeFile(input.absolutePath)
        if (src == null) {
            input.copyTo(output, overwrite = true)
            return@withContext
        }

        var dst: Bitmap? = null
        try {
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= slices) {
                input.copyTo(output, overwrite = true)
                return@withContext
            }
            dst = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(dst)
            val bands = JmCrypto.computeDescrambleBands(h, slices)
            for (b in bands) {
                if (b.height <= 0) continue
                val srcRect = Rect(0, b.srcTop, w, (b.srcTop + b.height).coerceAtMost(h))
                val dstRect = Rect(0, b.dstTop, w, (b.dstTop + b.height).coerceAtMost(h))
                canvas.drawBitmap(src, srcRect, dstRect, null)
            }
            output.outputStream().use { os ->
                dst.compress(Bitmap.CompressFormat.JPEG, 92, os)
            }
        } finally {
            src.recycle()
            dst?.recycle()
        }
    }
}
