package com.manbansanhe.app.ui.screen.mine

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.R
import com.manbansanhe.app.data.config.RouteOptimizationSummary
import com.manbansanhe.app.data.network.SmartDnsPrefs
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.Disguise
import kotlinx.coroutines.launch
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.GridPrefs
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.LockChange
import com.manbansanhe.app.contract.LockMethod
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.contract.ProxyPolicy
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceAccount
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.data.prefs.DownloadPolicyStore
import com.manbansanhe.app.data.prefs.MotionPrefsStore
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.buildReadingInsightsSummary
import com.manbansanhe.app.data.prefs.formatDurationZh
import com.manbansanhe.app.data.update.AppUpdateDownloadState
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.components.TopSearchPillBar
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.RowIconBadge
import com.manbansanhe.app.ui.designsystem.icons.WoodfishEmblem
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.motion.labelZh
import com.manbansanhe.app.ui.designsystem.motion.normalizeReaderLoadStyle
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteId
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.GlassTier
import com.manbansanhe.app.ui.designsystem.theme.IconVisualStyle
import com.manbansanhe.app.ui.designsystem.theme.SearchEntryPlacement
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.manbansanhe.app.ui.designsystem.theme.accentColor
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.contrastOnColor
import com.manbansanhe.app.ui.designsystem.theme.controlAccent
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import com.manbansanhe.app.ui.designsystem.theme.stageNameZh
import com.manbansanhe.app.ui.screen.lock.PatternLockPad
import com.manbansanhe.app.ui.screen.lock.PinKeypadInput
import java.util.Locale

private val OvalPetalShape = GenericShape { size, _ ->
    addOval(Rect(0f, 0f, size.width, size.height))
}

private fun Grid.labelZh(): String = when (this) {
    Grid.EXPLORE -> "首页探索"
    Grid.FAVORITES -> "收藏夹"
    Grid.DOWNLOADED -> "已下载"
    Grid.HISTORY -> "历史观看"
    Grid.SEARCH -> "搜索结果"
}

private fun Icons.labelZh(): String = when (this) {
    Icons.FROST -> "磨砂浮雕"
    Icons.TRI_COLOR -> "三原色"
    Icons.BASALT -> "深岩灰"
}

