package com.manbansanhe.app.data.update

import kotlinx.serialization.Serializable
import java.io.File

/**
 * 应用内更新路线：
 * - [FEIJIPAN]：路线一（首选），基于专属 Cloudflare Pages 服务 `fjp-direct-zpgtk.pages.dev` 的小飞机网盘直链。
 * - [GITEE]：路线二（国内备用），Gitee 公开仓库发行版（Release）APK 附件。
 * - [GITHUB]：路线三（海外兜底），GitHub Release 中的 APK 安装包。
 */
@Serializable
enum class UpdateRoute {
    FEIJIPAN,
    GITEE,
    GITHUB,
}

@Serializable
data class AppUpdatePrefs(
    val preferredRoute: UpdateRoute = UpdateRoute.FEIJIPAN,
    val autoCheckOnStart: Boolean = true,
    val ignoredVersionCode: Long = 0L,
    val ignoredVersionName: String = "",
    val customFeijipanInput: String = "",
    val customFeijipanPwd: String = "",
    val lastAutoCheckAt: Long = 0L,
)

@Serializable
data class RemoteUpdateManifest(
    val versionCode: Long = 0L,
    val versionName: String = "",
    val releaseNotes: String = "",
    val publishedAt: String = "",
    val feijipanUrl: String = "",
    val feijipanPwd: String = "",
    val feijipanIdx: Int? = null,
    val apkFileName: String = "",
    val apkSizeBytes: Long = 0L,
    val sha256: String = "",
    val giteeReleaseUrl: String = "",
    val giteeApkUrl: String = "",
    val githubReleaseUrl: String = "",
    val githubApkUrl: String = "",
    val minAndroidSdk: Int = 26,
)

data class ResolvedUpdateRoute(
    val route: UpdateRoute,
    val downloadUrl: String,
    val displayHost: String,
    val fileName: String,
    val expectedSizeBytes: Long = 0L,
    val releasePageUrl: String? = null,
)

data class AppUpdateInfo(
    val currentVersionCode: Long,
    val currentVersionName: String,
    val latestVersionCode: Long,
    val latestVersionName: String,
    val hasUpdate: Boolean,
    val releaseNotes: String = "",
    val publishedAt: String = "",
    val primaryFeijipan: ResolvedUpdateRoute? = null,
    val backupGitee: ResolvedUpdateRoute? = null,
    val backupGithub: ResolvedUpdateRoute? = null,
    val sha256: String = "",
    val metadataSource: String = "",
    val checkedAtMillis: Long = System.currentTimeMillis(),
)

data class FeijipanProbeResult(
    val resolvedDirectUrl: String,
    val displayHost: String,
    val downloadHost: String,
    val fileName: String,
    val sizeBytes: Long,
)

data class FeijipanHttpError(
    val message: String,
    val needPassword: Boolean = false,
)

sealed interface AppUpdateDownloadState {
    data object Idle : AppUpdateDownloadState

    data class Preparing(
        val route: UpdateRoute,
        val message: String,
    ) : AppUpdateDownloadState

    data class Downloading(
        val route: UpdateRoute,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
        val fallbackNote: String? = null,
    ) : AppUpdateDownloadState

    data class Verifying(
        val route: UpdateRoute,
    ) : AppUpdateDownloadState

    data class ReadyToInstall(
        val route: UpdateRoute,
        val file: File,
        val fileName: String,
        val fileSizeBytes: Long,
        val versionName: String,
    ) : AppUpdateDownloadState

    data class Failed(
        val route: UpdateRoute,
        val message: String,
        val fallbackAvailable: Boolean,
        val needPassword: Boolean = false,
    ) : AppUpdateDownloadState
}

data class AppUpdateState(
    val currentVersionCode: Long,
    val currentVersionName: String,
    val prefs: AppUpdatePrefs,
    val checking: Boolean = false,
    val checkError: String? = null,
    val updateInfo: AppUpdateInfo? = null,
    val downloadState: AppUpdateDownloadState = AppUpdateDownloadState.Idle,
    val hasUnseenUpdatePrompt: Boolean = false,
)
