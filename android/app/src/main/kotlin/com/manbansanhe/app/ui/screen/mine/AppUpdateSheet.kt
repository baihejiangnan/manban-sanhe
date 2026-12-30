package com.manbansanhe.app.ui.screen.mine

import android.content.Intent
import android.graphics.PathMeasure
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.manbansanhe.app.R
import com.manbansanhe.app.data.update.ApkInstaller
import com.manbansanhe.app.data.update.AppUpdateDownloadState
import com.manbansanhe.app.data.update.AppUpdateManager
import com.manbansanhe.app.data.update.FeijipanProbeResult
import com.manbansanhe.app.data.update.UpdateRoute
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * 全局应用更新弹窗调度器：
 * - 支持从「我的 → 检查更新」直接唤起；
 * - 支持从启动自动更新提示胶囊的「去更新」或后台下载完成的「立即安装」跨页面一键唤起。
 */
object AppUpdateSheetBus {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun open() {
        _visible.value = true
    }

    fun close() {
        _visible.value = false
    }
}

private enum class StageVisualMode {
    CHECKING,
    AVAILABLE,
    LATEST,
    DOWNLOADING,
    READY,
}

private class FlyingMangaPage(
    var t: Float,
    val speed: Float,
    var angle: Float,
    val radiusFactor: Float,
    val widthDp: Float,
    val heightDp: Float,
    val curveRad: Float,
    val brandIdx: Int,
    val panelLayout: Int,
)

private class PageImpactRipple(
    var radiusFraction: Float,
    var alpha: Float,
    val brandIdx: Int,
)

/**
 * 极简居中悬浮「检查更新 / 正在更新」弹窗（1:1 复刻最终定稿原型 + 方案 C 定制动效）：
 * - 分镜书页剪影从四周螺旋涌入真实漫瓣图标；
 * - 图标随下载进度由虚化逐步凝实，100% 完成掠过镜面高光；
 * - 外圈紧贴图标 Squircle 圆角绘制三源流光进度环；
 * - 更新说明默认折叠、双路线收口为极简 1 行分段胶囊、启动自动检查低调收在底栏。
 */