/* ============================================================================
   1. MINE HOME SCREEN (1:1 Match to 07_mine_home.png — Account Petals Stage Card!)
   ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineHomeScreen(
    state: MineState,
    gridState: LazyGridState,
    reselectToken: Long,
    onIntent: (MineIntent) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPalette: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReadingStats: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(ctx) { (ctx.applicationContext as ManbanApp).graph }
    val authRecords by graph.authVault.records.collectAsState()
    val realModes by graph.configStore.realSourceEnabled.collectAsState()
    val excludeRules by graph.catalog.observe().collectAsState(initial = emptyList())
    val settings = state.settings
    val iconStyle = settings?.portable?.icons ?: Icons.FROST
    val isEx = settings?.realm == Realm.EX
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    var bloomed by rememberSaveable { mutableStateOf(true) }
    var activeAccountSource by remember { mutableStateOf<Source?>(null) }
    var ehWebLoginOpen by remember { mutableStateOf(false) }
    var quickNetworkSheetOpen by remember { mutableStateOf(false) }
    var routeProbeSheetOpen by remember { mutableStateOf(false) }
    var probeLoading by remember { mutableStateOf(false) }
    var probeResults by remember { mutableStateOf<List<com.manbansanhe.app.data.config.RouteProbeResult>>(emptyList()) }
    var probeSummary by remember { mutableStateOf<RouteOptimizationSummary?>(null) }
    var lastReselect by rememberSaveable { mutableLongStateOf(reselectToken) }
    val ehDictState by graph.ehTagTranslator.state.collectAsState()
    val ehLimits by graph.sourceExtras.ehLimits.collectAsState()
    val checkInSummary by graph.checkInStore.summary.collectAsState()
    val readingStatsSnapshot by ReadingStatsStore.snapshot.collectAsState()
    val readingInsights = remember(readingStatsSnapshot) { buildReadingInsightsSummary(readingStatsSnapshot) }
    val appUpdateState by graph.appUpdater.uiState.collectAsState()

    LaunchedEffect(reselectToken) {
        if (reselectToken != lastReselect) {
            lastReselect = reselectToken
            gridState.animateScrollToItem(0)
        }
    }

    val accounts = remember(state.accounts, authRecords, realModes, isEx) {
        fun buildAccount(src: Source, defaultRoute: String): SourceAccount {
            val isReal = realModes[src] ?: true
            val base = state.accounts[src] ?: SourceAccount(src, false, "游客模式", defaultRoute)
            if (!isReal) return base.copy(routeLabel = "${base.routeLabel} · 演示")
            val key = ChannelKey(src, if (src == Source.EH && isEx) Realm.EX else Realm.STANDARD)
            val rec = authRecords[key]
            val routeText = if (src == Source.EH) (if (isEx) "里站" else "表站") else base.routeLabel
            return SourceAccount(
                source = src,
                loggedIn = rec?.isLoggedIn == true,
                username = rec?.username?.takeIf { it.isNotBlank() } ?: if (rec?.isLoggedIn == true) "已登录" else "游客模式",
                routeLabel = routeText,
            )
        }
        mapOf(
            Source.JM to buildAccount(Source.JM, "分流 1"),
            Source.PICA to buildAccount(Source.PICA, "分流 1"),
            Source.EH to buildAccount(Source.EH, if (isEx) "里站" else "表站"),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding(),
    ) {
        // 极简页眉：去除与底部 3+1 Dock 重复的顶部搜索栏，仅保留标题与日/夜快捷切换
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.PageHorizontal, vertical = ManbanSpace.Xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "我的",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.cardSolid)
                    .border(1.dp, colors.cardBorder, CircleShape)
                    .clickable {
                        val next = if (colors.isDark) Theme.LIGHT else Theme.DARK
                        onIntent(MineIntent.QuickTheme(next))
                    },
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(
                    icon = if (colors.isDark) ManbanIconKey.SUN else ManbanIconKey.MOON,
                    tint = colors.textPrimary,
                    size = 16.dp,
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            state = gridState,
            contentPadding = PaddingValues(
                start = ManbanSpace.PageHorizontal,
                end = ManbanSpace.PageHorizontal,
                top = ManbanSpace.Xxs,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Signature 3-Petal Account Stage Card (无白边玻璃质感花瓣 · 含启用/停用双态视觉)
            item(key = "account_stage") {
                val includedMap = remember(settings) {
                    Source.entries.associateWith { src ->
                        settings?.sources?.get(src)?.included ?: (src == Source.JM)
                    }
                }
                AccountStageCard(
                    bloomed = bloomed,
                    accounts = accounts,
                    includedMap = includedMap,
                    isEx = isEx,
                    onToggleBloom = { bloomed = !bloomed },
                    onTapSource = { activeAccountSource = it },
                )
            }

            // 严格还原 v9 单组「常用控制」4 项：线路与代理 / 标签排除 / 调色板 / 设置（极简无多余胶囊）
            item(key = "mine_quick_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text(
                        text = "常用控制",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = ManbanSpace.Xxs),
                    )
                    MineCardContainer {
                        val signPart = when {
                            checkInSummary.jmCheckedToday && checkInSummary.picaCheckedToday -> "今日全签"
                            checkInSummary.jmCheckedToday || checkInSummary.picaCheckedToday -> "已签1源"
                            else -> "待签"
                        }
                        val timePart = when {
                            readingInsights.todayMinutes > 0 -> "今日${readingInsights.todayMinutes}分"
                            readingInsights.totalSeconds >= 60L -> formatDurationZh(readingInsights.totalSeconds)
                            checkInSummary.currentStreak > 0 -> "连签${checkInSummary.currentStreak}天"
                            else -> ""
                        }
                        val traceTail = listOf(signPart, timePart).filter { it.isNotEmpty() }.joinToString(" · ")
                        ProtoRowItem(
                            icon = ManbanIconKey.STAR_FILLED,
                            iconStyle = iconStyle,
                            title = "漫迹",
                            subtitle = "",
                            tail = traceTail,
                            onClick = onOpenReadingStats,
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.SOURCES,
                            iconStyle = iconStyle,
                            title = "线路与代理",
                            subtitle = "",
                            tail = if (probeResults.isNotEmpty()) "${probeResults.count { it.reachable }}/${probeResults.size} 在线" else "测速 · 3源",
                            onClick = { quickNetworkSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.TAGS,
                            iconStyle = iconStyle,
                            title = "标签排除",
                            subtitle = "",
                            tail = if (excludeRules.isEmpty()) "管理" else "${excludeRules.size} 项",
                            onClick = onOpenTags,
                        )
                        RowHairline()
                        val paletteTail = if (colors.isDark && brandPrefs.autoNightPalette) {
                            "夜璃"
                        } else {
                            brandPrefs.paletteId.label
                        }
                        ProtoRowItem(
                            icon = ManbanIconKey.THEME,
                            iconStyle = iconStyle,
                            title = "调色板",
                            subtitle = "",
                            tail = paletteTail,
                            brandDots = listOf(BrandColors.Jm, BrandColors.Pica, Source.EH.brandColor(isEx)),
                            onClick = onOpenPalette,
                        )
                        RowHairline()
                        val updateInfo = appUpdateState.updateInfo
                        val updateHasNew = updateInfo?.hasUpdate == true
                        val updateTail = when (val dl = appUpdateState.downloadState) {
                            is AppUpdateDownloadState.Downloading -> {
                                if (dl.totalBytes > 0L) {
                                    "下载中 ${((dl.downloadedBytes * 100L) / dl.totalBytes).coerceIn(0L, 100L)}%"
                                } else {
                                    "下载中"
                                }
                            }
                            is AppUpdateDownloadState.Preparing -> "准备下载..."
                            is AppUpdateDownloadState.Verifying -> "校验中..."
                            is AppUpdateDownloadState.ReadyToInstall -> "待安装"
                            else -> when {
                                appUpdateState.checking -> "检查中..."
                                updateHasNew -> "发现 v${updateInfo?.latestVersionName.orEmpty()}"
                                else -> "v${appUpdateState.currentVersionName}"
                            }
                        }
                        ProtoRowItem(
                            icon = ManbanIconKey.REFRESH,
                            iconStyle = iconStyle,
                            title = "检查更新",
                            subtitle = "",
                            tail = updateTail,
                            highlightDot = updateHasNew || appUpdateState.downloadState is AppUpdateDownloadState.ReadyToInstall,
                            tailHighlight = updateHasNew || appUpdateState.downloadState is AppUpdateDownloadState.ReadyToInstall,
                            onClick = { AppUpdateSheetBus.open() },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.SETTINGS,
                            iconStyle = iconStyle,
                            title = "设置",
                            subtitle = "",
                            tail = "",
                            onClick = onOpenSettings,
                        )
                    }
                }
            }
        }
    }

    if (quickNetworkSheetOpen && settings != null) {
        SourceNetworkTabbedSheet(
            settings = settings,
            onDismiss = { quickNetworkSheetOpen = false },
            onOpenRouteProbe = {
                quickNetworkSheetOpen = false
                routeProbeSheetOpen = true
            },
            onSaveSource = { src, nextPrefs, nextRealm ->
                onIntent(MineIntent.Network(src, nextPrefs))
                if (src == Source.EH && nextRealm != settings.realm) {
                    onIntent(MineIntent.EhRealm(nextRealm))
                }
            },
        )
    }

    if (routeProbeSheetOpen && settings != null) {
        RouteProbeModalSheet(
            settings = settings,
            graph = graph,
            probeLoading = probeLoading,
            probeResults = probeResults,
            probeSummary = probeSummary,
            onProbeLoadingChange = { probeLoading = it },
            onProbeResultChange = { summary, results ->
                probeSummary = summary
                probeResults = results
            },
            onDismiss = { routeProbeSheetOpen = false },
        )
    }

    // Account quick sheet when tapping one of the 3 liquid-glass petals (大厂级源中控与登录抽屉)
    activeAccountSource?.let { src ->
        val acc = accounts[src]!!
        val isRealSrc = realModes[src] ?: true
        val srcBrandColor = src.brandColor(isEx)
        val ctrlAccent = src.controlAccent(colors, isEx)
        val ctrlOnAccent = ctrlAccent.contrastOnColor()
        val curSourcePrefs = settings?.sources?.get(src)
        val isIncluded = curSourcePrefs?.included ?: (src == Source.JM)
        val enabledCount = remember(settings) {
            Source.entries.count { s -> settings?.sources?.get(s)?.included ?: (s == Source.JM) }
        }
        val needsLoginToEnable = isRealSrc && (src == Source.PICA || (src == Source.EH && isEx))
        val canToggleInclude = !needsLoginToEnable || acc.loggedIn

        var usernameInput by remember(src) { mutableStateOf("") }
        var passwordInput by remember(src) { mutableStateOf("") }
        var passwordVisible by remember(src) { mutableStateOf(false) }
        var cookieInput by remember(src) { mutableStateOf("") }
        var showManualCookie by remember(src) { mutableStateOf(false) }
        var authBusy by remember(src) { mutableStateOf(false) }
        var toolBusy by remember(src) { mutableStateOf(false) }
        var authFeedback by remember(src) { mutableStateOf<String?>(null) }
        var authFeedbackSuccess by remember(src) { mutableStateOf(false) }
        val focusManager = LocalFocusManager.current

        val toggleSourceIncluded: (Boolean) -> Unit = { next ->
            if (!canToggleInclude) {
                GlobalFeedbackBus.toast(
                    message = "请先登录 ${src.fullNameZh(isEx)}，登录后将自动启用",
                    tone = FeedbackTone.INFO,
                    durationMs = 2800L,
                )
            } else if (!next && enabledCount <= 1 && isIncluded) {
                GlobalFeedbackBus.toast(
                    message = "至少保留 1 个启用源，才能正常浏览与搜索",
                    tone = FeedbackTone.WARNING,
                    durationMs = 2800L,
                )
            } else if (curSourcePrefs != null && next != isIncluded) {
                onIntent(MineIntent.Network(src, curSourcePrefs.copy(included = next)))
                GlobalFeedbackBus.toast(
                    message = if (next) {
                        "已启用 ${src.shortNameZh()} 参与探索与搜索聚合"
                    } else {
                        "已停用 ${src.shortNameZh()}，不再参与搜索与全部推荐"
                    },
                    tone = if (next) FeedbackTone.SUCCESS else FeedbackTone.INFO,
                    durationMs = 2600L,
                )
            }
        }

        val submitCredentialsLogin: () -> Unit = submitLogin@{
            if (authBusy) return@submitLogin
            if (!isRealSrc) {
                onIntent(MineIntent.ToggleAccount(src, !acc.loggedIn, acc.routeLabel.substringBefore(" ·")))
                activeAccountSource = null
                return@submitLogin
            }
            if (usernameInput.isBlank() || passwordInput.isBlank()) {
                authFeedbackSuccess = false
                authFeedback = "请输入账号与密码"
                return@submitLogin
            }
            focusManager.clearFocus()
            authBusy = true
            authFeedback = null
            scope.launch {
                val res = when (src) {
                    Source.JM -> graph.realJmSource.login(usernameInput.trim(), passwordInput)
                    Source.PICA -> graph.realPicaSource.login(usernameInput.trim(), passwordInput)
                    Source.EH -> Result.failure(IllegalStateException())
                }
                authBusy = false
                res.onSuccess {
                    onIntent(MineIntent.ToggleAccount(src, true, acc.routeLabel))
                    activeAccountSource = null
                    val probe = graph.autoEnableSourceAfterLogin(src)
                    if (probe.reachable) {
                        GlobalFeedbackBus.toast(
                            message = "${src.fullNameZh(isEx)} 登录成功并已自动启用（${probe.latencyMs}ms）",
                            tone = FeedbackTone.SUCCESS,
                            durationMs = 3200L,
                        )
                    } else {
                        GlobalFeedbackBus.toast(
                            message = "${src.fullNameZh(isEx)} 已自动启用，当前网络环境波动，建议检查线路",
                            tone = FeedbackTone.WARNING,
                            durationMs = 4500L,
                            actionLabel = "去测速",
                            onAction = { routeProbeSheetOpen = true },
                        )
                    }
                }.onFailure { err ->
                    authFeedbackSuccess = false
                    authFeedback = err.message ?: "登录失败，请检查代理与账号"
                }
            }
        }

        ManbanBottomSheet(
            onDismissRequest = { activeAccountSource = null },
            maxHeightFraction = 0.90f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // ① 品牌柔光头图卡（Brand Hero Header）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    srcBrandColor.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
                                    colors.cardSolid,
                                ),
                            ),
                        )
                        .border(1.dp, srcBrandColor.copy(alpha = if (colors.isDark) 0.30f else 0.20f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            srcBrandColor.copy(alpha = 0.92f),
                                            srcBrandColor.copy(alpha = 0.68f),
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when (src) {
                                    Source.JM -> "JM"
                                    Source.PICA -> "咔"
                                    Source.EH -> if (isEx) "Ex" else "E"
                                },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = src.fullNameZh(isEx),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.textPrimary,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isIncluded) ctrlAccent.copy(alpha = if (colors.isDark) 0.24f else 0.13f)
                                            else colors.inputBg,
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (isIncluded) "已启用" else "未启用",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isIncluded) ctrlAccent else colors.textMuted,
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    acc.loggedIn -> "${acc.username} · ${acc.routeLabel}"
                                    !needsLoginToEnable -> "游客模式可直接浏览 · ${acc.routeLabel}"
                                    else -> "未登录 · 登录后解锁完整内容与聚合"
                                },
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.cardSolid.copy(alpha = 0.85f))
                                .border(0.75.dp, colors.cardBorder, CircleShape)
                                .clickable {
                                    activeAccountSource = null
                                    routeProbeSheetOpen = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "线路测速",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                // ② 聚合启用开关卡（Master Enable Card — 一键启停是否参与探索/搜索）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(18.dp))
                        .clickable { toggleSourceIncluded(!isIncluded) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "参与探索与搜索聚合",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canToggleInclude) colors.textPrimary else colors.textMuted,
                        )
                        Text(
                            text = when {
                                !canToggleInclude -> "登录后开启"
                                isIncluded -> "已参与探索与搜索"
                                else -> "已暂停"
                            },
                            fontSize = 11.sp,
                            color = colors.textMuted,
                            lineHeight = 15.sp,
                        )
                    }
                    Box(modifier = Modifier.alpha(if (canToggleInclude) 1f else 0.45f)) {
                        ProtoSwitch(
                            checked = isIncluded && canToggleInclude,
                            onCheckedChange = { toggleSourceIncluded(it) },
                        )
                    }
                }

                // ③ E站专属生态增强区：中文标签动态词库 + Image Limits 配额查询
                if (src == Source.EH && isRealSrc) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("E站中文标签词库", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text(
                                    text = when {
                                        ehDictState.syncing -> "正在从开源社区拉取词库…"
                                        ehDictState.entryCount > 0 -> "已缓存 ${ehDictState.entryCount} 条译名（支持中文搜标签）"
                                        else -> "未下载词库（按需下载，不占安装包体积）"
                                    },
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                )
                            }
                            ProtoSwitch(
                                checked = ehDictState.enabled,
                                onCheckedChange = { graph.ehTagTranslator.setEnabled(it) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(ctrlAccent.copy(alpha = if (colors.isDark) 0.20f else 0.12f))
                                    .clickable(enabled = !ehDictState.syncing) {
                                        scope.launch {
                                            val r = graph.ehTagTranslator.syncFromRemote()
                                            r.onSuccess { count ->
                                                GlobalFeedbackBus.alert(
                                                    title = "词库已更新",
                                                    message = "E站中文标签词库已同步完成（共 $count 条）。",
                                                    tone = FeedbackTone.SUCCESS,
                                                )
                                            }.onFailure { err ->
                                                GlobalFeedbackBus.alert(
                                                    title = "词库更新失败",
                                                    message = err.message ?: "词库下载失败，请检查网络或代理后重试。",
                                                    tone = FeedbackTone.DANGER,
                                                )
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (ehDictState.syncing) "下载中…" else if (ehDictState.entryCount > 0) "更新词库" else "下载中文词库",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ctrlAccent,
                                )
                            }
                            if (ehDictState.entryCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.inputBg)
                                        .clickable {
                                            GlobalFeedbackBus.confirm(
                                                title = "清空 E 站中文词库？",
                                                message = "清空后标签将恢复为英文原名，后续随时可以重新下载恢复。",
                                                confirmLabel = "确认清空",
                                                dangerous = true,
                                                onConfirm = {
                                                    graph.ehTagTranslator.clearCache()
                                                    GlobalFeedbackBus.alert(
                                                        title = "已清空词库",
                                                        message = "本地 E 站中文标签词库已清理完成。",
                                                        tone = FeedbackTone.SUCCESS,
                                                    )
                                                },
                                            )
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("清空", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                                }
                            }
                        }

                        if (acc.loggedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ehLimits?.let { "图片配额：${it.used} / ${it.limit}" } ?: "图片配额：点击查询",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                )
                                Text(
                                    text = if (toolBusy) "查询中…" else "刷新配额",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ctrlAccent,
                                    modifier = Modifier.clickable(enabled = !toolBusy) {
                                        toolBusy = true
                                        scope.launch {
                                            val r = graph.sourceExtras.fetchEhImageLimits()
                                            toolBusy = false
                                            r.onSuccess { lim ->
                                                authFeedbackSuccess = true
                                                authFeedback = "当前图片配额 ${lim.used} / ${lim.limit}"
                                            }.onFailure { err ->
                                                authFeedbackSuccess = false
                                                authFeedback = err.message ?: "查询配额失败"
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                // ④ 未登录态：大厂级软底无边框表单（iOS / 微信风）
                if (isRealSrc && !acc.loggedIn) {
                    if (src == Source.EH) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ManbanBeamButton(
                                text = "网页一键登录",
                                subtitle = "内置浏览器自动提取安全凭据",
                                onClick = { ehWebLoginOpen = true },
                                accentColor = ctrlAccent,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.cardSolid)
                                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                                    .clickable { showManualCookie = !showManualCookie }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "高级：手动粘贴 Cookie",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                )
                                Text(
                                    text = if (showManualCookie) "收起 ▴" else "展开 ▾",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textMuted,
                                )
                            }
                            AnimatedVisibility(visible = showManualCookie) {
                                SoftAuthInputField(
                                    value = cookieInput,
                                    onValueChange = { cookieInput = it; authFeedback = null },
                                    placeholder = "粘贴含 ipb_member_id 与 ipb_pass_hash 的 Cookie",
                                    accentColor = ctrlAccent,
                                    singleLine = false,
                                    minLines = 3,
                                    maxLines = 5,
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SoftAuthInputField(
                                value = usernameInput,
                                onValueChange = { usernameInput = it; authFeedback = null },
                                placeholder = if (src == Source.PICA) "输入哔咔账号或邮箱" else "输入 JM 账号",
                                accentColor = ctrlAccent,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                ),
                                trailing = if (usernameInput.isNotEmpty()) {
                                    {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(colors.cardSolid)
                                                .clickable { usernameInput = ""; authFeedback = null },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            ManbanGlyph(ManbanIconKey.CLOSE, colors.textMuted, size = 11.dp)
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                            SoftAuthInputField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it; authFeedback = null },
                                placeholder = "输入登录密码",
                                accentColor = ctrlAccent,
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitCredentialsLogin() }),
                                trailing = {
                                    Text(
                                        text = if (passwordVisible) "隐藏" else "显示",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (passwordVisible) ctrlAccent else colors.textMuted,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { passwordVisible = !passwordVisible }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                authFeedback?.let { tip ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                (if (authFeedbackSuccess) BrandColors.Success else BrandColors.Danger).copy(alpha = 0.12f),
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tip,
                            fontSize = 12.sp,
                            color = if (authFeedbackSuccess) BrandColors.Success else BrandColors.Danger,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                val showPrimaryAuthBtn = !(isRealSrc && !acc.loggedIn && src == Source.EH && !showManualCookie)
                if (showPrimaryAuthBtn) {
                    val canSubmit = when {
                        authBusy -> false
                        acc.loggedIn || !isRealSrc -> true
                        src == Source.EH -> cookieInput.isNotBlank()
                        else -> usernameInput.isNotBlank() && passwordInput.isNotBlank()
                    }
                    if (acc.loggedIn && isRealSrc) {
                        // 已登录态：柔和危险描边退出按钮（大厂账户中心规范，避免误触）
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(BrandColors.Danger.copy(alpha = if (colors.isDark) 0.14f else 0.08f))
                                .border(1.dp, BrandColors.Danger.copy(alpha = 0.28f), CircleShape)
                                .clickable(enabled = !authBusy) {
                                    val key = ChannelKey(src, if (src == Source.EH && isEx) Realm.EX else Realm.STANDARD)
                                    GlobalFeedbackBus.confirm(
                                        title = "退出 ${src.fullNameZh(isEx)}？",
                                        message = "退出后将清除本机加密保存的登录凭据与会话 Cookie，书架离线作品不受影响。",
                                        confirmLabel = "确认退出",
                                        dangerous = true,
                                        onConfirm = {
                                            graph.authVault.clear(key)
                                            if (src == Source.EH) {
                                                graph.authVault.clear(ChannelKey(Source.EH, Realm.STANDARD))
                                                graph.authVault.clear(ChannelKey(Source.EH, Realm.EX))
                                            }
                                            scope.launch {
                                                graph.networks.clear(key)
                                                graph.disableSourceAfterLogout(src)
                                            }
                                            onIntent(MineIntent.ToggleAccount(src, false, acc.routeLabel))
                                            activeAccountSource = null
                                            GlobalFeedbackBus.alert(
                                                title = "已退出登录",
                                                message = if (src == Source.PICA || src == Source.EH) {
                                                    "${src.fullNameZh(isEx)} 的本地凭据已清除，并已自动从首页聚合中关闭。"
                                                } else {
                                                    "${src.fullNameZh(isEx)} 的本地凭据已清除。"
                                                },
                                                tone = FeedbackTone.INFO,
                                            )
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "退出登录并清除凭据",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.Danger,
                            )
                        }
                    } else {
                        ManbanBeamButton(
                            text = when {
                                authBusy -> "正在安全登录…"
                                !isRealSrc -> "演示登录"
                                src == Source.EH -> "保存 Cookie 并登录"
                                else -> "安全登录"
                            },
                            enabled = canSubmit,
                            accentColor = ctrlAccent,
                            height = 48.dp,
                            onClick = {
                                if (!isRealSrc) {
                                    onIntent(MineIntent.ToggleAccount(src, !acc.loggedIn, acc.routeLabel.substringBefore(" ·")))
                                    activeAccountSource = null
                                } else if (src == Source.EH) {
                                    val ok = graph.authVault.saveManualEhCookies(cookieInput)
                                    if (ok) {
                                        onIntent(MineIntent.ToggleAccount(src, true, acc.routeLabel))
                                        activeAccountSource = null
                                        scope.launch {
                                            val probe = graph.autoEnableSourceAfterLogin(Source.EH)
                                            if (probe.reachable) {
                                                GlobalFeedbackBus.toast(
                                                    message = "${src.fullNameZh(isEx)} 已自动启用 · 网络畅通（${probe.latencyMs}ms）",
                                                    tone = FeedbackTone.SUCCESS,
                                                    durationMs = 3200L,
                                                )
                                            } else {
                                                GlobalFeedbackBus.toast(
                                                    message = "${src.fullNameZh(isEx)} 已自动启用，但当前网络直连受限，请开启代理或检查线路",
                                                    tone = FeedbackTone.WARNING,
                                                    durationMs = 4800L,
                                                    actionLabel = "去测速",
                                                    onAction = { routeProbeSheetOpen = true },
                                                )
                                            }
                                        }
                                    } else {
                                        authFeedbackSuccess = false
                                        authFeedback = "未识别到 ipb_member_id 与 ipb_pass_hash，请核对 Cookie 格式"
                                    }
                                } else {
                                    submitCredentialsLogin()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    if (ehWebLoginOpen) {
        EhWebLoginDialog(
            onCookiesCaptured = { raw ->
                ehWebLoginOpen = false
                val ok = graph.authVault.saveManualEhCookies(raw)
                if (ok) {
                    onIntent(MineIntent.ToggleAccount(Source.EH, true, if (isEx) "里站" else "表站"))
                    activeAccountSource = null
                    scope.launch {
                        val probe = graph.autoEnableSourceAfterLogin(Source.EH)
                        if (probe.reachable) {
                            GlobalFeedbackBus.toast(
                                message = "${Source.EH.fullNameZh(isEx)} 登录成功并已自动启用（${probe.latencyMs}ms）",
                                tone = FeedbackTone.SUCCESS,
                                durationMs = 3200L,
                            )
                        } else {
                            GlobalFeedbackBus.toast(
                                message = "${Source.EH.fullNameZh(isEx)} 已自动启用，但当前网络直连受限，请开启代理或检查线路",
                                tone = FeedbackTone.WARNING,
                                durationMs = 4800L,
                                actionLabel = "去测速",
                                onAction = { routeProbeSheetOpen = true },
                            )
                        }
                    }
                }
            },
            onDismiss = { ehWebLoginOpen = false },
        )
    }
}

/* ============================================================================
   ACCOUNT PETALS STAGE CARD — 1:1 PORT OF proto.css:2093-2375 & 07_mine_home.png
   ============================================================================ */

