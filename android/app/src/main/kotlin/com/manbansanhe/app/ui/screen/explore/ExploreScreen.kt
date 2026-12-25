package com.manbansanhe.app.ui.screen.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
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
import com.manbansanhe.app.ui.designsystem.components.ComicPosterCard
import com.manbansanhe.app.ui.designsystem.components.GridAlignedPagerBar
import com.manbansanhe.app.ui.designsystem.components.SourceDockBar
import com.manbansanhe.app.ui.designsystem.components.TopSearchPillBar
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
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
    onToggleCoverVeil: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val realm = settings?.realm ?: Realm.STANDARD
    val isEx = realm == Realm.EX
    val coverVeil = settings?.privacy?.coverVeil == true
    val configuredCols = settings?.portable?.grids?.get(Grid.EXPLORE)?.columns ?: 0

    val isCompact by remember(gridState) {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 72
        }
    }
    var categorySheetOpen by remember { mutableStateOf(false) }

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
            // Unified Sticky Top Header (1:1 .top-flat-header)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isCompact) colors.headerStuckBg else colors.screenBg)
                    .statusBarsPadding()
                    .padding(top = 8.dp),
            ) {
                TopSearchPillBar(
                    onOpenSearch = onOpenSearch,
                    modifier = Modifier.padding(horizontal = 14.dp),
                    trailingAction = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .fillMaxHeight()
                                    .background(if (coverVeil) BrandColors.Jm.copy(alpha = 0.08f) else Color.Transparent)
                                    .clickable(onClick = onToggleCoverVeil),
                                contentAlignment = Alignment.Center,
                            ) {
                                ManbanGlyph(
                                    icon = if (coverVeil) ManbanIconKey.EYE_OFF else ManbanIconKey.EYE,
                                    tint = if (coverVeil) BrandColors.Jm else colors.textPrimary,
                                    size = 20.dp,
                                )
                            }
                            if (isCompact && state.categories.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(colors.divider),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .fillMaxHeight()
                                        .clickable { categorySheetOpen = true },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ManbanGlyph(ManbanIconKey.CATEGORY_DROP, colors.textPrimary, size = 19.dp)
                                }
                            }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(4.dp))

                SourceDockBar(
                    selected = state.source,
                    isEx = isEx,
                    onSelect = { onIntent(ExploreIntent.Switch(it)) },
                    modifier = Modifier.padding(horizontal = 6.dp),
                )

                HorizontalDivider(color = colors.headerHairline, thickness = 0.8.dp)

                // Collapsible horizontal category bar (3.5 visible items + right sliders icon)
                AnimatedVisibility(
                    visible = !isCompact,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dedupCats = remember(state.categories) {
                            state.categories.distinctBy { it.name }
                        }
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            item(key = "cat_featured") {
                                ExploreCatPill(
                                    label = "精选推荐",
                                    selected = state.selected == null,
                                    onClick = { onIntent(ExploreIntent.Category(null)) },
                                )
                            }
                            items(dedupCats, key = { "${it.source.name}:${it.kind}:${it.id}" }) { cat ->
                                val isSel = state.selected?.id == cat.id && state.selected.source == cat.source
                                ExploreCatPill(
                                    label = cat.name,
                                    selected = isSel,
                                    onClick = { onIntent(ExploreIntent.Category(cat)) },
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .width(1.dp)
                                .height(18.dp)
                                .background(colors.divider),
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { categorySheetOpen = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.SLIDERS, colors.textSecondary, size = 18.dp)
                        }
                    }
                }
                HorizontalDivider(color = colors.headerHairline, thickness = 0.6.dp)
            }

            // Main Feed with Pull-to-Refresh
            PullToRefreshBox(
                isRefreshing = state.feed.isRefreshing,
                onRefresh = { onIntent(ExploreIntent.Browse(FeedAction.Refresh)) },
                modifier = Modifier.weight(1f),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(effectiveCols),
                    state = gridState,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // Section Title Row ("精选推荐" | "全部三源 · N 部" or tri-tone Level Bars)
                    item(span = { GridItemSpan(maxLineSpan) }, key = "explore_sec_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.selected?.name ?: "精选推荐",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                            )
                            if (state.feed.loading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ManbanLoader(scene = LoadScene.LIST, size = 18.dp)
                                    Text("加载中", fontSize = 12.sp, color = colors.textMuted, fontWeight = FontWeight.Medium)
                                }
                            } else {
                                val srcDesc = state.source?.fullNameZh(isEx) ?: "全部三源"
                                Text(
                                    text = "$srcDesc · ${state.feed.cards.size} 部",
                                    fontSize = 12.sp,
                                    color = colors.textMuted,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    // Failure Banner
                    if (state.feed.failures.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "failures_banner") {
                            ExploreFailureBanner(
                                messages = state.feed.failures.map { it.message },
                                onRetry = {
                                    val retrySource = state.feed.failures.singleOrNull()?.source
                                    onIntent(ExploreIntent.Browse(FeedAction.Retry(retrySource)))
                                },
                            )
                        }
                    }

                    // Shimmer Skeleton Cards on Initial Load (matching 01_explore_light.png)
                    if (state.feed.loading && state.feed.cards.isEmpty()) {
                        items(effectiveCols * 4, key = { "skel_$it" }) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.71f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(colors.inputBg),
                                )
                                Spacer(modifier = Modifier.height(7.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(colors.inputBg),
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.inputBg),
                                )
                            }
                        }
                    } else if (state.feed.cards.isEmpty() && !state.feed.loading) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "explore_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("当前筛选暂无作品", color = colors.textMuted, fontSize = 13.5.sp)
                            }
                        }
                    } else {
                        items(state.feed.cards, key = { it.edition.id }) { card ->
                            val src = card.edition.key.source
                            val channel = ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
                            ComicPosterCard(
                                card = card,
                                imageLoader = imageLoaderFor(channel),
                                showSourceBadge = state.source == null,
                                coverVeil = coverVeil,
                                shelfMode = false,
                                onClick = { onOpenDetail(card.edition.id) },
                            )
                        }
                    }

                    // Embedded Grid-Aligned 3-Piece Pager
                    state.feed.pager?.let { pager ->
                        item(span = { GridItemSpan(maxLineSpan) }, key = "explore_pager") {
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
        }
    }

    if (categorySheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { categorySheetOpen = false },
            containerColor = colors.cardSolid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("选择动态分类（来源实时返回）", fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (state.selected == null) colors.pillActiveBg else colors.inputBg)
                        .clickable {
                            categorySheetOpen = false
                            onIntent(ExploreIntent.Category(null))
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "精选推荐（全部）",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.selected == null) colors.pillActiveText else colors.textPrimary,
                    )
                    if (state.selected == null) {
                        ManbanGlyph(ManbanIconKey.CHECK, colors.pillActiveText, size = 16.dp)
                    }
                }
                state.categories.chunked(3).forEach { rowCats ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowCats.forEach { cat ->
                            val active = state.selected == cat
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) cat.source.brandColor().copy(alpha = 0.16f) else colors.inputBg)
                                    .border(1.dp, if (active) cat.source.brandColor() else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable {
                                        categorySheetOpen = false
                                        onIntent(ExploreIntent.Category(cat))
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${cat.source.shortNameZh()} · ${cat.name}",
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) cat.source.brandColor() else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(3 - rowCats.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ExploreCatPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(if (selected) colors.pillActiveBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 16.dp else 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) colors.pillActiveText else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExploreFailureBanner(
    messages: List<String>,
    onRetry: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BrandColors.Danger.copy(alpha = if (colors.isDark) 0.18f else 0.10f))
            .border(1.dp, BrandColors.Danger.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = messages.distinct().joinToString("；"),
            fontSize = 12.sp,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) {
            Text("重试", color = BrandColors.Danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}
