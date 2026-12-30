package com.manbansanhe.app.ui.screen.mine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.extras.CheckInDayRecord
import com.manbansanhe.app.data.prefs.ReadingHeatCell
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.buildReadingInsightsSummary
import com.manbansanhe.app.data.prefs.formatDurationZh
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.formatFriendlyError
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class ManjiHeatmapMode(val label: String) {
    READING("阅读"),
    CHECKIN("签到"),
}

/**
 * 「漫迹」—— 每日签到 + 阅读统计二合一页面：
 * 1. 顶部今日双源签到卡（JM天堂 + 哔咔漫画，支持一键双签与严格失败守卫）；
 * 2. 二合一近 12 周热力图（「阅读 | 签到」双模式切换，点选任意日期同时展示阅读时长与签到状态）；
 * 3. 2×2 阅读总览 Bento 卡（累计时长 / 累计翻页 / 已读完作品 / 连续活跃）；
 * 4. 三源阅读分布条 + 偏好标签 Top 10（点标签直达搜索）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingStatsScreen(
    onBack: () -> Unit,
    onSearchTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }

    val snapshot by ReadingStatsStore.snapshot.collectAsState()
    val summary = remember(snapshot) { buildReadingInsightsSummary(snapshot) }

    val checkInSummary by remember(graph) {
        graph?.checkInStore?.summary ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val authRecords by remember(graph) {
        graph?.authVault?.records ?: kotlinx.coroutines.flow.flowOf(emptyMap())
    }.collectAsState(initial = emptyMap())

    LaunchedEffect(graph) {
        graph?.checkInStore?.refreshForCurrentDate()
    }

    val jmLoggedIn = authRecords[ChannelKey(Source.JM, Realm.STANDARD)]?.isLoggedIn == true
    val picaLoggedIn = authRecords[ChannelKey(Source.PICA, Realm.STANDARD)]?.isLoggedIn == true
    val jmChecked = checkInSummary?.jmCheckedToday == true
    val picaChecked = checkInSummary?.picaCheckedToday == true

    var busySource by remember { mutableStateOf<Source?>(null) }
    var batchBusy by remember { mutableStateOf(false) }
    var heatmapMode by remember { mutableStateOf(ManjiHeatmapMode.READING) }
    var selectedCell by remember { mutableStateOf<ReadingHeatCell?>(null) }

    val todayIso = remember { LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) }
    val todayLabel = remember(checkInSummary?.todayDate) {
        (checkInSummary?.todayDate ?: LocalDate.now()).format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
    }
    val checkInDaysByKey: Map<String, CheckInDayRecord> = checkInSummary?.daysByKey ?: emptyMap()

    fun triggerSingleCheckIn(source: Source) {
        val g = graph ?: return
        if (busySource != null || batchBusy) return
        busySource = source
        scope.launch {
            val res = if (source == Source.JM) {
                g.sourceExtras.checkInJm()
            } else {
                g.sourceExtras.punchInPica()
            }
            busySource = null
            res.onSuccess { msg ->
                GlobalFeedbackBus.toast(msg, FeedbackTone.SUCCESS, durationMs = 2800L)
            }.onFailure { err ->
                val friendly = formatFriendlyError(err.message, source)
                GlobalFeedbackBus.toast(friendly.toastMessage, FeedbackTone.WARNING, durationMs = 3600L)
            }
        }
    }

    fun triggerAllCheckIn() {
        val g = graph ?: return
        if (busySource != null || batchBusy) return
        val targets = buildList {
            if (jmLoggedIn && !jmChecked) add(Source.JM)
            if (picaLoggedIn && !picaChecked) add(Source.PICA)
        }
        if (targets.isEmpty()) return
        batchBusy = true
        scope.launch {
            val okSources = mutableListOf<String>()
            val failSources = mutableListOf<String>()
            for (src in targets) {
                busySource = src
                val res = if (src == Source.JM) g.sourceExtras.checkInJm() else g.sourceExtras.punchInPica()
                if (res.isSuccess) okSources.add(src.shortNameZh()) else failSources.add(src.shortNameZh())
            }
            busySource = null
            batchBusy = false
            val msg = when {
                okSources.isNotEmpty() && failSources.isEmpty() ->
                    "${okSources.joinToString("、")} 今日签到完成"
                okSources.isNotEmpty() ->
                    "${okSources.joinToString("、")} 已签；${failSources.joinToString("、")} 失败（请检查网络/代理）"
                else ->
                    "${failSources.joinToString("、")} 签到失败，请检查网络或代理后重试"
            }
            GlobalFeedbackBus.toast(
                message = msg,
                tone = when {
                    failSources.isEmpty() -> FeedbackTone.SUCCESS
                    okSources.isNotEmpty() -> FeedbackTone.WARNING
                    else -> FeedbackTone.DANGER
                },
                durationMs = 3600L,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding(),
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.PageHorizontal, vertical = ManbanSpace.Xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.BACK, colors.textPrimary, size = 18.dp)
                }
                Text("漫迹", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
            }
            Text(
                text = "清零统计",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textMuted,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        GlobalFeedbackBus.confirm(
                            title = "清空阅读统计？",
                            message = "仅清空本地时长、阅读热力图与标签偏好计数，不会影响你的历史签到、收藏与阅读进度。",
                            confirmLabel = "确认清空",
                            dangerous = true,
                            onConfirm = {
                                ReadingStatsStore.clearAll()
                                selectedCell = null
                                GlobalFeedbackBus.toast("阅读统计已清零", FeedbackTone.SUCCESS)
                            },
                        )
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = ManbanSpace.PageHorizontal,
                end = ManbanSpace.PageHorizontal,
                top = ManbanSpace.Xs,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
        ) {
            // 1. 首屏顶部 · 今日双源签到卡（JM天堂 + 哔咔漫画，支持一键双签）
            item(key = "manji_checkin_card") {
                val cardShape = RoundedCornerShape(ManbanRadius.Lg)
                val canBatch = (jmLoggedIn && !jmChecked) || (picaLoggedIn && !picaChecked)
                val checkInStreak = checkInSummary?.currentStreak ?: 0
                val checkInTotal = checkInSummary?.totalDays ?: 0
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("今日签到", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                            Text(
                                text = "$todayLabel · 连签 ${checkInStreak}天 · 累计 ${checkInTotal}天",
                                fontSize = 11.5.sp,
                                color = colors.textMuted,
                            )
                        }
                        if (canBatch) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(enabled = !batchBusy && busySource == null) { triggerAllCheckIn() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = if (batchBusy) "签到中…" else if (jmLoggedIn && !jmChecked && picaLoggedIn && !picaChecked) "一键双签" else "立即签到",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.onAccent,
                                )
                            }
                        } else if (jmChecked && picaChecked) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(BrandColors.Eh.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "✓ 今日全签",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BrandColors.Eh,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ManjiCheckInTile(
                            title = "JM天堂",
                            subtitle = when {
                                !jmLoggedIn -> "请先在「我的」登录"
                                jmChecked -> checkInSummary?.todayRewards?.get(Source.JM) ?: "今日已签"
                                else -> "领 JCoin 与经验"
                            },
                            dotColor = BrandColors.Jm,
                            loggedIn = jmLoggedIn,
                            checkedToday = jmChecked,
                            busy = busySource == Source.JM,
                            onClick = {
                                if (!jmLoggedIn) {
                                    GlobalFeedbackBus.toast("请先在「我的」页登录 JM天堂 账号", FeedbackTone.INFO)
                                } else {
                                    triggerSingleCheckIn(Source.JM)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ManjiCheckInTile(
                            title = "哔咔漫画",
                            subtitle = when {
                                !picaLoggedIn -> "请先在「我的」登录"
                                picaChecked -> checkInSummary?.todayRewards?.get(Source.PICA) ?: "今日已打卡"
                                else -> "领骑士经验值"
                            },
                            dotColor = BrandColors.Pica,
                            loggedIn = picaLoggedIn,
                            checkedToday = picaChecked,
                            busy = busySource == Source.PICA,
                            onClick = {
                                if (!picaLoggedIn) {
                                    GlobalFeedbackBus.toast("请先在「我的」页登录哔咔漫画账号", FeedbackTone.INFO)
                                } else {
                                    triggerSingleCheckIn(Source.PICA)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text(
                        text = "仅服务端真实确认后记入本地；E站无每日签到接口。",
                        fontSize = 10.5.sp,
                        color = colors.textMuted,
                    )
                }
            }

            // 2. 二合一 · 近 12 周热力图（「阅读 | 签到」双模式切换，点选任意日期同时展示阅读与签到详情）
            item(key = "manji_unified_heatmap") {
                val cardShape = RoundedCornerShape(ManbanRadius.Lg)
                val detailText = remember(selectedCell, checkInDaysByKey) {
                    val cell = selectedCell ?: return@remember "轻点任意方格，同时查看当日阅读与签到"
                    val rec = checkInDaysByKey[cell.date]
                    val readPart = if (cell.minutes > 0 || cell.pages > 0) {
                        "阅读 ${cell.minutes}分/${cell.pages}页"
                    } else {
                        "未阅读"
                    }
                    val jmDone = rec != null && Source.JM.name in rec.sources
                    val picaDone = rec != null && Source.PICA.name in rec.sources
                    val signPart = when {
                        jmDone && picaDone -> "已全签"
                        jmDone -> "JM 已签"
                        picaDone -> "哔咔已签"
                        else -> "未签到"
                    }
                    "${cell.date.removePrefix("${LocalDate.now().year}-")} · $readPart · $signPart"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("近 12 周足迹热力图", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                        // 阅读 | 签到 双段胶囊
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.inputBg)
                                .padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ManjiHeatmapMode.entries.forEach { mode ->
                                val active = heatmapMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) colors.accent else Color.Transparent)
                                        .clickable { heatmapMode = mode }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) colors.onAccent else colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = detailText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary,
                    )

                    // 12 列 × 7 行（每周一列）
                    val weeks = remember(summary.heatmapCells) { summary.heatmapCells.chunked(7) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weeks.forEach { week ->
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                week.forEach { cell ->
                                    val rec = checkInDaysByKey[cell.date]
                                    val cellColor = if (heatmapMode == ManjiHeatmapMode.READING) {
                                        when (cell.level) {
                                            0 -> colors.inputBg
                                            1 -> colors.accent.copy(alpha = if (colors.isDark) 0.28f else 0.22f)
                                            2 -> colors.accent.copy(alpha = if (colors.isDark) 0.50f else 0.45f)
                                            3 -> colors.accent.copy(alpha = if (colors.isDark) 0.76f else 0.72f)
                                            else -> colors.accent
                                        }
                                    } else {
                                        val jmDone = rec != null && Source.JM.name in rec.sources
                                        val picaDone = rec != null && Source.PICA.name in rec.sources
                                        when {
                                            jmDone && picaDone -> BrandColors.Eh
                                            jmDone -> BrandColors.Jm
                                            picaDone -> BrandColors.Pica
                                            else -> colors.inputBg
                                        }
                                    }
                                    val isSel = selectedCell?.date == cell.date
                                    val isToday = cell.date == todayIso
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(cellColor)
                                            .then(
                                                when {
                                                    isSel -> Modifier.border(1.3.dp, colors.textPrimary, RoundedCornerShape(4.dp))
                                                    isToday -> Modifier.border(1.dp, colors.accent, RoundedCornerShape(4.dp))
                                                    else -> Modifier
                                                },
                                            )
                                            .clickable { selectedCell = cell },
                                    )
                                }
                            }
                        }
                    }

                    // 底部图例
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (heatmapMode == ManjiHeatmapMode.READING) {
                            ManjiLegendDot(colors.inputBg, "0分")
                            Spacer(modifier = Modifier.width(8.dp))
                            ManjiLegendDot(colors.accent.copy(alpha = 0.28f), "轻读")
                            Spacer(modifier = Modifier.width(8.dp))
                            ManjiLegendDot(colors.accent.copy(alpha = 0.65f), "沉浸")
                            Spacer(modifier = Modifier.width(8.dp))
                            ManjiLegendDot(colors.accent, "35分+")
                        } else {
                            ManjiLegendDot(colors.inputBg, "未签")
                            Spacer(modifier = Modifier.width(8.dp))
                            ManjiLegendDot(BrandColors.Jm, "JM")
                            Spacer(modifier = Modifier.width(8.dp))
                            ManjiLegendDot(BrandColors.Pica, "哔咔")
                            Spacer(modifier = Modifier.width(8.dp))
                            ManjiLegendDot(BrandColors.Eh, "全签")
                        }
                    }
                }
            }

            // 3. 2×2 Bento 阅读总览卡
            item(key = "stats_bento") {
                val checkInStreak = checkInSummary?.currentStreak ?: 0
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatsMetricCard(
                            label = "累计阅读时长",
                            value = formatDurationZh(summary.totalSeconds),
                            sub = "今日 ${summary.todayMinutes} 分钟",
                            modifier = Modifier.weight(1f),
                        )
                        StatsMetricCard(
                            label = "累计翻页",
                            value = "${summary.totalPages} 页",
                            sub = "看过 ${summary.openedCount} 部作品",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatsMetricCard(
                            label = "已读完作品",
                            value = "${summary.completedCount} 本",
                            sub = "本地纯离线统计",
                            modifier = Modifier.weight(1f),
                        )
                        StatsMetricCard(
                            label = "连续活跃",
                            value = "${maxOf(summary.currentStreakDays, checkInStreak)} 天",
                            sub = "阅读 ${summary.currentStreakDays}天 · 连签 ${checkInStreak}天",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 4. 三源阅读分布
            item(key = "stats_sources") {
                val cardShape = RoundedCornerShape(ManbanRadius.Lg)
                val totalSrcSec = summary.sourceShare.values.sum().coerceAtLeast(1L)
                val hasSrcData = summary.sourceShare.values.any { it > 0L }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("三源阅读分布", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    if (hasSrcData) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(colors.inputBg),
                        ) {
                            Source.entries.forEach { src ->
                                val sec = summary.sourceShare[src] ?: 0L
                                if (sec > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(sec.toFloat() / totalSrcSec.toFloat())
                                            .fillMaxHeight()
                                            .background(src.brandColor()),
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Source.entries.forEach { src ->
                            val sec = summary.sourceShare[src] ?: 0L
                            val pct = if (hasSrcData) ((sec * 100L) / totalSrcSec).toInt() else 0
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(src.brandColor()),
                                    )
                                    Text(
                                        text = "${src.shortNameZh()} $pct%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                    )
                                }
                                Text(
                                    text = formatDurationZh(sec),
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                )
                            }
                        }
                    }
                }
            }

            // 5. 偏好标签 Top 10
            item(key = "stats_top_tags") {
                val cardShape = RoundedCornerShape(ManbanRadius.Lg)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("偏好标签 Top 10", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    if (summary.topTags.isEmpty()) {
                        Text(
                            text = "翻看几本漫画后，这里会自动统计你最常看的标签偏好（轻点可直达搜索）",
                            fontSize = 12.sp,
                            color = colors.textMuted,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            summary.topTags.forEachIndexed { idx, (tag, cnt) ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (idx < 3) colors.accent.copy(alpha = 0.14f) else colors.inputBg)
                                        .border(
                                            0.75.dp,
                                            if (idx < 3) colors.accent.copy(alpha = 0.36f) else colors.divider,
                                            CircleShape,
                                        )
                                        .clickable { onSearchTag(tag) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = tag,
                                        fontSize = 12.sp,
                                        fontWeight = if (idx < 3) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (idx < 3) colors.accent else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$cnt",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManjiCheckInTile(
    title: String,
    subtitle: String,
    dotColor: Color,
    loggedIn: Boolean,
    checkedToday: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val tileShape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val clickable = !checkedToday && !busy
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && loggedIn && clickable) 0.975f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "manji_checkin_tile_scale",
    )

    // 亮暗双态视觉层次：
    // - 已登录待签（激活主角）：极轻品牌微光底 + 清晰细边 + 品牌微胶囊「去签」
    // - 今日已签（完成态）：柔和翡翠浅底 + 翡翠细边 + 「✓ 已签」
    // - 未登录（静默态）：通透浅灰纸底（修复原先 inputBg.copy(alpha = 0.7f) 把 4% 黑底拉爆为 70% 炭黑的问题）+ 柔和降噪前景
    val bg = when {
        checkedToday -> BrandColors.Eh.copy(alpha = if (colors.isDark) 0.14f else 0.08f)
        !loggedIn -> if (colors.isDark) Color(0x0AFFFFFF) else Color(0xFFF6F6F8)
        pressed -> dotColor.copy(alpha = if (colors.isDark) 0.14f else 0.09f)
        else -> dotColor.copy(alpha = if (colors.isDark) 0.09f else 0.045f)
    }
    val borderColor = when {
        checkedToday -> BrandColors.Eh.copy(alpha = if (colors.isDark) 0.36f else 0.32f)
        !loggedIn -> colors.divider
        pressed -> dotColor.copy(alpha = 0.50f)
        else -> dotColor.copy(alpha = if (colors.isDark) 0.34f else 0.26f)
    }
    val borderWidth = if (loggedIn) 1.dp else 0.75.dp
    val badgeBg = when {
        busy -> dotColor.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
        checkedToday -> BrandColors.Eh.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
        !loggedIn -> if (colors.isDark) Color(0x12FFFFFF) else Color(0x0B18181B)
        else -> dotColor.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
    }
    val badgeFg = when {
        busy -> dotColor
        checkedToday -> BrandColors.Eh
        !loggedIn -> colors.textMuted
        else -> dotColor
    }
    val badgeLabel = when {
        busy -> "签到中"
        checkedToday -> "✓ 已签"
        !loggedIn -> "未登录"
        else -> "去签"
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(tileShape)
            .background(bg)
            .border(borderWidth, borderColor, tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = clickable,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (loggedIn) dotColor else dotColor.copy(alpha = 0.38f)),
                )
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (loggedIn) colors.textPrimary else colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badgeLabel,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = subtitle,
            fontSize = 10.5.sp,
            color = if (loggedIn) colors.textSecondary else colors.textMuted.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ManjiLegendDot(color: Color, label: String) {
    val colors = LocalManbanColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Text(label, fontSize = 10.sp, color = colors.textMuted)
    }
}

@Composable
private fun StatsMetricCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Lg)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.cardSolid)
            .border(0.75.dp, colors.cardBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(sub, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
