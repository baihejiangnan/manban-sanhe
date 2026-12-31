package com.manbansanhe.app.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.HttpUrl
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class StoredCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val expiresAt: Long = Long.MAX_VALUE,
    val secure: Boolean = true,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false,
) {
    fun toOkHttp(): Cookie? = runCatching {
        Cookie.Builder()
            .name(name)
            .value(value)
            .path(path)
            .expiresAt(expiresAt)
            .apply {
                if (hostOnly) hostOnlyDomain(domain) else domain(domain)
                if (secure) secure()
                if (httpOnly) httpOnly()
            }
            .build()
    }.getOrNull()

    companion object {
        fun fromOkHttp(c: Cookie): StoredCookie = StoredCookie(
            name = c.name,
            value = c.value,
            domain = c.domain,
            path = c.path,
            expiresAt = c.expiresAt,
            secure = c.secure,
            httpOnly = c.httpOnly,
            hostOnly = c.hostOnly,
        )
    }
}

@Serializable
data class ChannelAuthRecord(
    val cookies: List<StoredCookie> = emptyList(),
    val bearerToken: String? = null,
    val username: String? = null,
    val userId: String? = null,
    val updatedAt: Long = 0L,
) {
    val isLoggedIn: Boolean
        get() = !bearerToken.isNullOrBlank() || cookies.any {
            it.value.isNotBlank() && it.expiresAt > System.currentTimeMillis() &&
                (it.name == "ipb_member_id" || it.name == "ipb_pass_hash" || it.name == "AVS" || it.name == "remember")
        }
}

@Serializable
private data class AuthVaultPayload(
    val channels: Map<String, ChannelAuthRecord> = emptyMap(),
)

/**
 * 三源物理隔离加密凭据仓（独立于应用锁仓，绝不参与 JSON 备份导出）：
 * - 按 ChannelKey（JM / PICA / EH-STANDARD / EH-EX）独立保存 Cookie 与 Bearer Token；
 * - 使用 AndroidKeyStore AES-256-GCM 落盘加密；
 * - 单源退出或 clear() 仅擦除对应通道凭据，绝不跨源泄漏。
 */
class SourceAuthVault(context: Context) {
    private val app = context.applicationContext
    private val vaultFile = File(app.filesDir, "source_auth_vault_v1.enc")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()

    private val _records = MutableStateFlow(loadAll())
    val records: StateFlow<Map<ChannelKey, ChannelAuthRecord>> = _records.asStateFlow()

    private fun keyId(key: ChannelKey): String = "${key.source.name}:${key.realm.name}"

    private fun parseKeyId(raw: String): ChannelKey? {
        val parts = raw.split(':')
        if (parts.size != 2) return null
        val src = runCatching { Source.valueOf(parts[0]) }.getOrNull() ?: return null
        val realm = runCatching { Realm.valueOf(parts[1]) }.getOrNull() ?: return null
        return ChannelKey(src, realm)
    }

    fun record(key: ChannelKey): ChannelAuthRecord = _records.value[key] ?: ChannelAuthRecord()

    fun isLoggedIn(key: ChannelKey): Boolean = record(key).isLoggedIn

    fun token(key: ChannelKey): String? = record(key).bearerToken?.takeIf { it.isNotBlank() }

    fun jmAvs(): String? = record(ChannelKey(Source.JM, Realm.STANDARD))
        .cookies
        .firstOrNull { it.name == "AVS" && it.value.isNotBlank() && it.expiresAt > System.currentTimeMillis() }
        ?.value

    fun jmUserId(): String? = record(ChannelKey(Source.JM, Realm.STANDARD))
        .userId?.takeIf { it.isNotBlank() }

    fun saveCookies(key: ChannelKey, incoming: List<Cookie>) = synchronized(lock) {
        val now = System.currentTimeMillis()
        val cur = record(key)
        val merged = cur.cookies.filter { it.expiresAt > now }.toMutableList()
        for (c in incoming) {
            merged.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
            if (c.expiresAt > now && c.value.isNotEmpty()) {
                merged.add(StoredCookie.fromOkHttp(c))
            }
        }
        updateRecordLocked(key, cur.copy(cookies = merged, updatedAt = now))
    }

    fun loadCookiesFor(key: ChannelKey, url: HttpUrl): List<Cookie> = synchronized(lock) {
        val now = System.currentTimeMillis()
        val cur = record(key)
        val valid = cur.cookies.filter { it.expiresAt > now }
        if (valid.size != cur.cookies.size) {
            updateRecordLocked(key, cur.copy(cookies = valid, updatedAt = now))
        }
        valid.mapNotNull { it.toOkHttp() }.filter { it.matches(url) }
    }

