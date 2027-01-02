package com.manbansanhe.app.ui.screen.bookshelf

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import com.manbansanhe.app.ui.designsystem.theme.BookshelfViewMode
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.BookshelfLayoutGrouping
import com.manbansanhe.app.data.prefs.BookshelfSortField
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.data.prefs.UiHintStore
import com.manbansanhe.app.data.prefs.UpdateTrackerStore
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.LocalComicBridge
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.components.ManbanDangerButton
import com.manbansanhe.app.ui.designsystem.components.ManbanDangerLevel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.manbansanhe.app.ui.designsystem.motion.ManbanPullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import com.manbansanhe.app.contract.BookshelfIntent
import com.manbansanhe.app.contract.BookshelfState
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.DownloadTask
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.ui.designsystem.components.ComicPosterCard
import com.manbansanhe.app.ui.designsystem.components.GridAlignedPagerBar
import com.manbansanhe.app.ui.designsystem.components.TopSearchPillBar
import com.manbansanhe.app.data.prefs.nextGridColumns
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.ShelfDockIcon
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.SearchEntryPlacement
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import com.manbansanhe.app.ui.designsystem.theme.stageNameZh
import kotlin.math.floor
import kotlin.math.max

private val ShelfSourceOptions: List<Source?> = listOf(null, Source.JM, Source.PICA, Source.EH)

private val ShelfDockTabs = listOf(
    Triple(Shelf.FAVORITES, "收藏", "fav" to BrandColors.Jm),
    Triple(Shelf.HISTORY, "历史", "history" to BrandColors.Pica),
    Triple(Shelf.DOWNLOADED, "已下载", "downloaded" to BrandColors.Eh),
)

