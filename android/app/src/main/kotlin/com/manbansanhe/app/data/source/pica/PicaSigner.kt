package com.manbansanhe.app.data.source.pica

import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.data.config.PicaRouteConfig
import java.util.Locale
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 纯 JVM PicACG（哔咔）5 段小写 HMAC-SHA256 请求签名器（零 Android 依赖，支持 100% 离线单测）：
 * - raw = (cleanPath + time + nonce + method + apiKey).lowercase(Locale.US)
 * - signature = HMAC-SHA256(hmacSecret, raw) 小写 64 位十六进制
 */
object PicaSigner {
    fun sign(
        path: String,
        method: String,
        timestampSeconds: Long,
        nonce: String,
        apiKey: String,
        hmacSecret: String,
    ): String {
        val cleanPath = path.trimStart('/')
        val payload = (cleanPath + timestampSeconds.toString() + nonce + method + apiKey).lowercase(Locale.US)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hmacSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun generateNonce(): String = UUID.randomUUID().toString().replace("-", "").lowercase(Locale.US)

    fun mapImageQuality(quality: Quality): String = when (quality) {
        Quality.LOW -> "low"
        Quality.STANDARD -> "medium"
        Quality.HIGH -> "high"
        Quality.ORIGINAL -> "original"
    }

    fun buildHeaders(
        path: String,
        method: String,
        cfg: PicaRouteConfig,
        channel: String,
        quality: Quality,
        bearerToken: String?,
        timestampSeconds: Long = System.currentTimeMillis() / 1000L,
        nonce: String = generateNonce(),
    ): Map<String, String> {
        val sig = sign(path, method, timestampSeconds, nonce, cfg.apiKey, cfg.hmacSecret)
        return buildMap {
            put("api-key", cfg.apiKey)
            put("accept", "application/vnd.picacomic.com.v1+json")
            put("app-channel", channel)
            put("time", timestampSeconds.toString())
            put("nonce", nonce)
            put("signature", sig)
            put("app-version", cfg.appVersion)
            put("app-uuid", cfg.appUuid)
            put("app-platform", cfg.appPlatform)
            put("app-build-version", cfg.appBuildVersion)
            put("image-quality", mapImageQuality(quality))
            put("User-Agent", "okhttp/3.8.1")
            if (!bearerToken.isNullOrBlank()) {
                put("authorization", bearerToken)
            }
        }
    }
}