@Composable
fun AppUpdateModalSheet(
    updater: AppUpdateManager,
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by updater.uiState.collectAsState()

    var selectedRoute by rememberSaveable(state.prefs.preferredRoute) {
        mutableStateOf(state.prefs.preferredRoute)
    }
    var notesExpanded by rememberSaveable { mutableStateOf(false) }
    var routePwdInput by rememberSaveable { mutableStateOf("") }
    var manualExpanded by rememberSaveable { mutableStateOf(false) }
    var customLinkInput by rememberSaveable { mutableStateOf(state.prefs.customFeijipanInput) }
    var customPwdInput by rememberSaveable { mutableStateOf(state.prefs.customFeijipanPwd) }
    var lastCustomInputUsed by rememberSaveable { mutableStateOf<String?>(null) }
    var probeLoading by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf<FeijipanProbeResult?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        updater.markPromptShown()
        if (state.updateInfo == null && !state.checking) {
            updater.checkForUpdates(manual = true)
        }
    }

    LaunchedEffect(state.updateInfo) {
        val info = state.updateInfo ?: return@LaunchedEffect
        if (selectedRoute == UpdateRoute.FEIJIPAN && info.primaryFeijipan == null && info.backupGithub != null) {
            selectedRoute = UpdateRoute.GITHUB
        } else if (selectedRoute == UpdateRoute.GITHUB && info.backupGithub == null && info.primaryFeijipan != null) {
            selectedRoute = UpdateRoute.FEIJIPAN
        }
    }

    fun launchInstall(apkFile: File) {
        if (!apkFile.exists()) {
            GlobalFeedbackBus.toast("安装包已失效，请重新下载", FeedbackTone.WARNING)
            updater.clearDownloadState()
            return
        }
        if (!ApkInstaller.canRequestPackageInstalls(ctx)) {
            GlobalFeedbackBus.toast("请先允许「漫瓣」安装未知应用，授权后返回再点安装", FeedbackTone.INFO, durationMs = 3400L)
            runCatching { ctx.startActivity(ApkInstaller.createUnknownSourcesIntent(ctx)) }
                .onFailure {
                    GlobalFeedbackBus.toast("无法打开系统安装权限页，请在系统设置中手动授权", FeedbackTone.DANGER)
                }
            return
        }
        runCatching {
            ctx.startActivity(ApkInstaller.createInstallIntent(ctx, apkFile))
        }.onFailure { err ->
            GlobalFeedbackBus.toast("拉起系统安装器失败：${err.message.orEmpty()}", FeedbackTone.DANGER)
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            GlobalFeedbackBus.toast("无法打开外部浏览器链接", FeedbackTone.WARNING)
        }
    }

    val info = state.updateInfo
    val dl = state.downloadState
    val isDownloading = dl is AppUpdateDownloadState.Preparing ||
        dl is AppUpdateDownloadState.Downloading ||
        dl is AppUpdateDownloadState.Verifying
    val isReady = dl is AppUpdateDownloadState.ReadyToInstall
    val immersive = isDownloading || isReady

    val stageMode = when {
        isReady -> StageVisualMode.READY
        isDownloading -> StageVisualMode.DOWNLOADING
        state.checking -> StageVisualMode.CHECKING
        info?.hasUpdate == true -> StageVisualMode.AVAILABLE
        else -> StageVisualMode.LATEST
    }

    val downloadProgress: Float = when (dl) {
        is AppUpdateDownloadState.Preparing -> 0.04f
        is AppUpdateDownloadState.Downloading -> {
            if (dl.totalBytes > 0L) {
                (dl.downloadedBytes.toFloat() / dl.totalBytes.toFloat()).coerceIn(0.02f, 0.96f)
            } else {
                0.45f
            }
        }
        is AppUpdateDownloadState.Verifying -> 0.98f
        is AppUpdateDownloadState.ReadyToInstall -> 1f
        else -> 1f
    }

    val dialogBg = if (colors.isDark) Color(0xFF161B28) else Color(0xFFFCFDFF)
    val stageBg = if (colors.isDark) Color(0xFF111623) else Color(0xFFF4F6F9)
    val hairline = if (colors.isDark) Color(0x18F8FAFC) else Color(0x140F172A)
    val primaryActionBg = if (colors.isMonochrome) {
        if (colors.isDark) Color(0xFFF8FAFC) else Color(0xFF18181B)
    } else {
        colors.accent
    }
    val primaryActionFg = if (colors.isMonochrome && colors.isDark) Color(0xFF0F172A) else Color.White

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            val dialogShape = RoundedCornerShape(28.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .shadow(
                        elevation = if (colors.isDark) 24.dp else 18.dp,
                        shape = dialogShape,
                        ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.16f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.18f),
                    )
                    .clip(dialogShape)
                    .background(dialogBg)
                    .border(1.dp, hairline, dialogShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                // 1. 顶部纯净动效舞台（方案 C 定制版：四周螺旋分镜书页 + 图标由虚转实 + 贴合圆角三色进度光环）
                UpdateSolidifyStage(
                    mode = stageMode,
                    progress = downloadProgress,
                    isDark = colors.isDark,
                    stageBg = stageBg,
                    dialogBg = dialogBg,
                    hairline = hairline,
                    showRecheck = !immersive,
                    recheckSpinning = state.checking,
                    onRecheck = {
                        if (!state.checking) {
                            scope.launch { updater.checkForUpdates(manual = true) }
                        }
                    },
                )

                // 2. 极简主体区
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when {
                        isDownloading -> {
                            DownloadingMinimalBody(
                                dl = dl,
                                progress = downloadProgress,
                                isDark = colors.isDark,
                                hairline = hairline,
                                onBackground = onDismiss,
                                onCancel = { updater.cancelDownload() },
                            )
                        }

                        isReady -> {
                            val ready = dl as AppUpdateDownloadState.ReadyToInstall
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "${ready.versionName} 已准备就绪",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "${formatApkSize(ready.fileSizeBytes)} · 校验通过，可直接覆盖安装",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Button(
                                onClick = { launchInstall(ready.file) },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(15.dp),
                            ) {
                                Text("立即安装", fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = "稍后安装",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        else -> {
                            // 检查中 / 发现新版 / 已是最新 / 错误态
                            val primaryRoute = info?.primaryFeijipan
                            val backupRoute = info?.backupGithub
                            val activeRouteObj = if (selectedRoute == UpdateRoute.FEIJIPAN) primaryRoute else backupRoute
                            val sizeLabel = formatApkSize(
                                activeRouteObj?.expectedSizeBytes
                                    ?: primaryRoute?.expectedSizeBytes
                                    ?: backupRoute?.expectedSizeBytes
                                    ?: 0L,
                            )

                            val headline = when {
                                state.checking -> "正在检查更新…"
                                state.checkError != null -> "检查更新失败"
                                info?.hasUpdate == true -> "发现新版本 v${info.latestVersionName}"
                                else -> "已是最新版本"
                            }
                            val subline = when {
                                state.checking -> "当前 v${state.currentVersionName}"
                                state.checkError != null -> state.checkError.orEmpty()
                                info?.hasUpdate == true -> buildString {
                                    append("当前 v${state.currentVersionName}")
                                    if (sizeLabel.isNotEmpty()) append(" · $sizeLabel")
                                }
                                else -> "当前 v${state.currentVersionName}"
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = headline,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (state.checkError != null) Color(0xFFDC2626) else colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = subline,
                                    fontSize = 12.5.sp,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp,
                                )
                            }

                            // 默认折叠的「查看更新说明」
                            val notesText = info?.releaseNotes?.trim().orEmpty()
                            if (info?.hasUpdate == true && notesText.isNotEmpty()) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(ManbanRadius.Pill))
                                            .background(stageBg)
                                            .border(1.dp, hairline, RoundedCornerShape(ManbanRadius.Pill))
                                            .clickable { notesExpanded = !notesExpanded }
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (notesExpanded) "收起更新说明" else "查看更新说明",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textSecondary,
                                        )
                                        ManbanGlyph(
                                            icon = ManbanIconKey.CHEVRON_DOWN,
                                            tint = colors.textMuted,
                                            size = 12.dp,
                                            modifier = Modifier.rotate(if (notesExpanded) 180f else 0f),
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = notesExpanded,
                                        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                                        exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(stageBg)
                                                .border(1.dp, hairline, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 13.dp, vertical = 11.dp),
                                        ) {
                                            Text(
                                                text = notesText,
                                                fontSize = 12.sp,
                                                lineHeight = 18.5.sp,
                                                color = colors.textSecondary,
                                            )
                                        }
                                    }
                                }
                            }

                            // 极简 1 行双路线分段胶囊（仅在发现新版或存在可下载路线时展示）
                            if (!state.checking && (info?.hasUpdate == true || primaryRoute != null || backupRoute != null)) {
                                CompactRouteSegment(
                                    selected = selectedRoute,
                                    directAvailable = primaryRoute != null,
                                    githubAvailable = backupRoute != null,
                                    isDark = colors.isDark,
                                    hairline = hairline,
                                    onSelect = { route ->
                                        selectedRoute = route
                                        updater.setPreferredRoute(route)
                                    },
                                )
                            }

                            // 失败容错提示（提取码按需出现 + 一键切换备用路线）
                            if (dl is AppUpdateDownloadState.Failed) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x16DC2626))
                                        .border(1.dp, Color(0x34DC2626), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = dl.message,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = Color(0xFFDC2626),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (dl.needPassword && dl.route == UpdateRoute.FEIJIPAN) {
                                        MinimalUpdateInputField(
                                            value = routePwdInput,
                                            onValueChange = { routePwdInput = it },
                                            placeholder = "输入小飞机提取码",
                                            isDark = colors.isDark,
                                            focusBorder = primaryActionBg,
                                            hairline = hairline,
                                            singleLine = true,
                                        )
                                        Button(
                                            onClick = {
                                                updater.startDownload(
                                                    route = UpdateRoute.FEIJIPAN,
                                                    customFeijipanInput = lastCustomInputUsed,
                                                    customPwd = routePwdInput.trim(),
                                                )
                                            },
                                            enabled = routePwdInput.isNotBlank(),
                                            modifier = Modifier.fillMaxWidth().height(40.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = primaryActionBg,
                                                contentColor = primaryActionFg,
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Text("使用提取码重试", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }
                                    if (dl.fallbackAvailable) {
                                        val altRoute = if (dl.route == UpdateRoute.FEIJIPAN) {
                                            UpdateRoute.GITHUB
                                        } else {
                                            UpdateRoute.FEIJIPAN
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                selectedRoute = altRoute
                                                lastCustomInputUsed = null
                                                updater.setPreferredRoute(altRoute)
                                                updater.startDownload(altRoute)
                                            },
                                            modifier = Modifier.fillMaxWidth().height(38.dp),
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Text(
                                                text = if (altRoute == UpdateRoute.GITHUB) {
                                                    "切换 GitHub Release 备用路线"
                                                } else {
                                                    "切换线路 1 · 直链"
                                                },
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                            )
                                        }
                                    }
                                }
                            }

                            // 主操作按钮
                            if (!state.checking) {
                                val canDownloadSelected = activeRouteObj != null
                                val btnLabel = when {
                                    info?.hasUpdate == true && canDownloadSelected -> "立即更新"
                                    info?.hasUpdate == true -> "前往 GitHub Releases"
                                    state.checkError != null -> "重试检查"
                                    else -> "重新检查"
                                }
                                Button(
                                    onClick = {
                                        when {
                                            info?.hasUpdate == true && canDownloadSelected -> {
                                                lastCustomInputUsed = null
                                                updater.startDownload(selectedRoute)
                                            }
                                            info?.hasUpdate == true -> {
                                                val url = info.backupGithub?.releasePageUrl ?: AppUpdateManager.REPO_RELEASES_PAGE
                                                openExternalUrl(url)
                                            }
                                            else -> {
                                                scope.launch { updater.checkForUpdates(manual = true) }
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primaryActionBg,
                                        contentColor = primaryActionFg,
                                    ),
                                    shape = RoundedCornerShape(15.dp),
                                ) {
                                    Text(btnLabel, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                                }

                                // 默认收起的「手动粘贴小飞机网盘链接」精致折叠区
                                ManualDirectLinkDrawer(
                                    expanded = manualExpanded,
                                    linkInput = customLinkInput,
                                    pwdInput = customPwdInput,
                                    probeLoading = probeLoading,
                                    probeResult = probeResult,
                                    probeError = probeError,
                                    isDark = colors.isDark,
                                    stageBg = stageBg,
                                    hairline = hairline,
                                    primaryBg = primaryActionBg,
                                    primaryFg = primaryActionFg,
                                    onToggleExpand = { manualExpanded = !manualExpanded },
                                    onLinkChange = {
                                        customLinkInput = it
                                        probeError = null
                                    },
                                    onPwdChange = { customPwdInput = it },
                                    onPasteFromClipboard = {
                                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                        if (pasted.isNotEmpty()) {
                                            customLinkInput = pasted
                                            probeError = null
                                            probeResult = null
                                        } else {
                                            GlobalFeedbackBus.toast("剪贴板为空", FeedbackTone.INFO)
                                        }
                                    },
                                    onProbe = {
                                        updater.saveCustomFeijipan(customLinkInput, customPwdInput)
                                        probeLoading = true
                                        probeError = null
                                        probeResult = null
                                        scope.launch {
                                            updater.probeFeijipanLink(customLinkInput, customPwdInput)
                                                .onSuccess { probeResult = it }
                                                .onFailure { probeError = it.message ?: "直链校验失败" }
                                            probeLoading = false
                                        }
                                    },
                                    onDownload = {
                                        updater.saveCustomFeijipan(customLinkInput, customPwdInput)
                                        lastCustomInputUsed = customLinkInput.trim()
                                        updater.startDownload(
                                            route = UpdateRoute.FEIJIPAN,
                                            customFeijipanInput = customLinkInput,
                                            customPwd = customPwdInput,
                                        )
                                    },
                                )
                            }

                            // 底部极低调收口条：启动自动检查 + 暂不更新/关闭
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { updater.setAutoCheckOnStart(!state.prefs.autoCheckOnStart) }
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    MiniPillToggle(
                                        checked = state.prefs.autoCheckOnStart,
                                        activeBg = primaryActionBg,
                                        activeThumb = primaryActionFg,
                                    )
                                    Text(
                                        text = "启动自动检查",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textMuted,
                                    )
                                }

                                Text(
                                    text = if (info?.hasUpdate == true) "暂不更新" else "关闭",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (info?.hasUpdate == true) {
                                                updater.ignoreCurrentUpdate()
                                            }
                                            onDismiss()
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
   1. 方案 C 定制动效舞台：四周螺旋分镜书页 + 图标由虚转实 + 贴合圆角三色光环
   ============================================================================ */

@Composable
private fun UpdateSolidifyStage(
    mode: StageVisualMode,
    progress: Float,
    isDark: Boolean,
    stageBg: Color,
    dialogBg: Color,
    hairline: Color,
    showRecheck: Boolean,
    recheckSpinning: Boolean,
    onRecheck: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val immersive = mode == StageVisualMode.DOWNLOADING || mode == StageVisualMode.READY
    val stageHeight by animateDpAsState(
        targetValue = if (immersive) 224.dp else 186.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "update_stage_height",
    )
    val iconSize by animateDpAsState(
        targetValue = if (immersive) 96.dp else 84.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "update_icon_size",
    )

    val pages = remember {
        val rng = Random(20261230)
        List(24) { i ->
            FlyingMangaPage(
                t = rng.nextFloat(),
                speed = 0.24f + rng.nextFloat() * 0.26f,
                angle = (i.toFloat() / 24f) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.4f,
                radiusFactor = 0.78f + rng.nextFloat() * 0.30f,
                widthDp = 15f + rng.nextFloat() * 9f,
                heightDp = 21f + rng.nextFloat() * 11f,
                curveRad = (rng.nextFloat() - 0.5f) * 0.45f,
                brandIdx = i % 3,
                panelLayout = i % 3,
            )
        }
    }
    val ripples = remember { mutableListOf<PageImpactRipple>() }
    var frameClockSec by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }

    // 仅在需要粒子运动或呼吸动效时驱动帧循环；已是最新时保持静止省电
    val animateLoop = mode != StageVisualMode.LATEST
    LaunchedEffect(animateLoop, mode) {
        if (!animateLoop) return@LaunchedEffect
        var lastNs = 0L
        val rng = Random(System.nanoTime())
        while (true) {
            withFrameNanos { nowNs ->
                val dt = if (lastNs == 0L) 0.016f else ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = nowNs
                frameClockSec += dt

                val isDl = mode == StageVisualMode.DOWNLOADING
                val activeCount = when (mode) {
                    StageVisualMode.DOWNLOADING -> 24
                    StageVisualMode.CHECKING -> 10
                    StageVisualMode.AVAILABLE -> 6
                    StageVisualMode.READY, StageVisualMode.LATEST -> 0
                }
                val speedMul = when (mode) {
                    StageVisualMode.DOWNLOADING -> 0.88f + progress * 0.92f
                    StageVisualMode.CHECKING -> 0.56f
                    StageVisualMode.AVAILABLE -> 0.30f
                    else -> 0f
                }

                for (i in 0 until activeCount) {
                    val p = pages[i]
                    p.t += dt * p.speed * speedMul
                    if (p.t >= 1f) {
                        p.t = 0f
                        p.angle = rng.nextFloat() * (2f * PI.toFloat())
                        if (isDl) {
                            if (ripples.size >= 6) ripples.removeAt(0)
                            ripples.add(PageImpactRipple(radiusFraction = 0.24f, alpha = 0.34f, brandIdx = p.brandIdx))
                        }
                    }
                }

                val iter = ripples.iterator()
                while (iter.hasNext()) {
                    val rp = iter.next()
                    rp.radiusFraction += dt * 0.52f
                    rp.alpha -= dt * 0.46f
                    if (rp.alpha <= 0.01f) iter.remove()
                }
                frameTick++
            }
        }
    }

    // 100% 凝实完成时的镜面高光扫过动画
    val sheenAnim = remember { Animatable(-1.4f) }
    LaunchedEffect(mode) {
        if (mode == StageVisualMode.READY) {
            sheenAnim.snapTo(-1.4f)
            sheenAnim.animateTo(1.5f, tween(860, easing = FastOutSlowInEasing))
        } else {
            sheenAnim.snapTo(-1.4f)
        }
    }

    // 右上角刷新图标旋转动画
    val spinTransition = rememberInfiniteTransition(label = "recheck_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "recheck_spin_angle",
    )

    // 计算当前图标虚化 → 凝实参数
    val breathe = 0.5f + 0.5f * sin(frameClockSec * 2.4f)
    val clampedProgress = progress.coerceIn(0f, 1f)
    val easeProgress = 1f - (1f - clampedProgress).pow(1.65f)

    val blurDp = when (mode) {
        StageVisualMode.CHECKING -> (5.5f - breathe * 2.0f).dp
        StageVisualMode.DOWNLOADING -> ((1f - clampedProgress).pow(1.45f) * 13f).dp
        else -> 0.dp
    }
    val iconAlpha = when (mode) {
        StageVisualMode.CHECKING -> 0.58f + breathe * 0.18f
        StageVisualMode.DOWNLOADING -> 0.34f + easeProgress * 0.66f
        StageVisualMode.READY -> 1f
        StageVisualMode.AVAILABLE -> 1f
        StageVisualMode.LATEST -> 0.98f
    }
    val iconSaturation = when (mode) {
        StageVisualMode.CHECKING -> 0.52f + breathe * 0.28f
        StageVisualMode.DOWNLOADING -> 0.30f + easeProgress * 0.70f
        StageVisualMode.READY -> 1.06f
        StageVisualMode.AVAILABLE -> 1.02f
        StageVisualMode.LATEST -> 0.96f
    }
    val iconScale = when (mode) {
        StageVisualMode.CHECKING -> 0.93f + breathe * 0.03f
        StageVisualMode.DOWNLOADING -> {
            val microPulse = sin(frameClockSec * (3.2f + clampedProgress * 3.0f)) * (1f - clampedProgress) * 0.016f
            0.86f + easeProgress * 0.14f + microPulse
        }
        StageVisualMode.READY -> 1.02f
        StageVisualMode.AVAILABLE -> 0.99f + breathe * 0.015f
        StageVisualMode.LATEST -> 0.98f
    }
    val auraAlpha = when (mode) {
        StageVisualMode.CHECKING -> 0.28f + breathe * 0.22f
        StageVisualMode.DOWNLOADING -> 0.18f + easeProgress * 0.62f
        StageVisualMode.READY -> 0.78f
        StageVisualMode.AVAILABLE -> 0.45f + breathe * 0.20f
        StageVisualMode.LATEST -> 0.28f
    }

    val colorMatrixFilter = remember(iconSaturation) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(iconSaturation) })
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(stageHeight)
            .background(stageBg),
        contentAlignment = Alignment.Center,
    ) {
        // Canvas：四周螺旋涌入分镜书页 + 轻纸光涟漪 + 外圈紧贴图标圆角三色进度光环
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 显式读取 frameTick 触发每帧重绘
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = minOf(size.width, size.height) * 0.86f
            val brandColors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh)

            // 1. 柔和三源中心微光晕
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandColors.Pica.copy(alpha = 0.20f * auraAlpha),
                        BrandColors.Jm.copy(alpha = 0.12f * auraAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(cx - 12.dp.toPx(), cy - 6.dp.toPx()),
                    radius = 74.dp.toPx(),
                ),
                radius = 74.dp.toPx(),
                center = Offset(cx - 12.dp.toPx(), cy - 6.dp.toPx()),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandColors.Eh.copy(alpha = 0.20f * auraAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(cx + 16.dp.toPx(), cy + 10.dp.toPx()),
                    radius = 68.dp.toPx(),
                ),
                radius = 68.dp.toPx(),
                center = Offset(cx + 16.dp.toPx(), cy + 10.dp.toPx()),
            )

            // 2. 汇入轻涟漪
            for (rp in ripples) {
                val c = brandColors[rp.brandIdx]
                drawCircle(
                    color = c.copy(alpha = rp.alpha.coerceIn(0f, 1f)),
                    radius = maxR * rp.radiusFraction,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }

            // 3. 四周螺旋涌入的漫画分镜书页剪影（方案 A 轨迹）
            val activeCount = when (mode) {
                StageVisualMode.DOWNLOADING -> 24
                StageVisualMode.CHECKING -> 10
                StageVisualMode.AVAILABLE -> 6
                else -> 0
            }
            val isDl = mode == StageVisualMode.DOWNLOADING
            val isChk = mode == StageVisualMode.CHECKING

            for (i in 0 until activeCount) {
                val p = pages[i]
                val u = p.t
                val easeIn = u * u
                val fadeIn = (u * 4.2f).coerceIn(0f, 1f)
                val fadeOut = ((1f - u) * 5.0f).coerceIn(0f, 1f)
                val alpha = fadeIn * fadeOut * if (isDl) 0.92f else if (isChk) 0.68f else 0.42f
                val pageScale = 1.04f - easeIn * 0.56f

                val r = (maxR * p.radiusFactor) * (1f - easeIn * 0.88f)
                val theta = p.angle + u * 1.15f
                val x = cx + cos(theta) * r
                val y = cy + sin(theta) * r * 0.78f
                val rotDeg = ((theta + PI.toFloat() / 2f + p.curveRad * (1f - u)) * 180f / PI.toFloat())
                val tint = if (i % 3 == 0 || isDl) brandColors[p.brandIdx] else null

                drawMangaPageSilhouette(
                    x = x,
                    y = y,
                    w = p.widthDp.dp.toPx() * pageScale,
                    h = p.heightDp.dp.toPx() * pageScale,
                    rotationDeg = rotDeg,
                    alpha = alpha,
                    tint = tint,
                    panelLayout = p.panelLayout,
                    isDark = isDark,
                )
            }

            // 4. 方案 C 招牌：外圈紧贴图标 Squircle 圆角绘制三源流光进度环
            if (mode == StageVisualMode.DOWNLOADING || mode == StageVisualMode.READY) {
                val ringSide = (iconSize + 14.dp).toPx()
                val ringRadius = 27.dp.toPx()
                drawSquircleTriColorProgress(
                    cx = cx,
                    cy = cy,
                    side = ringSide,
                    cornerRadius = ringRadius,
                    progress = if (mode == StageVisualMode.READY) 1f else clampedProgress,
                    isDark = isDark,
                )
            }
        }

        // 中央真实漫瓣图标（随进度由虚化逐步凝实）
        val iconShape = RoundedCornerShape(23.dp)
        val plateBg = if (isDark) Color(0xFF1E273B) else Color.White
        Box(
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                    alpha = iconAlpha
                }
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.2.dp) {
                        Modifier.blur(blurDp)
                    } else {
                        Modifier
                    },
                )
                .shadow(
                    elevation = if (isDark) 16.dp else 12.dp,
                    shape = iconShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                )
                .clip(iconShape)
                .background(plateBg),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_petal_art),
                contentDescription = "漫瓣 Petalo",
                contentScale = ContentScale.Crop,
                colorFilter = colorMatrixFilter,
                modifier = Modifier.fillMaxSize(),
            )

            // Android 11 及以下不支持 Modifier.blur 时的柔雾凝实兜底（随进度渐褪）
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && (mode == StageVisualMode.DOWNLOADING || mode == StageVisualMode.CHECKING)) {
                val veilAlpha = if (mode == StageVisualMode.CHECKING) {
                    0.26f
                } else {
                    (1f - easeProgress) * 0.46f
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background((if (isDark) Color(0xFF161B28) else Color.White).copy(alpha = veilAlpha)),
                )
            }

            // 100% 凝实瞬间的镜面斜向高光扫过
            if (mode == StageVisualMode.READY) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val shift = sheenAnim.value * size.width
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.72f),
                                Color.Transparent,
                            ),
                            start = Offset(shift - size.width * 0.35f, 0f),
                            end = Offset(shift + size.width * 0.35f, size.height),
                        ),
                    )
                }
            }
        }

        // 右上角极轻圆形刷新按钮
        if (showRecheck) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(dialogBg)
                    .border(1.dp, hairline, CircleShape)
                    .clickable(enabled = !recheckSpinning, onClick = onRecheck),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(
                    icon = ManbanIconKey.REFRESH,
                    tint = colors.textSecondary,
                    size = 14.dp,
                    modifier = Modifier.rotate(if (recheckSpinning) spinAngle else 0f),
                )
            }
        }

        // 底部分隔细线
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.75.dp)
                .background(hairline),
        )
    }
}

