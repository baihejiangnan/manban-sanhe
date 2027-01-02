package com.manbansanhe.app.engine.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavCryptoAndUrlTest {

    private val sampleBackupJson = """{"schemaVersion":5,"exportedAt":1766826000000,"favorites":[{"key":{"source":"jm","remoteId":"422866"},"title":"测试漫瓣作品","addedAt":1766826000000}],"readingHistory":[],"readChapters":[]}"""

    @Test
    fun `blank passphrase keeps plain json untouched`() {
        val packed = WebDavCrypto.pack(sampleBackupJson, "   ")
        assertEquals(sampleBackupJson, packed)
        assertFalse(WebDavCrypto.isEncryptedEnvelope(packed))
        assertEquals(sampleBackupJson, WebDavCrypto.unpack(packed, ""))
    }

    @Test
    fun `non-blank passphrase encrypts with random salt and iv and roundtrips`() {
        val enc1 = WebDavCrypto.pack(sampleBackupJson, "my-secret-pass")
        val enc2 = WebDavCrypto.pack(sampleBackupJson, "my-secret-pass")

        assertTrue(WebDavCrypto.isEncryptedEnvelope(enc1))
        assertFalse(enc1.contains("测试漫瓣作品"))
        assertNotEquals(enc1, enc2)

        assertEquals(sampleBackupJson, WebDavCrypto.unpack(enc1, "my-secret-pass"))
        assertEquals(sampleBackupJson, WebDavCrypto.unpack(enc2, "my-secret-pass"))
    }

    @Test
    fun `wrong or missing passphrase is rejected cleanly`() {
        val enc = WebDavCrypto.pack(sampleBackupJson, "correct-pass")

        val missingErr = runCatching { WebDavCrypto.unpack(enc, "") }.exceptionOrNull()
        assertTrue(missingErr is IllegalArgumentException)
        assertTrue(missingErr?.message?.contains("加密密码") == true)

        val wrongErr = runCatching { WebDavCrypto.unpack(enc, "wrong-pass") }.exceptionOrNull()
        assertTrue(wrongErr is IllegalArgumentException)
        assertTrue(wrongErr?.message?.contains("密码") == true)
    }

    @Test
    fun `tampered ciphertext fails gcm authentication`() {
        val enc = WebDavCrypto.pack(sampleBackupJson, "secret-123")
        val idx = enc.indexOf("\"ct\":\"") + 6
        val mutatedChar = if (enc[idx] == 'A') 'B' else 'A'
        val tampered = enc.substring(0, idx) + mutatedChar + enc.substring(idx + 1)

        val err = runCatching { WebDavCrypto.unpack(tampered, "secret-123") }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
    }

    @Test
    fun `webdav url helper normalizes jianguoyun and nested paths safely`() {
        assertEquals(
            "https://dav.jianguoyun.com/dav/Petalo/petalo-backup-v5.json",
            WebDavUrlHelper.resolveBackupFileUrl("https://dav.jianguoyun.com/dav", " /Petalo/ "),
        )
        assertEquals(
            "https://dav.jianguoyun.com/dav/Petalo/petalo-prefs-v1.json",
            WebDavUrlHelper.resolvePrefsFileUrl("https://dav.jianguoyun.com/dav", " /Petalo/ "),
        )
        assertEquals(
            "https://nas.example.com/webdav/comics/petalo/petalo-backup-v5.json",
            WebDavUrlHelper.resolveBackupFileUrl("https://nas.example.com/webdav/", "../comics/./petalo"),
        )
        assertEquals(
            "https://nas.example.com/webdav/comics/petalo/petalo-prefs-v1.json",
            WebDavUrlHelper.resolvePrefsFileUrl("https://nas.example.com/webdav/", "../comics/./petalo"),
        )
        assertTrue(WebDavUrlHelper.friendlyHttpError(401, isJianguoyun = true).contains("应用密码"))
        assertTrue(WebDavUrlHelper.friendlyHttpError(503, isJianguoyun = true).contains("503"))
    }

    @Test
    fun `companion prefs json encrypts and decrypts with identical passphrase`() {
        val samplePrefs = """{"schemaVersion":1,"exportedAt":1766826000000,"stores":{"manban_brand_palette_v1":{"last_single_palette_v1":{"type":"com.manbansanhe.app.data.prefs.PrefValue.Str","v":"WISTERIA"}}}}"""
        val packed = WebDavCrypto.pack(samplePrefs, "shared-dav-pass")
        assertTrue(WebDavCrypto.isEncryptedEnvelope(packed))
        assertFalse(packed.contains("WISTERIA"))
        assertEquals(samplePrefs, WebDavCrypto.unpack(packed, "shared-dav-pass"))
    }
}