@Composable
private fun SoftAuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.inputBg)
            .border(
                width = if (focused) 1.35.dp else 0.75.dp,
                color = if (focused) accentColor.copy(alpha = 0.75f) else colors.cardBorder,
                shape = shape,
            )
            .padding(horizontal = 14.dp, vertical = if (singleLine) 13.dp else 11.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.5.sp,
                    color = colors.textMuted,
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    fontFamily = HarmonyOsSansFontFamily,
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun AccountStageCard(
    bloomed: Boolean,
    accounts: Map<Source, SourceAccount>,
    includedMap: Map<Source, Boolean>,
    isEx: Boolean,
    onToggleBloom: () -> Unit,
    onTapSource: (Source) -> Unit,
) {
    val colors = LocalManbanColors.current
    val density = LocalDensity.current

    val cardHeight by animateDpAsState(
        targetValue = if (bloomed) 192.dp else 72.dp,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "stageHeight",
    )
    val cardRadius by animateDpAsState(
        targetValue = if (bloomed) 24.dp else 22.dp,
        animationSpec = tween(300),
        label = "stageRadius",
    )
    val arcSize by animateDpAsState(
        targetValue = if (bloomed) 84.dp else 72.dp,
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "arcSize",
    )
    val bloomProgress by animateFloatAsState(
        targetValue = if (bloomed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bloomProg",
    )

    val jmAcc = accounts[Source.JM]!!
    val picaAcc = accounts[Source.PICA]!!
    val ehAcc = accounts[Source.EH]!!
    val jmEnabled = includedMap[Source.JM] ?: true
    val picaEnabled = includedMap[Source.PICA] ?: false
    val ehEnabled = includedMap[Source.EH] ?: false
    val enabledCount = listOf(jmEnabled, picaEnabled, ehEnabled).count { it }

    val cardShape = RoundedCornerShape(cardRadius)
    val cardBgBrush = if (colors.isDark) {
        Brush.linearGradient(listOf(Color(0xDC1E2638), Color(0xBD121826)))
    } else {
        Brush.linearGradient(listOf(Color(0xEBFFFFFF), Color(0xBDFFFFFF)))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .shadow(
                elevation = if (colors.isDark) 10.dp else 8.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
            )
            .clip(cardShape)
            .background(cardBgBrush)
            .border(1.dp, colors.cardBorder, cardShape)
            .clickable(
                enabled = !bloomed,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleBloom,
            ),
    ) {
        val stageW = maxWidth

        // 3-point soft ambient radial wash matching .stage-ambient (动态跟随 4 套品牌三原色预设)
        val jmCol = BrandColors.Jm
        val picaCol = BrandColors.Pica
        val ehCol = Source.EH.brandColor(isEx)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(jmCol.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.20f),
                    radius = size.width * 0.48f,
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.84f, size.height * 0.20f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(picaCol.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(size.width * 0.72f, size.height * 0.62f),
                    radius = size.width * 0.48f,
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.72f, size.height * 0.62f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ehCol.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.46f, size.height * 0.90f),
                    radius = size.width * 0.46f,
                ),
                radius = size.width * 0.46f,
                center = Offset(size.width * 0.46f, size.height * 0.90f),
            )
        }

        // Compact 72dp Collapsed Summary Strip (3 Live Mini Status Pills + Chevron)
        if (bloomProgress < 0.9f) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 82.dp, end = 12.dp)
                    .alpha((1f - bloomProgress * 1.4f).coerceIn(0f, 1f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Spacer(modifier = Modifier.weight(1f))
                MiniAccountChip("JM", BrandColors.Jm, enabled = jmEnabled, loggedIn = jmAcc.loggedIn)
                MiniAccountChip("哔咔", BrandColors.Pica, enabled = picaEnabled, loggedIn = picaAcc.loggedIn)
                MiniAccountChip(if (isEx) "Ex站" else "E站", Source.EH.brandColor(isEx), enabled = ehEnabled, loggedIn = ehAcc.loggedIn)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CHEVRON_DOWN, colors.textSecondary, size = 13.dp)
                }
            }
        }

        // 3 片无白边液态玻璃椭圆花瓣：已启用呈现琉璃光泽，已停用呈现柔雾去饱和态（不展示用户名，去掉写死的分流1）
        if (bloomProgress > 0.02f) {
            val scaleFactor = (stageW.value / 362f).coerceIn(0.86f, 1.15f)
            fun petalSub(acc: SourceAccount, enabled: Boolean, suffix: String? = null): String {
                val base = when {
                    acc.loggedIn && enabled -> "已登录"
                    acc.loggedIn && !enabled -> "未启用"
                    !acc.loggedIn && enabled -> "未登录"
                    else -> "未登录  ·  未启用"
                }
                return if (!suffix.isNullOrBlank() && (acc.loggedIn || enabled)) "$base  ·  $suffix" else base
            }
            val petals = listOf(
                GlassPetalSpec(
                    source = Source.JM,
                    title = "JM天堂",
                    sub = petalSub(jmAcc, jmEnabled),
                    online = jmAcc.loggedIn,
                    enabled = jmEnabled,
                    color = jmCol,
                    widthDp = 240f * scaleFactor,
                    heightDp = 56f,
                    offsetXDp = 62f * scaleFactor,
                    offsetYDp = 8f,
                    angleDeg = 1.5f,
                    rightInsetDp = 22f,
                ),
                GlassPetalSpec(
                    source = Source.PICA,
                    title = "哔咔漫画",
                    sub = petalSub(picaAcc, picaEnabled),
                    online = picaAcc.loggedIn,
                    enabled = picaEnabled,
                    color = picaCol,
                    widthDp = 226f * scaleFactor,
                    heightDp = 56f,
                    offsetXDp = 50f * scaleFactor,
                    offsetYDp = 34f,
                    angleDeg = 18.5f,
                    rightInsetDp = 24f,
                ),
                GlassPetalSpec(
                    source = Source.EH,
                    title = if (isEx) "ExHentai" else "E站",
                    sub = petalSub(ehAcc, ehEnabled, suffix = if (isEx) "里站" else "表站"),
                    online = ehAcc.loggedIn,
                    enabled = ehEnabled,
                    color = ehCol,
                    widthDp = 198f * scaleFactor,
                    heightDp = 54f,
                    offsetXDp = 38f * scaleFactor,
                    offsetYDp = 54f,
                    angleDeg = 33.5f,
                    rightInsetDp = 26f,
                ),
            )
            petals.forEach { spec ->
                GlassPetalBody(spec = spec, progress = bloomProgress) { onTapSource(spec.source) }
            }
            petals.forEachIndexed { idx, spec ->
                GlassPetalLabel(spec = spec, progress = bloomProgress, index = idx) { onTapSource(spec.source) }
            }
        }

        // Top-Left Quarter-Circle Frosted Arc Trigger + 3 Brand Status Arcs
        val arcShape = RoundedCornerShape(bottomEndPercent = 100)
        val arcBg = if (colors.isDark) {
            Brush.linearGradient(listOf(Color(0xEB2E3852), Color(0xB31A2132)))
        } else {
            Brush.linearGradient(listOf(Color(0xF0FFFFFF), Color(0x8FFFFFFF)))
        }
        Box(
            modifier = Modifier
                .size(arcSize)
                .shadow(
                    elevation = 8.dp,
                    shape = arcShape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                )
                .clip(arcShape)
                .background(arcBg)
                .clickable(onClick = onToggleBloom),
        ) {
            // 3 curved colored arc segments hugging the quarter-circle edge
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = with(density) { 2.5.dp.toPx() }
                val r = size.width - pad
                val ovalTopLeft = Offset(-r, -r)
                val ovalSize = Size(r * 2f, r * 2f)
                val sw = with(density) { 3.5.dp.toPx() }
                // Top-right arc: JM orange (2°..27°)
                drawArc(
                    color = BrandColors.Jm.copy(alpha = if (jmEnabled) 1f else 0.20f),
                    startAngle = 2f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Mid arc: Pica pink (32°..57°)
                drawArc(
                    color = BrandColors.Pica.copy(alpha = if (picaEnabled) 1f else 0.20f),
                    startAngle = 32f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Bottom-left arc: EH emerald (62°..88°)
                drawArc(
                    color = Source.EH.brandColor(isEx).copy(alpha = if (ehEnabled) 1f else 0.20f),
                    startAngle = 62f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }

            Column(
                modifier = Modifier.padding(start = 11.dp, top = if (bloomed) 11.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                if (bloomed) {
                    Text("×", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, lineHeight = 11.sp)
                    Text("收起", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 13.sp)
                } else {
                    Text("展开", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 13.sp)
                }
                Text(
                    text = "$enabledCount/3 启用",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    lineHeight = 11.sp,
                )
            }
        }
    }
}

private data class GlassPetalSpec(
    val source: Source,
    val title: String,
    val sub: String,
    val online: Boolean,
    val enabled: Boolean,
    val color: Color,
    val widthDp: Float,
    val heightDp: Float,
    val offsetXDp: Float,
    val offsetYDp: Float,
    val angleDeg: Float,
    val rightInsetDp: Float,
)

@Composable
private fun GlassPetalBody(
    spec: GlassPetalSpec,
    progress: Float,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val neutralMist = if (colors.isDark) Color(0xFF475066) else Color(0xFF9EA6B8)
    val color = if (spec.enabled) spec.color else lerp(neutralMist, spec.color, 0.16f)
    val pivotFracX = 10f / spec.widthDp
    Box(
        modifier = Modifier
            .offset(x = spec.offsetXDp.dp, y = spec.offsetYDp.dp)
            .size(width = spec.widthDp.dp, height = spec.heightDp.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(pivotFracX, 0.5f)
                rotationZ = spec.angleDeg
                translationX = (1f - progress) * -44f
                scaleX = 0.42f + 0.58f * progress
                scaleY = 0.42f + 0.58f * progress
                alpha = progress.coerceIn(0f, 1f) * (if (spec.enabled) 1f else 0.72f)
            }
            .shadow(
                elevation = if (spec.enabled) (if (colors.isDark) 10.dp else 7.dp) else 2.dp,
                shape = OvalPetalShape,
                ambientColor = color.copy(alpha = if (spec.enabled) 0.20f else 0.08f),
                spotColor = color.copy(alpha = if (spec.enabled) 0.24f else 0.08f),
            )
            .clip(OvalPetalShape)
            // 无白边液态玻璃质感：启用态琉璃流光，停用态柔雾去饱和
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.linearGradient(
                        colors = if (spec.enabled) {
                            listOf(
                                color.copy(alpha = if (colors.isDark) 0.20f else 0.12f),
                                color.copy(alpha = if (colors.isDark) 0.34f else 0.24f),
                                color.copy(alpha = if (colors.isDark) 0.48f else 0.38f),
                            )
                        } else {
                            listOf(
                                color.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                                color.copy(alpha = if (colors.isDark) 0.20f else 0.15f),
                                color.copy(alpha = if (colors.isDark) 0.26f else 0.20f),
                            )
                        },
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                val hc = Offset(w * 0.42f, h * 0.18f)
                scale(scaleX = 1f, scaleY = 0.32f, pivot = hc) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(
                                Color.White.copy(alpha = if (spec.enabled) (if (colors.isDark) 0.14f else 0.38f) else 0.12f),
                                Color.Transparent,
                            ),
                            center = hc,
                            radius = w * 0.46f,
                        ),
                        radius = w * 0.46f,
                        center = hc,
                    )
                }
                val dc = Offset(w * 0.80f, h * 1.0f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(
                            color.copy(alpha = if (spec.enabled) (if (colors.isDark) 0.30f else 0.20f) else 0.08f),
                            Color.Transparent,
                        ),
                        center = dc,
                        radius = w * 0.36f,
                    ),
                    radius = w * 0.36f,
                    center = dc,
                )
            }
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.30f),
                    0.5f to color.copy(alpha = 0.10f),
                    1f to color.copy(alpha = if (colors.isDark) 0.40f else 0.28f),
                ),
                shape = OvalPetalShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}