private fun DrawScope.drawMangaPageSilhouette(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    rotationDeg: Float,
    alpha: Float,
    tint: Color?,
    panelLayout: Int,
    isDark: Boolean,
) {
    if (alpha <= 0.01f || w <= 1f || h <= 1f) return
    val hw = w / 2f
    val hh = h / 2f
    val radius = minOf(3.5.dp.toPx(), w * 0.2f)
    val cr = CornerRadius(radius, radius)

    translate(left = x, top = y) {
        rotate(degrees = rotationDeg, pivot = Offset.Zero) {
            // 柔和纸张偏移投影
            drawRoundRect(
                color = (if (isDark) Color.Black else Color(0xFF0F172A)).copy(alpha = (if (isDark) 0.32f else 0.11f) * alpha),
                topLeft = Offset(-hw, -hh + 2.dp.toPx()),
                size = Size(w, h),
                cornerRadius = cr,
            )

            // 纸张本体
            drawRoundRect(
                color = (if (isDark) Color(0xFFF8FAFC).copy(alpha = 0.20f) else Color.White).copy(alpha = (if (isDark) 0.20f else 0.96f) * alpha),
                topLeft = Offset(-hw, -hh),
                size = Size(w, h),
                cornerRadius = cr,
            )

            // 锐利纸边描边
            val strokeColor = tint?.copy(alpha = (if (isDark) 0.78f else 0.62f) * alpha)
                ?: (if (isDark) Color(0xFFF8FAFC).copy(alpha = 0.42f * alpha) else Color(0xFF18181B).copy(alpha = 0.34f * alpha))
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(-hw, -hh),
                size = Size(w, h),
                cornerRadius = cr,
                style = Stroke(width = 1.15.dp.toPx()),
            )

            // 内部微缩漫画分镜格
            val pad = maxOf(2.dp.toPx(), w * 0.15f)
            val iw = (w - pad * 2f).coerceAtLeast(1f)
            val ih = (h - pad * 2f).coerceAtLeast(1f)
            val panelColor = tint?.copy(alpha = (if (isDark) 0.30f else 0.22f) * alpha)
                ?: (if (isDark) Color(0xFFF8FAFC).copy(alpha = 0.22f * alpha) else Color(0xFF18181B).copy(alpha = 0.16f * alpha))

            when (panelLayout) {
                0 -> {
                    drawRect(panelColor, Offset(-hw + pad, -hh + pad), Size(iw, ih * 0.44f))
                    drawRect(panelColor, Offset(-hw + pad, -hh + pad + ih * 0.54f), Size(iw * 0.46f, ih * 0.46f))
                    drawRect(panelColor, Offset(-hw + pad + iw * 0.54f, -hh + pad + ih * 0.54f), Size(iw * 0.46f, ih * 0.46f))
                }
                1 -> {
                    drawRect(panelColor, Offset(-hw + pad, -hh + pad), Size(iw * 0.45f, ih))
                    drawRect(panelColor, Offset(-hw + pad + iw * 0.55f, -hh + pad), Size(iw * 0.45f, ih * 0.46f))
                    drawRect(panelColor, Offset(-hw + pad + iw * 0.55f, -hh + pad + ih * 0.54f), Size(iw * 0.45f, ih * 0.46f))
                }
                else -> {
                    drawRect(panelColor, Offset(-hw + pad, -hh + pad), Size(iw, ih * 0.28f))
                    drawRect(panelColor, Offset(-hw + pad, -hh + pad + ih * 0.36f), Size(iw, ih * 0.28f))
                    drawRect(panelColor, Offset(-hw + pad, -hh + pad + ih * 0.72f), Size(iw, ih * 0.28f))
                }
            }
        }
    }
}

