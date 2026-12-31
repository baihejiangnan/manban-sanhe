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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
            // Signature 3-Petal Account Stage Card (无白边玻璃质感花瓣)
            item(key = "account_stage") {
                AccountStageCard(
                    bloomed = bloomed,
                    accounts = accounts,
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
                            readingInsights.totalSeconds > 0L -> formatDurationZh(readingInsights.totalSeconds)
                            checkInSummary.currentStreak > 0 -> "连签${checkInSummary.currentStreak}天"
                            else -> "签到 · 时长"
                        }
                        ProtoRowItem(
                            icon = ManbanIconKey.STAR_FILLED,
                            iconStyle = iconStyle,
                            title = "漫迹",
                            subtitle = "",
                            tail = "$signPart · $timePart",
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

    // Account quick sheet when tapping one of the 3 liquid-glass petals (真实账号 / 网页一键登录 / 站内工具)
    activeAccountSource?.let { src ->
        val acc = accounts[src]!!
        val isRealSrc = realModes[src] ?: true
        var usernameInput by remember(src) { mutableStateOf("") }
        var passwordInput by remember(src) { mutableStateOf("") }
        var cookieInput by remember(src) { mutableStateOf("") }
        var showManualCookie by remember(src) { mutableStateOf(false) }
        var authBusy by remember(src) { mutableStateOf(false) }
        var toolBusy by remember(src) { mutableStateOf(false) }
        var authFeedback by remember(src) { mutableStateOf<String?>(null) }
        var authFeedbackSuccess by remember(src) { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { activeAccountSource = null },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(src.brandColor(isEx)),
                        )
                        Text(
                            text = if (src == Source.EH) "${src.stageNameZh(isEx)} · 账号与词库" else "${src.stageNameZh(isEx)} · 账号",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = if (acc.loggedIn) acc.username else "未登录",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (acc.loggedIn) BrandColors.Eh else colors.textMuted,
                    )
                }

                // E站专属生态增强区：中文标签动态词库 + Image Limits 配额查询
                if (src == Source.EH && isRealSrc) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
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
                                        else -> "未下载词库（不内置硬编码词表，按需下载）"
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
                                    .background(BrandColors.Eh.copy(alpha = 0.14f))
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
                                    color = BrandColors.Eh,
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
                                    color = BrandColors.Eh,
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

                if (isRealSrc && !acc.loggedIn) {
                    if (src == Source.EH) {
                        Button(
                            onClick = { ehWebLoginOpen = true },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Eh,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            Text("网页一键登录（自动抓取 Cookie）", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (showManualCookie) "收起手动粘贴 Cookie ▴" else "高级：手动粘贴 Cookie ▾",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .clickable { showManualCookie = !showManualCookie }
                                .padding(vertical = 2.dp),
                        )
                        if (showManualCookie) {
                            OutlinedTextField(
                                value = cookieInput,
                                onValueChange = { cookieInput = it; authFeedback = null },
                                label = { Text("粘贴 E站 Cookie（含 ipb_member_id 与 ipb_pass_hash）", fontSize = 12.sp) },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it; authFeedback = null },
                            label = { Text(if (src == Source.PICA) "哔咔账号 / 邮箱" else "JM 账号", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it; authFeedback = null },
                            label = { Text("密码", fontSize = 12.sp) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                authFeedback?.let { tip ->
                    Text(
                        text = tip,
                        fontSize = 12.sp,
                        color = if (authFeedbackSuccess) BrandColors.Eh else BrandColors.Danger,
                        fontWeight = FontWeight.Medium,
                    )
                }

                val showPrimaryAuthBtn = !(isRealSrc && !acc.loggedIn && src == Source.EH && !showManualCookie)
                if (showPrimaryAuthBtn) {
                    Button(
                        enabled = !authBusy,
                        onClick = {
                            if (!isRealSrc) {
                                onIntent(MineIntent.ToggleAccount(src, !acc.loggedIn, acc.routeLabel.substringBefore(" ·")))
                                activeAccountSource = null
                                return@Button
                            }
                            val key = ChannelKey(src, if (src == Source.EH && isEx) Realm.EX else Realm.STANDARD)
                            if (acc.loggedIn) {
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
                                if (usernameInput.isBlank() || passwordInput.isBlank()) {
                                    authFeedbackSuccess = false
                                    authFeedback = "请输入账号与密码"
                                    return@Button
                                }
                                authBusy = true
                                authFeedback = null
                                scope.launch {
                                    val res = when (src) {
                                        Source.JM -> graph.realJmSource.login(usernameInput, passwordInput)
                                        Source.PICA -> graph.realPicaSource.login(usernameInput, passwordInput)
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
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (acc.loggedIn) colors.inputBg else src.brandColor(isEx),
                            contentColor = if (acc.loggedIn) colors.textPrimary else Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text(
                            text = when {
                                authBusy -> "登录中…"
                                acc.loggedIn -> "退出登录并清除凭据"
                                !isRealSrc -> "演示登录"
                                src == Source.EH -> "保存粘贴的 Cookie 并解锁"
                                else -> "加密登录"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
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
private fun AccountStageCard(
    bloomed: Boolean,
    accounts: Map<Source, SourceAccount>,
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
    val onlineCount = listOf(jmAcc, picaAcc, ehAcc).count { it.loggedIn }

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
                MiniAccountChip("JM", BrandColors.Jm, jmAcc.loggedIn)
                MiniAccountChip("哔咔", BrandColors.Pica, picaAcc.loggedIn)
                MiniAccountChip(if (isEx) "Ex站" else "E站", Source.EH.brandColor(isEx), ehAcc.loggedIn)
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

        // 3 片无白边液态玻璃椭圆花瓣：先画全部玻璃椭圆，再统一叠最顶层右对齐纯文字（零遮挡、零白边）
        if (bloomProgress > 0.02f) {
            val scaleFactor = (stageW.value / 362f).coerceIn(0.86f, 1.15f)
            val petals = listOf(
                GlassPetalSpec(
                    source = Source.JM,
                    title = "JM天堂",
                    sub = "${if (jmAcc.loggedIn) "已登录" else "未登录"}  ·  ${jmAcc.routeLabel}",
                    online = jmAcc.loggedIn,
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
                    sub = "${if (picaAcc.loggedIn) "已登录" else "未登录"}  ·  ${picaAcc.routeLabel}",
                    online = picaAcc.loggedIn,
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
                    sub = "${if (ehAcc.loggedIn) "已登录" else "未登录"}  ·  ${if (isEx) "里站" else "表站"}",
                    online = ehAcc.loggedIn,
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
                    color = BrandColors.Jm.copy(alpha = if (jmAcc.loggedIn) 1f else 0.24f),
                    startAngle = 2f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Mid arc: Pica pink (32°..57°)
                drawArc(
                    color = BrandColors.Pica.copy(alpha = if (picaAcc.loggedIn) 1f else 0.24f),
                    startAngle = 32f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Bottom-left arc: EH emerald (62°..88°)
                drawArc(
                    color = Source.EH.brandColor(isEx).copy(alpha = if (ehAcc.loggedIn) 1f else 0.24f),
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
                    text = "$onlineCount/3 在线",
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
    val color = spec.color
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
                alpha = progress.coerceIn(0f, 1f)
            }
            .shadow(
                elevation = if (colors.isDark) 10.dp else 7.dp,
                shape = OvalPetalShape,
                ambientColor = color.copy(alpha = 0.20f),
                spotColor = color.copy(alpha = 0.24f),
            )
            .clip(OvalPetalShape)
            // 无白边液态玻璃质感：品牌色斜向渐变底 + 左上镜面反光 + 右下同色沉光
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(
                            color.copy(alpha = if (colors.isDark) 0.20f else 0.12f),
                            color.copy(alpha = if (colors.isDark) 0.34f else 0.24f),
                            color.copy(alpha = if (colors.isDark) 0.48f else 0.38f),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                val hc = Offset(w * 0.42f, h * 0.18f)
                scale(scaleX = 1f, scaleY = 0.32f, pivot = hc) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.38f), Color.Transparent),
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
                        listOf(color.copy(alpha = if (colors.isDark) 0.30f else 0.20f), Color.Transparent),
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
                    .background(if (spec.online) spec.color else spec.color.copy(alpha = 0.42f)),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = spec.title,
                color = colors.textPrimary,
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
            color = colors.textSecondary,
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
private fun MiniAccountChip(label: String, color: Color, online: Boolean) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (online) color.copy(alpha = if (colors.isDark) 0.22f else 0.12f) else colors.inputBg)
            .border(1.dp, if (online) color.copy(alpha = 0.30f) else colors.divider, CircleShape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (online) color else Color.Transparent)
                .border(1.5.dp, if (online) Color.Transparent else color.copy(alpha = 0.45f), CircleShape),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (online) colors.textPrimary else colors.textMuted,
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
                            tail = p.icons.labelZh(),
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
                if (matches("其他", "评论", "关于", "致谢", "字体", "版本")) {
                    SettingsSection(title = "其他") {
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
                            tail = "v0.2",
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
        ModalBottomSheet(onDismissRequest = { searchPlacementSheetOpen = false }, containerColor = colors.glassStrong) {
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
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Pill))
                                    .background(colors.accent)
                                    .padding(horizontal = ManbanSpace.Sm, vertical = 4.dp),
                            ) {
                                Text("当前", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Md))
            }
        }
    }

    // Sheet: 三合一「屏幕防窥保护」弹窗
    if (screenGuardSheetOpen && settings != null) {
        ModalBottomSheet(onDismissRequest = { screenGuardSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Text("屏幕防窥保护", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text(
                    text = "开启「后台防窥」将在切入多任务瞬间自动铺上磨砂模糊幕（木鱼伪装时直接切木鱼）；仅开启「防截屏保护」时启用系统硬件级黑灰屏拦截。",
                    fontSize = 11.5.sp,
                    color = colors.textMuted,
                )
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
                        subtitle = "切屏或熄屏后自动全屏模糊",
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
                        subtitle = "系统级隐藏多任务预览（OriginOS 偏好毛玻璃可关此项并在系统多任务菜单开「模糊预览」）",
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

    // Sheet: 二合一「离线下载策略」弹窗（仅 Wi-Fi + 同时下载任务上限）
    if (downloadPolicySheetOpen) {
        val dlPolicy by DownloadPolicyStore.prefs.collectAsState()
        ModalBottomSheet(onDismissRequest = { downloadPolicySheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("离线下载策略", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text(
                        text = "控制书架与详情页的离线缓存任务行为；进入漫画预加载页数可在阅读器底部「设置」中随时调节。",
                        fontSize = 12.sp,
                        color = colors.textMuted,
                    )
                }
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
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) colors.accent else colors.inputBg)
                                    .clickable { DownloadPolicyStore.setMaxConcurrentTasks(n) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${n} 本",
                                    fontSize = 12.sp,
                                    fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                )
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
                        subtitle = "移动网络下自动暂停离线下载队列，避免消耗流量",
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
        ModalBottomSheet(onDismissRequest = { backupSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("备份与恢复", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text(
                        text = "包含书架收藏、阅读进度、章节标记与外观偏好，不含应用锁密码与代理凭据。",
                        fontSize = 12.sp,
                        color = colors.textMuted,
                    )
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
        ModalBottomSheet(onDismissRequest = { glassSheetOpen = false }, containerColor = colors.glassStrong) {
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
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Pill))
                                    .background(colors.accent)
                                    .padding(horizontal = ManbanSpace.Sm, vertical = 4.dp),
                            ) {
                                Text("当前", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ManbanSpace.Sm))
            }
        }
    }

    // Sheet 2: Icon Style Visual Selector (3 styles)
    if (iconStyleSheetOpen && settings != null) {
        val p = settings.portable
        ModalBottomSheet(onDismissRequest = { iconStyleSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("设置图标风格", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Icons.entries.forEach { st ->
                    val selected = p.icons == st
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) colors.accentSoft else colors.cardSolid)
                            .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else colors.cardBorder, RoundedCornerShape(15.dp))
                            .clickable {
                                onIntent(MineIntent.Appearance(p.theme, p.palette, st, p.splash, settings.lightFrost))
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RowIconBadge(ManbanIconKey.THEME, st)
                            RowIconBadge(ManbanIconKey.MOTION, st)
                            RowIconBadge(ManbanIconKey.SOURCES, st)
                            Text(st.labelZh(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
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
        ModalBottomSheet(onDismissRequest = { gridSheetOpen = false }, containerColor = colors.glassStrong) {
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrong,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
        included = true,
        apiRoute = "default",
        imageRoute = "default",
        quality = Quality.HIGH,
        original = false,
        parallel = if (activeSource == Source.EH) 2 else 2,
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

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("线路与独立网络通道", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = 0.14f))
                        .border(1.dp, colors.accent.copy(alpha = 0.32f), CircleShape)
                        .clickable(onClick = onOpenRouteProbe)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.HOTFIX, colors.accent, size = 12.dp)
                    Text("测速与优选", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                }
            }

            // 三合一数据源快捷总开关 + 实时网络环境检查与提示
            val netCtx = LocalContext.current
            val netScope = rememberCoroutineScope()
            val netGraph = remember(netCtx) { (netCtx.applicationContext as ManbanApp).graph }
            val realModesMap by netGraph.configStore.realSourceEnabled.collectAsState()
            val authMap by netGraph.authVault.records.collectAsState()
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
                        val r = netGraph.probeSourceNetwork(s, settings.realm)
                        sourceProbeMap = sourceProbeMap + (s to r)
                        probingSources = probingSources - s
                    }
                }
            }

            LaunchedEffect(Unit) {
                val enabledList = Source.entries.filter { s -> settings.sources[s]?.included != false }
                runEnvCheckFor(enabledList)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.inputBg)
                    .border(0.75.dp, colors.divider, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("启用的数据源", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text(
                        text = if (probingSources.isNotEmpty()) "网络环境检测中…" else "未登录默认关闭 · 点击复检",
                        fontSize = 10.5.sp,
                        color = colors.textMuted,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = probingSources.isEmpty()) {
                                val enabledList = Source.entries.filter { s -> settings.sources[s]?.included != false }
                                runEnvCheckFor(enabledList)
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val enabledCount = Source.entries.count { s -> settings.sources[s]?.included != false }
                    Source.entries.forEach { s ->
                        val srcPrefs = settings.sources[s] ?: com.manbansanhe.app.contract.SourcePrefs(
                            included = s == Source.JM,
                            apiRoute = "default",
                            imageRoute = "default",
                            quality = Quality.HIGH,
                            original = false,
                            parallel = 2,
                            proxy = ProxyPolicy.FollowSystem,
                        )
                        val isOn = srcPrefs.included
                        val isLogged = when (s) {
                            Source.JM -> authMap[ChannelKey(Source.JM, Realm.STANDARD)]?.isLoggedIn == true
                            Source.PICA -> authMap[ChannelKey(Source.PICA, Realm.STANDARD)]?.isLoggedIn == true
                            Source.EH -> authMap[ChannelKey(Source.EH, Realm.STANDARD)]?.isLoggedIn == true ||
                                authMap[ChannelKey(Source.EH, Realm.EX)]?.isLoggedIn == true
                        }
                        val probe = sourceProbeMap[s]
                        val isProbing = s in probingSources
                        val brand = s.brandColor(settings.realm == Realm.EX)
                        val chipShape = RoundedCornerShape(11.dp)

                        val statusLabel = when {
                            !isOn && !isLogged && (s == Source.PICA || s == Source.EH) -> "未登录·停用"
                            !isOn -> "已停用"
                            isProbing -> "检测中…"
                            !deviceOnline -> "无网络"
                            probe != null && probe.reachable -> "畅通 ${probe.latencyMs}ms"
                            probe != null && !probe.reachable -> if (s == Source.EH) "需代理" else "连接受限"
                            else -> "已启用"
                        }
                        val statusColor = when {
                            !isOn -> colors.textMuted.copy(alpha = 0.72f)
                            isProbing -> colors.textSecondary
                            !deviceOnline || (probe != null && !probe.reachable) -> BrandColors.Warning
                            probe != null && probe.reachable -> BrandColors.Eh
                            else -> brand
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(chipShape)
                                .background(
                                    if (isOn) brand.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
                                    else colors.cardSolid.copy(alpha = if (colors.isDark) 0.45f else 0.72f),
                                )
                                .border(
                                    width = if (isOn) 1.dp else 0.75.dp,
                                    color = if (isOn) brand.copy(alpha = 0.40f) else colors.divider,
                                    shape = chipShape,
                                )
                                .clickable {
                                    if (isOn && enabledCount <= 1) {
                                        GlobalFeedbackBus.toast("至少需保留 1 个启用数据源", FeedbackTone.INFO)
                                        return@clickable
                                    }
                                    val nextIncluded = !isOn
                                    if (s == activeSource) included = nextIncluded
                                    onSaveSource(s, srcPrefs.copy(included = nextIncluded), settings.realm)
                                    if (nextIncluded) {
                                        if (!isLogged && s == Source.PICA) {
                                            GlobalFeedbackBus.toast("已启用哔咔，请记得在「我的」登录账号", FeedbackTone.INFO, durationMs = 3000L)
                                        }
                                        runEnvCheckFor(listOf(s))
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isOn) brand else colors.textMuted.copy(alpha = 0.40f)),
                                )
                                Text(
                                    text = s.shortNameZh(),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isOn) colors.textPrimary else colors.textMuted,
                                )
                            }
                            Text(
                                text = statusLabel,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 实时网络环境异常诊断横幅（仅当离线或已启用源检测到直连受限时展示，不多余打扰）
                val blockedEnabledSources = Source.entries.filter { s ->
                    settings.sources[s]?.included != false && sourceProbeMap[s]?.reachable == false
                }
                if (!deviceOnline || blockedEnabledSources.isNotEmpty()) {
                    val bannerText = when {
                        !deviceOnline -> "当前设备未联网，请检查 Wi-Fi 或移动数据。"
                        Source.EH in blockedEnabledSources && blockedEnabledSources.size == 1 ->
                            "当前网络直连 E站 受限，建议开启代理或在下方配置独立 HTTP 代理。"
                        else -> {
                            val names = blockedEnabledSources.joinToString("、") { it.shortNameZh() }
                            "检测到 ${names} 当前网络直连受限，建议开启代理或点击右上角「测速与优选」切换线路。"
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BrandColors.Warning.copy(alpha = if (colors.isDark) 0.16f else 0.11f))
                            .border(0.75.dp, BrandColors.Warning.copy(alpha = 0.34f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(BrandColors.Warning),
                        )
                        Text(
                            text = bannerText,
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Source switcher tabs

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Source.entries.forEach { s ->
                    SelectChip(s.fullNameZh(realm == Realm.EX), activeSource == s, s.brandColor(realm == Realm.EX)) {
                        activeSource = s
                    }
                }
            }

            // 真实站点 / 离线演示 按源一键切换（无代理时随时可切演示）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("连接真实站点", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                ProtoSwitch(
                    checked = curRealMode,
                    onCheckedChange = { enabled ->
                        netGraph.configStore.setRealMode(activeSource, enabled)
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("参与首页三源聚合", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                ProtoSwitch(
                    checked = included,
                    onCheckedChange = { next ->
                        val otherEnabled = Source.entries.any { s -> s != activeSource && settings.sources[s]?.included != false }
                        if (!next && !otherEnabled) {
                            GlobalFeedbackBus.toast("至少需保留 1 个启用数据源", FeedbackTone.INFO)
                        } else {
                            included = next
                        }
                    },
                )
            }

            if (activeSource == Source.EH) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("表站 E-Hentai", realm == Realm.STANDARD, BrandColors.Eh) { realm = Realm.STANDARD }
                    SelectChip("里站 ExHentai", realm == Realm.EX, BrandColors.Ex) { realm = Realm.EX }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("优先加载原图（强制低并发保护）", fontSize = 13.sp, color = colors.textPrimary)
                    ProtoSwitch(checked = original, onCheckedChange = { original = it })
                }
            }

            if (activeSource == Source.JM || activeSource == Source.PICA) {
                Text("API 分流线路", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                val routeChoices = if (activeSource == Source.JM) {
                    listOf("自动优选" to "AUTO", "分流 1" to "route1", "分流 2" to "route2", "分流 3" to "route3")
                } else {
                    listOf("分流 1" to "channel1", "分流 2" to "channel2", "分流 3" to "channel3")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    routeChoices.forEach { (label, code) ->
                        val selected = apiRoute.equals(code, ignoreCase = true) ||
                            (code == "AUTO" && (apiRoute == "default" || apiRoute.isBlank())) ||
                            (activeSource == Source.PICA && code == "channel1" && (apiRoute == "default" || apiRoute == "AUTO" || apiRoute.isBlank()))
                        SelectChip(label, selected, activeSource.brandColor()) {
                            apiRoute = code
                        }
                    }
                }
            }

            if (activeSource == Source.PICA) {
                Text("哔咔图片画质", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quality.entries.forEach { q ->
                        SelectChip(q.name, quality == q, BrandColors.Pica) { quality = q }
                    }
                }
            }

            if (activeSource != Source.EH) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("独立并发线程数", fontSize = 13.sp, color = colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4).forEach { n ->
                            SelectChip("$n", parallel == n, activeSource.brandColor()) { parallel = n }
                        }
                    }
                }
            }

            Text("独立代理策略（绝不串源）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("跟随 VPN", proxyMode == "SYSTEM", activeSource.brandColor(realm == Realm.EX)) { proxyMode = "SYSTEM" }
                SelectChip("HTTP 代理", proxyMode == "HTTP", activeSource.brandColor(realm == Realm.EX)) { proxyMode = "HTTP" }
                SelectChip("直连", proxyMode == "DIRECT", activeSource.brandColor(realm == Realm.EX)) { proxyMode = "DIRECT" }
            }

            if (proxyMode == "HTTP") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proxyHost,
                        onValueChange = { proxyHost = it },
                        label = { Text("Host") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f),
                    )
                    OutlinedTextField(
                        value = proxyPort,
                        onValueChange = { proxyPort = it.filter(Char::isDigit) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f),
                    )
                }
            }

            Button(
                onClick = {
                    val policy = when (proxyMode) {
                        "HTTP" -> ProxyPolicy.Http(proxyHost.trim().ifBlank { "127.0.0.1" }, (proxyPort.toIntOrNull() ?: 7890).coerceIn(1, 65535))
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
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = activeSource.brandColor(realm == Realm.EX), contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("保存 ${activeSource.shortNameZh()} 独立通道", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/* ============================================================================
   3. APP LOCK CONFIGURATION SHEET (All security fixes preserved 100%)
   ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppLockConfigSheet(
    lockInfo: com.manbansanhe.app.contract.LockInfo?,
    currentDisguise: Disguise = Disguise.DEFAULT,
    onDismiss: () -> Unit,
    onSubmit: (LockChange) -> Unit,
    onApplyDisguise: (Disguise) -> Unit = {},
) {
    val colors = LocalManbanColors.current
    var activeSegment by remember { mutableIntStateOf(0) } // 0 = 应用锁与胁迫, 1 = 图标与名称伪装
    var draftDisguise by remember(currentDisguise) { mutableStateOf(currentDisguise) }
    var previewCyberWoodfish by remember { mutableStateOf(false) }
    val currentlyEnabled = lockInfo?.method != null
    var method by remember(lockInfo) { mutableStateOf(lockInfo?.method ?: LockMethod.PIN) }
    var biometric by remember(lockInfo) { mutableStateOf(lockInfo?.biometric ?: false) }
    var step by remember { mutableIntStateOf(if (currentlyEnabled) 0 else 1) } // 0=verify current, 1=primary1, 2=primary2, 3=duress(opt)
    var currentSecret by remember { mutableStateOf<CharArray?>(null) }
    var firstPrimary by remember { mutableStateOf<CharArray?>(null) }
    var confirmedPrimary by remember { mutableStateOf<CharArray?>(null) }
    var statusTip by remember {
        mutableStateOf(if (currentlyEnabled) "请先输入当前主凭据以修改或关闭应用锁" else "设置新主凭据（第 1 次）")
    }

    DisposableEffect(Unit) {
        onDispose {
            currentSecret?.fill('\u0000')
            firstPrimary?.fill('\u0000')
            confirmedPrimary?.fill('\u0000')
        }
    }

    fun selectNewMethod(next: LockMethod) {
        if (method == next) return
        method = next
        firstPrimary?.fill('\u0000')
        firstPrimary = null
        confirmedPrimary?.fill('\u0000')
        confirmedPrimary = null
        if (step >= 1) {
            step = 1
            statusTip = "已切换锁定方式，请重新输入新主凭据（第 1 次）"
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("应用锁与伪装", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 14.dp)
                }
            }

            // 顶部双分段胶囊：应用锁与胁迫 | 图标与名称伪装
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.inputBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("应用锁与胁迫", "图标与名称伪装").forEachIndexed { idx, label ->
                    val selected = activeSegment == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) colors.cardSolid else Color.Transparent)
                            .clickable { activeSegment = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) colors.accent else colors.textSecondary,
                        )
                    }
                }
            }

            if (activeSegment == 1) {
                // Dark frosted live Android launcher preview card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1F2739), Color(0xFF131926))))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Android 桌面实时效果预览", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) "木鱼" else "Petalo",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = "切换桌面图标与名称，配合胁迫密码更隐蔽",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = Color(0xFFCBD5E1),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (draftDisguise == Disguise.WOODFISH) {
                            WoodfishEmblem(size = 56.dp)
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_app_petal_art),
                                contentDescription = "漫瓣 Petalo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(16.dp)),
                            )
                        }
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) "木鱼" else "Petalo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DisguiseOptionCard(
                        title = "漫瓣 · Petalo",
                        subtitle = "桌面显示 Petalo",
                        selected = draftDisguise == Disguise.DEFAULT,
                        accent = BrandColors.Eh,
                        icon = {
                            Image(
                                painter = painterResource(R.drawable.ic_app_petal_art),
                                contentDescription = "漫瓣 Petalo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        },
                        onClick = { draftDisguise = Disguise.DEFAULT },
                        modifier = Modifier.weight(1f),
                    )
                    DisguiseOptionCard(
                        title = "木鱼",
                        subtitle = "静心木鱼",
                        selected = draftDisguise == Disguise.WOODFISH,
                        accent = BrandColors.Eh,
                        icon = { WoodfishEmblem(size = 42.dp) },
                        onClick = { draftDisguise = Disguise.WOODFISH },
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = "开启木鱼伪装后，下次从桌面点「木鱼」启动将直接进入赛博木鱼；长按底部词条「心静」1.2 秒可隐蔽切回漫瓣。",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = colors.textMuted,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { previewCyberWoodfish = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                    ) {
                        Text("试敲木鱼", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                    }
                    Button(
                        onClick = { onApplyDisguise(draftDisguise) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.pillActiveBg,
                            contentColor = colors.pillActiveText,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp),
                    ) {
                        Text("应用伪装", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                return@Column
            }

            if (step == 1 && firstPrimary == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("数字密码", method == LockMethod.PIN, colors.accent) { selectNewMethod(LockMethod.PIN) }
                    SelectChip("图案锁", method == LockMethod.PATTERN, colors.accent) { selectNewMethod(LockMethod.PATTERN) }
                }
            }
            if (!currentlyEnabled || step >= 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("同时启用强生物识别（BiometricPrompt）", fontSize = 13.sp, color = colors.textPrimary)
                    ProtoSwitch(checked = biometric, onCheckedChange = { biometric = it })
                }
            }
            Text(statusTip, fontSize = 13.sp, color = colors.textSecondary)

            val onSecretEntered: (CharArray) -> Unit = { input ->
                when (step) {
                    0 -> {
                        currentSecret = input
                        step = 1
                        statusTip = "已记录当前凭据；请输入新主凭据（第 1 次），或点击下方关闭应用锁"
                    }
                    1 -> {
                        firstPrimary = input
                        step = 2
                        statusTip = "请再次确认新主凭据（第 2 次）"
                    }
                    2 -> {
                        val first = firstPrimary
                        if (first != null && first.contentEquals(input)) {
                            confirmedPrimary = input
                            step = 3
                            statusTip = "主凭据已确认！可选：输入同类型的「胁迫密码」进入木鱼，或直接保存"
                        } else {
                            input.fill('\u0000')
                            firstPrimary?.fill('\u0000')
                            firstPrimary = null
                            step = 1
                            statusTip = "两次输入不一致，请重新输入新主凭据"
                        }
                    }
                    3 -> {
                        val primary = confirmedPrimary
                        if (primary != null && primary.contentEquals(input)) {
                            input.fill('\u0000')
                            statusTip = "胁迫凭据不能与主凭据相同，请重新输入"
                        } else {
                            onSubmit(LockChange(currentSecret, method, primary, input, biometric))
                        }
                    }
                }
            }

            if (method == LockMethod.PIN) {
                PinKeypadInput(enabled = true, onSubmit = onSecretEntered)
            } else {
                PatternLockPad(enabled = true, onComplete = onSecretEntered)
            }

            if (step == 3 && confirmedPrimary != null) {
                Button(
                    onClick = { onSubmit(LockChange(currentSecret, method, confirmedPrimary, null, biometric)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("不设胁迫密码，直接保存")
                }
            }
            if (currentlyEnabled && currentSecret != null) {
                TextButton(
                    onClick = { onSubmit(LockChange(currentSecret, null, null, null, false)) },
                ) {
                    Text("关闭应用锁", color = BrandColors.Danger, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (previewCyberWoodfish) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { previewCyberWoodfish = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            com.manbansanhe.app.ui.screen.lock.CyberWoodfishScreen(
                onHoldTitle = { previewCyberWoodfish = false },
                modifier = Modifier.fillMaxSize(),
            )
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
                Text("v0.2 · Kotlin + Jetpack Compose", fontSize = 12.sp, color = colors.textMuted)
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
    selectedText: Color = Color.White,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(ManbanRadius.Sm))
            .background(if (selected) accent else colors.inputBg)
            .clickable(onClick = onClick)
            .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) selectedText else colors.textPrimary,
        )
    }
}