@Composable
private fun GlassPetalLabel(
    spec: GlassPetalSpec,
    progress: Float,
    index: Int,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val rad = Math.toRadians(spec.angleDeg.toDouble())
    val cosR = cos(rad).toFloat()
    val sinR = sin(rad).toFloat()
    val labelAlpha = ((progress - 0.35f - index * 0.08f) / 0.5f).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier
            .layout { measurable, _ ->
                val p = measurable.measure(androidx.compose.ui.unit.Constraints())
                layout(p.width, p.height) {
                    val pivotX = (spec.offsetXDp + 10f).dp.toPx()
                    val pivotY = (spec.offsetYDp + spec.heightDp / 2f).dp.toPx()
                    val rightDist = (spec.widthDp - 10f - spec.rightInsetDp).dp.toPx()
                    val centerDist = rightDist - p.width / 2f
                    val cx = pivotX + centerDist * cosR
                    val cy = pivotY + centerDist * sinR
                    p.place((cx - p.width / 2f).roundToInt(), (cy - p.height / 2f).roundToInt())
                }
            }
            .graphicsLayer {
                alpha = labelAlpha
                translationX = (1f - labelAlpha) * -14f
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 1.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (spec.enabled) spec.color else Color.Transparent)
                    .border(
                        width = if (spec.enabled) 0.dp else 1.5.dp,
                        color = if (spec.enabled) Color.Transparent else colors.textMuted.copy(alpha = 0.60f),
                        shape = CircleShape,
                    ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = spec.title,
                color = if (spec.enabled) colors.textPrimary else colors.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = spec.sub,
            color = if (spec.enabled) colors.textSecondary else colors.textMuted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 13.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniAccountChip(label: String, color: Color, enabled: Boolean, loggedIn: Boolean) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (enabled) color.copy(alpha = if (colors.isDark) 0.22f else 0.12f) else colors.inputBg)
            .border(1.dp, if (enabled) color.copy(alpha = 0.30f) else colors.divider, CircleShape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (enabled) color else Color.Transparent)
                .border(
                    1.5.dp,
                    if (enabled) Color.Transparent else if (loggedIn) color.copy(alpha = 0.45f) else colors.textMuted.copy(alpha = 0.50f),
                    CircleShape,
                ),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) colors.textPrimary else colors.textMuted,
            maxLines = 1,
        )
    }
}