private fun DrawScope.drawSquircleTriColorProgress(
    cx: Float,
    cy: Float,
    side: Float,
    cornerRadius: Float,
    progress: Float,
    isDark: Boolean,
) {
    val left = cx - side / 2f
    val top = cy - side / 2f
    val cr = CornerRadius(cornerRadius, cornerRadius)

    // 1. 轨道底环
    drawRoundRect(
        color = if (isDark) Color(0x1CF8FAFC) else Color(0x160F172A),
        topLeft = Offset(left, top),
        size = Size(side, side),
        cornerRadius = cr,
        style = Stroke(width = 2.4.dp.toPx()),
    )

    // 2. 沿圆角矩形轮廓截取精确进度弧（从顶部中点顺时针出发）
    val fullPath = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = left,
                top = top,
                right = left + side,
                bottom = top + side,
                cornerRadius = cr,
            ),
        )
    }
    val pm = PathMeasure(fullPath.asAndroidPath(), false)
    val totalLen = pm.length
    if (totalLen <= 0f) return
    val targetLen = totalLen * progress.coerceIn(0.02f, 1f)
    val segmentAndroidPath = android.graphics.Path()
    pm.getSegment(0f, targetLen, segmentAndroidPath, true)

    drawPath(
        path = segmentAndroidPath.asComposePath(),
        brush = Brush.linearGradient(
            colors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh),
            start = Offset(left, top),
            end = Offset(left + side, top + side),
        ),
        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
    )
}

