package com.manbansanhe.app.engine.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

@Serializable
internal data class WebDavEncryptedEnvelope(
    val petaloWebDavEnc: Int = 1,
    val alg: String = "PBKDF2-AES-256-GCM+GZIP",
    val iter: Int = DEFAULT_ITERATIONS,
    val salt: String,
    val iv: String,
    val ct: String,
) {
    companion object {
        const val DEFAULT_ITERATIONS: Int = 120_000
    }
}

/**
 * Pure-JVM WebDAV payload codec:
 * - Blank passphrase -> plain UTF-8 BackupV5 JSON (compatible with local JSON export/import);
 * - Non-blank passphrase -> GZIP + PBKDF2WithHmacSHA256 + AES-256-GCM JSON envelope.
 */
object WebDavCrypto {
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val MAX_DECOMPRESSED_BYTES = 8 * 1024 * 1024

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun isEncryptedEnvelope(rawPayload: String): Boolean {
        val trimmed = rawPayload.trim()
        if (!trimmed.startsWith("{")) return false
        val root = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() as? JsonObject ?: return false
        return (root["petaloWebDavEnc"] as? JsonPrimitive)?.intOrNull != null
    }

    fun pack(plainJson: String, passphrase: String?): String {
        val pwd = passphrase?.trim().orEmpty()
        if (pwd.isEmpty()) return plainJson

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val compressed = gzip(plainJson.toByteArray(Charsets.UTF_8))
        val key = deriveKey(pwd, salt, WebDavEncryptedEnvelope.DEFAULT_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(compressed)

        val b64 = Base64.getEncoder()
        val envelope = WebDavEncryptedEnvelope(
            petaloWebDavEnc = 1,
            iter = WebDavEncryptedEnvelope.DEFAULT_ITERATIONS,
            salt = b64.encodeToString(salt),
            iv = b64.encodeToString(iv),
            ct = b64.encodeToString(ciphertext),
        )
        return json.encodeToString(envelope)
    }

    fun unpack(rawPayload: String, passphrase: String?): String {
        if (!isEncryptedEnvelope(rawPayload)) return rawPayload

        val pwd = passphrase?.trim().orEmpty()
        require(pwd.isNotEmpty()) { "云端备份已开启端到端加密，请先填写加密密码" }

        val envelope = try {
            json.decodeFromString<WebDavEncryptedEnvelope>(rawPayload)
        } catch (e: Throwable) {
            throw IllegalArgumentException("云端加密信封格式损坏，无法解析", e)
        }
        require(envelope.petaloWebDavEnc == 1) { "不支持的云端加密版本：v${envelope.petaloWebDavEnc}" }
        require(envelope.iter in 10_000..600_000) { "非法加密迭代次数" }

        val b64 = Base64.getDecoder()
        val salt = b64.decode(envelope.salt)
        val iv = b64.decode(envelope.iv)
        val ct = b64.decode(envelope.ct)
        val key = deriveKey(pwd, salt, envelope.iter)

        val compressed = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (e: AEADBadTagException) {
            throw IllegalArgumentException("加密密码不正确或云端密文已损坏", e)
        } catch (e: Throwable) {
            throw IllegalArgumentException("解密失败：请检查加密密码是否正确", e)
        }

        return gunzipCapped(compressed).toString(Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun gzip(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }

    private fun gunzipCapped(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        GZIPInputStream(ByteArrayInputStream(input)).use { gis ->
            var total = 0
            while (true) {
                val n = gis.read(buf)
                if (n <= 0) break
                total += n
                require(total <= MAX_DECOMPRESSED_BYTES) { "云端备份解压后超过 8 MiB 安全上限" }
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray()
    }
}