/* ============================================================================
   2. FULL 5-GROUP SETTINGS SCREEN (1:1 Match to 14_mine_settings_390.png,
      15_mine_motion_390.png & 22_woodfish_loaded.png)
   ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MineState,
    onIntent: (MineIntent) -> Unit,
    onOpenPalette: () -> Unit,
    onOpenMotion: () -> Unit,
    onOpenLockDisguise: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenGuide: () -> Unit = {},
) {
    val colors = LocalManbanColors.current
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val settings = state.settings
    val iconStyle = settings?.portable?.icons ?: Icons.FROST

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var glassSheetOpen by remember { mutableStateOf(false) }
    var searchPlacementSheetOpen by remember { mutableStateOf(false) }
    var iconStyleSheetOpen by remember { mutableStateOf(false) }
    var gridSheetOpen by remember { mutableStateOf(false) }
    var screenGuardSheetOpen by remember { mutableStateOf(false) }
    var downloadPolicySheetOpen by remember { mutableStateOf(false) }
    var backupSheetOpen by remember { mutableStateOf(false) }
    @Suppress("UNUSED_VARIABLE")
    val keepPaletteCallback = onOpenPalette

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onIntent(MineIntent.Export(uri))
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onIntent(MineIntent.Preview(uri))
    }

    val q = searchQuery.trim().lowercase(Locale.ROOT)
    fun matches(vararg keywords: String): Boolean =
        q.isEmpty() || keywords.any { it.lowercase(Locale.ROOT).contains(q) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        // Sticky Header: "< 设置" + right search icon (14_mine_settings_390.png)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.headerStuckBg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = 20.dp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "设置",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(
                        icon = if (searchOpen) ManbanIconKey.CLOSE else ManbanIconKey.SEARCH,
                        tint = colors.textPrimary,
                        size = 16.dp,
                    )
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                        .padding(3.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    if (colors.isDark) listOf(Color(0xD41E283D), Color(0xBA141B2B))
                                    else listOf(Color(0xEDFFFFFF), Color(0xCCFFFFFF)),
                                ),
                            )
                            .border(1.2.dp, colors.accent.copy(alpha = 0.68f), CircleShape)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ManbanGlyph(ManbanIconKey.SEARCH, colors.accent, size = 16.dp)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text("搜索设置项…", fontSize = 12.5.sp, color = colors.textMuted)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary, fontFamily = HarmonyOsSansFontFamily),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(colors.headerHairline),
            )
        }

        // 设置页操作结果/错误全部走居中液态玻璃弹窗，绝不藏在页面顶部
        LaunchedEffect(state.message) {
            val msg = state.message ?: return@LaunchedEffect
            val title = when {
                msg.contains("缓存") -> "缓存已清理"
                msg.contains("备份") || msg.contains("导出") || msg.contains("恢复") -> "数据同步完成"
                msg.contains("锁") || msg.contains("伪装") -> "安全设置已更新"
                else -> "操作已完成"
            }
            GlobalFeedbackBus.alert(
                title = title,
                message = msg,
                tone = FeedbackTone.SUCCESS,
                onDismiss = { onIntent(MineIntent.DismissMessage) },
            )
        }
        LaunchedEffect(state.error?.message) {
            val err = state.error ?: return@LaunchedEffect
            GlobalFeedbackBus.alert(
                title = "操作未完成",
                message = err.message,
                tone = FeedbackTone.DANGER,
            )
        }

        if (settings == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ManbanLoader(scene = LoadScene.DETAIL, size = 40.dp, label = "正在读取配置")
            }
        } else {
            val p = settings.portable
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = ManbanSpace.PageHorizontal, end = ManbanSpace.PageHorizontal, top = ManbanSpace.Sm, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                // Group 1: 外观与动效（Apple 单行极简，与「我的 → 调色板」分工不重复）
                if (matches("外观", "图标风格", "网格", "列数", "液态", "玻璃", "毛玻璃", "省电", "搜索", "顶部", "底部", "悬浮", "dock", "加载", "动效", "开屏")) {
                    val motionPrefs by MotionPrefsStore.prefs.collectAsState()
                    SettingsSection(title = "外观与动效") {
                        ProtoRowItem(
                            icon = ManbanIconKey.GLASS,
                            iconStyle = iconStyle,
                            title = "液态玻璃质感",
                            subtitle = "",
                            tail = colors.glassTier.label,
                            onClick = { glassSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.SEARCH,
                            iconStyle = iconStyle,
                            title = "搜索入口位置",
                            subtitle = "",
                            tail = brandPrefs.searchPlacement.label,
                            onClick = { searchPlacementSheetOpen = true },
                        )
                        RowHairline()
                        val customCount = p.grids.values.count { it.columns > 0 }
                        ProtoRowItem(
                            icon = ManbanIconKey.COLUMNS,
                            iconStyle = iconStyle,
                            title = "网格列数",
                            subtitle = "",
                            tail = if (customCount == 0) "自适应" else "$customCount 项自定义",
                            onClick = { gridSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.ICON_STYLE,
                            iconStyle = iconStyle,
                            title = "图标风格",
                            subtitle = "",
                            tail = brandPrefs.iconVisualStyle.label,
                            onClick = { iconStyleSheetOpen = true },
                        )
                        RowHairline()
                        val motionTail = buildString {
                            append(normalizeReaderLoadStyle(settings.reader.style).labelZh())
                            if (p.splash) append(" · ${motionPrefs.splashStyle.label}")
                        }
                        ProtoRowItem(
                            icon = ManbanIconKey.MOTION,
                            iconStyle = iconStyle,
                            title = "加载与开屏动效",
                            subtitle = "",
                            tail = motionTail,
                            onClick = onOpenMotion,
                        )
                    }
                }

                // Group 2: 隐私与通用（阅读器专属开关均已归口至阅读器底部设置，彻底零重复）
                if (matches("隐私", "安全", "锁", "木鱼", "伪装", "图标", "截屏", "后台", "防窥", "遮罩", "模糊", "剪贴板", "番号", "通用")) {
                    SettingsSection(title = "隐私与通用") {
                        val lockDisguiseTail = buildList {
                            state.lock?.method?.let { m ->
                                add(if (m == LockMethod.PIN) "密码锁" else "图案锁")
                            }
                            if (settings.disguise == Disguise.WOODFISH) {
                                add("木鱼伪装")
                            } else if (state.lock?.duress == true) {
                                add("胁迫木鱼")
                            }
                        }.joinToString(" · ").ifEmpty { "未开启" }
                        ProtoRowItem(
                            icon = ManbanIconKey.LOCK,
                            iconStyle = iconStyle,
                            title = "应用锁与伪装",
                            subtitle = "",
                            tail = lockDisguiseTail,
                            onClick = onOpenLockDisguise,
                        )
                        RowHairline()
                        val guardCount = listOf(
                            settings.privacy.coverVeil,
                            settings.privacy.hideRecents,
                            settings.privacy.preventScreenshots,
                        ).count { it }
                        ProtoRowItem(
                            icon = ManbanIconKey.SHIELD,
                            iconStyle = iconStyle,
                            title = "屏幕防窥保护",
                            subtitle = "",
                            tail = if (guardCount == 0) "未开启" else "已开 $guardCount/3",
                            onClick = { screenGuardSheetOpen = true },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.CLIPBOARD,
                            iconStyle = iconStyle,
                            title = "剪贴板识别番号",
                            subtitle = "",
                            checked = settings.clipboard,
                            onCheckedChange = { onIntent(MineIntent.Clipboard(it)) },
                        )
                        val silencedAlerts by SourceToastSilenceStore.silenced.collectAsState()
                        if (silencedAlerts.isNotEmpty()) {
                            val settingsCtx = LocalContext.current
                            RowHairline()
                            ProtoRowItem(
                                icon = ManbanIconKey.REFRESH,
                                iconStyle = iconStyle,
                                title = "恢复已静默的源提示",
                                subtitle = "",
                                tail = "已隐藏 ${silencedAlerts.size} 项",
                                onClick = {
                                    SourceToastSilenceStore.clearAll(settingsCtx)
                                    GlobalFeedbackBus.toast("已恢复全部数据源提示", FeedbackTone.SUCCESS)
                                },
                            )
                        }
                    }
                }

                // Group 3: 数据与下载（离线下载策略 2 合 1 弹窗 + 备份恢复 + 清理缓存，全行等高清爽）
                if (matches("数据", "存储", "备份", "恢复", "导出", "导入", "缓存", "清理", "下载", "wifi", "并发")) {
                    val dlPolicy by DownloadPolicyStore.prefs.collectAsState()
                    SettingsSection(title = "数据与下载") {
                        val dlTail = "${if (dlPolicy.wifiOnly) "仅 Wi-Fi" else "不限网络"} · ${dlPolicy.maxConcurrentTasks} 并发"
                        ProtoRowItem(
                            icon = ManbanIconKey.DOWNLOAD,
                            iconStyle = iconStyle,
                            title = "离线下载策略",
                            subtitle = "",
                            tail = dlTail,
                            onClick = { downloadPolicySheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.BACKUP,
                            iconStyle = iconStyle,
                            title = "备份与恢复",
                            subtitle = "",
                            tail = "JSON",
                            onClick = { backupSheetOpen = true },
                        )
                        RowHairline()
                        val cacheStr = state.cacheBytes?.let { bytes ->
                            String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                        } ?: "计算中"
                        ProtoRowItem(
                            icon = ManbanIconKey.CLEAR_CACHE,
                            iconStyle = iconStyle,
                            title = "清理图片缓存",
                            subtitle = "",
                            tail = cacheStr,
                            onClick = {
                                val sizeDesc = if (cacheStr == "计算中") "本地图片磁盘缓存" else "约 $cacheStr 图片磁盘缓存"
                                GlobalFeedbackBus.confirm(
                                    title = "清理图片缓存？",
                                    message = "将清理 $sizeDesc 以释放存储空间。\n已离线下载的漫画文件与阅读进度会完好保留。",
                                    confirmLabel = "确认清理",
                                    dangerous = true,
                                    onConfirm = { onIntent(MineIntent.ClearCache) },
                                )
                            },
                        )
                    }
                }

                // Group 6: 其他
                if (matches("其他", "引导", "教程", "帮助", "新手", "评论", "关于", "致谢", "字体", "版本")) {
                    SettingsSection(title = "其他") {
                        ProtoRowItem(
                            icon = ManbanIconKey.BOOK,
                            iconStyle = iconStyle,
                            title = "新手引导",
                            subtitle = "",
                            tail = "4 页基础引导",
                            onClick = onOpenGuide,
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.COMMENTS,
                            iconStyle = iconStyle,
                            title = "我的评论",
                            subtitle = "",
                            tail = "${state.comments.size} 条",
                            onClick = onOpenComments,
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.ABOUT,
                            iconStyle = iconStyle,
                            title = "关于与致谢",
                            subtitle = "",
                            tail = "v0.3.2",
                            onClick = onOpenAbout,
                        )
                    }
                }
            }
        }
    }

    // Sheet 0b: Search Entry Placement (底部悬浮球 / 顶部搜索栏)
    if (searchPlacementSheetOpen) {
        val ctx = LocalContext.current
        ManbanBottomSheet(onDismissRequest = { searchPlacementSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Text("搜索入口位置", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                SearchEntryPlacement.entries.forEach { placement ->
                    val selected = brandPrefs.searchPlacement == placement
                    val shape = RoundedCornerShape(ManbanRadius.Md)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (selected) colors.accentSoft else colors.cardSolid)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.cardBorder,
                                shape = shape,
                            )
                            .clickable {
                                BrandPaletteStore.setSearchPlacement(ctx, placement)
                                searchPlacementSheetOpen = false
                            }
                            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = placement.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) colors.accent else colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(placement.desc, fontSize = 11.5.sp, color = colors.textMuted)
                        }
                        if (selected) {
                            ManbanGlyph(ManbanIconKey.CHECK, colors.accent, size = 16.dp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Md))
            }
        }
    }

    // Sheet: 三合一「屏幕防窥保护」弹窗（精简文案）
    if (screenGuardSheetOpen && settings != null) {
        ManbanBottomSheet(onDismissRequest = { screenGuardSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Text("屏幕防窥保护", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ManbanRadius.Lg))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg)),
                ) {
                    ProtoSwitchRow(
                        icon = ManbanIconKey.SHIELD,
                        iconStyle = iconStyle,
                        title = "离屏自动隐私模糊",
                        subtitle = "切屏或熄屏后全屏模糊",
                        checked = settings.privacy.coverVeil,
                        onCheckedChange = {
                            onIntent(MineIntent.Protect(settings.privacy.copy(coverVeil = it)))
                        },
                    )
                    RowHairline()
                    ProtoSwitchRow(
                        icon = ManbanIconKey.BG_GUARD,
                        iconStyle = iconStyle,
                        title = "后台防窥",
                        subtitle = "隐藏多任务后台预览",
                        checked = settings.privacy.hideRecents,
                        onCheckedChange = {
                            onIntent(MineIntent.Protect(settings.privacy.copy(hideRecents = it)))
                        },
                    )
                    RowHairline()
                    ProtoSwitchRow(
                        icon = ManbanIconKey.FLAG_SECURE,
                        iconStyle = iconStyle,
                        title = "防截屏保护",
                        subtitle = "禁止系统截屏与录屏",
                        checked = settings.privacy.preventScreenshots,
                        onCheckedChange = {
                            onIntent(MineIntent.Protect(settings.privacy.copy(preventScreenshots = it)))
                        },
                    )
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Md))
            }
        }
    }

    // Sheet: 二合一「离线下载策略」弹窗
    if (downloadPolicySheetOpen) {
        val dlPolicy by DownloadPolicyStore.prefs.collectAsState()
        ManbanBottomSheet(onDismissRequest = { downloadPolicySheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                Text("离线下载策略", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ManbanRadius.Lg))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg))
                        .padding(horizontal = ManbanSpace.Md, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("同时下载任务上限", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Text("${dlPolicy.maxConcurrentTasks} 本", fontSize = 12.sp, color = colors.accent, fontWeight = FontWeight.ExtraBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(1, 2, 3, 4).forEach { n ->
                            val sel = dlPolicy.maxConcurrentTasks == n
                            SelectChip(
                                label = "${n} 本",
                                selected = sel,
                                accent = colors.accent,
                                modifier = Modifier.weight(1f),
                            ) {
                                DownloadPolicyStore.setMaxConcurrentTasks(n)
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ManbanRadius.Lg))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg)),
                ) {
                    ProtoSwitchRow(
                        icon = ManbanIconKey.DOWNLOAD,
                        iconStyle = iconStyle,
                        title = "仅 Wi-Fi 离线下载",
                        subtitle = "移动网络自动暂停下载",
                        checked = dlPolicy.wifiOnly,
                        onCheckedChange = { DownloadPolicyStore.setWifiOnly(it) },
                    )
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Md))
            }
        }
    }

    // Sheet: 二合一「备份与恢复」弹窗
    if (backupSheetOpen) {
        ManbanBottomSheet(onDismissRequest = { backupSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("备份与恢复", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text("迁移收藏、进度与偏好，不含安全凭据", fontSize = 12.sp, color = colors.textMuted)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(ManbanRadius.Lg))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg))
                            .clickable {
                                backupSheetOpen = false
                                exportBackupLauncher.launch("manban-backup-v5.json")
                            }
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.BACKUP, colors.accent, size = 18.dp)
                        }
                        Text("导出备份", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                        Text("保存为 JSON 文件", fontSize = 11.5.sp, color = colors.textMuted)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(ManbanRadius.Lg))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg))
                            .clickable {
                                backupSheetOpen = false
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            }
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BrandColors.Eh.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.PATH, BrandColors.Eh, size = 18.dp)
                        }
                        Text("导入恢复", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                        Text("自动合并较新进度", fontSize = 11.5.sp, color = colors.textMuted)
                    }
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Md))
            }
        }
    }

    // Sheet 0: Selectable Liquid Glass Tier (真·液态毛玻璃 / 高透液态玻璃 / 纯净实底)
    if (glassSheetOpen && settings != null) {
        val p = settings.portable
        val ctx = LocalContext.current
        ManbanBottomSheet(onDismissRequest = { glassSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Text("液态玻璃质感", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                GlassTier.entries.forEach { tier ->
                    val selected = colors.glassTier == tier
                    val shape = RoundedCornerShape(ManbanRadius.Md)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (selected) colors.accentSoft else colors.cardSolid)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.cardBorder,
                                shape = shape,
                            )
                            .clickable {
                                BrandPaletteStore.setGlassTier(ctx, tier)
                                val wantLightFrost = tier == GlassTier.SOLID
                                if (settings.lightFrost != wantLightFrost) {
                                    onIntent(MineIntent.Appearance(p.theme, p.palette, p.icons, p.splash, wantLightFrost))
                                }
                                glassSheetOpen = false
                            }
                            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tier.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) colors.accent else colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(tier.desc, fontSize = 11.5.sp, color = colors.textMuted)
                        }
                        if (selected) {
                            ManbanGlyph(ManbanIconKey.CHECK, colors.accent, size = 16.dp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Sm))
            }
        }
    }

    // Sheet 2: Icon Style Visual Selector (4 Curated Styles: 双色微点 / 极细纯线 / 柔光晕点 / 磨砂浮雕)
    if (iconStyleSheetOpen && settings != null) {
        val ctx = LocalContext.current
        ManbanBottomSheet(onDismissRequest = { iconStyleSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("图标风格", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                IconVisualStyle.entries.forEach { st ->
                    val selected = brandPrefs.iconVisualStyle == st
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) colors.accentSoft else colors.cardSolid)
                            .border(
                                width = if (selected) 1.35.dp else 0.85.dp,
                                color = if (selected) colors.accent else colors.cardBorder,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                BrandPaletteStore.setIconVisualStyle(ctx, st)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            RowIconBadge(ManbanIconKey.THEME, Icons.FROST, overrideVisualStyle = st)
                            RowIconBadge(ManbanIconKey.SOURCES, Icons.FROST, overrideVisualStyle = st)
                            RowIconBadge(ManbanIconKey.LOCK, Icons.FROST, overrideVisualStyle = st)
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = st.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                )
                                Text(
                                    text = st.desc,
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (selected) ManbanGlyph(ManbanIconKey.CHECK, colors.accent, size = 16.dp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Sheet 3: 5-Grid Columns & Page Limits
    if (gridSheetOpen && settings != null) {
        val p = settings.portable
        ManbanBottomSheet(onDismissRequest = { gridSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("网格列数与每页数量", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("全部页面一键套用", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0, 2, 3, 4).forEach { col ->
                            val allSelected = Grid.entries.all { g -> (p.grids[g]?.columns ?: 0) == col }
                            SelectChip(if (col == 0) "自动" else "${col}列", allSelected, colors.accent) {
                                Grid.entries.forEach { targetGrid ->
                                    val current = p.grids[targetGrid] ?: GridPrefs(0, if (targetGrid == Grid.EXPLORE || targetGrid == Grid.SEARCH) 40 else 24)
                                    onIntent(MineIntent.Layout(targetGrid, current.copy(columns = col)))
                                }
                            }
                        }
                    }
                }
                Grid.entries.forEach { g ->
                    val gp = p.grids[g] ?: GridPrefs(0, if (g == Grid.EXPLORE || g == Grid.SEARCH) 40 else 24)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(g.labelZh(), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0, 2, 3, 4).forEach { col ->
                                    SelectChip(if (col == 0) "自动" else "${col}列", gp.columns == col, colors.accent) {
                                        onIntent(MineIntent.Layout(g, gp.copy(columns = col)))
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("每页", fontSize = 11.sp, color = colors.textMuted)
                            listOf(12, 24, 36, 40).forEach { limit ->
                                SelectChip("$limit", gp.limit == limit, colors.accent) {
                                    onIntent(MineIntent.Layout(g, gp.copy(limit = limit)))
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // 应用锁与伪装已升级为独立全屏页面 LockDisguiseScreen（彻底消除抽屉手势冲突与自动收合）

    // Backup Import Preview & Merge Dialog
    state.preview?.let { preview ->
        var applyPrefs by remember(preview.token) { mutableStateOf(preview.preferences != null) }
        AlertDialog(
            onDismissRequest = { onIntent(MineIntent.Discard) },
            containerColor = colors.cardSolid,
            title = { Text("备份导入预览（v${preview.version}）", fontWeight = FontWeight.Bold, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("新增收藏：${preview.addFavorites} 部", color = colors.textPrimary)
                    Text("更新较新进度：${preview.updateHistory} 条", color = colors.textPrimary)
                    Text("更新章节标记：${preview.updateMarks} 条", color = colors.textPrimary)
                    Text("本机较新保留：${preview.kept} 条", color = colors.textSecondary)
                    if (preview.skipped.isNotEmpty()) {
                        Text(
                            text = "跳过条目（${preview.skipped.size}）：${preview.skipped.take(3).joinToString("；")}",
                            color = BrandColors.Warning,
                            fontSize = 12.sp,
                        )
                    }
                    if (preview.preferences != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = applyPrefs, onCheckedChange = { applyPrefs = it })
                            Text("同时应用备份中的外观与布局偏好", fontSize = 12.sp, color = colors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onIntent(MineIntent.Merge(preview.token, applyPrefs)) }) {
                    Text("确认合并")
                }
            },
            dismissButton = {
                TextButton(onClick = { onIntent(MineIntent.Discard) }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
internal fun DisguiseOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = if (colors.isDark) 0.16f else 0.08f) else colors.cardSolid)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon()
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RouteProbeModalSheet(
    settings: com.manbansanhe.app.contract.Settings,
    graph: com.manbansanhe.app.di.AppGraph,
    probeLoading: Boolean,
    probeResults: List<com.manbansanhe.app.data.config.RouteProbeResult>,
    probeSummary: RouteOptimizationSummary?,
    onProbeLoadingChange: (Boolean) -> Unit,
    onProbeResultChange: (RouteOptimizationSummary?, List<com.manbansanhe.app.data.config.RouteProbeResult>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val sheetScope = rememberCoroutineScope()
    val liveConfig by graph.configStore.config.collectAsState()
    var advancedExpanded by remember { mutableStateOf(false) }
    var remoteUrlInput by remember { mutableStateOf(graph.configStore.lastRemoteConfigUrl()) }
    var jsonInput by remember { mutableStateOf("") }
    var showJsonImport by remember { mutableStateOf(false) }
    var hotfixBusy by remember { mutableStateOf(false) }
    var hotfixTip by remember { mutableStateOf<String?>(null) }
    var hotfixOk by remember { mutableStateOf(false) }

    val runProbeNow: () -> Unit = {
        if (!probeLoading) {
            onProbeLoadingChange(true)
            sheetScope.launch {
                try {
                    val summary = graph.configStore.probeAndOptimizeAll(
                        realm = settings.realm,
                        clientFor = graph.networks::client,
                        onBeforeJmProbe = { graph.realJmSource.syncDynamicImageHostIfNeeded(force = true) },
                    )
                    onProbeResultChange(summary, summary.results)
                    graph.realJmSource.resetPreferredApiDomain()
                } catch (e: Throwable) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    onProbeResultChange(null, probeResults)
                } finally {
                    onProbeLoadingChange(false)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (probeResults.isEmpty() && !probeLoading) {
            runProbeNow()
        }
    }

    val probeScrollState = rememberScrollState()
    LaunchedEffect(advancedExpanded) {
        if (advancedExpanded) {
            delay(80L)
            probeScrollState.animateScrollTo(probeScrollState.maxValue)
        }
    }

    ManbanBottomSheet(
        onDismissRequest = onDismiss,
        maxHeightFraction = 0.88f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // 固定顶栏：滚动或展开高级区时始终可见
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "线路测速与优选",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    val subLabel = when {
                        probeLoading -> "正在并发探测三源 API 与图床节点…"
                        probeResults.isNotEmpty() -> {
                            val ok = probeResults.count { it.reachable }
                            "$ok/${probeResults.size} 站点在线 · 已按延迟排序优选"
                        }
                        else -> "点击右侧立即并发测速"
                    }
                    Text(subLabel, fontSize = 11.5.sp, color = colors.textMuted)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (probeLoading) colors.inputBg else colors.accent.copy(alpha = 0.14f))
                        .border(
                            1.dp,
                            if (probeLoading) colors.cardBorder else colors.accent.copy(alpha = 0.35f),
                            CircleShape,
                        )
                        .clickable(enabled = !probeLoading, onClick = runProbeNow)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ManbanGlyph(
                        ManbanIconKey.REFRESH,
                        if (probeLoading) colors.textMuted else colors.accent,
                        size = 12.dp,
                    )
                    Text(
                        text = if (probeLoading) "探测中" else "重新测速",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (probeLoading) colors.textMuted else colors.accent,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(probeScrollState)
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {

            val isEx = settings.realm == Realm.EX
            val displaySources = listOf(Source.JM, Source.PICA, Source.EH)
            val resultMap = probeResults.associateBy { it.source }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                displaySources.forEach { src ->
                    val r = resultMap[src]
                    val srcColor = src.brandColor(isEx)
                    val cardShape = RoundedCornerShape(18.dp)
                    val cardBg = Brush.verticalGradient(
                        if (colors.isDark) {
                            listOf(Color(0xE01F2A40), Color(0xBD131B2C))
                        } else {
                            listOf(Color(0xFCFFFFFF), Color(0xEDF4F7FB))
                        },
                    )
                    val rimBrush = Brush.verticalGradient(
                        if (colors.isDark) {
                            listOf(Color(0x38FFFFFF), Color(0x10FFFFFF), srcColor.copy(alpha = 0.25f))
                        } else {
                            listOf(Color(0xE6FFFFFF), Color(0x14000000), srcColor.copy(alpha = 0.18f))
                        },
                    )
                    val badgePair: Pair<String, Color> = when {
                        probeLoading -> "测速" to colors.accent
                        r == null -> "待测" to colors.textMuted
                        !r.reachable -> "不通" to BrandColors.Danger
                        r.latencyMs == 0L -> "演示" to colors.textSecondary
                        r.latencyMs <= 350L -> "极速" to BrandColors.Eh
                        r.latencyMs <= 800L -> "良好" to srcColor
                        else -> "偏慢" to BrandColors.Warning
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .shadow(
                                elevation = if (colors.isDark) 8.dp else 5.dp,
                                shape = cardShape,
                                ambientColor = srcColor.copy(alpha = if (colors.isDark) 0.20f else 0.08f),
                                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.36f else 0.06f),
                            )
                            .clip(cardShape)
                            .background(cardBg)
                            .border(1.dp, rimBrush, cardShape),
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(srcColor.copy(alpha = if (colors.isDark) 0.16f else 0.10f), Color.Transparent),
                                    center = Offset(size.width * 0.85f, 0f),
                                    radius = size.width * 0.85f,
                                ),
                                radius = size.width * 0.85f,
                                center = Offset(size.width * 0.85f, 0f),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (r != null && !r.reachable) BrandColors.Danger else srcColor),
                                    )
                                    Text(
                                        text = src.shortNameZh(),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgePair.second.copy(alpha = 0.14f))
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                                ) {
                                    Text(
                                        text = badgePair.first,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgePair.second,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                val valueStr = when {
                                    probeLoading -> "…"
                                    r == null -> "--"
                                    !r.reachable -> "--"
                                    r.latencyMs == 0L -> "本地"
                                    else -> r.latencyMs.toString()
                                }
                                val unitStr = when {
                                    probeLoading || r == null || !r.reachable || r.latencyMs == 0L -> ""
                                    else -> "ms"
                                }
                                Text(
                                    text = valueStr,
                                    fontSize = if (valueStr.length > 3) 20.sp else 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (r != null && !r.reachable) BrandColors.Danger else colors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (unitStr.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = unitStr,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textMuted,
                                        modifier = Modifier.padding(bottom = 3.dp),
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                            Text(
                                text = r?.host?.removePrefix("www.") ?: "等待检测",
                                fontSize = 9.5.sp,
                                color = if (r != null && !r.reachable) BrandColors.Danger else colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            val jmImgHost = probeSummary?.jmBestImage ?: liveConfig.jm.imageDomains.firstOrNull()
            if (!jmImgHost.isNullOrBlank()) {
                val imgMs = probeSummary?.jmBestImageMs?.let { " · ${it}ms" }.orEmpty()
                val optTag = if (probeSummary?.optimizedApplied == true) "已切换最快节点" else "当前优选"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ManbanRadius.Md))
                        .background(BrandColors.Eh.copy(alpha = if (colors.isDark) 0.14f else 0.09f))
                        .border(0.75.dp, BrandColors.Eh.copy(alpha = 0.26f), RoundedCornerShape(ManbanRadius.Md))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "JM 图床 · ${jmImgHost.removePrefix("https://")}$imgMs",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = optTag,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandColors.Eh,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            // 智能 DNS 防污染（解决移动 IPv6 投毒地址 2001:c73b::/32 导致的 10s 连接超时）
            val dnsSettings by SmartDnsPrefs.state.collectAsState()
            val dnsCtx = LocalContext.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManbanRadius.Md))
                    .background(colors.cardSolid.copy(alpha = 0.82f))
                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Md))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "IPv4 优先（防 IPv6 污染）",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "自动屏蔽假 IPv6 黑洞，避免连接卡死超时",
                            fontSize = 10.5.sp,
                            color = colors.textMuted,
                        )
                    }
                    ProtoSwitch(
                        checked = dnsSettings.preferIpv4Only,
                        onCheckedChange = { SmartDnsPrefs.setPreferIpv4Only(dnsCtx, it) },
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DoH 加密解析兜底",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "系统 DNS 异常或被污染时自动切换 DoH 获取 IPv4",
                            fontSize = 10.5.sp,
                            color = colors.textMuted,
                        )
                    }
                    ProtoSwitch(
                        checked = dnsSettings.dohFallback,
                        onCheckedChange = { SmartDnsPrefs.setDohFallback(dnsCtx, it) },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManbanRadius.Md))
                    .background(colors.cardSolid.copy(alpha = 0.72f))
                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Md)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { advancedExpanded = !advancedExpanded }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "高级：自定义线路热更新与重置",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = if (advancedExpanded) "收起 ▴" else (if (liveConfig.updatedAt > 0L) "已自定义 ▾" else "展开 ▾"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                    )
                }
                if (advancedExpanded) {
                    RowHairline()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "当域名失效时，可导入新配置 JSON（自动保留内置线路兜底），无需重装应用。",
                            fontSize = 11.sp,
                            color = colors.textMuted,
                        )
                        OutlinedTextField(
                            value = remoteUrlInput,
                            onValueChange = { remoteUrlInput = it; hotfixTip = null },
                            label = { Text("配置 JSON 链接（可选）", fontSize = 11.5.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(if (hotfixBusy) colors.accent.copy(alpha = 0.45f) else colors.accent)
                                    .clickable(enabled = !hotfixBusy) {
                                        val url = remoteUrlInput.trim()
                                        if (url.isEmpty()) {
                                            hotfixOk = false
                                            hotfixTip = "请先填入 http/https 配置链接"
                                        } else {
                                            hotfixBusy = true
                                            hotfixTip = null
                                            sheetScope.launch {
                                                val res = graph.configStore.updateFromUrl(
                                                    url = url,
                                                    client = graph.networks.client(ChannelKey(Source.JM, Realm.STANDARD)),
                                                )
                                                res.onSuccess {
                                                    graph.realJmSource.resetPreferredApiDomain()
                                                    hotfixOk = true
                                                    hotfixTip = "已拉取并混合生效"
                                                }.onFailure { e ->
                                                    hotfixOk = false
                                                    hotfixTip = "拉取失败：${e.message ?: "网络异常"}"
                                                }
                                                hotfixBusy = false
                                            }
                                        }
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (hotfixBusy) "拉取中…" else "拉取更新",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(colors.inputBg)
                                    .clickable { showJsonImport = !showJsonImport }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("粘贴 JSON", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(colors.inputBg)
                                    .clickable(enabled = !hotfixBusy) {
                                        graph.configStore.resetToBuiltIn()
                                        graph.realJmSource.resetPreferredApiDomain()
                                        hotfixOk = true
                                        hotfixTip = "已恢复内置默认线路"
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("恢复默认", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                            }
                        }
                        if (showJsonImport) {
                            OutlinedTextField(
                                value = jsonInput,
                                onValueChange = { jsonInput = it; hotfixTip = null },
                                label = { Text("粘贴配置 JSON", fontSize = 11.5.sp) },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(colors.accentSoft)
                                    .clickable(enabled = !hotfixBusy) {
                                        val raw = jsonInput.trim()
                                        if (raw.isEmpty()) {
                                            hotfixOk = false
                                            hotfixTip = "请先粘贴 JSON 内容"
                                        } else {
                                            hotfixBusy = true
                                            sheetScope.launch {
                                                val res = graph.configStore.updateFromJson(raw)
                                                res.onSuccess {
                                                    graph.realJmSource.resetPreferredApiDomain()
                                                    hotfixOk = true
                                                    hotfixTip = "JSON 导入成功并已混合生效"
                                                }.onFailure { e ->
                                                    hotfixOk = false
                                                    hotfixTip = "导入失败：${e.message ?: "格式错误"}"
                                                }
                                                hotfixBusy = false
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("导入并生效", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                            }
                        }
                        hotfixTip?.let { tip ->
                            Text(
                                text = tip,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (hotfixOk) BrandColors.Eh else BrandColors.Danger,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(ManbanSpace.Sm))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceNetworkTabbedSheet(
    settings: com.manbansanhe.app.contract.Settings,
    onDismiss: () -> Unit,
    onOpenRouteProbe: () -> Unit,
    onSaveSource: (Source, com.manbansanhe.app.contract.SourcePrefs, Realm) -> Unit,
) {
    val colors = LocalManbanColors.current
    var activeSource by remember { mutableStateOf(Source.JM) }
    val sp = settings.sources[activeSource] ?: com.manbansanhe.app.contract.SourcePrefs(
        included = activeSource == Source.JM,
        apiRoute = "default",
        imageRoute = "default",
        quality = Quality.HIGH,
        original = false,
        parallel = 2,
        proxy = ProxyPolicy.FollowSystem,
    )
    var included by remember(activeSource, sp) { mutableStateOf(sp.included) }
    var apiRoute by remember(activeSource, sp) { mutableStateOf(sp.apiRoute) }
    var original by remember(activeSource, sp) { mutableStateOf(sp.original) }
    var parallel by remember(activeSource, sp) { mutableIntStateOf(sp.parallel) }
    var quality by remember(activeSource, sp) { mutableStateOf(sp.quality) }
    var realm by remember(activeSource, settings.realm) { mutableStateOf(settings.realm) }
    var proxyMode by remember(activeSource, sp) {
        mutableStateOf(
            when (sp.proxy) {
                is ProxyPolicy.Http -> "HTTP"
                ProxyPolicy.Direct -> "DIRECT"
                ProxyPolicy.FollowSystem -> "SYSTEM"
            },
        )
    }
    var proxyHost by remember(activeSource, sp) { mutableStateOf((sp.proxy as? ProxyPolicy.Http)?.host ?: "127.0.0.1") }
    var proxyPort by remember(activeSource, sp) { mutableStateOf(((sp.proxy as? ProxyPolicy.Http)?.port ?: 7890).toString()) }

    val netCtx = LocalContext.current
    val netScope = rememberCoroutineScope()
    val netGraph = remember(netCtx) { (netCtx.applicationContext as ManbanApp).graph }
    val realModesMap by netGraph.configStore.realSourceEnabled.collectAsState()
    val curRealMode = realModesMap[activeSource] ?: true

    var deviceOnline by remember { mutableStateOf(netGraph.isDeviceNetworkAvailable()) }
    var probingSources by remember { mutableStateOf<Set<Source>>(emptySet()) }
    var sourceProbeMap by remember {
        mutableStateOf<Map<Source, com.manbansanhe.app.data.config.RouteProbeResult>>(emptyMap())
    }

    fun runEnvCheckFor(targets: List<Source>) {
        val onlineNow = netGraph.isDeviceNetworkAvailable()
        deviceOnline = onlineNow
        if (!onlineNow) {
            sourceProbeMap = sourceProbeMap + targets.associateWith { s ->
                com.manbansanhe.app.data.config.RouteProbeResult(s, "", false, 0L, "无网络连接")
            }
            return
        }
        targets.forEach { s ->
            netScope.launch {
                probingSources = probingSources + s
                val r = netGraph.probeSourceNetwork(s, realm)
                sourceProbeMap = sourceProbeMap + (s to r)
                probingSources = probingSources - s
            }
        }
    }

    LaunchedEffect(Unit) {
        val enabledList = Source.entries.filter { s -> settings.sources[s]?.included != false }
        runEnvCheckFor(enabledList.ifEmpty { listOf(Source.JM) })
    }

    val isExRealm = realm == Realm.EX
    val ctrlAccent = activeSource.controlAccent(colors, isExRealm)
    val ctrlOnAccent = ctrlAccent.contrastOnColor()
    val cardShape = RoundedCornerShape(20.dp)

    ManbanBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrong,
        maxHeightFraction = 0.90f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // ① 固定页眉：标题 + 一键直达「测速与优选」
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "线路与独立通道",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onOpenRouteProbe)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.HOTFIX, colors.accent, size = 12.dp)
                    Text("测速与优选", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                }
            }

            // ② 唯一顶部源分段胶囊（彻底消除旧版 3 源开关卡 + 3 源按钮的双重重复）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.inputBg)
                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Source.entries.forEach { s ->
                    val selected = activeSource == s
                    val srcIncluded = if (s == activeSource) included else (settings.sources[s]?.included ?: (s == Source.JM))
                    val srcDotColor = s.brandColor(isExRealm)
                    val probe = sourceProbeMap[s]
                    val isProbing = s in probingSources
                    val miniStatus = when {
                        !srcIncluded -> "未启用"
                        isProbing -> "检测中…"
                        !deviceOnline -> "离线"
                        probe != null && probe.reachable -> "${probe.latencyMs}ms"
                        probe != null -> "受限"
                        else -> "已启用"
                    }
                    val miniStatusColor = when {
                        !srcIncluded -> colors.textMuted
                        isProbing -> colors.textSecondary
                        !deviceOnline || (probe != null && !probe.reachable) -> BrandColors.Warning
                        probe != null && probe.reachable -> BrandColors.Success
                        else -> colors.textSecondary
                    }
                    val tabBg = if (selected) colors.cardSolid else Color.Transparent
                    val tabBorder = if (selected) ctrlAccent.copy(alpha = if (colors.isMonochrome) 0.28f else 0.42f) else Color.Transparent
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(tabBg)
                            .border(if (selected) 1.dp else 0.dp, tabBorder, RoundedCornerShape(13.dp))
                            .clickable { activeSource = s }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (srcIncluded) srcDotColor else Color.Transparent)
                                    .border(
                                        width = if (srcIncluded) 0.dp else 1.5.dp,
                                        color = if (srcIncluded) Color.Transparent else colors.textMuted.copy(alpha = 0.50f),
                                        shape = CircleShape,
                                    ),
                            )
                            Text(
                                text = s.shortNameZh(),
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = miniStatus,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = miniStatusColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            // ③ 主内容滚动体（Apple HIG Inset Grouped 3 张圆角分组卡）
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Card 1 · 源状态与聚合
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("参与探索与搜索聚合", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = if (included) "已启用" else "已停用",
                                fontSize = 11.sp,
                                color = colors.textMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        ProtoSwitch(
                            checked = included,
                            onCheckedChange = { next ->
                                val otherEnabled = Source.entries.any { s -> s != activeSource && settings.sources[s]?.included != false }
                                if (!next && !otherEnabled) {
                                    GlobalFeedbackBus.toast("至少需保留 1 个启用数据源", FeedbackTone.WARNING)
                                } else {
                                    included = next
                                    if (next) runEnvCheckFor(listOf(activeSource))
                                }
                            },
                        )
                    }

                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("连接真实站点", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = if (curRealMode) "官方实时源" else "本地演示模式",
                                fontSize = 11.sp,
                                color = colors.textMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        ProtoSwitch(
                            checked = curRealMode,
                            onCheckedChange = { enabled -> netGraph.configStore.setRealMode(activeSource, enabled) },
                        )
                    }

                    val activeProbe = sourceProbeMap[activeSource]
                    val activeProbing = activeSource in probingSources
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                activeProbing -> "正在探测 ${activeSource.shortNameZh()} 连通性…"
                                !deviceOnline -> "当前设备未联网"
                                activeProbe != null && activeProbe.reachable -> "当前通道畅通（${activeProbe.latencyMs}ms）"
                                activeProbe != null -> "${activeSource.shortNameZh()} 直连受限，建议开启代理或测速"
                                else -> "网络状态待检测"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                !deviceOnline || (activeProbe != null && !activeProbe.reachable) -> BrandColors.Warning
                                activeProbe != null && activeProbe.reachable -> BrandColors.Success
                                else -> colors.textSecondary
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (activeProbing) "检测中" else "复检",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ctrlAccent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !activeProbing) { runEnvCheckFor(listOf(activeSource)) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Card 2 · 线路与画质
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "线路与画质",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                    )

                    if (activeSource == Source.EH) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val ehTabAccent = if (colors.isMonochrome) colors.accent else BrandColors.Eh
                            val exTabAccent = if (colors.isMonochrome) colors.accent else BrandColors.Ex
                            SelectChip("表站 E-Hentai", realm == Realm.STANDARD, ehTabAccent) { realm = Realm.STANDARD }
                            SelectChip("里站 ExHentai", realm == Realm.EX, exTabAccent) { realm = Realm.EX }
                        }
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("优先加载原图", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text("自动启用低并发保护，防止配额超限", fontSize = 11.sp, color = colors.textMuted)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            ProtoSwitch(checked = original, onCheckedChange = { original = it })
                        }
                    }

                    if (activeSource == Source.JM || activeSource == Source.PICA) {
                        val routeChoices = if (activeSource == Source.JM) {
                            listOf("自动优选" to "AUTO", "分流 1" to "route1", "分流 2" to "route2", "分流 3" to "route3")
                        } else {
                            listOf("分流 1" to "channel1", "分流 2" to "channel2", "分流 3" to "channel3")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            routeChoices.forEach { (label, code) ->
                                val selected = apiRoute.equals(code, ignoreCase = true) ||
                                    (code == "AUTO" && (apiRoute == "default" || apiRoute.isBlank())) ||
                                    (activeSource == Source.PICA && code == "channel1" && (apiRoute == "default" || apiRoute == "AUTO" || apiRoute.isBlank()))
                                SelectChip(
                                    label = label,
                                    selected = selected,
                                    accent = ctrlAccent,
                                    modifier = Modifier.weight(1f),
                                ) { apiRoute = code }
                            }
                        }
                    }

                    if (activeSource == Source.PICA) {
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("图片画质", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    Quality.LOW to "低",
                                    Quality.STANDARD to "标清",
                                    Quality.HIGH to "高",
                                    Quality.ORIGINAL to "原图",
                                ).forEach { (q, label) ->
                                    SelectChip(
                                        label = label,
                                        selected = quality == q,
                                        accent = ctrlAccent,
                                        modifier = Modifier.weight(1f),
                                    ) { quality = q }
                                }
                            }
                        }
                    }

                    if (activeSource != Source.EH) {
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("独立并发线程", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 3, 4).forEach { n ->
                                    SelectChip("$n", parallel == n, ctrlAccent) { parallel = n }
                                }
                            }
                        }
                    }
                }

                // Card 3 · 独立代理通道
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "独立代理策略（绝不串源）",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("跟随 VPN", proxyMode == "SYSTEM", ctrlAccent) { proxyMode = "SYSTEM" }
                        SelectChip("HTTP 代理", proxyMode == "HTTP", ctrlAccent) { proxyMode = "HTTP" }
                        SelectChip("直连", proxyMode == "DIRECT", ctrlAccent) { proxyMode = "DIRECT" }
                    }
                    AnimatedVisibility(visible = proxyMode == "HTTP") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(0.66f)) {
                                SoftAuthInputField(
                                    value = proxyHost,
                                    onValueChange = { proxyHost = it },
                                    placeholder = "Host（如 127.0.0.1）",
                                    accentColor = ctrlAccent,
                                )
                            }
                            Box(modifier = Modifier.weight(0.34f)) {
                                SoftAuthInputField(
                                    value = proxyPort,
                                    onValueChange = { proxyPort = it.filter(Char::isDigit) },
                                    placeholder = "端口",
                                    accentColor = ctrlAccent,
                                )
                            }
                        }
                    }
                }
            }

            // ④ 吸底保存主按钮（B2 底部彩线光轨）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                ManbanBeamButton(
                    text = "保存 ${activeSource.shortNameZh()} 独立通道",
                    accentColor = ctrlAccent,
                    height = 48.dp,
                    onClick = {
                        val policy = when (proxyMode) {
                            "HTTP" -> ProxyPolicy.Http(
                                proxyHost.trim().ifBlank { "127.0.0.1" },
                                (proxyPort.toIntOrNull() ?: 7890).coerceIn(1, 65535),
                            )
                            "DIRECT" -> ProxyPolicy.Direct
                            else -> ProxyPolicy.FollowSystem
                        }
                        onSaveSource(
                            activeSource,
                            sp.copy(
                                included = included,
                                apiRoute = apiRoute,
                                original = original,
                                quality = quality,
                                parallel = if (activeSource == Source.EH) parallel.coerceIn(1, 2) else parallel.coerceIn(1, 4),
                                proxy = policy,
                            ),
                            realm,
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/* ============================================================================
   4. COMMENTS & ABOUT SUB-SCREENS
   ============================================================================ */