/* ============================================================================
   2. 沉浸式「正在更新」主体 & 极简双路线分段胶囊
   ============================================================================ */

@Composable
private fun DownloadingMinimalBody(
    dl: AppUpdateDownloadState,
    progress: Float,
    isDark: Boolean,
    hairline: Color,
    onBackground: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val pctInt = (progress * 100f).toInt().coerceIn(0, 100)
    val routeName = when (dl) {
        is AppUpdateDownloadState.Preparing -> if (dl.route == UpdateRoute.FEIJIPAN) "线路 1 · 直链" else "GitHub Release"
        is AppUpdateDownloadState.Downloading -> if (dl.route == UpdateRoute.FEIJIPAN) "线路 1 · 直链" else "GitHub Release"
        is AppUpdateDownloadState.Verifying -> if (dl.route == UpdateRoute.FEIJIPAN) "线路 1 · 直链" else "GitHub Release"
        else -> "线路 1 · 直链"
    }
    val stageLabel = when (dl) {
        is AppUpdateDownloadState.Preparing -> "正在解析连接…"
        is AppUpdateDownloadState.Verifying -> "完整性校验中"
        is AppUpdateDownloadState.Downloading -> when {
            pctInt < 35 -> "书页汇入中"
            pctInt < 92 -> "图标凝实中"
            else -> "即将完成"
        }
        else -> "准备中"
    }
    val speedText = if (dl is AppUpdateDownloadState.Downloading && dl.speedBytesPerSec > 0L) {
        "${formatApkSize(dl.speedBytesPerSec)}/s"
    } else if (dl is AppUpdateDownloadState.Verifying) {
        "校验签名"
    } else {
        "连接中"
    }
    val bytesText = if (dl is AppUpdateDownloadState.Downloading) {
        val cur = formatApkSize(dl.downloadedBytes).ifEmpty { "0 KB" }
        val tot = formatApkSize(dl.totalBytes)
        if (tot.isNotEmpty()) "$cur / $tot" else cur
    } else {
        ""
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$pctInt",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = colors.textPrimary,
                    lineHeight = 32.sp,
                )
                Text(
                    text = "%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = colors.textMuted,
                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = speedText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = colors.textPrimary,
                )
                if (bytesText.isNotEmpty()) {
                    Text(
                        text = bytesText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // 三源细流光进度条
        val trackColor = if (isDark) Color(0x1AF8FAFC) else Color(0x1418181B)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh),
                        ),
                    ),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = routeName, fontSize = 11.5.sp, color = colors.textMuted)
            Text(text = stageLabel, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val ghostBg = if (isDark) Color(0xFF141A29) else Color(0xFFF4F5F7)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(ghostBg)
                    .border(1.dp, hairline, RoundedCornerShape(13.dp))
                    .clickable(onClick = onBackground),
                contentAlignment = Alignment.Center,
            ) {
                Text("后台下载", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(ghostBg)
                    .border(1.dp, hairline, RoundedCornerShape(13.dp))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Text("取消", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
            }
        }
    }
}

