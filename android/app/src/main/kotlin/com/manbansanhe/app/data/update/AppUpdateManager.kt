package com.manbansanhe.app.data.update

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.manbansanhe.app.data.network.SmartIpv4Dns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

internal data class GithubReleaseInfo(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
)

/**
 * 应用内双路线更新管理器：
 * - 路线一（首选）：基于 `https://fjp-direct-zpgtk.pages.dev` 的小飞机网盘直链；
 * - 路线二（备用）：GitHub `baihejiangnan/manban-sanhe` Releases APK 安装包。
 */
class AppUpdateManager(
    context: Context,
    private val metadataClient: OkHttpClient = defaultMetadataClient(),
    private val noRedirectClient: OkHttpClient = defaultNoRedirectClient(),
    private val downloadClient: OkHttpClient = defaultDownloadClient(),
) {
    private val appContext = context.applicationContext
    private val sharedPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val updaterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checkMutex = Mutex()
    private val activeCall = AtomicReference<Call?>(null)
    private val activeDownloadJob = AtomicReference<Job?>(null)

    @Volatile
    private var checkedInCurrentProcess: Boolean = false

    private val currentVersionCode: Long
    private val currentVersionName: String

    init {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            }
        }.getOrNull()

        currentVersionCode = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
        } else {
            0L
        }
        currentVersionName = pkgInfo?.versionName.orEmpty().ifBlank { "0.0.0" }
    }

    private val _uiState = MutableStateFlow(
        AppUpdateState(
            currentVersionCode = currentVersionCode,
            currentVersionName = currentVersionName,
            prefs = readPrefs(),
        ),
    )
    val uiState: StateFlow<AppUpdateState> = _uiState.asStateFlow()

    suspend fun autoCheckIfDue(): AppUpdateState = checkForUpdates(manual = false)

    suspend fun checkForUpdates(manual: Boolean = true): AppUpdateState = checkMutex.withLock {
        val now = System.currentTimeMillis()
        val currentPrefs = _uiState.value.prefs
        if (!manual) {
            if (!currentPrefs.autoCheckOnStart) return _uiState.value
            if (checkedInCurrentProcess) return _uiState.value
            val hasRecentAutoCheck = currentPrefs.lastAutoCheckAt > 0L &&
                (now - currentPrefs.lastAutoCheckAt) < AUTO_CHECK_COOLDOWN_MS &&
                _uiState.value.updateInfo != null
            if (hasRecentAutoCheck) return _uiState.value
        }

        if (!isNetworkAvailable()) {
            if (manual) {
                _uiState.update {
                    it.copy(
                        checking = false,
                        checkError = OFFLINE_ERROR_MESSAGE,
                    )
                }
            }
            return _uiState.value
        }

        _uiState.update { it.copy(checking = true, checkError = null) }

        return try {
            val outcome = withContext(Dispatchers.IO) {
                fetchAndMergeSources(now)
            }
            checkedInCurrentProcess = true
            val nextPrefs = if (!manual) {
                currentPrefs.copy(lastAutoCheckAt = now).also(::persistPrefs)
            } else {
                currentPrefs
            }

            if (outcome.info != null) {
                val info = outcome.info
                val shouldPrompt = info.hasUpdate && !isVersionIgnored(info, nextPrefs)
                _uiState.update {
                    it.copy(
                        prefs = nextPrefs,
                        checking = false,
                        checkError = null,
                        updateInfo = info,
                        hasUnseenUpdatePrompt = if (shouldPrompt) true else it.hasUnseenUpdatePrompt && info.hasUpdate,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        prefs = nextPrefs,
                        checking = false,
                        checkError = outcome.errorMessage ?: "检查更新失败，请检查网络或代理设置后重试",
                    )
                }
            }
            _uiState.value
        } catch (e: CancellationException) {
            _uiState.update { it.copy(checking = false) }
            throw e
        } catch (e: Throwable) {
            _uiState.update {
                it.copy(
                    checking = false,
                    checkError = friendlyNetworkError(e),
                )
            }
            _uiState.value
        }
    }

    /**
     * 对小飞机网盘分享链接或直链做一次轻量无下载预检（严格脱敏，不泄露临时签名）。
     */
    suspend fun probeFeijipanLink(
        rawInput: String,
        pwdOverride: String = "",
    ): Result<FeijipanProbeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val directUrl = FeijipanLinkResolver.resolve(rawInput, pwdOverride)
                ?: throw IllegalArgumentException("无法识别小飞机网盘分享链接，请粘贴 share.feijipan.com / feijix.com 或 fjp-direct-zpgtk.pages.dev 链接")

            val hop = resolveFeijipanTemporaryLocation(directUrl)
            val meta = probeTargetMetadata(hop.temporaryLocation)
            FeijipanProbeResult(
                resolvedDirectUrl = FeijipanLinkResolver.redactUrlForDisplay(directUrl),
                displayHost = FeijipanLinkResolver.DIRECT_HOST,
                downloadHost = FeijipanLinkResolver.extractHost(hop.temporaryLocation).ifBlank { "feijipan-cdn" },
                fileName = meta.fileName,
                sizeBytes = meta.sizeBytes,
            )
        }
    }

    /**
     * 智能三路线下载：
     * 1. 线路一：小飞机国内高速直链
     * 2. 线路二：Gitee 发行版国内备用
     * 3. 线路三：GitHub Release 海外兜底
     * 任一线路失败（非提取码错误）自动带着中文原因无缝切至下一条可用线路。
     */
    fun startSmartDownload() {
        cancelDownload()
        val job = updaterScope.launch {
            if (!isNetworkAvailable()) {
                _uiState.update {
                    it.copy(
                        downloadState = AppUpdateDownloadState.Failed(
                            route = UpdateRoute.FEIJIPAN,
                            message = OFFLINE_ERROR_MESSAGE,
                            fallbackAvailable = false,
                            needPassword = false,
                        ),
                    )
                }
                return@launch
            }
            val info = _uiState.value.updateInfo
            val candidates = buildList {
                if (info?.primaryFeijipan != null) add(UpdateRoute.FEIJIPAN)
                if (info?.backupGitee != null) add(UpdateRoute.GITEE)
                if (info?.backupGithub != null) add(UpdateRoute.GITHUB)
            }
            if (candidates.isEmpty()) {
                _uiState.update {
                    it.copy(
                        downloadState = AppUpdateDownloadState.Failed(
                            route = UpdateRoute.FEIJIPAN,
                            message = "当前版本暂无可用的更新安装包",
                            fallbackAvailable = false,
                        ),
                    )
                }
                return@launch
            }
            var fallbackNote: String? = null
            for (idx in candidates.indices) {
                val route = candidates[idx]
                val hasNext = idx + 1 < candidates.size
                if (fallbackNote != null) {
                    _uiState.update {
                        it.copy(
                            downloadState = AppUpdateDownloadState.Preparing(
                                route = route,
                                message = fallbackNote!!,
                            ),
                        )
                    }
                }
                val attempt = executeDownload(
                    route = route,
                    customFeijipanInput = null,
                    customPwd = null,
                    suppressFailureIfFallback = hasNext,
                    fallbackNote = fallbackNote,
                )
                if (attempt.succeeded || attempt.needPassword) {
                    return@launch
                }
                if (hasNext) {
                    fallbackNote = buildFallbackHint(route, candidates[idx + 1], attempt.failureMessage)
                }
            }
        }
        activeDownloadJob.set(job)
        job.invokeOnCompletion {
            activeDownloadJob.compareAndSet(job, null)
        }
    }

    /**
     * 在管理器独立作用域中后台启动指定路线下载，关闭底部弹窗不会中断下载进度。
     */
    fun startDownload(
        route: UpdateRoute,
        customFeijipanInput: String? = null,
        customPwd: String? = null,
    ) {
        cancelDownload()
        val job = updaterScope.launch {
            if (!isNetworkAvailable()) {
                _uiState.update {
                    it.copy(
                        downloadState = AppUpdateDownloadState.Failed(
                            route = route,
                            message = OFFLINE_ERROR_MESSAGE,
                            fallbackAvailable = false,
                            needPassword = false,
                        ),
                    )
                }
                return@launch
            }
            executeDownload(route, customFeijipanInput, customPwd, suppressFailureIfFallback = false)
        }
        activeDownloadJob.set(job)
        job.invokeOnCompletion {
            activeDownloadJob.compareAndSet(job, null)
        }
    }

    /**
     * 按选定路线下载 APK 并执行完整性与包名校验。
     * - 路线一（[UpdateRoute.FEIJIPAN]）：支持使用清单中的小飞机直链或用户手动粘贴的 `customFeijipanInput` / `customPwd`。
     * - 路线二（[UpdateRoute.GITHUB]）：下载 GitHub Release APK 附件。
     */
    suspend fun downloadApk(
        route: UpdateRoute,
        customFeijipanInput: String? = null,
        customPwd: String? = null,
    ) {
        cancelDownload()
        coroutineScope {
            val job = coroutineContext[Job]
            activeDownloadJob.set(job)
            try {
                withContext(Dispatchers.IO) {
                    executeDownload(route, customFeijipanInput, customPwd)
                }
            } finally {
                activeDownloadJob.compareAndSet(job, null)
            }
        }
    }

    fun cancelDownload() {
        activeCall.getAndSet(null)?.cancel()
        activeDownloadJob.getAndSet(null)?.cancel()
        runCatching {
            File(appContext.cacheDir, "$UPDATE_CACHE_DIR/$PART_FILE_NAME").delete()
        }
        _uiState.update {
            if (it.downloadState is AppUpdateDownloadState.Downloading ||
                it.downloadState is AppUpdateDownloadState.Preparing ||
                it.downloadState is AppUpdateDownloadState.Verifying
            ) {
                it.copy(downloadState = AppUpdateDownloadState.Idle)
            } else {
                it
            }
        }
    }

    fun clearDownloadState() {
        _uiState.update { it.copy(downloadState = AppUpdateDownloadState.Idle) }
    }

    fun setPreferredRoute(route: UpdateRoute) {
        val next = _uiState.value.prefs.copy(preferredRoute = route)
        persistPrefs(next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun setAutoCheckOnStart(enabled: Boolean) {
        val next = _uiState.value.prefs.copy(autoCheckOnStart = enabled)
        persistPrefs(next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun saveCustomFeijipan(input: String, pwd: String) {
        val next = _uiState.value.prefs.copy(
            customFeijipanInput = input.trim(),
            customFeijipanPwd = pwd.trim(),
        )
        persistPrefs(next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun markPromptShown() {
        _uiState.update { it.copy(hasUnseenUpdatePrompt = false) }
    }

    fun ignoreCurrentUpdate() {
        val info = _uiState.value.updateInfo ?: return
        val next = _uiState.value.prefs.copy(
            ignoredVersionCode = info.latestVersionCode,
            ignoredVersionName = info.latestVersionName,
        )
        persistPrefs(next)
        _uiState.update { it.copy(prefs = next, hasUnseenUpdatePrompt = false) }
    }

    private data class SourceFetchOutcome(
        val info: AppUpdateInfo?,
        val errorMessage: String?,
    )

    private data class DownloadAttemptResult(
        val succeeded: Boolean,
        val failureMessage: String? = null,
        val needPassword: Boolean = false,
    )

    private suspend fun fetchAndMergeSources(now: Long): SourceFetchOutcome = coroutineScope {
        // 阶段 1：优先走国内 Gitee 双通道（Raw + Open API），任一成功即秒出结果，避免等待海外 GitHub 超时
        val giteeRawTask = async { fetchManifest(GITEE_RAW_MANIFEST_URL) }
        val giteeApiTask = async { fetchGiteeApiManifest(GITEE_API_MANIFEST_URL) }
        val giteeRawRes = giteeRawTask.await()
        val giteeApiRes = giteeApiTask.await()
        val domesticManifest = pickBetterManifest(giteeRawRes.getOrNull(), giteeApiRes.getOrNull())
        if (domesticManifest != null &&
            (domesticManifest.versionCode > 0L || domesticManifest.versionName.isNotBlank())
        ) {
            val merged = mergeUpdateSources(
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
                manifest = domesticManifest,
                githubRelease = null,
                checkedAtMillis = now,
                manifestSourceLabel = "Gitee 国内直连",
            )
            return@coroutineScope SourceFetchOutcome(info = merged, errorMessage = null)
        }

        // 阶段 2：国内源均不可用时，回退并发拉取海外清单与 GitHub Release
        val manifestRawTask = async { fetchManifest(RAW_MANIFEST_URL) }
        val manifestCdnTask = async { fetchManifest(JSDELIVR_MANIFEST_URL) }
        val githubReleaseTask = async { fetchLatestGithubRelease(GITHUB_LATEST_RELEASE_URL) }

        val rawRes = manifestRawTask.await()
        val cdnRes = manifestCdnTask.await()
        val ghRes = githubReleaseTask.await()

        val manifest = pickBetterManifest(rawRes.getOrNull(), cdnRes.getOrNull())
        val githubRelease = ghRes.getOrNull()
        val githubNotFoundOnly = ghRes.exceptionOrNull() is GithubReleaseNotFoundException

        if (manifest == null && githubRelease == null) {
            if (githubNotFoundOnly) {
                return@coroutineScope SourceFetchOutcome(
                    info = AppUpdateInfo(
                        currentVersionCode = currentVersionCode,
                        currentVersionName = currentVersionName,
                        latestVersionCode = currentVersionCode,
                        latestVersionName = currentVersionName,
                        hasUpdate = false,
                        releaseNotes = "",
                        publishedAt = "",
                        primaryFeijipan = null,
                        backupGithub = null,
                        metadataSource = "GitHub Release（暂未发布）",
                        checkedAtMillis = now,
                    ),
                    errorMessage = null,
                )
            }
            val firstError = giteeRawRes.exceptionOrNull()
                ?: giteeApiRes.exceptionOrNull()
                ?: cdnRes.exceptionOrNull()
                ?: rawRes.exceptionOrNull()
                ?: ghRes.exceptionOrNull()
            return@coroutineScope SourceFetchOutcome(
                info = null,
                errorMessage = friendlyNetworkError(firstError),
            )
        }

        val merged = mergeUpdateSources(
            currentVersionCode = currentVersionCode,
            currentVersionName = currentVersionName,
            manifest = manifest,
            githubRelease = githubRelease,
            checkedAtMillis = now,
        )
        SourceFetchOutcome(info = merged, errorMessage = null)
    }

    private fun fetchManifest(url: String): Result<RemoteUpdateManifest> = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        metadataClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("清单响应异常（HTTP ${resp.code}）")
            }
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) throw IOException("更新清单为空")
            json.decodeFromString<RemoteUpdateManifest>(body)
        }
    }

    private fun fetchGiteeApiManifest(url: String): Result<RemoteUpdateManifest> = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        metadataClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Gitee 清单响应异常（HTTP ${resp.code}）")
            }
            val body = resp.body?.string().orEmpty()
            parseGiteeContentsManifest(body) ?: throw IOException("无法解析 Gitee 更新清单")
        }
    }

    private fun fetchLatestGithubRelease(url: String): Result<GithubReleaseInfo> = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        metadataClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) {
                throw GithubReleaseNotFoundException()
            }
            if (!resp.isSuccessful) {
                throw IOException("GitHub Release 接口异常（HTTP ${resp.code}）")
            }
            val body = resp.body?.string().orEmpty()
            parseGithubReleaseJson(body) ?: throw IOException("无法解析 GitHub Release 数据")
        }
    }

    private suspend fun executeDownload(
        route: UpdateRoute,
        customFeijipanInput: String?,
        customPwd: String?,
        suppressFailureIfFallback: Boolean = false,
        fallbackNote: String? = null,
    ): DownloadAttemptResult {
        val state = _uiState.value
        val info = state.updateInfo
        val isCustomManual = route == UpdateRoute.FEIJIPAN && !customFeijipanInput.isNullOrBlank()
        val hasFallback = when (route) {
            UpdateRoute.FEIJIPAN -> info?.backupGitee != null || info?.backupGithub != null
            UpdateRoute.GITEE -> info?.backupGithub != null || info?.primaryFeijipan != null
            UpdateRoute.GITHUB -> info?.backupGitee != null || info?.primaryFeijipan != null
        }

        try {
            val targetUrl: String
            var expectedName: String
            var expectedSha256 = ""
            val versionLabel: String

            when (route) {
                UpdateRoute.FEIJIPAN -> {
                    _uiState.update {
                        it.copy(downloadState = AppUpdateDownloadState.Preparing(route, "正在连接国内高速直链…"))
                    }
                    val directSource = if (isCustomManual) {
                        FeijipanLinkResolver.resolve(customFeijipanInput!!, customPwd.orEmpty())
                            ?: throw UpdateRouteException("小飞机分享链接无效，请检查链接格式", needPassword = false)
                    } else {
                        val primary = info?.primaryFeijipan
                            ?: throw UpdateRouteException("当前版本尚未配置国内直链", needPassword = false)
                        if (!customPwd.isNullOrBlank()) {
                            FeijipanLinkResolver.resolve(primary.downloadUrl, customPwd)
                                ?: throw UpdateRouteException("提取码格式不合法（需为 1–16 位可见字符）", needPassword = true)
                        } else {
                            primary.downloadUrl
                        }
                    }
                    val hop = resolveFeijipanTemporaryLocation(directSource)
                    targetUrl = hop.temporaryLocation
                    expectedName = info?.primaryFeijipan?.fileName.orEmpty().ifBlank { "petalo-update.apk" }
                    expectedSha256 = if (isCustomManual) "" else info?.sha256.orEmpty()
                    versionLabel = if (isCustomManual) "手动安装包" else info?.latestVersionName.orEmpty().ifBlank { "新版本" }
                }

                UpdateRoute.GITEE -> {
                    _uiState.update {
                        it.copy(
                            downloadState = AppUpdateDownloadState.Preparing(
                                route = route,
                                message = fallbackNote ?: "正在连接 Gitee 国内备用线路…",
                            ),
                        )
                    }
                    val backup = info?.backupGitee
                        ?: throw UpdateRouteException("当前版本未提供 Gitee 发行版附件", needPassword = false)
                    targetUrl = backup.downloadUrl
                    expectedName = backup.fileName.ifBlank { "petalo-gitee-update.apk" }
                    expectedSha256 = info.sha256
                    versionLabel = info.latestVersionName.ifBlank { "新版本" }
                }

                UpdateRoute.GITHUB -> {
                    _uiState.update {
                        it.copy(
                            downloadState = AppUpdateDownloadState.Preparing(
                                route = route,
                                message = fallbackNote ?: "正在连接 GitHub 备用路线…",
                            ),
                        )
                    }
                    val backup = info?.backupGithub
                        ?: throw UpdateRouteException("当前版本未提供 GitHub Release 附件", needPassword = false)
                    targetUrl = backup.downloadUrl
                    expectedName = backup.fileName.ifBlank { "petalo-github-update.apk" }
                    expectedSha256 = info.sha256
                    versionLabel = info.latestVersionName.ifBlank { "新版本" }
                }
            }

            val updatesDir = File(appContext.cacheDir, UPDATE_CACHE_DIR).apply { mkdirs() }
            val partFile = File(updatesDir, PART_FILE_NAME)
            if (partFile.exists()) partFile.delete()

            val request = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            val call = downloadClient.newCall(request)
            activeCall.set(call)

            val responseFileName: String
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val msg = if (route == UpdateRoute.FEIJIPAN) {
                            "国内直链下载失败（HTTP ${resp.code}）"
                        } else {
                            "备用路线下载失败（HTTP ${resp.code}），请检查网络后重试"
                        }
                        throw UpdateRouteException(msg)
                    }
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    if (contentType.startsWith("text/html") ||
                        contentType.startsWith("text/plain") ||
                        contentType.startsWith("application/json")
                    ) {
                        throw UpdateRouteException("远端返回了非安装包内容，请检查分享链接是否为单个 APK 文件")
                    }
                    val fromHeader = FeijipanLinkResolver.parseContentDispositionFileName(resp.header("Content-Disposition"))
                    responseFileName = fromHeader.ifBlank { expectedName }.let { name ->
                        if (name.endsWith(".apk", ignoreCase = true)) name else "$name.apk"
                    }

                    val body = resp.body ?: throw UpdateRouteException("下载响应内容为空")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    var lastReportTime = System.currentTimeMillis()
                    var lastReportBytes = 0L

                    _uiState.update {
                        it.copy(
                            downloadState = AppUpdateDownloadState.Downloading(
                                route = route,
                                downloadedBytes = 0L,
                                totalBytes = totalBytes,
                                speedBytesPerSec = 0L,
                                fallbackNote = fallbackNote,
                            ),
                        )
                    }

                    body.byteStream().use { input ->
                        partFile.outputStream().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val nowMs = System.currentTimeMillis()
                                val deltaMs = nowMs - lastReportTime
                                if (deltaMs >= PROGRESS_EMIT_INTERVAL_MS) {
                                    val speed = ((downloaded - lastReportBytes) * 1000L) / deltaMs.coerceAtLeast(1L)
                                    lastReportTime = nowMs
                                    lastReportBytes = downloaded
                                    _uiState.update {
                                        it.copy(
                                            downloadState = AppUpdateDownloadState.Downloading(
                                                route = route,
                                                downloadedBytes = downloaded,
                                                totalBytes = totalBytes,
                                                speedBytesPerSec = speed.coerceAtLeast(0L),
                                                fallbackNote = fallbackNote,
                                            ),
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    _uiState.update {
                        it.copy(
                            downloadState = AppUpdateDownloadState.Downloading(
                                route = route,
                                downloadedBytes = downloaded,
                                totalBytes = if (totalBytes > 0L) totalBytes else downloaded,
                                speedBytesPerSec = 0L,
                                fallbackNote = fallbackNote,
                            ),
                        )
                    }
                }
            } finally {
                activeCall.compareAndSet(call, null)
            }

            _uiState.update { it.copy(downloadState = AppUpdateDownloadState.Verifying(route)) }

            val fileSize = partFile.length()
            if (fileSize < MIN_APK_BYTES) {
                throw UpdateRouteException("下载的文件过小（${fileSize / 1024} KB），不是有效的 APK 安装包")
            }
            if (!ApkInstaller.hasZipMagic(partFile)) {
                throw UpdateRouteException("文件头校验失败，下载内容不是合法的 APK 文件")
            }
            if (expectedSha256.isNotBlank()) {
                val actual = ApkInstaller.computeSha256Hex(partFile)
                if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                    throw UpdateRouteException("APK 完整性校验未通过，已中止安装")
                }
            }
            verifyApkPackageMatch(partFile)

            // 清理旧安装包并原子落盘最终 APK
            val safeFinalName = responseFileName
                .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .ifBlank { "petalo-update.apk" }
            val finalFile = File(updatesDir, safeFinalName)
            updatesDir.listFiles()?.forEach { existing ->
                if (existing != partFile && existing.isFile) {
                    runCatching { existing.delete() }
                }
            }
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            _uiState.update {
                it.copy(
                    downloadState = AppUpdateDownloadState.ReadyToInstall(
                        route = route,
                        file = finalFile,
                        fileName = finalFile.name,
                        fileSizeBytes = finalFile.length(),
                        versionName = versionLabel,
                    ),
                )
            }
            return DownloadAttemptResult(succeeded = true)
        } catch (e: CancellationException) {
            runCatching { File(appContext.cacheDir, "$UPDATE_CACHE_DIR/$PART_FILE_NAME").delete() }
            _uiState.update { it.copy(downloadState = AppUpdateDownloadState.Idle) }
            throw e
        } catch (e: UpdateRouteException) {
            runCatching { File(appContext.cacheDir, "$UPDATE_CACHE_DIR/$PART_FILE_NAME").delete() }
            val errMsg = e.message ?: "更新包下载失败，请稍后重试"
            if (suppressFailureIfFallback && !e.needPassword) {
                return DownloadAttemptResult(succeeded = false, failureMessage = errMsg, needPassword = false)
            }
            _uiState.update {
                it.copy(
                    downloadState = AppUpdateDownloadState.Failed(
                        route = route,
                        message = errMsg,
                        fallbackAvailable = hasFallback,
                        needPassword = e.needPassword,
                    ),
                )
            }
            return DownloadAttemptResult(succeeded = false, failureMessage = errMsg, needPassword = e.needPassword)
        } catch (e: Throwable) {
            runCatching { File(appContext.cacheDir, "$UPDATE_CACHE_DIR/$PART_FILE_NAME").delete() }
            val errMsg = friendlyNetworkError(e)
            if (suppressFailureIfFallback) {
                return DownloadAttemptResult(succeeded = false, failureMessage = errMsg, needPassword = false)
            }
            _uiState.update {
                it.copy(
                    downloadState = AppUpdateDownloadState.Failed(
                        route = route,
                        message = errMsg,
                        fallbackAvailable = hasFallback,
                        needPassword = false,
                    ),
                )
            }
            return DownloadAttemptResult(succeeded = false, failureMessage = errMsg, needPassword = false)
        }
    }

    private fun verifyApkPackageMatch(apkFile: File) {
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
        } ?: throw UpdateRouteException("无法解析下载的 APK 安装包，文件可能已损坏")

        if (archiveInfo.packageName != appContext.packageName) {
            throw UpdateRouteException(
                "安装包应用标识不匹配（期望 ${appContext.packageName}，实际 ${archiveInfo.packageName}），已阻止安装",
            )
        }
    }

    private data class FeijipanHopResult(
        val temporaryLocation: String,
    )

    private fun resolveFeijipanTemporaryLocation(directUrl: String): FeijipanHopResult {
        val headReq = Request.Builder()
            .url(directUrl)
            .header("User-Agent", USER_AGENT)
            .head()
            .build()

        val firstResp = noRedirectClient.newCall(headReq).execute()
        firstResp.use { resp ->
            if (resp.code in 301..308) {
                val loc = resp.header("Location").orEmpty().trim()
                if (loc.isBlank()) {
                    throw UpdateRouteException("小飞机直链未返回有效跳转地址")
                }
                return FeijipanHopResult(temporaryLocation = loc)
            }
            if (resp.code != 405) {
                val snippet = readSafeErrorSnippet(resp.body?.string())
                val classified = FeijipanLinkResolver.classifyDirectLinkError(
                    statusCode = resp.code,
                    bodySnippet = snippet,
                    retryAfter = resp.header("Retry-After"),
                )
                throw UpdateRouteException(classified.message, needPassword = classified.needPassword)
            }
        }

        // 若节点不支持 HEAD（405），回退为无重定向 GET 读取状态码/错误文案或 Location
        val getReq = Request.Builder()
            .url(directUrl)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        noRedirectClient.newCall(getReq).execute().use { resp ->
            if (resp.code in 301..308) {
                val loc = resp.header("Location").orEmpty().trim()
                if (loc.isBlank()) {
                    throw UpdateRouteException("小飞机直链未返回有效跳转地址")
                }
                return FeijipanHopResult(temporaryLocation = loc)
            }
            val snippet = readSafeErrorSnippet(resp.body?.string())
            val classified = FeijipanLinkResolver.classifyDirectLinkError(
                statusCode = resp.code,
                bodySnippet = snippet,
                retryAfter = resp.header("Retry-After"),
            )
            throw UpdateRouteException(classified.message, needPassword = classified.needPassword)
        }
    }

    private data class TargetProbeMeta(
        val fileName: String,
        val sizeBytes: Long,
    )

    private fun probeTargetMetadata(temporaryUrl: String): TargetProbeMeta {
        return runCatching {
            val req = Request.Builder()
                .url(temporaryUrl)
                .header("User-Agent", USER_AGENT)
                .head()
                .build()
            metadataClient.newCall(req).execute().use { resp ->
                val name = FeijipanLinkResolver.parseContentDispositionFileName(resp.header("Content-Disposition"))
                val length = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                TargetProbeMeta(fileName = name, sizeBytes = length)
            }
        }.getOrDefault(TargetProbeMeta(fileName = "", sizeBytes = -1L))
    }

    private fun isNetworkAvailable(): Boolean = runCatching {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    private fun readSafeErrorSnippet(raw: String?): String =
        raw.orEmpty().take(512)

    private fun readPrefs(): AppUpdatePrefs {
        val raw = sharedPrefs.getString(KEY_PREFS_JSON, null)
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<AppUpdatePrefs>(raw) }.getOrNull()?.let { return it }
        }
        return AppUpdatePrefs()
    }

    private fun persistPrefs(prefs: AppUpdatePrefs) {
        val encoded = runCatching { json.encodeToString(prefs) }.getOrNull() ?: return
        sharedPrefs.edit().putString(KEY_PREFS_JSON, encoded).apply()
    }

    private class GithubReleaseNotFoundException : IOException("GitHub Release 暂未发布")

    private class UpdateRouteException(
        message: String,
        val needPassword: Boolean = false,
    ) : IOException(message)

    companion object {
        const val REPO_OWNER = "baihejiangnan"
        const val REPO_NAME = "manban-sanhe"
        const val GITEE_OWNER = "vinicunca"
        const val GITEE_UPDATE_REPO = "petalo-update"
        const val REPO_RELEASES_PAGE = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        const val GITEE_RAW_MANIFEST_URL =
            "https://gitee.com/$GITEE_OWNER/$GITEE_UPDATE_REPO/raw/master/update.json"
        const val GITEE_API_MANIFEST_URL =
            "https://gitee.com/api/v5/repos/$GITEE_OWNER/$GITEE_UPDATE_REPO/contents/update.json?ref=master"
        const val JSDELIVR_MANIFEST_URL =
            "https://cdn.jsdelivr.net/gh/$REPO_OWNER/$REPO_NAME@main/update.json"
        const val RAW_MANIFEST_URL =
            "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/main/update.json"
        const val GITHUB_LATEST_RELEASE_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

        const val OFFLINE_ERROR_MESSAGE = "当前无网络连接，请检查 Wi-Fi 或移动数据后重试"
        private const val PREFS_NAME = "petalo_app_update_v1"
        private const val KEY_PREFS_JSON = "prefs_json"
        private const val UPDATE_CACHE_DIR = "updates"
        private const val PART_FILE_NAME = "petalo-update.apk.part"
        private const val USER_AGENT = "Petalo-Android-Updater/1.0"
        private const val AUTO_CHECK_COOLDOWN_MS = 30L * 60L * 1000L
        private const val PROGRESS_EMIT_INTERVAL_MS = 180L
        private const val MIN_APK_BYTES = 100L * 1024L

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        private fun defaultMetadataClient(): OkHttpClient = OkHttpClient.Builder()
            .dns(SmartIpv4Dns)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        private fun defaultNoRedirectClient(): OkHttpClient = OkHttpClient.Builder()
            .dns(SmartIpv4Dns)
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        private fun defaultDownloadClient(): OkHttpClient = OkHttpClient.Builder()
            .dns(SmartIpv4Dns)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        internal fun pickBetterManifest(
            first: RemoteUpdateManifest?,
            second: RemoteUpdateManifest?,
        ): RemoteUpdateManifest? {
            if (first == null) return second
            if (second == null) return first
            if (first.versionCode != second.versionCode) {
                return if (first.versionCode > second.versionCode) first else second
            }
            val cmp = AppVersionComparator.compareNames(first.versionName, second.versionName)
            if (cmp != 0) return if (cmp > 0) first else second
            val firstScore = listOf(first.feijipanUrl, first.githubApkUrl, first.releaseNotes).count { it.isNotBlank() }
            val secondScore = listOf(second.feijipanUrl, second.githubApkUrl, second.releaseNotes).count { it.isNotBlank() }
            return if (firstScore >= secondScore) first else second
        }

        internal fun parseGithubReleaseJson(jsonBody: String): GithubReleaseInfo? {
            val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
            val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            if (tagName.isBlank()) return null
            val name = root["name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            val body = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { REPO_RELEASES_PAGE }
            val publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull.orEmpty()

            val assets = root["assets"] as? JsonArray ?: JsonArray(emptyList())
            val apkCandidates = assets.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val assetName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val downloadUrl = obj["browser_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
                if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    Triple(assetName, downloadUrl, size)
                } else {
                    null
                }
            }
            val preferredApk = apkCandidates.firstOrNull { it.first.contains("release", ignoreCase = true) }
                ?: apkCandidates.firstOrNull()

            return GithubReleaseInfo(
                tagName = tagName,
                name = name,
                body = body,
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
                apkDownloadUrl = preferredApk?.second.orEmpty(),
                apkFileName = preferredApk?.first.orEmpty(),
                apkSizeBytes = preferredApk?.third ?: 0L,
            )
        }

        internal fun parseGiteeContentsManifest(jsonBody: String): RemoteUpdateManifest? {
            val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
            val encoded = root["content"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            if (encoded.isBlank()) return null
            val decoded = runCatching {
                String(Base64.getMimeDecoder().decode(encoded), StandardCharsets.UTF_8)
            }.getOrNull().orEmpty().trim()
            if (decoded.isBlank()) return null
            return runCatching { json.decodeFromString<RemoteUpdateManifest>(decoded) }.getOrNull()
        }

        internal fun buildFallbackHint(
            failedRoute: UpdateRoute,
            nextRoute: UpdateRoute,
            primaryReason: String?,
        ): String {
            val fromName = when (failedRoute) {
                UpdateRoute.FEIJIPAN -> "线路 1 直链"
                UpdateRoute.GITEE -> "线路 2 Gitee"
                UpdateRoute.GITHUB -> "GitHub 路线"
            }
            val toName = when (nextRoute) {
                UpdateRoute.FEIJIPAN -> "线路 1 直链"
                UpdateRoute.GITEE -> "Gitee 国内备用"
                UpdateRoute.GITHUB -> "GitHub 兜底路线"
            }
            val msg = primaryReason.orEmpty()
            return when {
                msg.contains("超时") -> "${fromName}超时，已切至${toName}"
                msg.contains("安全连接") || msg.contains("SSL", ignoreCase = true) -> "${fromName}握手失败，已切至${toName}"
                msg.contains("HTTP") -> "${fromName}响应异常，已切至${toName}"
                msg.contains("网络") -> "${fromName}暂不可达，已切至${toName}"
                else -> "${fromName}暂不可用，已切至${toName}"
            }
        }

        internal fun mergeUpdateSources(
            currentVersionCode: Long,
            currentVersionName: String,
            manifest: RemoteUpdateManifest?,
            githubRelease: GithubReleaseInfo?,
            checkedAtMillis: Long = System.currentTimeMillis(),
            manifestSourceLabel: String = "update.json",
        ): AppUpdateInfo {
            val manifestCode = manifest?.versionCode ?: 0L
            val manifestName = manifest?.versionName.orEmpty().trim()
            val ghName = githubRelease?.tagName.orEmpty().trim().removePrefix("v").removePrefix("V")

            val useGithubAsPrimaryMeta = when {
                manifest == null && githubRelease != null -> true
                manifest != null && githubRelease != null -> {
                    AppVersionComparator.compareNames(ghName, manifestName) > 0
                }
                else -> false
            }

            val latestCode = if (useGithubAsPrimaryMeta) 0L else manifestCode
            val latestName = if (useGithubAsPrimaryMeta) {
                ghName.ifBlank { manifestName.ifBlank { currentVersionName } }
            } else {
                manifestName.ifBlank { ghName.ifBlank { currentVersionName } }
            }

            val hasUpdate = AppVersionComparator.isNewer(
                remoteVersionCode = latestCode,
                remoteVersionName = latestName,
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
            )

            // 路线一（小飞机网盘直链）：仅在 manifest 与目标版本一致时使用 manifest.feijipanUrl；
            // 若 GitHub Release 比旧缓存 manifest 更新，改从新版 GitHub Release 正文提取，避免旧版直链/SHA 错配。
            val feijipanDirectUrl = if (useGithubAsPrimaryMeta) {
                githubRelease?.body
                    ?.takeIf { it.isNotBlank() }
                    ?.let { FeijipanLinkResolver.resolve(it) }
            } else {
                manifest?.feijipanUrl
                    ?.takeIf { it.isNotBlank() }
                    ?.let { FeijipanLinkResolver.resolve(it, manifest.feijipanPwd, manifest.feijipanIdx) }
                    ?: githubRelease?.body
                        ?.takeIf { it.isNotBlank() }
                        ?.let { FeijipanLinkResolver.resolve(it) }
            }

            val primaryFeijipan = feijipanDirectUrl?.let { url ->
                ResolvedUpdateRoute(
                    route = UpdateRoute.FEIJIPAN,
                    downloadUrl = url,
                    displayHost = FeijipanLinkResolver.DIRECT_HOST,
                    fileName = if (useGithubAsPrimaryMeta) {
                        githubRelease?.apkFileName.orEmpty().ifBlank { "petalo-$latestName.apk" }
                    } else {
                        manifest?.apkFileName.orEmpty()
                            .ifBlank { githubRelease?.apkFileName.orEmpty() }
                            .ifBlank { "petalo-$latestName.apk" }
                    },
                    expectedSizeBytes = if (useGithubAsPrimaryMeta) {
                        githubRelease?.apkSizeBytes ?: 0L
                    } else {
                        manifest?.apkSizeBytes?.takeIf { it > 0L }
                            ?: githubRelease?.apkSizeBytes
                            ?: 0L
                    },
                )
            }

            // 路线二（Gitee 发行版国内备用）：仅在 manifest 与目标版本一致时采用 manifest.giteeApkUrl
            val giteeApkUrl = if (useGithubAsPrimaryMeta) {
                ""
            } else {
                manifest?.giteeApkUrl.orEmpty().trim()
            }
            val giteeReleasePage = manifest?.giteeReleaseUrl.orEmpty()
                .ifBlank { "https://gitee.com/$GITEE_OWNER/$GITEE_UPDATE_REPO/releases" }
            val backupGitee = giteeApkUrl.takeIf { it.isNotBlank() }?.let { url ->
                ResolvedUpdateRoute(
                    route = UpdateRoute.GITEE,
                    downloadUrl = url,
                    displayHost = FeijipanLinkResolver.extractHost(url).ifBlank { "gitee.com" },
                    fileName = manifest?.apkFileName.orEmpty().ifBlank { "petalo-$latestName.apk" },
                    expectedSizeBytes = manifest?.apkSizeBytes ?: 0L,
                    releasePageUrl = giteeReleasePage,
                )
            }

            // 路线三（GitHub Release 海外兜底）：优先 GitHub Release APK 附件，其次同版本 manifest.githubApkUrl
            val githubApkUrl = if (useGithubAsPrimaryMeta) {
                githubRelease?.apkDownloadUrl.orEmpty()
            } else {
                githubRelease?.apkDownloadUrl.orEmpty()
                    .ifBlank { manifest?.githubApkUrl.orEmpty() }
            }
            val githubReleasePage = githubRelease?.htmlUrl.orEmpty()
                .ifBlank { manifest?.githubReleaseUrl.orEmpty() }
                .ifBlank { REPO_RELEASES_PAGE }

            val backupGithub = githubApkUrl.takeIf { it.isNotBlank() }?.let { url ->
                ResolvedUpdateRoute(
                    route = UpdateRoute.GITHUB,
                    downloadUrl = url,
                    displayHost = FeijipanLinkResolver.extractHost(url).ifBlank { "github.com" },
                    fileName = githubRelease?.apkFileName.orEmpty()
                        .ifBlank { manifest?.apkFileName.orEmpty() }
                        .ifBlank { "app-release.apk" },
                    expectedSizeBytes = githubRelease?.apkSizeBytes?.takeIf { it > 0L }
                        ?: manifest?.apkSizeBytes
                        ?: 0L,
                    releasePageUrl = githubReleasePage,
                )
            }

            val releaseNotes = if (useGithubAsPrimaryMeta) {
                githubRelease?.body.orEmpty().ifBlank { manifest?.releaseNotes.orEmpty() }
            } else {
                manifest?.releaseNotes.orEmpty().ifBlank { githubRelease?.body.orEmpty() }
            }

            val publishedAt = if (useGithubAsPrimaryMeta) {
                githubRelease?.publishedAt.orEmpty().ifBlank { manifest?.publishedAt.orEmpty() }
            } else {
                manifest?.publishedAt.orEmpty().ifBlank { githubRelease?.publishedAt.orEmpty() }
            }

            val sourceTag = buildList {
                if (manifest != null) add(manifestSourceLabel)
                if (githubRelease != null) add("GitHub Release")
            }.joinToString(" + ").ifBlank { "远端清单" }

            return AppUpdateInfo(
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
                latestVersionCode = latestCode,
                latestVersionName = latestName,
                hasUpdate = hasUpdate,
                releaseNotes = releaseNotes.trim(),
                publishedAt = publishedAt.trim(),
                primaryFeijipan = primaryFeijipan,
                backupGitee = backupGitee,
                backupGithub = backupGithub,
                sha256 = if (useGithubAsPrimaryMeta) "" else manifest?.sha256.orEmpty().trim(),
                metadataSource = sourceTag,
                checkedAtMillis = checkedAtMillis,
            )
        }

        internal fun isVersionIgnored(info: AppUpdateInfo, prefs: AppUpdatePrefs): Boolean {
            if (!info.hasUpdate) return true
            if (info.latestVersionCode > 0L && prefs.ignoredVersionCode == info.latestVersionCode) {
                return true
            }
            if (info.latestVersionName.isNotBlank() &&
                prefs.ignoredVersionName.equals(info.latestVersionName, ignoreCase = true)
            ) {
                return true
            }
            return false
        }

        internal fun friendlyNetworkError(error: Throwable?): String {
            val raw = error?.message.orEmpty().trim()
            val lower = raw.lowercase()
            return when {
                lower.contains("enetunreach") ||
                    lower.contains("ehostunreach") ||
                    lower.contains("network is unreachable") ||
                    lower.contains("no route to host") ->
                    OFFLINE_ERROR_MESSAGE

                lower.contains("timeout") || lower.contains("timed out") ->
                    "连接更新服务超时，当前网络较慢，请稍后重试"

                lower.contains("unknownhost") ||
                    lower.contains("unable to resolve") ||
                    lower.contains("no address associated") ->
                    "当前网络不可用，请检查 Wi-Fi 或移动数据连接"

                lower.contains("failed to connect") ||
                    lower.contains("econnrefused") ||
                    lower.contains("connection refused") ||
                    lower.contains("connection reset") ||
                    lower.contains("unexpected end of stream") ||
                    lower.contains("broken pipe") ->
                    "网络不太稳定，暂时无法连接更新服务，请稍后重试"

                lower.contains("ssl") || lower.contains("handshake") || lower.contains("cert") ->
                    "安全连接建立失败，请检查系统时间或网络代理"

                raw.isNotBlank() && raw.any { it.code in 0x4E00..0x9FFF } -> raw
                else -> "网络不太稳定，暂时无法连接更新服务，请稍后重试"
            }
        }
    }
}