@Composable
fun CommentsScreen(
    state: MineState,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    var cardMetaByEdition by remember { mutableStateOf<Map<Long, Pair<Source, String>>>(emptyMap()) }
    val timeFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA) }

    LaunchedEffect(state.comments, graph) {
        val g = graph ?: return@LaunchedEffect
        val missing = state.comments.map { it.editionId }.distinct().filter { it !in cardMetaByEdition }
        if (missing.isEmpty()) return@LaunchedEffect
        val resolved = buildMap<Long, Pair<Source, String>> {
            putAll(cardMetaByEdition)
            for (eid in missing) {
                runCatching { g.library.card(eid) }.getOrNull()?.let { c ->
                    put(eid, c.edition.key.source to c.work.title)
                }
            }
        }
        cardMetaByEdition = resolved
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        SubPageTopBar(title = "我的评论", onBack = onBack)
        if (state.comments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("暂无评论记录", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("在作品详情页发表的评论会自动同步记录在这里", color = colors.textMuted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.comments, key = { it.id }) { comment ->
                    val meta = cardMetaByEdition[comment.editionId]
                    val src = meta?.first
                    val title = meta?.second ?: "作品 #${comment.editionId}"
                    val timeText = remember(comment.createdAt) {
                        runCatching { timeFmt.format(java.util.Date(comment.createdAt)) }.getOrDefault("")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenDetail(comment.editionId) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (src != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(src.brandColor())
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(src.shortNameZh(), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    }
                                }
                                Text(
                                    text = title,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (timeText.isNotEmpty()) {
                                Text(timeText, fontSize = 10.5.sp, color = colors.textMuted)
                            }
                        }
                        Text(comment.body, fontSize = 13.5.sp, lineHeight = 20.sp, color = colors.textSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "删除记录",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        scope.launch { runCatching { graph?.shelf?.deleteComment(comment.id) } }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            Text("查看作品 ›", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        SubPageTopBar(title = "关于与致谢", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_petal_art),
                contentDescription = "漫瓣 Petalo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(16.dp)),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("漫瓣 · Petalo", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text("v0.3.2 · Kotlin + Jetpack Compose", fontSize = 12.sp, color = colors.textMuted)
            }
            MineCardContainer {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("核心特性", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 三源（JM天堂 / 哔咔漫画 / E站）独立通道、独立代理与线路隔离\n" +
                            "• 跨源换源进度映射、离线下载与 CBZ 打包导出\n" +
                            "• 应用锁、防截屏遮罩与静心木鱼伪装",
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = colors.textSecondary,
                    )
                }
            }
            MineCardContainer {
                Column(modifier = Modifier.padding(ManbanSpace.Md), verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text("设计参考与开源致谢", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 交互与三源架构参考：jmcomic-next、PicaComic-Mod、PicaX、Venera、EhViewer、Mihon\n" +
                            "• 字体：HarmonyOS Sans",
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

/* ============================================================================
   5. SHARED PROTOTYPE SETTINGS CARDS & ROWS
   ============================================================================ */

@Composable
private fun SubPageTopBar(title: String, onBack: () -> Unit) {
    val colors = LocalManbanColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.headerStuckBg)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = 20.dp)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.75.dp).background(colors.headerHairline))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalManbanColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 4.dp),
        )
        MineCardContainer(content = content)
    }
}

@Composable
private fun MineCardContainer(content: @Composable () -> Unit) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Lg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 4.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.28f else 0.05f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.28f else 0.05f),
            )
            .clip(shape)
            .background(colors.cardSolid)
            .border(1.dp, colors.cardBorder, shape),
    ) {
        content()
    }
}

