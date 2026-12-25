package com.manbansanhe.app.security.lock

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val WRAP = "manban.lock.wrap.v1"
private const val BIO = "manban.lock.bio.v1"
private const val MAGIC = 0x4d424c4b
private const val VERSION = 1
private const val MAX_BYTES = 8192

class AndroidLockVault(context: Context) : LockVault {
    private val app = context.applicationContext
    private val file = File(app.noBackupFilesDir, "lock.v1")
    private val atomic = AtomicFile(file)
    private val keys by lazy { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }
    private val aad = "${app.packageName}:$VERSION".toByteArray()

    @Suppress("DEPRECATION")
    private fun generate(alias: String): SecretKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        if (alias == BIO) {
            spec.setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true)
            if (Build.VERSION.SDK_INT >= 30)
                spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            else spec.setUserAuthenticationValidityDurationSeconds(-1)
        }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").run { init(spec.build()); generateKey() }
    }

    private fun key(alias: String) = checkNotNull(keys.getKey(alias, null) as? SecretKey)
    private fun cipher() = Cipher.getInstance("AES/GCM/NoPadding")

    internal fun enrollCipher() = cipher().apply {
        init(Cipher.ENCRYPT_MODE, if (keys.containsAlias(BIO)) key(BIO) else generate(BIO))
    }
    internal fun unlockCipher(iv: ByteArray) = cipher().apply {
        init(Cipher.DECRYPT_MODE, key(BIO), GCMParameterSpec(128, iv))
    }
    internal fun removeBio() {
        if (keys.containsAlias(BIO)) keys.deleteEntry(BIO)
    }

    private fun installed(): Boolean {
        val databases = File(app.dataDir, "databases")
        val hasAppDb = databases.exists() &&
            (databases.list() ?: throw IOException("无法检查安装记录")).any { it.startsWith("manban.db") }
        if (hasAppDb) return true

        val datastore = File(app.filesDir, "datastore")
        val hasDatastore = datastore.exists() &&
            (datastore.list() ?: throw IOException("无法检查安装记录")).isNotEmpty()
        if (hasDatastore) return true

        val downloads = File(app.filesDir, "downloads")
        if (downloads.exists() && (downloads.list() ?: throw IOException("无法检查安装记录")).isNotEmpty()) {
            return true
        }
        return false
    }

    override fun read(): LockRecord {
        if (!file.exists() && !File(file.path + ".bak").exists()) {
            check(!keys.containsAlias(BIO) && !installed()) { "缺少锁文件" }
            if (keys.containsAlias(WRAP)) {
                keys.deleteEntry(WRAP)
            }
            generate(WRAP)
            save(LockRecord.disabled)
        }
        return decrypt()
    }

    private fun decrypt(): LockRecord {
        val bytes = atomic.openRead().use { input ->
            val length = input.channel.size()
            require(length in 41L..MAX_BYTES.toLong())
            ByteArray(length.toInt()).also { java.io.DataInputStream(input).readFully(it) }
        }
        val buffer = ByteBuffer.wrap(bytes)
        require(buffer.int == MAGIC && buffer.int == VERSION)
        val iv = ByteArray(12).also { buffer.get(it) }
        val size = buffer.int
        require(size == buffer.remaining() && size > 16)
        val aes = cipher()
        aes.init(Cipher.DECRYPT_MODE, key(WRAP), GCMParameterSpec(128, iv))
        aes.updateAAD(aad)
        val plain = aes.doFinal(bytes, buffer.position(), size)
        return try { Json.decodeFromString<LockRecord>(plain.decodeToString(throwOnInvalidSequence = true)) }
        finally { plain.fill(0) }
    }

    override fun save(record: LockRecord) {
        val aes = cipher()
        aes.init(Cipher.ENCRYPT_MODE, key(WRAP))
        check(aes.iv.size == 12)
        aes.updateAAD(aad)
        val json = Json.encodeToString(record)
        val encrypted = aes.doFinal(json.toByteArray())
        val output = ByteBuffer.allocate(24 + encrypted.size).putInt(MAGIC).putInt(VERSION)
            .put(aes.iv).putInt(encrypted.size).put(encrypted).array()
        require(output.size <= MAX_BYTES)
        val stream = atomic.startWrite()
        try {
            stream.write(output)
            stream.fd.sync()
            atomic.finishWrite(stream)
        } catch (e: Exception) {
            atomic.failWrite(stream)
            throw e
        }
        check(Json.encodeToString(decrypt()) == json) { "锁写入校验失败" }
        if (!record.biometric) removeBio()
    }

    override fun reset() {
        generate(WRAP)
        save(LockRecord.disabled)
    }
}