    /**
     * 解析并保存手动粘贴的 Cookie 字符串（如 "ipb_member_id=xxx; ipb_pass_hash=yyy; igneous=zzz"），
     * 同时写入 EH 表站与里站通道以便无缝切换。
     */
    fun saveManualEhCookies(rawCookieString: String, username: String? = null): Boolean = synchronized(lock) {
        val pairs = rawCookieString.split(';', '\n')
            .mapNotNull { seg ->
                val idx = seg.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val k = seg.substring(0, idx).trim()
                val v = seg.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) k to v else null
            }
            .toMap()
        if (pairs["ipb_member_id"].isNullOrBlank() || pairs["ipb_pass_hash"].isNullOrBlank()) {
            return false
        }
        val now = System.currentTimeMillis()
        val exp = now + 365L * 24 * 3600 * 1000L
        val stdCookies = pairs.map { (k, v) ->
            StoredCookie(name = k, value = v, domain = "e-hentai.org", expiresAt = exp)
        }
        val exCookies = pairs.map { (k, v) ->
            StoredCookie(name = k, value = v, domain = "exhentai.org", expiresAt = exp)
        }
        val label = username?.takeIf { it.isNotBlank() } ?: "ID ${pairs["ipb_member_id"]}"
        updateRecordLocked(
            ChannelKey(Source.EH, Realm.STANDARD),
            ChannelAuthRecord(cookies = stdCookies, username = label, updatedAt = now),
        )
        updateRecordLocked(
            ChannelKey(Source.EH, Realm.EX),
            ChannelAuthRecord(cookies = exCookies, username = label, updatedAt = now),
        )
        true
    }

    fun saveToken(key: ChannelKey, token: String, username: String? = null) = synchronized(lock) {
        val cur = record(key)
        updateRecordLocked(
            key,
            cur.copy(
                bearerToken = token.trim(),
                username = username ?: cur.username,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    fun saveUsername(key: ChannelKey, username: String) = synchronized(lock) {
        val cur = record(key)
        updateRecordLocked(key, cur.copy(username = username, updatedAt = System.currentTimeMillis()))
    }

    /**
     * 保存 JM天堂登录会话：将返回的 AVS（字段 s）写入全部 API 域名，并持久化 jwttoken。
     */
    fun saveJmSession(
        avs: String?,
        jwtToken: String?,
        username: String,
        apiDomains: List<String>,
        userId: String? = null,
    ) = synchronized(lock) {
        val key = ChannelKey(Source.JM, Realm.STANDARD)
        val now = System.currentTimeMillis()
        val exp = now + 180L * 24 * 3600 * 1000L
        val cur = record(key)
        val merged = cur.cookies.filter { it.expiresAt > now && it.name != "AVS" }.toMutableList()
        if (!avs.isNullOrBlank()) {
            apiDomains.map { it.lowercase().removePrefix("www.") }.distinct().forEach { rootDomain ->
                merged.add(
                    StoredCookie(
                        name = "AVS",
                        value = avs.trim(),
                        domain = rootDomain,
                        expiresAt = exp,
                        secure = true,
                    ),
                )
            }
        }
        updateRecordLocked(
            key,
            cur.copy(
                cookies = merged,
                bearerToken = jwtToken?.takeIf { it.isNotBlank() } ?: cur.bearerToken,
                username = username.ifBlank { cur.username },
                userId = userId?.trim()?.takeIf { it.isNotBlank() } ?: cur.userId,
                updatedAt = now,
            ),
        )
    }

    fun clear(key: ChannelKey) = synchronized(lock) {
        val next = _records.value.toMutableMap()
        next.remove(key)
        if (key.source == Source.EH) {
            next.remove(ChannelKey(Source.EH, Realm.STANDARD))
            next.remove(ChannelKey(Source.EH, Realm.EX))
        }
        _records.value = next
        persistLocked(next)
    }

    private fun updateRecordLocked(key: ChannelKey, record: ChannelAuthRecord) {
        val next = _records.value.toMutableMap()
        next[key] = record
        _records.value = next
        persistLocked(next)
        if (record.isLoggedIn) {
            SourceToastSilenceStore.unsilenceSource(app, key.source, SourceToastSilenceStore.KIND_AUTH)
        }
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "petalo_source_auth_aes_v1"
        (ks.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        ).apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }.getOrNull()

    private fun persistLocked(map: Map<ChannelKey, ChannelAuthRecord>) {
        runCatching {
            val payload = AuthVaultPayload(map.mapKeys { keyId(it.key) })
            val plain = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
            val secretKey = getOrCreateKey() ?: return
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain)
            val out = ByteArray(1 + iv.size + encrypted.size)
            out[0] = iv.size.toByte()
            System.arraycopy(iv, 0, out, 1, iv.size)
            System.arraycopy(encrypted, 0, out, 1 + iv.size, encrypted.size)
            val tmp = File(app.filesDir, "source_auth_vault_v1.enc.tmp")
            tmp.writeBytes(out)
            tmp.renameTo(vaultFile)
        }
    }

    private fun loadAll(): Map<ChannelKey, ChannelAuthRecord> {
        if (!vaultFile.isFile) return emptyMap()
        return runCatching {
            val bytes = vaultFile.readBytes()
            if (bytes.size < 16) return emptyMap()
            val ivLen = bytes[0].toInt() and 0xFF
            if (ivLen <= 0 || bytes.size <= 1 + ivLen) return emptyMap()
            val iv = bytes.copyOfRange(1, 1 + ivLen)
            val ciphertext = bytes.copyOfRange(1 + ivLen, bytes.size)
            val secretKey = getOrCreateKey() ?: return emptyMap()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            val payload = json.decodeFromString<AuthVaultPayload>(plain)
            payload.channels.mapNotNull { (k, v) -> parseKeyId(k)?.let { it to v } }.toMap()
        }.getOrDefault(emptyMap())
    }
}
