package com.manbansanhe.app.data.source.jm

import com.manbansanhe.app.data.config.JmRouteConfig
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

data class DescrambleBand(
    val srcTop: Int,
    val dstTop: Int,
    val height: Int,
)

/**
 * 纯 JVM JMComic 加解密与切图反混淆数学核心（零 Android 依赖，支持 100% 离线单测）：
 * - token = MD5(timestamp + appSecret)
 * - AES-256-ECB / PKCS5Padding 响应体解密（key = MD5(timestamp + dataSecret) 的 32 字节 UTF-8）
 * - 兼容三代 scramble_id 阈值（220980 / 268850 / 421926）的精准切片数与像素带映射
 */
object JmCrypto {
    fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun buildToken(tsSeconds: Long, appSecret: String): String = md5Hex("$tsSeconds$appSecret")

    fun buildTokenParam(tsSeconds: Long, appVersion: String): String = "$tsSeconds,$appVersion"

    fun decryptData(encryptedBase64: String, tsSeconds: Long, dataSecret: String): String {
        val clean = encryptedBase64.trim()
        if (clean.startsWith("{") || clean.startsWith("[")) return clean
        val keyBytes = md5Hex("$tsSeconds$dataSecret").toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
        val decoded = Base64.getMimeDecoder().decode(clean)
        return String(cipher.doFinal(decoded), Charsets.UTF_8)
    }

    /**
     * 按 JM 官方客户端规则计算需要垂直重排的切片段数（返回 0 表示无需反混淆）：
     */
    fun calculateSliceCount(
        photoId: Long,
        imageNameWithoutExt: String,
        cfg: JmRouteConfig = JmRouteConfig(),
    ): Int {
        if (photoId < cfg.scrambleId) return 0
        if (photoId < cfg.scrambleNewId) return 10
        val hash = md5Hex("$photoId$imageNameWithoutExt")
        val lastCode = hash.last().code
        return if (photoId < cfg.scrambleLatestId) {
            (lastCode % 10) * 2 + 2
        } else {
            (lastCode % 8) * 2 + 2
        }
    }

    /**
     * 计算无 1px 缝隙的垂直重排像素带列表：
     * 混淆图将原图从底到顶切块堆叠，且最后一块吸收 remainder = height % sliceCount。
     */
    fun computeDescrambleBands(imageHeight: Int, sliceCount: Int): List<DescrambleBand> {
        if (sliceCount <= 1 || imageHeight <= 0) {
            return listOf(DescrambleBand(0, 0, imageHeight.coerceAtLeast(0)))
        }
        val baseH = imageHeight / sliceCount
        val remainder = imageHeight % sliceCount
        val bands = ArrayList<DescrambleBand>(sliceCount)
        var dstTop = 0
        for (i in 0 until sliceCount) {
            val h = if (i == 0) baseH + remainder else baseH
            val srcTop = imageHeight - (baseH * (i + 1)) - remainder
            val fixedSrcTop = if (i == 0) imageHeight - h else srcTop
            bands.add(DescrambleBand(srcTop = fixedSrcTop.coerceAtLeast(0), dstTop = dstTop, height = h))
            dstTop += h
        }
        return bands
    }

    fun extractPhotoIdAndImageName(locator: String): Pair<Long, String>? {
        val m = Regex("""/media/photos/(\d+)/([^/?#]+)""").find(locator) ?: return null
        val photoId = m.groupValues[1].toLongOrNull() ?: return null
        val fileName = m.groupValues[2]
        val baseName = fileName.substringBeforeLast('.')
        if (baseName.isEmpty()) return null
        return photoId to baseName
    }
}
