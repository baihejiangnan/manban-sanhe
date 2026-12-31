package com.manbansanhe.app.ui.screen.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.ExploreIntent
import com.manbansanhe.app.contract.ExploreState
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.prefs.ExplorePartitionStore
import com.manbansanhe.app.data.prefs.SourcePartitionConfig
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import com.manbansanhe.app.presentation.ExploreViewModel
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.summarizeFeedFailures
import com.manbansanhe.app.ui.designsystem.components.ComicPosterCard
import com.manbansanhe.app.ui.designsystem.components.EditorialRankTabBar
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.components.GridAlignedPagerBar
import com.manbansanhe.app.ui.designsystem.components.LightPartitionChipRail
import com.manbansanhe.app.ui.designsystem.components.SourceDockBar
import com.manbansanhe.app.ui.designsystem.components.TopSearchPillBar
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.motion.ManbanPullToRefreshBox
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.SearchEntryPlacement
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.stageNameZh
import kotlin.math.floor
import kotlin.math.max

/**
 * 1:1 Prototype Explore Screen (matching 漫瓣三合-A探索版.html):
 * - Row 1: Unified rounded white search bar + cover-veil eye toggle (+ compact category trigger when scrolled);
 * - Row 2: 4-source flat dock with handcrafted icons & spring 26dp glider;
 * - Row 3: Dynamic horizontal category pill rail (collapsible on scroll) + right sliders picker;
 * - Section heading ("精选推荐" / selected category + right count or tri-tone Level Bars indicator);
 * - 3-col (or adaptive/custom) real-cover poster grid with "186P · Author" metadata;
 * - Grid-aligned 3-part pager bar; ZERO continue-reading carousel, ZERO EH resume card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ExploreState,
    settings: Settings?,
    gridState: LazyGridState,
    reselectToken: Long,
    onIntent: (ExploreIntent) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val realm = settings?.realm ?: Realm.STANDARD
    val isEx = realm == Realm.EX
    val enabledSources = remember(settings) {
        settings?.sources?.filterValues { it.included }?.keys?.ifEmpty { Source.entries.toSet() } ?: Source.entries.toSet()
    }
    LaunchedEffect(enabledSources, state.source) {
        if (enabledSources.size == 1) {
            val only = enabledSources.single()
            if (state.source != only) {
                onIntent(ExploreIntent.Switch(only))
            }
        } else if (state.source != null && state.source !in enabledSources) {
            onIntent(ExploreIntent.Switch(null))
        }
    }
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val showTopSearchBar = brandPrefs.searchPlacement == SearchEntryPlacement.TOP_BAR
    val context = LocalContext.current
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    val partitionStore = remember(context) { ExplorePartitionStore.get(context) }
    val partitionConfigs by partitionStore.configs.collectAsState()
    var editPartitionSheetOpen by remember { mutableStateOf(false) }
    val configuredCols = settings?.portable?.grids?.get(Grid.EXPLORE)?.columns ?: 0
    val imageLoaders = remember(realm, imageLoaderFor) {
        Source.entries.associateWith { src ->
            imageLoaderFor(ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD))
        }
    }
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
                onIntent(ExploreIntent.Browse(FeedAction.Refresh))
            }
        }
    }

    val ctx = LocalContext.current
    val silencedKeys by SourceToastSilenceStore.silenced.collectAsState()
    val visibleFailures = remember(state.feed.failures, silencedKeys) {
        SourceToastSilenceStore.filterUnsilenced(state.feed.failures, silencedKeys)
    }
    var lastNotifiedFailureSig by rememberSaveable { mutableStateOf("") }
    val failureSig = remember(visibleFailures, state.feed.loading, state.source) {
        if (state.feed.loading || visibleFailures.isEmpty()) {
            ""
        } else {
            "${state.source?.name ?: "ALL"}|" +
                visibleFailures.joinToString("|") { "${it.source?.name}:${it.message}" }
        }
    }
    val emptyFailureSummary = remember(state.feed.failures) {
        if (state.feed.failures.isEmpty()) null else summarizeFeedFailures(state.feed.failures)
    }
    LaunchedEffect(failureSig) {
        if (failureSig.isEmpty()) {
            lastNotifiedFailureSig = ""
        } else if (failureSig != lastNotifiedFailureSig) {
            lastNotifiedFailureSig = failureSig
            val snapshotFailures = visibleFailures.toList()
            val summary = summarizeFeedFailures(snapshotFailures)
            val retryAction: () -> Unit = {
                lastNotifiedFailureSig = ""
                onIntent(ExploreIntent.Browse(FeedAction.Retry(snapshotFailures.singleOrNull()?.source)))
            }
            if (state.feed.cards.isNotEmpty()) {
                GlobalFeedbackBus.toast(
                    message = summary.toastMessage,
                    tone = FeedbackTone.WARNING,
                    durationMs = 5200L,
                    actionLabel = "重试",
                    onAction = retryAction,
                    secondaryActionLabel = "不再提示",
                    onSecondaryAction = {
                        SourceToastSilenceStore.silenceProblems(ctx, snapshotFailures)
                    },
                )
            } else {
                GlobalFeedbackBus.alert(
                    title = summary.title,
                    message = summary.dialogMessage,
                    tone = if (summary.isNetworkIssue) FeedbackTone.WARNING else FeedbackTone.DANGER,
                    confirmLabel = "不再提示",
                    onDismiss = {
                        SourceToastSilenceStore.silenceProblems(ctx, snapshotFailures)
                    },
                    actionLabel = "重试",
                    onAction = retryAction,
                )
            }
        }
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
            onIntent(ExploreIntent.Browse(FeedAction.Columns(effectiveCols)))
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // 解析当前选中的榜单 ID 与分区 ID（兼容单源双维度组合筛选）
            val (selectedRankId, selectedPartId) = remember(state.selected) {
                val sel = state.selected
                when {
                    sel == null -> null to null
                    sel.kind == ExploreViewModel.EXPLORE_COMBO_KIND -> {
                        val parts = sel.id.split('|')
                        parts.getOrNull(0) to parts.getOrNull(1)
                    }
                    sel.kind.endsWith("rank") -> sel.id to null
                    else -> null to sel.id
                }
            }

            // 第 2 层榜单列表：全部模式用跨站同步原版榜单；单源模式用该源原版专属榜单
            val rankItems = remember(state.source, state.categories) {
                val src = state.source
                if (src == null) {
                    listOf(
                        CategoryRef(Source.JM, "rank_day", "日榜", "rank"),
                        CategoryRef(Source.JM, "rank_week", "周榜", "rank"),
                        CategoryRef(Source.JM, "rank_month", "月榜", "rank"),
                        CategoryRef(Source.JM, "rank_all", "热门总榜", "rank"),
                    )
                } else {
                    val dynamicRanks = state.categories.filter { it.source == src && it.kind.endsWith("rank") }
                    dynamicRanks.ifEmpty {
                        when (src) {
                            Source.JM -> listOf(
                                CategoryRef(Source.JM, "rank_day", "日榜", "jm_rank"),
                                CategoryRef(Source.JM, "rank_week", "周榜", "jm_rank"),
                                CategoryRef(Source.JM, "rank_month", "月榜", "jm_rank"),
                                CategoryRef(Source.JM, "rank_all", "最多观看", "jm_rank"),
                                CategoryRef(Source.JM, "rank_likes", "最多收藏", "jm_rank"),
                            )
                            Source.PICA -> listOf(
                                CategoryRef(Source.PICA, "rank_day", "24小时榜", "pica_rank"),
                                CategoryRef(Source.PICA, "rank_week", "7日榜", "pica_rank"),
                                CategoryRef(Source.PICA, "rank_month", "30日榜", "pica_rank"),
                                CategoryRef(Source.PICA, "rank_random", "随机本子", "pica_rank"),
                                CategoryRef(Source.PICA, "rank_likes", "最多爱心", "pica_rank"),
                                CategoryRef(Source.PICA, "rank_all", "最多指名", "pica_rank"),
                            )
                            Source.EH -> listOf(
                                CategoryRef(Source.EH, "rank_day", "即时热门", "eh_rank"),
                                CategoryRef(Source.EH, "rank_week", "昨日榜", "eh_rank"),
                                CategoryRef(Source.EH, "rank_month", "月榜", "eh_rank"),
                                CategoryRef(Source.EH, "rank_all", "历史总榜", "eh_rank"),
                                CategoryRef(Source.EH, "rank_watched", "关注更新", "eh_rank"),
                            )
                        }
                    }
                }
            }

            // 第 3 层分区列表：仅在单源（JM / 哔咔 / E站）下展示，默认精选热门常用分区，并支持用户自由删减/排序/新增自定义关键词
            val rawPartitionItems = remember(state.source, state.categories) {
                val src = state.source ?: return@remember emptyList()
                state.categories.filter { it.source == src && !it.kind.endsWith("rank") }.distinctBy { it.id }
            }
            val currentSourceConfig = state.source?.let { partitionConfigs[it] } ?: SourcePartitionConfig()
            val partitionItems = remember(state.source, rawPartitionItems, currentSourceConfig) {
                val src = state.source ?: return@remember emptyList()
                ExplorePartitionStore.resolveDisplayed(src, rawPartitionItems, currentSourceConfig)
            }

            val railAccent = if (colors.isMonochrome) colors.accent else (state.source?.brandColor(isEx) ?: colors.accent)
            val firstRankLabel = if (state.source == Source.EH) "最新画廊" else "最新更新"
            val rankLabels = remember(rankItems, firstRankLabel) {
                listOf(firstRankLabel) + rankItems.map { it.name }
            }
            val selectedRankIdx = remember(selectedRankId, rankItems) {
                if (selectedRankId == null) 0
                else {
                    val idx = rankItems.indexOfFirst { it.id == selectedRankId }
                    if (idx >= 0) idx + 1 else 0
                }
            }
            val partLabels = remember(partitionItems) {
                if (partitionItems.isEmpty()) emptyList() else listOf("全部分区") + partitionItems.map { it.name }
            }
            val selectedPartIdx = remember(selectedPartId, partitionItems) {
                if (selectedPartId == null) 0
                else {
                    val idx = partitionItems.indexOfFirst { it.id == selectedPartId }
                    if (idx >= 0) idx + 1 else 0
                }
            }

            // Unified Sticky Top Header（面 → 线 → 点 三级阶梯排版：第 1 层源胶囊 → 第 2 层无框下划线原版榜单 → 第 3 层 28dp 轻盈分区）
            ExploreStickyHeader(
                state = state,
                gridState = gridState,
                isEx = isEx,
                enabledSources = enabledSources,
                showTopSearchBar = showTopSearchBar,
                railAccent = railAccent,
                rankLabels = rankLabels,
                selectedRankIdx = selectedRankIdx,
                rankItems = rankItems,
                firstRankLabel = firstRankLabel,
                partitionItems = partitionItems,
                partLabels = partLabels,
                selectedPartIdx = selectedPartIdx,
                onIntent = onIntent,
                onOpenSearch = onOpenSearch,
                onEditPartition = { editPartitionSheetOpen = true },
            )

            // Main Feed with Manban Custom Pull-to-Refresh（iOS 顶推留白纯净裸特效）
            ManbanPullToRefreshBox(
                isRefreshing = state.feed.isRefreshing,
                onRefresh = { onIntent(ExploreIntent.Browse(FeedAction.Refresh)) },
                modifier = Modifier.weight(1f),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(effectiveCols),
                    state = gridState,
                    contentPadding = PaddingValues(start = ManbanSpace.PageHorizontal, end = ManbanSpace.PageHorizontal, top = ManbanSpace.Xs, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                    verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
                    modifier = Modifier.fillMaxSize(),
                ) {

                    // 仅在非下拉刷新切换榜单/分区时显示极轻状态条，避免与下拉纯净裸特效重复
                    if (state.feed.loading && !state.feed.isRefreshing && state.feed.cards.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "explore_loading_hint", contentType = "explore_loading") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ManbanLoader(scene = LoadScene.LIST, size = ManbanSize.Xs)
                                Spacer(modifier = Modifier.width(ManbanSpace.Xs))
                                Text("更新中", fontSize = 11.5.sp, color = colors.textMuted, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    // Shimmer Skeleton Cards on Initial Load (strict 4/8dp grid)
                    if (state.feed.loading && state.feed.cards.isEmpty()) {
                        items(effectiveCols * 4, key = { "skel_$it" }, contentType = { "explore_skeleton" }) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.71f)
                                        .clip(RoundedCornerShape(ManbanRadius.Sm))
                                        .background(colors.inputBg),
                                )
                                Spacer(modifier = Modifier.height(ManbanSpace.Xs))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(ManbanSpace.Sm)
                                        .clip(CircleShape)
                                        .background(colors.inputBg),
                                )
                                Spacer(modifier = Modifier.height(ManbanSpace.Xxs))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(ManbanSpace.Xs)
                                        .clip(CircleShape)
                                        .background(colors.inputBg),
                                )
                            }
                        }
                    } else if (state.feed.cards.isEmpty() && !state.feed.loading) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "explore_empty", contentType = "explore_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val failureSummary = emptyFailureSummary
                                if (failureSummary != null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = failureSummary.title,
                                            color = colors.textMuted,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        TextButton(
                                            onClick = {
                                                lastNotifiedFailureSig = ""
                                                onIntent(
                                                    ExploreIntent.Browse(
                                                        FeedAction.Retry(state.feed.failures.singleOrNull()?.source),
                                                    ),
                                                )
                                            },
                                        ) {
                                            Text("重新加载", color = railAccent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                        }
                                    }
                                } else {
                                    Text("当前筛选暂无作品", color = colors.textMuted, fontSize = 13.5.sp)
                                }
                            }
                        }
                    } else {
                        items(state.feed.cards, key = { it.edition.id }, contentType = { "explore_card" }) { card ->
                            val src = card.edition.key.source
                            ComicPosterCard(
                                card = card,
                                imageLoader = imageLoaders.getValue(src),
                                showSourceBadge = state.source == null,
                                coverVeil = false,
                                shelfMode = false,
                                onClick = { onOpenDetail(card.edition.id) },
                            )
                        }
                    }

                    // Embedded Grid-Aligned 3-Piece Pager
                    state.feed.pager?.let { pager ->
                        item(span = { GridItemSpan(maxLineSpan) }, key = "explore_pager", contentType = "explore_pager") {
                            GridAlignedPagerBar(
                                pager = pager,
                                sourceAccent = state.source,
                                onAction = { action -> onIntent(ExploreIntent.Browse(FeedAction.Page(action))) },
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            )
                        }
                    }
                }
            }

            // 自定义分区栏半屏编辑器（删减、置顶、恢复剩余原版分区、新增自定义常用关键词）
            val editingSource = state.source
            if (editPartitionSheetOpen && editingSource != null) {
                PartitionEditorSheet(
                    source = editingSource,
                    isEx = isEx,
                    accent = railAccent,
                    displayed = partitionItems,
                    allRaw = rawPartitionItems,
                    store = partitionStore,
                    onDismiss = { editPartitionSheetOpen = false },
                    onSelectedRemoved = { removedId ->
                        if (selectedPartId == removedId) {
                            onIntent(
                                ExploreIntent.Category(
                                    CategoryRef(editingSource, ExploreViewModel.CLEAR_PARTITION_ID, "全部分区", "cat"),
                                ),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ExploreStickyHeader(
    state: ExploreState,
    gridState: LazyGridState,
    isEx: Boolean,
    enabledSources: Set<Source>,
    showTopSearchBar: Boolean,
    railAccent: Color,
    rankLabels: List<String>,
    selectedRankIdx: Int,
    rankItems: List<CategoryRef>,
    firstRankLabel: String,
    partitionItems: List<CategoryRef>,
    partLabels: List<String>,
    selectedPartIdx: Int,
    onIntent: (ExploreIntent) -> Unit,
    onOpenSearch: () -> Unit,
    onEditPartition: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val isCompact by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 72
        }
    }
    var compactCatOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isCompact) {
        if (!isCompact) compactCatOpen = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCompact) colors.headerStuckBg else colors.screenBg)
            .statusBarsPadding(),
    ) {
        if (showTopSearchBar && !isCompact) {
            TopSearchPillBar(
                onOpenSearch = onOpenSearch,
                modifier = Modifier
                    .padding(horizontal = ManbanSpace.PageHorizontal)
                    .padding(top = ManbanSpace.Xs),
            )
        }

        val singleEnabledSource = enabledSources.singleOrNull()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isCompact) Modifier.height(ManbanSize.Xl) else Modifier)
                .padding(horizontal = ManbanSpace.PageHorizontal)
                .padding(
                    top = if (isCompact) 0.dp else ManbanSpace.Xs,
                    bottom = if (isCompact) 0.dp else ManbanSpace.Xxs,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (singleEnabledSource != null) {
                // 单源杂志风顶栏（Apple Books / 小红书风）：告别孤零零拉宽的单胶囊，左侧品牌点+大标题，右侧自然留白或快捷工具
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = if (isCompact) 0.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isCompact) 8.dp else 9.dp)
                            .clip(CircleShape)
                            .background(singleEnabledSource.brandColor(isEx)),
                    )
                    Text(
                        text = singleEnabledSource.stageNameZh(isEx),
                        fontSize = if (isCompact) 17.sp else 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                }
            } else {
                SourceDockBar(
                    selected = state.source,
                    isEx = isEx,
                    compact = isCompact,
                    enabledSources = enabledSources,
                    onSelect = { onIntent(ExploreIntent.Switch(it)) },
                    modifier = Modifier.weight(1f),
                )
            }
            AnimatedContent(
                targetState = isCompact,
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(140)) },
                label = "explore_compact_actions",
            ) { compact ->
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(ManbanSpace.Xs))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (compactCatOpen) colors.inputBg else Color.Transparent)
                                .clickable { compactCatOpen = !compactCatOpen },
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(
                                icon = ManbanIconKey.CATEGORY_DROP,
                                tint = if (compactCatOpen) railAccent else colors.textPrimary,
                                size = ManbanSize.Xs,
                            )
                        }
                        if (showTopSearchBar) {
                            Spacer(modifier = Modifier.width(ManbanSpace.Xxs))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.inputBg)
                                    .clickable(onClick = onOpenSearch),
                                contentAlignment = Alignment.Center,
                            ) {
                                ManbanGlyph(
                                    icon = ManbanIconKey.SEARCH,
                                    tint = colors.textPrimary,
                                    size = ManbanSize.Xs,
                                )
                            }
                        }
                    }
                } else if (singleEnabledSource != null && !showTopSearchBar) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.cardSolid)
                            .border(0.75.dp, colors.cardBorder, CircleShape)
                            .clickable(onClick = onOpenSearch),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(
                            icon = ManbanIconKey.SEARCH,
                            tint = colors.textPrimary,
                            size = ManbanSize.Xs,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(0.dp))
                }
            }
        }

        // 第 2 层（原版榜单）+ 第 3 层（单源原版分区），下拉浏览时自动折叠让出视野
        AnimatedVisibility(
            visible = !isCompact || compactCatOpen,
            enter = expandVertically(tween(140)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(140)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = ManbanSpace.Xs),
            ) {
                EditorialRankTabBar(
                    labels = rankLabels,
                    selectedIndex = selectedRankIdx,
                    accentColor = railAccent,
                    onSelect = { idx ->
                        if (idx == 0) {
                            val src = state.source
                            if (src == null) {
                                onIntent(ExploreIntent.Category(null))
                            } else {
                                onIntent(
                                    ExploreIntent.Category(
                                        CategoryRef(src, ExploreViewModel.CLEAR_RANK_ID, firstRankLabel, "rank"),
                                    ),
                                )
                            }
                        } else {
                            rankItems.getOrNull(idx - 1)?.let { onIntent(ExploreIntent.Category(it)) }
                        }
                    },
                    modifier = Modifier.padding(top = 2.dp),
                )

                if (state.source != null) {
                    LightPartitionChipRail(
                        labels = if (partLabels.isEmpty()) listOf("全部分区") else partLabels,
                        selectedIndex = selectedPartIdx,
                        accentColor = railAccent,
                        onSelect = { idx ->
                            if (idx == 0) {
                                val src = state.source ?: return@LightPartitionChipRail
                                onIntent(
                                    ExploreIntent.Category(
                                        CategoryRef(src, ExploreViewModel.CLEAR_PARTITION_ID, "全部分区", "cat"),
                                    ),
                                )
                            } else {
                                partitionItems.getOrNull(idx - 1)?.let { onIntent(ExploreIntent.Category(it)) }
                            }
                        },
                        onEditClick = onEditPartition,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PartitionEditorSheet(
    source: Source,
    isEx: Boolean,
    accent: Color,
    displayed: List<CategoryRef>,
    allRaw: List<CategoryRef>,
    store: ExplorePartitionStore,
    onDismiss: () -> Unit,
    onSelectedRemoved: (String) -> Unit,
) {
    val colors = LocalManbanColors.current
    var keywordInput by remember { mutableStateOf("") }
    val displayedIds = remember(displayed) { displayed.map { it.id } }
    val hiddenRaw = remember(allRaw, displayedIds) {
        val set = displayedIds.toSet()
        allRaw.filter { it.id !in set }
    }

    ManbanBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ManbanSpace.PageHorizontal)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "常用分区 · ${if (source == Source.EH && isEx) "Ex站" else source.fullNameZh()}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                )
                TextButton(onClick = { store.reset(source) }) {
                    Text("恢复默认", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = accent)
                }
            }

            // 新增自定义常用关键词
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = keywordInput,
                    onValueChange = { if (it.length <= 24) keywordInput = it },
                    placeholder = { Text("添加常用关键词（如 纯爱、全彩、画师名）", fontSize = 12.5.sp) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (store.addCustomKeyword(source, keywordInput, displayedIds)) {
                            keywordInput = ""
                        }
                    },
                    enabled = keywordInput.trim().isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text("添加", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 当前已展示分区（点击置顶，点 × 隐藏/删除）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "已展示（轻点置顶 · 点 × 移出）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                )
                if (displayed.isEmpty()) {
                    Text("暂无固定分区，可在下方点击添加", fontSize = 12.5.sp, color = colors.textMuted)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        displayed.forEachIndexed { index, cat ->
                            val isCustom = ExplorePartitionStore.extractKeyword(cat) != null
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = if (colors.isDark) 0.20f else 0.11f))
                                    .border(0.75.dp, accent.copy(alpha = if (colors.isDark) 0.45f else 0.30f), CircleShape)
                                    .clickable {
                                        if (index > 0) store.moveToFront(source, cat.id, displayedIds)
                                    }
                                    .padding(start = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (isCustom) "#${cat.name}" else cat.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.16f))
                                        .clickable {
                                            val kw = ExplorePartitionStore.extractKeyword(cat)
                                            if (kw != null) {
                                                store.removeCustomKeyword(source, kw, displayedIds)
                                            } else {
                                                store.togglePartition(source, cat.id, displayedIds)
                                            }
                                            onSelectedRemoved(cat.id)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("×", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, lineHeight = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 更多可用原版分区（轻点 + 加入）
            if (hiddenRaw.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "更多可用分区（轻点添加）",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMuted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        hiddenRaw.forEach { cat ->
                            Row(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(if (colors.isDark) Color(0x14FFFFFF) else Color(0x0B000000))
                                    .clickable { store.togglePartition(source, cat.id, displayedIds) }
                                    .padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                                Text(
                                    text = cat.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

