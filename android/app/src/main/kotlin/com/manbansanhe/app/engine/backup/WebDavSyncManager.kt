package com.manbansanhe.app.engine.backup

import com.manbansanhe.app.data.prefs.PrefsSyncAcl
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class WebDavUploadOutcome(
    val bytesUploaded: Int,
    val encrypted: Boolean,
    val remoteUrl: String,
    val syncedAt: Long,
    val prefsIncluded: Boolean = false,
)

data class WebDavRestoreOutcome(
    val version: Int,
    val addFavorites: Int,
    val updateHistory: Int,
    val updateMarks: Int,
    val kept: Int,
    val encrypted: Boolean,
    val syncedAt: Long,
    val prefsRestoredCount: Int = 0,
)

object WebDavUrlHelper {
    const val BACKUP_FILE_NAME = "petalo-backup-v5.json"
    const val PREFS_FILE_NAME = "petalo-prefs-v1.json"

    fun normalizeServerUrl(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            "WebDAV 地址必须以 https:// 或 http:// 开头"
        }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    fun normalizeDirSegments(rawDir: String): List<String> =
        rawDir.trim()
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .ifEmpty { listOf("Petalo") }

    fun resolveDirUrl(serverUrl: String, remoteDir: String): String {
        val base = normalizeServerUrl(serverUrl)
        val segs = normalizeDirSegments(remoteDir)
        return base + segs.joinToString("/") + "/"
    }

    fun resolveBackupFileUrl(serverUrl: String, remoteDir: String): String =
        resolveDirUrl(serverUrl, remoteDir) + BACKUP_FILE_NAME

    fun resolvePrefsFileUrl(serverUrl: String, remoteDir: String): String =
        resolveDirUrl(serverUrl, remoteDir) + PREFS_FILE_NAME

    fun friendlyHttpError(code: Int, isJianguoyun: Boolean): String = when (code) {
        401 -> if (isJianguoyun) "认证失败（401）：请检查坚果云邮箱和「应用密码」（非登录密码）" else "认证失败（401）：请检查账号与密码"
        403 -> "无写入权限（403）：请检查 WebDAV 账号权限或目录路径"
        404 -> "远端路径不存在（404）"
        409 -> "远端父目录不存在（409）：请检查同步目录层级"
        423 -> "远端文件被锁定（423），请稍后重试"
        503 -> if (isJianguoyun) "坚果云请求过于频繁（503），请等待几分钟后再试" else "服务器限流或维护中（503）"
        else -> "WebDAV 请求失败（HTTP $code）"
    }
}

/**
 * Standard WebDAV sync engine (with first-class Jianguoyun preset + optional client-side AES-GCM encryption).
 * Reuses DefaultBackupService's BackupV5 export and non-destructive transactional merge.
 */