@Composable
private fun RowHairline() {
    val colors = LocalManbanColors.current
    HorizontalDivider(color = colors.divider, thickness = 0.75.dp, modifier = Modifier.padding(start = ManbanSpace.SettingsDividerStart))
}

@Composable
private fun ProtoRowItem(
    icon: ManbanIconKey,
    iconStyle: Icons,
    title: String,
    subtitle: String,
    tail: String,
    brandDots: List<Color>? = null,
    highlightDot: Boolean = false,
    tailHighlight: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
    ) {
        RowIconBadge(icon = icon, style = iconStyle, boxSize = ManbanSize.Md)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xxs),
        ) {
            if (highlightDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444)),
                )
            }
            if (!brandDots.isNullOrEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(end = ManbanSpace.Xxs),
                ) {
                    brandDots.forEach { dot ->
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
                    }
                }
            }
            if (tail.isNotEmpty()) {
                Text(
                    text = tail,
                    fontSize = 12.5.sp,
                    fontWeight = if (tailHighlight) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (tailHighlight) colors.accent else colors.textSecondary,
                )
            }
            ManbanGlyph(ManbanIconKey.CHEVRON_RIGHT, colors.textMuted, size = ManbanSize.Xs)
        }
    }
}

@Composable
private fun ProtoSwitchRow(
    icon: ManbanIconKey,
    iconStyle: Icons,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
    ) {
        RowIconBadge(icon = icon, style = iconStyle, boxSize = ManbanSize.Md)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ProtoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SelectChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Sm)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    accent.copy(alpha = if (colors.isDark) 0.16f else 0.09f)
                } else {
                    colors.inputBg
                },
            )
            .border(
                width = if (selected) 1.25.dp else 0.75.dp,
                color = if (selected) accent else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) accent else colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