/**
 * 1:1 Prototype Bookshelf Screen (matching 05_bookshelf_fav.png & 06_bookshelf_downloaded.png):
 * - Row 1: Unified rounded white search bar;
 * - Row 2: 3-column Shelf Dock (⭐ 收藏 / 🕒 历史观看 / ☑️ 已下载) with handcrafted icons + 26dp glider;
 * - Row 3: Source filter chips (全部 / ● JM / ● 哔咔 / ● E站) + right Two-in-One [⭕ 下载 X% | 管理] hub;
 * - Meta strip ("共 X 本 · 第 P/T 页" | "多站收藏同步" or download hint);
 * - Grouped source sections with colored vertical bar when grouped & source == null;
 * - ZERO favorites continue-reading resume card.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookshelfScreen(
    state: BookshelfState,
    settings: Settings?,
    gridState: LazyGridState,
    reselectToken: Long,
    onIntent: (BookshelfIntent) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenReader: (Long) -> Unit = onOpenDetail,
    onOpenLocalReader: (String) -> Unit = {},
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val realm = settings?.realm ?: Realm.STANDARD
    val imageLoaders = remember(realm, imageLoaderFor) {
        Source.entries.associateWith { src ->
            imageLoaderFor(ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD))
        }
    }
    val bySource = remember(state.feed.cards) {
        state.feed.cards.groupBy { it.edition.key.source }
    }
    val effectiveViewMode = if (state.managing) BookshelfViewMode.GRID else brandPrefs.bookshelfMode
    val gridKind = when (state.shelf) {
        Shelf.FAVORITES -> Grid.FAVORITES
        Shelf.HISTORY -> Grid.HISTORY
        Shelf.DOWNLOADED -> Grid.DOWNLOADED
    }
    val configuredCols = settings?.portable?.grids?.get(gridKind)?.columns ?: 0
    var queueSheetOpen by remember { mutableStateOf(false) }
    var cloudSyncSheetOpen by remember { mutableStateOf(false) }
    var organizeSheetOpen by remember { mutableStateOf(false) }
    var importLocalSheetOpen by remember { mutableStateOf(false) }
    var deleteLocalTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val localComics by LocalComicBridge.entries.collectAsState()
    val localImporting by LocalComicBridge.importing.collectAsState()
    var collectionManagerOpen by remember { mutableStateOf(false) }
    var assignCollectionTargetIds by remember { mutableStateOf<List<Long>?>(null) }
    var batchDownloadConfirmIds by remember { mutableStateOf<List<Long>?>(null) }
    var selectAllBusy by remember { mutableStateOf(false) }
    var randomPickBusy by remember { mutableStateOf(false) }
    var lastRandomEditionId by remember { mutableLongStateOf(-1L) }
    val sortSpec by BookshelfSortStore.spec.collectAsState()
    val layoutGrouping by BookshelfSortStore.layoutGrouping.collectAsState()
    val shelfSearchQuery by BookshelfSortStore.searchQuery.collectAsState()
    val collectionsSnapshot by BookshelfCollectionStore.snapshot.collectAsState()
    val activeCollectionId by BookshelfCollectionStore.activeCollectionId.collectAsState()
    val updateRecords by UpdateTrackerStore.records.collectAsState()
    val checkingUpdates by UpdateTrackerStore.checking.collectAsState()
    val checkProgressLabel by UpdateTrackerStore.progressLabel.collectAsState()
    val onlyUpdatedFilter by UpdateTrackerStore.onlyUpdatedFilter.collectAsState()
    val updatedTotalCount = remember(updateRecords) { updateRecords.values.count { it.newCount > 0 } }
    var shelfSearchExpanded by rememberSaveable { mutableStateOf(shelfSearchQuery.isNotBlank()) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentSelectedState by rememberUpdatedState(state.selected)
    val currentCardsState by rememberUpdatedState(state.feed.cards)
    val currentManagingState by rememberUpdatedState(state.managing)

    // 仅首次进入管理模式时通过全局悬浮玻璃胶囊轻提示一次，不占管理栏空间
    LaunchedEffect(state.managing) {
        if (state.managing && UiHintStore.consumeBookshelfManageDragHint(context)) {
            GlobalFeedbackBus.toast(
                message = "轻点单选，横划或长按封面拖动可连续多选",
                tone = FeedbackTone.INFO,
                durationMs = 3000L,
            )
        }
    }
    val shelfMatchedTotal by remember(graph) {
        graph?.shelf?.totalCount ?: kotlinx.coroutines.flow.flowOf(0)
    }.collectAsState(initial = 0)
    val shelfUnfilteredTotal by remember(graph) {
        graph?.shelf?.unmatchedShelfTotalCount ?: kotlinx.coroutines.flow.flowOf(0)
    }.collectAsState(initial = 0)
    val shelfSourceCounts by remember(graph) {
        graph?.shelf?.sourceCounts ?: kotlinx.coroutines.flow.flowOf(emptyMap())
    }.collectAsState(initial = emptyMap())

    var lastConsumedScrollTop by rememberSaveable { mutableLongStateOf(state.feed.scrollTopId) }
    var lastConsumedReselect by rememberSaveable { mutableLongStateOf(reselectToken) }

    LaunchedEffect(state.feed.scrollTopId) {
        if (state.feed.scrollTopId != lastConsumedScrollTop) {
            lastConsumedScrollTop = state.feed.scrollTopId
            gridState.scrollToItem(0)
        }
    }
    LaunchedEffect(reselectToken) {
        if (reselectToken != lastConsumedReselect) {
            lastConsumedReselect = reselectToken
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 20) {
                gridState.animateScrollToItem(0)
            } else {
                onIntent(BookshelfIntent.Browse(FeedAction.Refresh))
            }
        }
    }

    val activeTasks = remember(state.queue) {
        state.queue.filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED }
    }
    val pausedTasks = remember(state.queue) {
        state.queue.filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }
    }
    val avgProgress = remember(state.queue) {
        val relevant = activeTasks.ifEmpty { pausedTasks }
        if (relevant.isEmpty()) 0f
        else relevant.map { t ->
            val tot = t.total ?: 0
            if (tot > 0) (t.done.toFloat() / tot.toFloat()).coerceIn(0f, 1f) else 0f
        }.average().toFloat()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        val availWidthDp = (maxWidth.value - 28f).coerceAtLeast(100f)
        val autoCols = max(3, floor((availWidthDp + 10f) / 118f).toInt()).coerceAtMost(6)
        val effectiveCols = if (configuredCols in 1..6) configuredCols else autoCols

        LaunchedEffect(effectiveCols) {
            onIntent(BookshelfIntent.Browse(FeedAction.Columns(effectiveCols)))
        }

        Column(modifier = Modifier.fillMaxSize()) {
            val show3DMode = effectiveViewMode == BookshelfViewMode.CAROUSEL_3D && state.feed.cards.isNotEmpty()
            val showDlSlot = state.shelf == Shelf.DOWNLOADED || activeTasks.isNotEmpty() || pausedTasks.isNotEmpty()
            val hasActiveOrganizeFilter = (state.shelf == Shelf.FAVORITES && (activeCollectionId != null || onlyUpdatedFilter)) ||
                (effectiveViewMode == BookshelfViewMode.GRID && state.source == null && layoutGrouping != BookshelfLayoutGrouping.FLAT)

            fun triggerRandomRead() {
                if (randomPickBusy) return
                val g = graph
                if (g == null) {
                    val cards = state.feed.cards
                    if (cards.isEmpty()) {
                        GlobalFeedbackBus.toast("当前书架暂无可挑选的作品", FeedbackTone.INFO)
                        return
                    }
                    val pool = if (cards.size > 1) cards.filter { it.edition.id != lastRandomEditionId }.ifEmpty { cards } else cards
                    val picked = pool.random().edition.id
                    lastRandomEditionId = picked
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenReader(picked)
                    return
                }
                randomPickBusy = true
                scope.launch {
                    val colIds = if (state.shelf == Shelf.FAVORITES) {
                        activeCollectionId?.let { BookshelfCollectionStore.editionIdsIn(it) }
                    } else null
                    val updIds = if (state.shelf == Shelf.FAVORITES && onlyUpdatedFilter) {
                        UpdateTrackerStore.updatedEditionIds()
                    } else null
                    val allIds = runCatching {
                        g.shelf.matchingEditionIds(
                            state.shelf,
                            state.source,
                            shelfSearchQuery,
                            collectionFilterIds = colIds,
                            updatedFilterIds = updIds,
                        )
                    }.getOrDefault(state.feed.cards.map { it.edition.id }.toSet()).toList()
                    randomPickBusy = false
                    if (allIds.isEmpty()) {
                        GlobalFeedbackBus.toast("当前筛选范围暂无可挑选的作品", FeedbackTone.INFO)
                    } else {
                        val pool = if (allIds.size > 1) allIds.filter { it != lastRandomEditionId }.ifEmpty { allIds } else allIds
                        val picked = pool.random()
                        lastRandomEditionId = picked
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenReader(picked)
                    }
                }
            }

            // =================================================================
            // Apple Books / 微信读书风格「2 行极净顶栏 + 统一底部整理抽屉」
            // Row 1: 收藏 / 历史 / 已下载 文字主签 + 右侧轻图标（下载环 / 搜内 / 展册网格 / 整理）
            // Row 2: 轻量源切换（全部/JM/哔咔/E站）+ 右侧「随缘」「排序」发丝线胶囊
            // =================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.screenBg)
                    .statusBarsPadding()
                    .padding(horizontal = ManbanSpace.PageHorizontal)
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Row 1: Editorial Tabs + Clean Bare-Icon Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        ShelfDockTabs.forEach { (shelf, label, _) ->
                            val selected = state.shelf == shelf
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { onIntent(BookshelfIntent.Scope(shelf, state.source)) }
                                    .padding(vertical = 2.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontSize = if (selected) 20.sp else 15.5.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) colors.textPrimary else colors.textMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 18.dp else 0.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) colors.accent else Color.Transparent),
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.managing) {
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentSoft)
                                    .border(1.dp, colors.accent, CircleShape)
                                    .clickable { onIntent(BookshelfIntent.Manage(false)) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("完成", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = colors.accent)
                            }
                        } else {
                            if (showDlSlot) {
                                val ringColor = when {
                                    activeTasks.isNotEmpty() -> colors.accent
                                    pausedTasks.isNotEmpty() -> BrandColors.Warning
                                    else -> colors.textSecondary
                                }
                                Row(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .border(0.85.dp, ringColor.copy(alpha = 0.45f), CircleShape)
                                        .clickable { queueSheetOpen = true }
                                        .padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Canvas(modifier = Modifier.size(13.dp)) {
                                        val st = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                        drawCircle(ringColor.copy(alpha = 0.25f), style = st)
                                        drawArc(
                                            color = ringColor,
                                            startAngle = -90f,
                                            sweepAngle = (if (activeTasks.isNotEmpty() || pausedTasks.isNotEmpty()) avgProgress.coerceAtLeast(0.12f) else 1f) * 360f,
                                            useCenter = false,
                                            style = st,
                                        )
                                    }
                                    if (activeTasks.isNotEmpty()) {
                                        Text("${(avgProgress * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ringColor)
                                    }
                                }
                            }
                            // 搜内图标
                            val searchActive = shelfSearchExpanded || shelfSearchQuery.isNotBlank()
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (searchActive) 1.dp else 0.dp,
                                        color = if (searchActive) colors.accent else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        if (shelfSearchExpanded && shelfSearchQuery.isEmpty()) {
                                            shelfSearchExpanded = false
                                        } else {
                                            shelfSearchExpanded = true
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                ManbanGlyph(
                                    ManbanIconKey.SEARCH,
                                    if (searchActive) colors.accent else colors.textSecondary,
                                    size = 18.dp,
                                )
                            }
                            // 展册 / 网格一键切换图标
                            val is3DPref = effectiveViewMode == BookshelfViewMode.CAROUSEL_3D
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (is3DPref) 1.dp else 0.dp,
                                        color = if (is3DPref) colors.accent else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        val nextMode = if (is3DPref) BookshelfViewMode.GRID else BookshelfViewMode.CAROUSEL_3D
                                        BrandPaletteStore.setBookshelfMode(context, nextMode)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                ManbanGlyph(
                                    if (is3DPref) ManbanIconKey.COLUMNS else ManbanIconKey.BOOK,
                                    if (is3DPref) colors.accent else colors.textSecondary,
                                    size = 18.dp,
                                )
                            }
                            // 统一整理与筛选抽屉图标
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (hasActiveOrganizeFilter) 1.dp else 0.dp,
                                        color = if (hasActiveOrganizeFilter) colors.accent else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable { organizeSheetOpen = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                ManbanGlyph(
                                    ManbanIconKey.SLIDERS,
                                    if (hasActiveOrganizeFilter) colors.accent else colors.textSecondary,
                                    size = 18.dp,
                                )
                            }
                        }
                    }
                }

                // 收藏内搜索条（默认折叠，仅点搜内图标或有关键词时展开）
                if (shelfSearchExpanded || shelfSearchQuery.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(colors.cardSolid)
                            .border(1.dp, colors.accent.copy(alpha = 0.50f), CircleShape)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ManbanGlyph(ManbanIconKey.SEARCH, colors.accent, size = 15.dp)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (shelfSearchQuery.isEmpty()) {
                                val scopeHint = when (state.shelf) {
                                    Shelf.FAVORITES -> "在当前收藏内搜书名、作者或番号…"
                                    Shelf.HISTORY -> "在观看历史内搜书名、作者或番号…"
                                    Shelf.DOWNLOADED -> "在已下载作品内搜书名、作者或番号…"
                                }
                                Text(scopeHint, fontSize = 12.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            BasicTextField(
                                value = shelfSearchQuery,
                                onValueChange = { BookshelfSortStore.setSearchQuery(it) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 13.sp,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = HarmonyOsSansFontFamily,
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (shelfSearchQuery.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.inputBg)
                                    .clickable { BookshelfSortStore.clearSearchQuery() },
                                contentAlignment = Alignment.Center,
                            ) {
                                ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 11.dp)
                            }
                        }
                        Text(
                            text = "收起",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary,
                            modifier = Modifier.clickable {
                                BookshelfSortStore.clearSearchQuery()
                                shelfSearchExpanded = false
                            },
                        )
                    }
                }

                // Row 2: 唯一轻量筛选行（左：文字源切签 + 当前激活筛选标记；右：网格下「随缘」+「排序」）
                val enabledShelfSources = remember(settings) {
                    settings?.sources?.filterValues { it.included }?.keys?.ifEmpty { Source.entries.toSet() } ?: Source.entries.toSet()
                }
                val visibleShelfSources = remember(enabledShelfSources, shelfSourceCounts) {
                    Source.entries.filter { src -> src in enabledShelfSources || (shelfSourceCounts[src] ?: 0) > 0 }
                        .ifEmpty { Source.entries }
                }
                val dynamicShelfOptions: List<Source?> = remember(visibleShelfSources) {
                    if (visibleShelfSources.size <= 1) visibleShelfSources else listOf(null) + visibleShelfSources
                }
                LaunchedEffect(visibleShelfSources, state.source) {
                    if (state.source != null && state.source !in visibleShelfSources) {
                        onIntent(BookshelfIntent.Scope(state.shelf, null))
                    }
                }

                val activeColName = remember(collectionsSnapshot, activeCollectionId) {
                    collectionsSnapshot.collections.firstOrNull { it.id == activeCollectionId }?.name
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (visibleShelfSources.size <= 1) {
                                val onlySrc = visibleShelfSources.single()
                                val onlyCount = shelfSourceCounts.values.sum()
                                Text(
                                    text = if (onlyCount > 0) "${onlySrc.shortNameZh()} $onlyCount" else onlySrc.shortNameZh(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.accent,
                                    maxLines = 1,
                                )
                            } else {
                                dynamicShelfOptions.forEach { src ->
                                    val active = state.source == src
                                    val tabAccent = if (colors.isMonochrome) colors.accent else (src?.brandColor(realm == Realm.EX) ?: colors.accent)
                                    val srcCount = if (src == null) shelfSourceCounts.values.sum() else (shelfSourceCounts[src] ?: 0)
                                    val labelText = if (srcCount > 0) "${src?.shortNameZh() ?: "全部"} $srcCount" else (src?.shortNameZh() ?: "全部")
                                    Text(
                                        text = labelText,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) tabAccent else colors.textMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { onIntent(BookshelfIntent.Scope(state.shelf, src)) }
                                            .padding(vertical = 4.dp),
                                    )
                                }
                            }
                            if (state.shelf == Shelf.FAVORITES && activeColName != null) {
                                Text(
                                    text = "$activeColName ×",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.85.dp, colors.accent, CircleShape)
                                        .clickable { BookshelfCollectionStore.selectCollection(null) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (state.shelf == Shelf.FAVORITES && onlyUpdatedFilter) {
                                Text(
                                    text = "仅看更新 ×",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.85.dp, colors.accent, CircleShape)
                                        .clickable { UpdateTrackerStore.toggleOnlyUpdatedFilter() }
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // 上下文槽位替换：「已下载」分页替换为「导入」发丝线胶囊，其余分页保留「随缘」
                            if (state.shelf == Shelf.DOWNLOADED && !state.managing) {
                                BookshelfImportPill(importing = localImporting, onClick = { importLocalSheetOpen = true })
                            } else if (!show3DMode && state.feed.cards.isNotEmpty() && !state.managing) {
                                Row(
                                    modifier = Modifier
                                        .height(29.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, colors.accent, CircleShape)
                                        .clickable(enabled = !randomPickBusy) { triggerRandomRead() }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ManbanGlyph(ManbanIconKey.SHUFFLE, colors.accent, size = 12.dp)
                                    Text(
                                        text = if (randomPickBusy) "抽取中" else "随缘",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent,
                                        maxLines = 1,
                                    )
                                }
                            }
                            // 排序 / 整理抽屉轻胶囊
                            Box(
                                modifier = Modifier
                                    .height(29.dp)
                                    .clip(CircleShape)
                                    .border(0.85.dp, colors.cardBorder, CircleShape)
                                    .clickable { organizeSheetOpen = true }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${sortSpec.field.label}${if (sortSpec.ascending) "↑" else "↓"}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                }
            }

            // Batch Manage Bar（去掉易误触的「清空收藏」，改为真正「全选/取消全选」+ 滑动连选提示 + 「下载」「删除」）
            if (state.managing) {
                val totalCountAllPages = if (shelfMatchedTotal > 0 || state.feed.cards.isEmpty()) shelfMatchedTotal else state.feed.cards.size
                val isAllSelected = totalCountAllPages > 0 && state.selected.size >= totalCountAllPages
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ManbanSpace.PageHorizontal)
                        .padding(bottom = ManbanSpace.Xs)
                        .clip(RoundedCornerShape(ManbanRadius.Md))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Md))
                        .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Xs))
                                    .background(if (isAllSelected) colors.accent.copy(alpha = 0.14f) else colors.inputBg)
                                    .clickable(enabled = !selectAllBusy && totalCountAllPages > 0) {
                                        if (isAllSelected) {
                                            onIntent(BookshelfIntent.Select(emptySet()))
                                        } else {
                                            val g = graph
                                            if (g == null) {
                                                onIntent(BookshelfIntent.Select(state.feed.cards.map { it.edition.id }.toSet()))
                                            } else {
                                                selectAllBusy = true
                                                scope.launch {
                                                    val colIds = if (state.shelf == Shelf.FAVORITES) {
                                                        activeCollectionId?.let { BookshelfCollectionStore.editionIdsIn(it) }
                                                    } else null
                                                    val updIds = if (state.shelf == Shelf.FAVORITES && onlyUpdatedFilter) {
                                                        UpdateTrackerStore.updatedEditionIds()
                                                    } else null
                                                    val allIds = runCatching {
                                                        g.shelf.matchingEditionIds(
                                                            state.shelf,
                                                            state.source,
                                                            shelfSearchQuery,
                                                            collectionFilterIds = colIds,
                                                            updatedFilterIds = updIds,
                                                        )
                                                    }.getOrDefault(state.feed.cards.map { it.edition.id }.toSet())
                                                    selectAllBusy = false
                                                    onIntent(BookshelfIntent.Select(allIds))
                                                }
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (isAllSelected) "取消全选" else if (selectAllBusy) "选中中…" else "全选",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAllSelected) colors.accent else colors.textPrimary,
                                )
                            }
                            Text(
                                text = "已选 ${state.selected.size}/${totalCountAllPages.coerceAtLeast(state.selected.size)}",
                                fontSize = 11.5.sp,
                                color = colors.textMuted,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                            if (state.shelf == Shelf.FAVORITES) {
                                val canAssign = state.selected.isNotEmpty()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(ManbanRadius.Xs))
                                        .background(if (canAssign) colors.accent.copy(alpha = 0.14f) else colors.inputBg)
                                        .clickable(enabled = canAssign) {
                                            assignCollectionTargetIds = state.selected.toList()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "书单",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (canAssign) colors.accent else colors.textMuted,
                                    )
                                }
                            }
                            if (state.shelf != Shelf.DOWNLOADED && graph != null) {
                                val canDl = state.selected.isNotEmpty()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(ManbanRadius.Xs))
                                        .background(if (canDl) colors.accent else colors.inputBg)
                                        .clickable(enabled = canDl) {
                                            batchDownloadConfirmIds = state.selected.toList()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "下载",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (canDl) colors.onAccent else colors.textMuted,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Xs))
                                    .background(if (state.selected.isNotEmpty()) BrandColors.Danger else colors.inputBg)
                                    .clickable(enabled = state.selected.isNotEmpty()) {
                                        onIntent(BookshelfIntent.RequestClear(selectionOnly = true))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "删除",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (state.selected.isNotEmpty()) Color.White else colors.textMuted,
                                )
                            }
                        }
                    }
                }
            }

            // Content Stage with Manban PullToRefresh（支持「3D 展册」与「精修 3 列网格」双模式平滑切换）
            ManbanPullToRefreshBox(
                isRefreshing = state.feed.isRefreshing,
                onRefresh = { onIntent(BookshelfIntent.Browse(FeedAction.Refresh)) },
                modifier = Modifier.weight(1f),
            ) {
                AnimatedContent(
                    targetState = show3DMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "bookshelf_view_mode",
                    modifier = Modifier.fillMaxSize(),
                ) { show3D ->
                    if (show3D) {
                        Bookshelf3DShowcase(
                            cards = state.feed.cards,
                            realm = realm,
                            pager = state.feed.pager,
                            sourceAccent = state.source,
                            onOpenDetail = onOpenDetail,
                            onRandomRead = { triggerRandomRead() },
                            randomReadBusy = randomPickBusy,
                            onPageAction = { onIntent(BookshelfIntent.Browse(FeedAction.Page(it))) },
                            imageLoaderFor = imageLoaderFor,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val totalDisplay = if (shelfMatchedTotal > 0 || state.feed.cards.isEmpty()) shelfMatchedTotal else state.feed.cards.size
                        val indexedPager = state.feed.pager as? Pager.Indexed
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(effectiveCols),
                            state = gridState,
                            contentPadding = PaddingValues(start = ManbanSpace.PageHorizontal, end = ManbanSpace.PageHorizontal, top = 10.dp, bottom = 108.dp),
                            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                            verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
                            modifier = Modifier
                                .fillMaxSize()
                                .albumDragSelect(
                                    enabled = state.managing,
                                    gridState = gridState,
                                    cardsProvider = { currentCardsState },
                                    selectedProvider = { currentSelectedState },
                                    scope = scope,
                                    haptic = haptic,
                                    density = density,
                                    onSelect = { onIntent(BookshelfIntent.Select(it)) },
                                ),
                        ) {
                    if (totalDisplay > 0) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "shelf_meta_summary", contentType = "shelf_meta") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (shelfSearchQuery.isNotBlank()) {
                                        "命中 $totalDisplay / 共 ${shelfUnfilteredTotal.coerceAtLeast(totalDisplay)} 本"
                                    } else {
                                        "共 $totalDisplay 本"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textMuted,
                                )
                                Text(
                                    text = if (indexedPager != null && indexedPager.total > 1) {
                                        "第 ${indexedPager.page}/${indexedPager.total} 页"
                                    } else if (checkingUpdates && !checkProgressLabel.isNullOrBlank()) {
                                        checkProgressLabel.orEmpty()
                                    } else {
                                        layoutGrouping.label
                                    },
                                    fontSize = 11.5.sp,
                                    color = colors.textMuted,
                                )
                            }
                        }
                    }
                    val visibleLocalComics = if (state.shelf == Shelf.DOWNLOADED && state.source == null) {
                        if (shelfSearchQuery.isBlank()) localComics else localComics.filter { it.title.contains(shelfSearchQuery, ignoreCase = true) }
                    } else emptyList()
                    if (visibleLocalComics.isNotEmpty()) {
                        items(visibleLocalComics, key = { "loc_${it.id}" }, contentType = { "local_card" }) { loc ->
                            LocalComicPosterCard(
                                title = loc.title, coverPath = loc.coverPath, lastReadPage = loc.lastReadPage,
                                pageCount = loc.pageCount, finished = loc.finished,
                                onClick = { onOpenLocalReader(loc.id) },
                                onLongClick = { deleteLocalTarget = loc.id to loc.title },
                            )
                        }
                    }
                    if (state.feed.cards.isEmpty() && visibleLocalComics.isEmpty() && !state.feed.loading && !(state.shelf == Shelf.DOWNLOADED && state.grouped && state.source == null)) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "shelf_empty", contentType = "shelf_empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(ManbanRadius.Lg)).background(colors.cardSolid).padding(vertical = ManbanSize.Xl),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.shelf == Shelf.DOWNLOADED && shelfSearchQuery.isBlank()) {
                                    LocalDownloadedEmptyPrompt(importing = localImporting, onImportClick = { importLocalSheetOpen = true })
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (shelfSearchQuery.isNotBlank()) "未在当前列表中找到「$shelfSearchQuery」" else when (state.shelf) {
                                                Shelf.FAVORITES -> "暂无收藏作品"
                                                Shelf.HISTORY -> "暂无观看历史"
                                                Shelf.DOWNLOADED -> "暂无已下载作品"
                                            },
                                            color = colors.textMuted, fontSize = 13.5.sp,
                                        )
                                        if (shelfSearchQuery.isNotBlank()) {
                                            Text(
                                                text = "清空收藏内搜索", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.accent,
                                                modifier = Modifier.clip(CircleShape).background(colors.accent.copy(alpha = 0.12f))
                                                    .clickable { BookshelfSortStore.clearSearchQuery() }.padding(horizontal = 14.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (state.grouped && state.source == null) {
                        Source.entries.forEach { src ->
                            val groupCards = bySource[src].orEmpty()
                            if (groupCards.isEmpty() && state.shelf != Shelf.DOWNLOADED) return@forEach
                            item(span = { GridItemSpan(maxLineSpan) }, key = "grp_${src.name}", contentType = "shelf_group_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = ManbanSpace.Xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(ManbanSpace.Xxs)
                                            .height(ManbanSize.Xs)
                                            .clip(CircleShape)
                                            .background(src.brandColor()),
                                    )
                                    Text(
                                        text = src.stageNameZh(realm == Realm.EX),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "${groupCards.size} 本",
                                        fontSize = 11.5.sp,
                                        color = colors.textMuted,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            if (groupCards.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "grp_empty_${src.name}", contentType = "shelf_group_empty") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(ManbanRadius.Sm))
                                            .background(colors.cardSolid)
                                            .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Sm),
                                    ) {
                                        Text("暂无已下载漫画", fontSize = 12.sp, color = colors.textMuted)
                                    }
                                }
                            } else {
                                items(groupCards, key = { it.edition.id }, contentType = { "shelf_card" }) { card ->
                                    val isSel = card.edition.id in state.selected
                                    ComicPosterCard(
                                        card = card,
                                        imageLoader = imageLoaders.getValue(src),
                                        showSourceBadge = true,
                                        shelfMode = true,
                                        managing = state.managing,
                                        selected = isSel,
                                        updateBadgeCount = updateRecords[card.edition.id]?.newCount ?: 0,
                                        onClick = {
                                            if (state.managing) {
                                                val next = if (isSel) state.selected - card.edition.id else state.selected + card.edition.id
                                                onIntent(BookshelfIntent.Select(next))
                                            } else {
                                                onOpenDetail(card.edition.id)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.feed.cards, key = { it.edition.id }, contentType = { "shelf_card" }) { card ->
                            val src = card.edition.key.source
                            val isSel = card.edition.id in state.selected
                            ComicPosterCard(
                                card = card,
                                imageLoader = imageLoaders.getValue(src),
                                showSourceBadge = true,
                                shelfMode = true,
                                managing = state.managing,
                                selected = isSel,
                                updateBadgeCount = updateRecords[card.edition.id]?.newCount ?: 0,
                                onClick = {
                                    if (state.managing) {
                                        val next = if (isSel) state.selected - card.edition.id else state.selected + card.edition.id
                                        onIntent(BookshelfIntent.Select(next))
                                    } else {
                                        onOpenDetail(card.edition.id)
                                    }
                                },
                            )
                        }
                    }

                    state.feed.pager?.let { pager ->
                        item(span = { GridItemSpan(maxLineSpan) }, key = "shelf_pager", contentType = "shelf_pager") {
                            GridAlignedPagerBar(
                                pager = pager,
                                sourceAccent = state.source,
                                onAction = { onIntent(BookshelfIntent.Browse(FeedAction.Page(it))) },
                                modifier = Modifier.padding(top = ManbanSpace.Sm),
                            )
                        }
                    }
                }
                    }
                }
            }
        }
    }

    BookshelfLocalOverlayHost(importLocalSheetOpen, { importLocalSheetOpen = false }, deleteLocalTarget, { deleteLocalTarget = null })
    if (collectionManagerOpen) {
        CollectionManagerDialog(snapshot = collectionsSnapshot, onDismiss = { collectionManagerOpen = false })
    }
    assignCollectionTargetIds?.let { targetIds ->
        val initialSet = if (targetIds.size == 1) BookshelfCollectionStore.collectionsForEdition(targetIds.first()) else emptySet()
        AssignToCollectionDialog(
            title = if (targetIds.size == 1) "归入自定义书单" else "将已选 ${targetIds.size} 部作品加入书单",
            collections = collectionsSnapshot.collections,
            initialSelectedIds = initialSet,
            onDismiss = { assignCollectionTargetIds = null },
            onConfirm = { pickedIds ->
                if (targetIds.size == 1) BookshelfCollectionStore.setEditionCollections(targetIds.first(), pickedIds)
                else BookshelfCollectionStore.addEditionsToCollections(targetIds, pickedIds)
                assignCollectionTargetIds = null
                onIntent(BookshelfIntent.Manage(false))
                GlobalFeedbackBus.toast("已更新书单归属", FeedbackTone.SUCCESS)
            },
        )
    }

    // 批量下载二次确认弹窗
    batchDownloadConfirmIds?.let { targetIds ->
        val g = graph
        AlertDialog(
            onDismissRequest = { batchDownloadConfirmIds = null },
            containerColor = colors.cardSolid,
            title = { Text("确认批量离线下载？", fontWeight = FontWeight.ExtraBold, color = colors.textPrimary) },
            text = {
                Text(
                    text = "已选中 ${targetIds.size} 部作品，将自动跳过已完整离线缓存的作品，其余全部加入下载队列。",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                ManbanBeamButton(
                    text = "开始下载",
                    height = 42.dp,
                    onClick = {
                        batchDownloadConfirmIds = null
                        if (g != null) {
                            scope.launch {
                                var enqueued = 0
                                for (eid in targetIds) {
                                    runCatching {
                                        g.downloads.enqueue(eid)
                                        enqueued++
                                    }
                                }
                                GlobalFeedbackBus.alert(
                                    title = "已加入下载队列",
                                    message = "已将 $enqueued 部作品提交至离线下载队列（已完整缓存的作品将自动跳过）。",
                                    tone = FeedbackTone.SUCCESS,
                                )
                            }
                        }
                        onIntent(BookshelfIntent.Manage(false))
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { batchDownloadConfirmIds = null }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }

    // Drift-safe Confirmation Dialog
    state.confirm?.let { plan ->
        val shelfLabel = when (plan.shelf) {
            Shelf.FAVORITES -> "收藏"
            Shelf.HISTORY -> "观看历史"
            Shelf.DOWNLOADED -> "已下载离线文件"
        }
        AlertDialog(
            onDismissRequest = { onIntent(BookshelfIntent.CancelClear) },
            containerColor = colors.cardSolid,
            title = { Text("确认清理 $shelfLabel", fontWeight = FontWeight.ExtraBold, color = colors.textPrimary) },
            text = {
                Text(
                    "将删除 ${plan.editionIds.size} 个版本的${shelfLabel}（按当前冻结快照执行，删除后不可恢复）。",
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                )
            },
            confirmButton = {
                ManbanDangerButton(
                    text = "确认删除",
                    onClick = { onIntent(BookshelfIntent.Confirm(plan.token)) },
                    level = ManbanDangerLevel.CONFIRM,
                    height = 40.dp,
                )
            },
            dismissButton = {
                TextButton(onClick = { onIntent(BookshelfIntent.CancelClear) }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }

    if (queueSheetOpen) {
        DownloadQueueSheet(
            queue = state.queue,
            graph = graph,
            onDismiss = { queueSheetOpen = false },
            onIntent = onIntent,
            onDeleteTask = { editionId ->
                val g = graph ?: return@DownloadQueueSheet
                scope.launch {
                    runCatching { g.downloads.remove(setOf(editionId)) }
                        .onSuccess {
                            GlobalFeedbackBus.toast("已停止下载并清理缓存文件", FeedbackTone.SUCCESS)
                        }
                        .onFailure {
                            GlobalFeedbackBus.alert(
                                title = "删除失败",
                                message = "删除下载任务失败，请稍后重试。",
                                tone = FeedbackTone.DANGER,
                            )
                        }
                }
            },
        )
    }

    if (cloudSyncSheetOpen && graph != null) {
        val authRecords by graph.authVault.records.collectAsState()
        val bidirectional by graph.sourceExtras.cloudBidirectionalSync.collectAsState()
        var syncBusy by remember { mutableStateOf(false) }
        var syncTip by remember { mutableStateOf<String?>(null) }

        ManbanBottomSheet(
            onDismissRequest = { cloudSyncSheetOpen = false },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("三站云端收藏同步", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text(
                    text = "拉取各站云端收藏并合并到本地书架，严格保留已有本地阅读进度。",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                )

                Source.entries.forEach { src ->
                    val ch = ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
                    val logged = authRecords[ch]?.isLoggedIn == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(src.brandColor(realm == Realm.EX)),
                            )
                            Column {
                                Text(
                                    text = src.stageNameZh(realm == Realm.EX),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = if (logged) (authRecords[ch]?.username ?: "已登录") else "请先在「我的」登录",
                                    fontSize = 11.sp,
                                    color = if (logged) BrandColors.Eh else colors.textMuted,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (logged && !syncBusy) src.brandColor(realm == Realm.EX) else colors.inputBg)
                                .clickable(enabled = logged && !syncBusy) {
                                    syncBusy = true
                                    syncTip = "正在拉取 ${src.shortNameZh()} 云端收藏…"
                                    scope.launch {
                                        val res = graph.sourceExtras.syncCloudFavorites(src) { pageNum, fetched ->
                                            scope.launch {
                                                syncTip = "正在拉取 ${src.shortNameZh()} 第 $pageNum 页（已获取 $fetched 本）…"
                                            }
                                        }
                                        syncBusy = false
                                        res.onSuccess { r ->
                                            val folderHint = if (r.folderCount > 1) "（覆盖 ${r.folderCount} 个收藏夹）" else ""
                                            syncTip = "${src.shortNameZh()} 全量同步完成：拉取 ${r.fetchedCount} 本$folderHint，新增 ${r.addedToLocalCount} 本，本地共 ${r.localTotalAfterSync} 本收藏"
                                            onIntent(BookshelfIntent.Browse(FeedAction.Refresh))
                                        }.onFailure { err ->
                                            syncTip = err.message ?: "同步失败"
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (syncBusy) "同步中…" else "拉取合并",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (logged && !syncBusy) Color.White else colors.textMuted,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("详情页收藏时同步到云端（双向）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("默认关闭，开启后在详情页点星会同时提交到对应源", fontSize = 11.sp, color = colors.textMuted)
                    }
                    ProtoSwitch(
                        checked = bidirectional,
                        onCheckedChange = { graph.sourceExtras.setCloudBidirectionalSync(it) },
                    )
                }

                syncTip?.let { tip ->
                    val isErr = tip.contains("失败") || tip.contains("失效") || tip.contains("过期") || tip.contains("重新登录")
                    Text(
                        text = tip,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isErr) BrandColors.Danger else colors.accent,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // =========================================================================
    // 统一书架整理与筛选底部抽屉（零删减收纳：排序 / 排列 / 书单 / 追更 / 云同步 / 批量管理）
    // =========================================================================
    if (organizeSheetOpen) {
        ManbanBottomSheet(
            onDismissRequest = { organizeSheetOpen = false },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("书架整理与筛选", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text(
                        text = "完成",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { organizeSheetOpen = false }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // 1. 排序方式（再次点选切换升降序）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("排序方式", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BookshelfSortField.entries.forEach { field ->
                            val selected = sortSpec.field == field
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.accentSoft else colors.cardSolid)
                                    .border(
                                        width = if (selected) 1.2.dp else 0.75.dp,
                                        color = if (selected) colors.accent else colors.cardBorder,
                                        shape = CircleShape,
                                    )
                                    .clickable { BookshelfSortStore.select(context, field) }
                                    .padding(horizontal = 13.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (selected) "${field.label}${if (sortSpec.ascending) " ↑" else " ↓"}" else field.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                )
                            }
                        }
                    }
                }

                // 2. 跨平台排列方式（仅全部源 + 网格）
                if (state.source == null && effectiveViewMode == BookshelfViewMode.GRID) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("跨平台排列", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BookshelfLayoutGrouping.entries.forEach { mode ->
                                val active = layoutGrouping == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(if (active) colors.accentSoft else colors.cardSolid)
                                        .border(
                                            width = if (active) 1.2.dp else 0.75.dp,
                                            color = if (active) colors.accent else colors.cardBorder,
                                            shape = CircleShape,
                                        )
                                        .clickable { BookshelfSortStore.setGrouping(context, mode) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) colors.accent else colors.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 收藏书单与追更筛选
                if (state.shelf == Shelf.FAVORITES) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("书单与状态", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                            Text(
                                text = "管理书单",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        organizeSheetOpen = false
                                        collectionManagerOpen = true
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val allSel = activeCollectionId == null && !onlyUpdatedFilter
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(if (allSel) colors.accentSoft else colors.cardSolid)
                                    .border(if (allSel) 1.2.dp else 0.75.dp, if (allSel) colors.accent else colors.cardBorder, CircleShape)
                                    .clickable {
                                        BookshelfCollectionStore.selectCollection(null)
                                        if (onlyUpdatedFilter) UpdateTrackerStore.toggleOnlyUpdatedFilter()
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("全部收藏", fontSize = 12.sp, fontWeight = if (allSel) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (allSel) colors.accent else colors.textPrimary)
                            }
                            collectionsSnapshot.collections.forEach { col ->
                                val colSel = activeCollectionId == col.id
                                val colCount = collectionsSnapshot.membership.values.count { col.id in it }
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .background(if (colSel) colors.accentSoft else colors.cardSolid)
                                        .border(if (colSel) 1.2.dp else 0.75.dp, if (colSel) colors.accent else colors.cardBorder, CircleShape)
                                        .clickable { BookshelfCollectionStore.selectCollection(if (colSel) null else col.id) }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (colCount > 0) "${col.name} $colCount" else col.name,
                                        fontSize = 12.sp,
                                        fontWeight = if (colSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (colSel) colors.accent else colors.textPrimary,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(if (onlyUpdatedFilter) colors.accentSoft else colors.cardSolid)
                                    .border(if (onlyUpdatedFilter) 1.2.dp else 0.75.dp, if (onlyUpdatedFilter) colors.accent else colors.cardBorder, CircleShape)
                                    .clickable { UpdateTrackerStore.toggleOnlyUpdatedFilter() }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (updatedTotalCount > 0) "只看更新 $updatedTotalCount" else "只看更新",
                                    fontSize = 12.sp,
                                    fontWeight = if (onlyUpdatedFilter) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (onlyUpdatedFilter) colors.accent else colors.textPrimary,
                                )
                            }
                        }
                    }
                }

                // 4. 常用工具（云同步 / 检查追更 / 批量管理）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("常用工具", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.shelf == Shelf.FAVORITES && graph != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardSolid)
                                    .border(0.85.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        organizeSheetOpen = false
                                        cloudSyncSheetOpen = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("云同步", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardSolid)
                                    .border(0.85.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                                    .clickable(enabled = !checkingUpdates) {
                                        organizeSheetOpen = false
                                        scope.launch {
                                            GlobalFeedbackBus.toast("开始检查连载作品更新…", FeedbackTone.INFO)
                                            val res = UpdateTrackerStore.checkFavoriteUpdates(graph, state.source)
                                            val msg = when {
                                                res.checkedCount == 0 && res.failedCount == 0 -> "未找到可检查的连载作品"
                                                res.updatedCount > 0 -> "发现 ${res.updatedCount} 部作品有新话（已查 ${res.checkedCount} 部）"
                                                res.failedCount > 0 && res.checkedCount == 0 -> "追更检查失败（${res.failedCount} 部网络超时，请检查代理）"
                                                else -> "已检查 ${res.checkedCount} 部作品，暂无新话"
                                            }
                                            GlobalFeedbackBus.toast(
                                                message = msg,
                                                tone = when {
                                                    res.updatedCount > 0 -> FeedbackTone.SUCCESS
                                                    res.failedCount > 0 && res.checkedCount == 0 -> FeedbackTone.WARNING
                                                    else -> FeedbackTone.INFO
                                                },
                                                durationMs = 3600L,
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (checkingUpdates) "检查中…" else "检查追更",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.cardSolid)
                                .border(0.85.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    organizeSheetOpen = false
                                    if (effectiveViewMode == BookshelfViewMode.CAROUSEL_3D) {
                                        BrandPaletteStore.setBookshelfMode(context, BookshelfViewMode.GRID)
                                    }
                                    onIntent(BookshelfIntent.Manage(true))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("批量管理", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun ShelfDockBar(
    selected: Shelf,
    onSelect: (Shelf) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val items = ShelfDockTabs
    val activeIdx = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val activeAccent = if (colors.isMonochrome) colors.textPrimary else items[activeIdx].third.second

    val trackBg = if (colors.isDark) Color(0x1CFFFFFF) else Color(0xBDFFFFFF)
    val trackRim = if (colors.isDark) Color(0x22FFFFFF) else Color(0x14000000)
    val pillBg = remember(colors.isDark, colors.isMonochrome, activeAccent) {
        Brush.verticalGradient(
            if (colors.isDark) {
                if (colors.isMonochrome) {
                    listOf(Color(0xFF282D3B), Color(0xFF1D222E))
                } else {
                    listOf(lerp(Color(0xFF28334C), activeAccent, 0.24f), lerp(Color(0xFF1E273B), activeAccent, 0.14f))
                }
            } else {
                if (colors.isMonochrome) {
                    listOf(Color(0xFFFFFFFF), Color(0xFFF8F8FA))
                } else {
                    listOf(Color(0xFFFFFFFF), lerp(Color(0xFFFFFFFF), activeAccent, 0.08f))
                }
            },
        )
    }
    val pillRim = if (colors.isMonochrome) {
        if (colors.isDark) Color(0x2EFFFFFF) else Color(0x1618181B)
    } else if (colors.isDark) {
        activeAccent.copy(alpha = 0.42f)
    } else {
        activeAccent.copy(alpha = 0.28f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(0.75.dp, trackRim, CircleShape)
            .padding(ManbanSpace.Xxs),
    ) {
        val segW = maxWidth / items.size
        val pillOffset by animateDpAsState(
            targetValue = segW * activeIdx,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
            label = "shelfPillOffset",
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segW)
                .fillMaxHeight()
                .shadow(
                    elevation = if (colors.isDark) 6.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = activeAccent.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.34f else 0.09f),
                )
                .clip(CircleShape)
                .background(pillBg)
                .border(0.75.dp, pillRim, CircleShape),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (shelf, label, pair) ->
                val (kind, accent) = pair
                val active = shelf == selected
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(shelf) },
                        ),
                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xxs, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShelfDockIcon(kind = kind, active = active, tint = colors.textSecondary, size = ManbanSize.Xs)
                    Text(
                        text = label,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (active) (if (colors.isMonochrome) colors.accent else accent) else colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun Modifier.albumDragSelect(
    enabled: Boolean,
    gridState: LazyGridState,
    cardsProvider: () -> List<com.manbansanhe.app.contract.Card>,
    selectedProvider: () -> Set<Long>,
    scope: kotlinx.coroutines.CoroutineScope,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    density: androidx.compose.ui.unit.Density,
    onSelect: (Set<Long>) -> Unit,
): Modifier {
    if (!enabled) return this
    return this.pointerInput(enabled) {
        val edgePx = with(density) { 64.dp.toPx() }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startPos = down.position
            val startId = findGridEditionIdAt(gridState, startPos.x, startPos.y)
                ?: return@awaitEachGesture
            val orderedIds = cardsProvider().map { it.edition.id }
            val startIdx = orderedIds.indexOf(startId)
            if (startIdx < 0) return@awaitEachGesture

            val downTimeMs = System.currentTimeMillis()
            val slop = viewConfiguration.touchSlop
            var dragLocked = false
            var baseSelected = selectedProvider()
            var selectMode = startId !in baseSelected
            var lastIdx = startIdx
            var lastPointerY = startPos.y
            var autoScrollJob: kotlinx.coroutines.Job? = null

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val pos = change.position
                    lastPointerY = pos.y

                    if (!dragLocked) {
                        val dx = abs(pos.x - startPos.x)
                        val dy = abs(pos.y - startPos.y)
                        val heldMs = System.currentTimeMillis() - downTimeMs
                        if ((dx > slop && dx > dy * 1.1f) || (heldMs >= 260L && (dx > slop * 0.4f || dy > slop * 0.4f))) {
                            dragLocked = true
                            baseSelected = selectedProvider()
                            selectMode = startId !in baseSelected
                            lastIdx = startIdx
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSelect(
                                BookshelfSortStore.computeDragSelectionRange(
                                    baseSelected = baseSelected,
                                    visibleIds = orderedIds,
                                    startIndex = startIdx,
                                    currentIndex = startIdx,
                                    selectMode = selectMode,
                                ),
                            )
                            change.consume()
                            autoScrollJob = scope.launch {
                                while (true) {
                                    delay(16L)
                                    val vpH = gridState.layoutInfo.viewportSize.height.toFloat()
                                    val delta = when {
                                        lastPointerY < edgePx -> -((edgePx - lastPointerY) / edgePx * 18f).coerceAtLeast(4f)
                                        vpH > edgePx * 2 && lastPointerY > vpH - edgePx ->
                                            ((lastPointerY - (vpH - edgePx)) / edgePx * 18f).coerceAtLeast(4f)
                                        else -> 0f
                                    }
                                    if (delta != 0f) gridState.scrollBy(delta)
                                }
                            }
                        } else if (dy > slop && dy >= dx * 1.1f) {
                            break
                        }
                    } else {
                        change.consume()
                        val hitId = findGridEditionIdAt(gridState, pos.x, pos.y)
                        if (hitId != null) {
                            val curIdx = orderedIds.indexOf(hitId)
                            if (curIdx >= 0 && curIdx != lastIdx) {
                                lastIdx = curIdx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(
                                    BookshelfSortStore.computeDragSelectionRange(
                                        baseSelected = baseSelected,
                                        visibleIds = orderedIds,
                                        startIndex = startIdx,
                                        currentIndex = curIdx,
                                        selectMode = selectMode,
                                    ),
                                )
                            }
                        }
                    }
                }
            } finally {
                autoScrollJob?.cancel()
            }
        }
    }
}

private fun findGridEditionIdAt(gridState: LazyGridState, x: Float, y: Float): Long? {
    val tol = 8f
    for (item in gridState.layoutInfo.visibleItemsInfo) {
        val eid = item.key as? Long ?: continue
        val left = item.offset.x.toFloat() - tol
        val top = item.offset.y.toFloat() - tol
        val right = item.offset.x.toFloat() + item.size.width + tol
        val bottom = item.offset.y.toFloat() + item.size.height + tol
        if (x in left..right && y in top..bottom) {
            return eid
        }
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadQueueSheet(
    queue: List<DownloadTask>,
    graph: com.manbansanhe.app.di.AppGraph?,
    onDismiss: () -> Unit,
    onIntent: (BookshelfIntent) -> Unit,
    onDeleteTask: (Long) -> Unit,
) {
    val colors = LocalManbanColors.current
    var metaByEdition by remember { mutableStateOf<Map<Long, Pair<Source, String>>>(emptyMap()) }
    var pendingDeleteTask by remember { mutableStateOf<DownloadTask?>(null) }

    LaunchedEffect(queue, graph) {
        val g = graph ?: return@LaunchedEffect
        val missing = queue.map { it.editionId }.distinct().filter { it !in metaByEdition }
        if (missing.isEmpty()) return@LaunchedEffect
        val next = buildMap<Long, Pair<Source, String>> {
            putAll(metaByEdition)
            for (eid in missing) {
                runCatching { g.library.card(eid) }.getOrNull()?.let { c ->
                    put(eid, c.edition.key.source to c.work.title)
                }
            }
        }
        metaByEdition = next
    }

    ManbanBottomSheet(onDismissRequest = onDismiss, containerColor = colors.cardSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("下载中心", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { onIntent(BookshelfIntent.PauseAll) }) { Text("全部暂停", fontSize = 12.sp) }
                    TextButton(onClick = { onIntent(BookshelfIntent.ResumeAll) }) { Text("全部继续", fontSize = 12.sp) }
                    TextButton(onClick = { onIntent(BookshelfIntent.ClearCompleted) }) { Text("清除已完成", fontSize = 12.sp) }
                }
            }
            Spacer(modifier = Modifier.height(ManbanSpace.Xs))
            if (queue.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = ManbanSpace.Xxl), contentAlignment = Alignment.Center) {
                    Text("当前下载队列为空", color = colors.textMuted, fontSize = 13.5.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm), modifier = Modifier.fillMaxWidth()) {
                    items(queue, key = { it.id }) { task ->
                        val ratio = task.total?.takeIf { it > 0 }?.let { task.done.toFloat() / it.toFloat() } ?: 0f
                        val meta = metaByEdition[task.editionId]
                        val src = meta?.first
                        val title = meta?.second ?: "离线任务 #${task.editionId}"
                        val statusZh = when (task.status) {
                            DownloadStatus.RUNNING -> "下载中"
                            DownloadStatus.QUEUED -> "排队中"
                            DownloadStatus.PAUSED -> "已暂停"
                            DownloadStatus.FAILED -> "失败"
                            DownloadStatus.COMPLETED -> "已完成"
                            DownloadStatus.REMOVING -> "清理中"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ManbanRadius.Sm))
                                .background(colors.inputBg)
                                .padding(ManbanSpace.Sm),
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
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(src.brandColor())
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        ) {
                                            Text(src.shortNameZh(), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                        }
                                    }
                                    Text(
                                        text = title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    when (task.status) {
                                        DownloadStatus.RUNNING, DownloadStatus.QUEUED -> TextButton(
                                            onClick = { onIntent(BookshelfIntent.Pause(task.id)) },
                                        ) { Text("暂停", fontSize = 12.sp) }
                                        DownloadStatus.PAUSED, DownloadStatus.FAILED -> TextButton(
                                            onClick = { onIntent(BookshelfIntent.Resume(task.id)) },
                                        ) { Text("继续", fontSize = 12.sp, color = BrandColors.Eh) }
                                        DownloadStatus.COMPLETED -> Text("已完成", fontSize = 11.5.sp, color = BrandColors.Eh, fontWeight = FontWeight.Bold)
                                        DownloadStatus.REMOVING -> Text("清理中", fontSize = 11.5.sp, color = colors.textMuted)
                                    }
                                    if (task.status != DownloadStatus.REMOVING) {
                                        TextButton(
                                            onClick = { pendingDeleteTask = task },
                                        ) {
                                            Text("删除", fontSize = 12.sp, color = BrandColors.Danger, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(ManbanSpace.Xxs).clip(CircleShape),
                                color = when (task.status) {
                                    DownloadStatus.PAUSED -> BrandColors.Warning
                                    DownloadStatus.FAILED -> BrandColors.Danger
                                    else -> BrandColors.Eh
                                },
                                trackColor = colors.divider,
                            )
                            Spacer(modifier = Modifier.height(ManbanSpace.Xxs))
                            Text(
                                text = task.error ?: "$statusZh · ${task.done}/${task.total ?: "?"} 页",
                                fontSize = 11.sp,
                                color = if (task.error != null) BrandColors.Danger else colors.textMuted,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(ManbanSpace.Sm))
        }
    }

    // 删除半截/进行中/已完成下载任务二次确认弹窗
    pendingDeleteTask?.let { task ->
        val title = metaByEdition[task.editionId]?.second ?: "作品 #${task.editionId}"
        AlertDialog(
            onDismissRequest = { pendingDeleteTask = null },
            containerColor = colors.cardSolid,
            title = { Text("删除下载任务？", fontWeight = FontWeight.ExtraBold, color = colors.textPrimary) },
            text = {
                Text(
                    text = "将停止下载《$title》并清理已缓存的 ${task.done} 页文件，此操作不可恢复。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteTask = null
                        onDeleteTask(task.editionId)
                    },
                ) { Text("确认删除", color = BrandColors.Danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTask = null }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }
}