class WebDavSyncManager(
    val vault: WebDavConfigVault,
    private val backupService: DefaultBackupService,
    private val prefsAcl: PrefsSyncAcl? = null,
    private val onPrefsRestored: (() -> Unit)? = null,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val syncMutex = Mutex()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val config: StateFlow<WebDavConfig> = vault.config

    suspend fun testConnection(candidate: WebDavConfig): Result<String> = withContext(io) {
        runCatching {
            val base = WebDavUrlHelper.normalizeServerUrl(candidate.serverUrl)
            require(candidate.username.isNotBlank()) { "请填写 WebDAV 账号" }
            require(candidate.appPassword.isNotBlank()) { "请填写应用密码" }
            val auth = Credentials.basic(candidate.username.trim(), candidate.appPassword.trim(), Charsets.UTF_8)
            val propfindBody = PROPFIND_MINIMAL_XML.toRequestBody(XML_MEDIA_TYPE)
            val req = Request.Builder()
                .url(base)
                .header("Authorization", auth)
                .header("Depth", "0")
                .method("PROPFIND", propfindBody)
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code in listOf(200, 204, 207)) {
                    if (candidate.isJianguoyun) "坚果云 WebDAV 连接成功" else "WebDAV 连接成功"
                } else {
                    throw IOException(WebDavUrlHelper.friendlyHttpError(resp.code, candidate.isJianguoyun))
                }
            }
        }
    }

    suspend fun uploadNow(overrideConfig: WebDavConfig? = null): Result<WebDavUploadOutcome> = withContext(io) {
        syncMutex.withLock {
            _busy.value = true
            try {
                val cfg = (overrideConfig ?: vault.current()).also {
                    if (overrideConfig != null) vault.save(it)
                }
                require(cfg.isConfigured) { "请先填写完整的 WebDAV 地址、账号与应用密码" }

                val plainJson = backupService.exportJsonString()
                val encrypted = cfg.encryptPassphrase.isNotBlank()
                val payload = WebDavCrypto.pack(plainJson, cfg.encryptPassphrase)
                val payloadBytes = payload.toByteArray(Charsets.UTF_8)

                val auth = Credentials.basic(cfg.username, cfg.appPassword, Charsets.UTF_8)
                ensureDirectories(cfg, auth)

                val fileUrl = WebDavUrlHelper.resolveBackupFileUrl(cfg.serverUrl, cfg.remoteDir)
                val putReq = Request.Builder()
                    .url(fileUrl)
                    .header("Authorization", auth)
                    .put(payloadBytes.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                client.newCall(putReq).execute().use { resp ->
                    if (resp.code !in 200..299) {
                        throw IOException(WebDavUrlHelper.friendlyHttpError(resp.code, cfg.isJianguoyun))
                    }
                }

                // Companion preferences snapshot (petalo-prefs-v1.json) using identical AES-256-GCM passphrase
                var prefsBytesCount = 0
                var prefsUploaded = false
                if (prefsAcl != null) {
                    val prefsPlain = prefsAcl.exportJson()
                    val prefsPayload = WebDavCrypto.pack(prefsPlain, cfg.encryptPassphrase).toByteArray(Charsets.UTF_8)
                    val prefsUrl = WebDavUrlHelper.resolvePrefsFileUrl(cfg.serverUrl, cfg.remoteDir)
                    val putPrefsReq = Request.Builder()
                        .url(prefsUrl)
                        .header("Authorization", auth)
                        .put(prefsPayload.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                    client.newCall(putPrefsReq).execute().use { resp ->
                        if (resp.code !in 200..299) {
                            throw IOException(WebDavUrlHelper.friendlyHttpError(resp.code, cfg.isJianguoyun))
                        }
                    }
                    prefsBytesCount = prefsPayload.size
                    prefsUploaded = true
                }

                val totalBytes = payloadBytes.size + prefsBytesCount
                val ts = now()
                val kb = (totalBytes / 1024.0).let { if (it < 1.0) "<1 KB" else String.format("%.1f KB", it) }
                val modeTag = if (encrypted) "加密" else "明文"
                val summary = if (prefsUploaded) "已上传（$kb · $modeTag · 含偏好）" else "已上传（$kb · $modeTag）"
                vault.update {
                    it.copy(
                        lastSyncAt = ts,
                        lastSyncSummary = summary,
                        lastSyncError = null,
                    )
                }
                Result.success(
                    WebDavUploadOutcome(
                        bytesUploaded = totalBytes,
                        encrypted = encrypted,
                        remoteUrl = fileUrl,
                        syncedAt = ts,
                        prefsIncluded = prefsUploaded,
                    ),
                )
            } catch (e: Throwable) {
                val msg = e.message ?: "上传失败，请检查网络连接"
                vault.update { it.copy(lastSyncError = msg) }
                Result.failure(e)
            } finally {
                _busy.value = false
            }
        }
    }

    suspend fun downloadAndMerge(
        applyPreferences: Boolean? = null,
        overrideConfig: WebDavConfig? = null,
    ): Result<WebDavRestoreOutcome> = withContext(io) {
        syncMutex.withLock {
            _busy.value = true
            try {
                val cfg = (overrideConfig ?: vault.current()).also {
                    if (overrideConfig != null) vault.save(it)
                }
                require(cfg.isConfigured) { "请先填写完整的 WebDAV 地址、账号与应用密码" }

                val auth = Credentials.basic(cfg.username, cfg.appPassword, Charsets.UTF_8)
                val fileUrl = WebDavUrlHelper.resolveBackupFileUrl(cfg.serverUrl, cfg.remoteDir)
                val getReq = Request.Builder()
                    .url(fileUrl)
                    .header("Authorization", auth)
                    .get()
                    .build()
                val rawBody = client.newCall(getReq).execute().use { resp ->
                    when {
                        resp.code == 404 -> throw IOException("云端暂无备份文件（${cfg.remoteDir}/${WebDavUrlHelper.BACKUP_FILE_NAME}），请先上传一次")
                        resp.code !in 200..299 -> throw IOException(WebDavUrlHelper.friendlyHttpError(resp.code, cfg.isJianguoyun))
                        else -> resp.body?.string().orEmpty()
                    }
                }
                require(rawBody.isNotBlank()) { "云端备份文件为空" }

                val encrypted = WebDavCrypto.isEncryptedEnvelope(rawBody)
                val plainJson = WebDavCrypto.unpack(rawBody, cfg.encryptPassphrase)
                val preview = backupService.previewJson(plainJson)
                val shouldApplyPrefs = applyPreferences ?: cfg.applyPrefsOnRestore
                backupService.merge(preview.token, applyPreferences = shouldApplyPrefs)

                // Best-effort companion prefs restore: 404 is treated as graceful no-op (v0.3.3 backward compat)
                var prefsRestoredCount = 0
                if (shouldApplyPrefs && prefsAcl != null) {
                    val prefsUrl = WebDavUrlHelper.resolvePrefsFileUrl(cfg.serverUrl, cfg.remoteDir)
                    val getPrefsReq = Request.Builder()
                        .url(prefsUrl)
                        .header("Authorization", auth)
                        .get()
                        .build()
                    val rawPrefsBody = client.newCall(getPrefsReq).execute().use { resp ->
                        when {
                            resp.code == 404 -> null
                            resp.code !in 200..299 -> null
                            else -> resp.body?.string()?.takeIf { it.isNotBlank() }
                        }
                    }
                    if (rawPrefsBody != null) {
                        val plainPrefs = WebDavCrypto.unpack(rawPrefsBody, cfg.encryptPassphrase)
                        prefsRestoredCount = prefsAcl.importJson(plainPrefs)
                        if (prefsRestoredCount > 0) {
                            onPrefsRestored?.invoke()
                        }
                    }
                }

                val ts = now()
                val prefsNote = if (prefsRestoredCount > 0) " · 含偏好" else ""
                val summary = "已合并：+${preview.addFavorites} 收藏 · ${preview.updateHistory} 进度$prefsNote"
                vault.update {
                    it.copy(
                        lastSyncAt = ts,
                        lastSyncSummary = summary,
                        lastSyncError = null,
                    )
                }
                Result.success(
                    WebDavRestoreOutcome(
                        version = preview.version,
                        addFavorites = preview.addFavorites,
                        updateHistory = preview.updateHistory,
                        updateMarks = preview.updateMarks,
                        kept = preview.kept,
                        encrypted = encrypted,
                        syncedAt = ts,
                        prefsRestoredCount = prefsRestoredCount,
                    ),
                )
            } catch (e: Throwable) {
                val msg = e.message ?: "恢复失败，请检查网络连接"
                vault.update { it.copy(lastSyncError = msg) }
                Result.failure(e)
            } finally {
                _busy.value = false
            }
        }
    }

    /**
     * Silent throttled auto-upload for background / foreground sync without triggering Jianguoyun 503 limits.
     */
    suspend fun syncIfDue(minIntervalMs: Long = DEFAULT_AUTO_SYNC_INTERVAL_MS) {
        val cfg = vault.current()
        if (!cfg.autoSyncEnabled || !cfg.isConfigured) return
        if (now() - cfg.lastSyncAt < minIntervalMs) return
        runCatching { uploadNow() }
    }

    private fun ensureDirectories(cfg: WebDavConfig, auth: String) {
        val base = WebDavUrlHelper.normalizeServerUrl(cfg.serverUrl)
        val segments = WebDavUrlHelper.normalizeDirSegments(cfg.remoteDir)
        var current = base
        for (seg in segments) {
            current += "$seg/"
            val mkcol = Request.Builder()
                .url(current)
                .header("Authorization", auth)
                .method("MKCOL", null)
                .build()
            client.newCall(mkcol).execute().use { resp ->
                // 201 Created, 405 Method Not Allowed (already exists), 200/301/302 are all acceptable
                if (resp.code !in listOf(200, 201, 204, 301, 302, 405)) {
                    throw IOException(WebDavUrlHelper.friendlyHttpError(resp.code, cfg.isJianguoyun))
                }
            }
        }
    }

    companion object {
        const val DEFAULT_AUTO_SYNC_INTERVAL_MS = 15L * 60L * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
        private const val PROPFIND_MINIMAL_XML =
            """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>"""
    }
}