@Composable
private fun CompactRouteSegment(
    selected: UpdateRoute,
    directAvailable: Boolean,
    githubAvailable: Boolean,
    isDark: Boolean,
    hairline: Color,
    onSelect: (UpdateRoute) -> Unit,
) {
    val colors = LocalManbanColors.current
    val containerBg = if (isDark) Color(0xFF111624) else Color(0xFFF2F3F6)
    val activeBg = if (isDark) Color(0xFF222B42) else Color.White
    val activeBorder = if (isDark) Color(0x38F8FAFC) else Color(0x260F172A)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(containerBg)
            .border(1.dp, hairline, RoundedCornerShape(15.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RouteSegmentCell(
            title = "线路 1 · 直链",
            subtitle = if (directAvailable) "首选 · 国内高速" else "暂未配置",
            active = selected == UpdateRoute.FEIJIPAN,
            activeBg = activeBg,
            activeBorder = activeBorder,
            isDark = isDark,
            onClick = { onSelect(UpdateRoute.FEIJIPAN) },
            modifier = Modifier.weight(1f),
        )
        RouteSegmentCell(
            title = "GitHub Release",
            subtitle = if (githubAvailable) "备用路线" else "备用 · 暂无附件",
            active = selected == UpdateRoute.GITHUB,
            activeBg = activeBg,
            activeBorder = activeBorder,
            isDark = isDark,
            onClick = { onSelect(UpdateRoute.GITHUB) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RouteSegmentCell(
    title: String,
    subtitle: String,
    active: Boolean,
    activeBg: Color,
    activeBorder: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(11.dp)
    Column(
        modifier = modifier
            .then(
                if (active) {
                    Modifier
                        .shadow(
                            elevation = if (isDark) 4.dp else 2.dp,
                            shape = shape,
                            ambientColor = Color.Black.copy(alpha = 0.08f),
                            spotColor = Color.Black.copy(alpha = 0.08f),
                        )
                        .clip(shape)
                        .background(activeBg)
                        .border(1.dp, activeBorder, shape)
                } else {
                    Modifier.clip(shape)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (active) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) colors.textSecondary else colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ManualDirectLinkDrawer(
    expanded: Boolean,
    linkInput: String,
    pwdInput: String,
    probeLoading: Boolean,
    probeResult: FeijipanProbeResult?,
    probeError: String?,
    isDark: Boolean,
    stageBg: Color,
    hairline: Color,
    primaryBg: Color,
    primaryFg: Color,
    onToggleExpand: () -> Unit,
    onLinkChange: (String) -> Unit,
    onPwdChange: (String) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onProbe: () -> Unit,
    onDownload: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(stageBg)
            .border(1.dp, hairline, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 13.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "手动粘贴直链下载",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textSecondary,
            )
            ManbanGlyph(
                icon = ManbanIconKey.CHEVRON_DOWN,
                tint = colors.textMuted,
                size = 13.dp,
                modifier = Modifier.rotate(if (expanded) 180f else 0f),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MinimalUpdateInputField(
                    value = linkInput,
                    onValueChange = onLinkChange,
                    placeholder = "粘贴小飞机分享链接或直链…",
                    isDark = isDark,
                    focusBorder = primaryBg,
                    hairline = hairline,
                    singleLine = false,
                    maxLines = 3,
                    trailingActionLabel = if (linkInput.isBlank()) "粘贴" else "清空",
                    onTrailingAction = {
                        if (linkInput.isBlank()) onPasteFromClipboard() else onLinkChange("")
                    },
                )

                MinimalUpdateInputField(
                    value = pwdInput,
                    onValueChange = onPwdChange,
                    placeholder = "提取码（选填，留空自动识别）",
                    isDark = isDark,
                    focusBorder = primaryBg,
                    hairline = hairline,
                    singleLine = true,
                )

                probeResult?.let { probe ->
                    val detail = buildString {
                        if (probe.fileName.isNotBlank()) append(probe.fileName)
                        val sz = formatApkSize(probe.sizeBytes)
                        if (sz.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(sz)
                        }
                        if (isEmpty()) append(probe.downloadHost)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x1610B981))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF059669)),
                        )
                        Text(
                            text = "直链可用 · $detail",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF059669),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                probeError?.let { err ->
                    Text(
                        text = err,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFDC2626),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val ghostBg = if (isDark) Color(0xFF1A2133) else Color.White
                    val canAct = linkInput.isNotBlank() && !probeLoading
                    Box(
                        modifier = Modifier
                            .weight(0.85f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(ghostBg)
                            .border(1.dp, hairline, RoundedCornerShape(11.dp))
                            .clickable(enabled = canAct, onClick = onProbe),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (probeLoading) "校验中…" else "校验",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canAct) colors.textPrimary else colors.textMuted,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (linkInput.isNotBlank()) primaryBg else primaryBg.copy(alpha = 0.35f))
                            .clickable(enabled = linkInput.isNotBlank(), onClick = onDownload),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "直链下载并安装",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryFg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalUpdateInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isDark: Boolean,
    focusBorder: Color,
    hairline: Color,
    singleLine: Boolean,
    maxLines: Int = 1,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    var focused by remember { mutableStateOf(false) }
    val fieldBg = if (isDark) Color(0xFF1A2133) else Color.White
    val borderColor = if (focused) focusBorder.copy(alpha = 0.72f) else hairline
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fieldBg)
            .border(if (focused) 1.25.dp else 1.dp, borderColor, shape)
            .padding(horizontal = 12.dp, vertical = if (singleLine) 10.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 12.5.sp,
                    color = colors.textMuted,
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else maxLines,
                textStyle = TextStyle(
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(focusBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (trailingActionLabel != null && onTrailingAction != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isDark) Color(0x1CF8FAFC) else Color(0x0D0F172A))
                    .clickable(onClick = onTrailingAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = trailingActionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun MiniPillToggle(
    checked: Boolean,
    activeBg: Color,
    activeThumb: Color,
) {
    val trackColor = if (checked) activeBg else Color(0x5C94A3B8)
    val thumbColor = if (checked) activeThumb else Color.White
    Box(
        modifier = Modifier
            .width(30.dp)
            .height(17.dp)
            .clip(CircleShape)
            .background(trackColor)
            .padding(2.5.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

private fun formatApkSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}
