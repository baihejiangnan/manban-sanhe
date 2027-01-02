package com.manbansanhe.app.engine.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class WebDavPreset(
    val id: String,
    val label: String,
    val defaultUrl: String,
) {
    JIANGUOYUN("jianguoyun", "坚果云", "https://dav.jianguoyun.com/dav/"),
    CUSTOM("custom", "自定义 WebDAV", ""),
}

@Serializable
data class WebDavConfig(
    val serverUrl: String = WebDavPreset.JIANGUOYUN.defaultUrl,
    val remoteDir: String = "Petalo",
    val username: String = "",
    val appPassword: String = "",
    val encryptPassphrase: String = "",
    val autoSyncEnabled: Boolean = false,
    val applyPrefsOnRestore: Boolean = false,
    val lastSyncAt: Long = 0L,
    val lastSyncSummary: String = "",
    val lastSyncError: String? = null,
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && appPassword.isNotBlank()

    val isJianguoyun: Boolean
        get() = serverUrl.contains("jianguoyun.com", ignoreCase = true)
}

/**
 * AndroidKeyStore AES-256-GCM encrypted vault for WebDAV credentials & sync metadata.
 * Completely isolated from BackupV5 exports and excluded from Android Auto Backup.
 */
class WebDavConfigVault(context: Context) {
    private val app = context.applicationContext
    private val vaultFile = File(app.filesDir, "webdav_sync_vault_v1.enc")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()

    private val _config = MutableStateFlow(loadInternal())
    val config: StateFlow<WebDavConfig> = _config.asStateFlow()

    fun current(): WebDavConfig = _config.value

    fun save(updated: WebDavConfig) {
        synchronized(lock) {
            val normalized = updated.copy(
                serverUrl = updated.serverUrl.trim(),
                remoteDir = updated.remoteDir.trim().trim('/').ifBlank { "Petalo" },
                username = updated.username.trim(),
                appPassword = updated.appPassword.trim(),
                encryptPassphrase = updated.encryptPassphrase.trim(),
            )
            persistInternal(normalized)
            _config.value = normalized
        }
    }

    fun update(transform: (WebDavConfig) -> WebDavConfig) {
        synchronized(lock) {
            val next = transform(_config.value)
            persistInternal(next)
            _config.value = next
        }
    }

    fun clearCredentials() {
        synchronized(lock) {
            val cleared = WebDavConfig()
            runCatching { if (vaultFile.exists()) vaultFile.delete() }
            _config.value = cleared
        }
    }

    private fun loadInternal(): WebDavConfig {
        if (!vaultFile.isFile) return WebDavConfig()
        return runCatching {
            val bytes = vaultFile.readBytes()
            if (bytes.size <= 13) return WebDavConfig()
            val iv = bytes.copyOfRange(0, 12)
            val ct = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(ct).toString(Charsets.UTF_8)
            json.decodeFromString<WebDavConfig>(plain)
        }.getOrElse { WebDavConfig() }
    }

    private fun persistInternal(cfg: WebDavConfig) {
        runCatching {
            val plain = json.encodeToString(cfg).toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val ct = cipher.doFinal(plain)
            val out = ByteArray(iv.size + ct.size)
            System.arraycopy(iv, 0, out, 0, iv.size)
            System.arraycopy(ct, 0, out, iv.size, ct.size)
            val tmp = File(vaultFile.parentFile, "${vaultFile.name}.tmp")
            tmp.writeBytes(out)
            if (!tmp.renameTo(vaultFile)) {
                vaultFile.writeBytes(out)
                tmp.delete()
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "manban_webdav_vault_v1"
    }
}
