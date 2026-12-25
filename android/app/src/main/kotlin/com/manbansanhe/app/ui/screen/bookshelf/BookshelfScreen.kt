package com.manbansanhe.app.ui.screen.bookshelf

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.ShelfDockIcon
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import com.manbansanhe.app.ui.designsystem.theme.stageNameZh
import kotlin.math.floor
import kotlin.math.max

/**
 * 1:1 Prototype Bookshelf Screen (matching 05_bookshelf_fav.png & 06_bookshelf_downloaded.png):
 * - Row 1: Unified rounded white search bar;
 * - Row 2: 3-column Shelf Dock (⭐ 收藏 / 🕒 历史观看 / ☑️ 已下载) with handcrafted icons + 26dp glider;
 * - Row 3: Source filter chips (全部 / ● JM / ● 哔咔 / ● E站) + right Two-in-One [⭕ 下载 X% | 管理] hub;
 * - Meta strip ("共 X 本 · 第 P/T 页" | "多站收藏同步" or download hint);
 * - Grouped source sections with colored vertical bar when grouped & source == null;
 * - ZERO favorites continue-reading resume card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookshelfScreen(
    state: BookshelfState,
    settings: Settings?,
    gridState: LazyGridState,
    reselectToken: Long,
    onIntent: (BookshelfIntent) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val realm = settings?.realm ?: Realm.STANDARD
    val coverVeil = settings?.privacy?.coverVeil == true
    val gridKind = when (state.shelf) {
        Shelf.FAVORITES -> Grid.FAVORITES
        Shelf.HISTORY -> Grid.HISTORY
        Shelf.DOWNLOADED -> Grid.DOWNLOADED
    }
    val configuredCols = settings?.portable?.grids?.get(gridKind)?.columns ?: 0
    var queueSheetOpen by remember { mutableStateOf(false) }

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
            // Sticky Header: Search Pill + 3-Tab Bookshelf Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.screenBg)
                    .statusBarsPadding()
                    .padding(top = 8.dp),
            ) {
                TopSearchPillBar(
                    onOpenSearch = onOpenSearch,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                ShelfDockBar(
                    selected = state.shelf,
                    onSelect = { shelf -> onIntent(BookshelfIntent.Scope(shelf, state.source)) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                HorizontalDivider(color = colors.headerHairline, thickness = 0.8.dp)
            }

            // Source Filter Pills + Two-in-One Manage / Download Hub
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val srcOptions: List<Source?> = listOf(null, Source.JM, Source.PICA, Source.EH)
                    srcOptions.forEach { src ->
                        val active = state.source == src
                        val borderColor = when {
                            !active -> Color.Transparent
                            src == null -> colors.textPrimary
                            else -> src.brandColor()
                        }
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(if (active) colors.cardSolid else colors.inputBg)
                                .border(1.2.dp, borderColor, CircleShape)
                                .clickable { onIntent(BookshelfIntent.Scope(state.shelf, src)) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (src != null) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(src.brandColor()))
                            }
                            Text(
                                text = src?.shortNameZh() ?: "全部",
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) colors.textPrimary else colors.textSecondary,
                            )
                        }
                    }
                }

                // Unified Two-in-One Hub: [ ⭕ 下载 XX% | 管理 ] on Downloaded (or when queue active), else [ 管理 ]
                val showDlSlot = state.shelf == Shelf.DOWNLOADED || activeTasks.isNotEmpty() || pausedTasks.isNotEmpty()
                val hubShape = CircleShape
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .shadow(2.dp, hubShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        .clip(hubShape)
                        .background(if (state.managing) colors.accentSoft else colors.cardSolid)
                        .border(1.dp, if (state.managing) colors.accent.copy(alpha = 0.45f) else colors.cardBorder, hubShape),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showDlSlot) {
                        val ringColor = when {
                            activeTasks.isNotEmpty() -> BrandColors.Eh
                            pausedTasks.isNotEmpty() -> BrandColors.Warning
                            else -> colors.textSecondary
                        }
                        val dlLabel = when {
                            activeTasks.isNotEmpty() -> "下载 ${(avgProgress * 100).toInt()}%"
                            pausedTasks.isNotEmpty() -> "已暂停"
                            else -> "队列"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .background(
                                    when {
                                        activeTasks.isNotEmpty() -> BrandColors.Eh.copy(alpha = 0.11f)
                                        pausedTasks.isNotEmpty() -> BrandColors.Warning.copy(alpha = 0.11f)
                                        else -> Color.Transparent
                                    },
                                )
                                .clickable { queueSheetOpen = true }
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.5.dp),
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
                            Text(dlLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ringColor)
                        }
                        Box(modifier = Modifier.width(1.dp).height(13.dp).background(colors.divider))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable { onIntent(BookshelfIntent.Manage(!state.managing)) }
                            .padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (state.managing) "完成" else "管理",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.managing) colors.accent else colors.textSecondary,
                        )
                    }
                }
            }

            // Meta Strip ("共 X 本 · 第 P/T 页" | "多站收藏同步" / group toggle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pageSuffix = (state.feed.pager as? Pager.Indexed)?.let { p ->
                    if (p.total > 1) " · 第 ${p.page}/${p.total} 页" else ""
                }.orEmpty()
                Text(
                    text = "共 ${state.feed.cards.size} 本$pageSuffix",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textMuted,
                )
                val rightHint = when {
                    state.shelf == Shelf.DOWNLOADED && activeTasks.isNotEmpty() ->
                        "正在下载 ${activeTasks.size} 项 · 点右上「下载」管理队列"
                    state.source == null -> if (state.grouped) "按源分组 · 点击切平铺" else "多站平铺 · 点击按源分组"
                    else -> "支持分源筛选与批量管理"
                }
                Text(
                    text = rightHint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = if (state.source == null) {
                        Modifier.clickable { onIntent(BookshelfIntent.Group(!state.grouped)) }
                    } else {
                        Modifier
                    },
                )
            }

            // Batch Manage Bar
            if (state.managing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val allIds = state.feed.cards.map { it.edition.id }.toSet()
                        val allSel = allIds.isNotEmpty() && state.selected.containsAll(allIds)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.inputBg)
                                .clickable {
                                    onIntent(BookshelfIntent.Select(if (allSel) emptySet() else allIds))
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Text(if (allSel) "取消全选" else "全选本页", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        }
                        Text("已选 ${state.selected.size} 项", fontSize = 11.sp, color = colors.textMuted, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val clearLabel = when (state.shelf) {
                            Shelf.FAVORITES -> "清空收藏"
                            Shelf.HISTORY -> "清空历史"
                            Shelf.DOWNLOADED -> "清空下载"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(BrandColors.Danger.copy(alpha = 0.12f))
                                .clickable(enabled = state.feed.cards.isNotEmpty()) {
                                    onIntent(BookshelfIntent.RequestClear(selectionOnly = false))
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Text(clearLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandColors.Danger)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (state.selected.isNotEmpty()) BrandColors.Danger else colors.inputBg)
                                .clickable(enabled = state.selected.isNotEmpty()) {
                                    onIntent(BookshelfIntent.RequestClear(selectionOnly = true))
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text(
                                "删除",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.selected.isNotEmpty()) Color.White else colors.textMuted,
                            )
                        }
                    }
                }
            }

            // Content Grid with PullToRefresh
            PullToRefreshBox(
                isRefreshing = state.feed.isRefreshing,
                onRefresh = { onIntent(BookshelfIntent.Browse(FeedAction.Refresh)) },
                modifier = Modifier.weight(1f),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(effectiveCols),
                    state = gridState,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.feed.cards.isEmpty() && !state.feed.loading && !(state.shelf == Shelf.DOWNLOADED && state.grouped && state.source == null)) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "shelf_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.cardSolid)
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when (state.shelf) {
                                        Shelf.FAVORITES -> "暂无收藏作品"
                                        Shelf.HISTORY -> "暂无观看历史"
                                        Shelf.DOWNLOADED -> "暂无已下载作品"
                                    },
                                    color = colors.textMuted,
                                    fontSize = 13.5.sp,
                                )
                            }
                        }
                    } else if (state.grouped && state.source == null) {
                        val bySource = state.feed.cards.groupBy { it.edition.key.source }
                        Source.entries.forEach { src ->
                            val groupCards = bySource[src].orEmpty()
                            if (groupCards.isEmpty() && state.shelf != Shelf.DOWNLOADED) return@forEach
                            item(span = { GridItemSpan(maxLineSpan) }, key = "grp_${src.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(5.dp)
                                            .height(15.dp)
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
                                    Spacer(modifier = Modifier.weight(1f))
                                    if (state.shelf == Shelf.FAVORITES) {
                                        Text(
                                            text = "账号收藏 · 本地演示 ›",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            if (groupCards.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "grp_empty_${src.name}") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.cardSolid)
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                    ) {
                                        Text("暂无已下载漫画", fontSize = 12.sp, color = colors.textMuted)
                                    }
                                }
                            } else {
                                items(groupCards, key = { it.edition.id }) { card ->
                                    val channel = ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
                                    val isSel = card.edition.id in state.selected
                                    ComicPosterCard(
                                        card = card,
                                        imageLoader = imageLoaderFor(channel),
                                        showSourceBadge = true,
                                        coverVeil = coverVeil,
                                        shelfMode = true,
                                        managing = state.managing,
                                        selected = isSel,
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
                        items(state.feed.cards, key = { it.edition.id }) { card ->
                            val src = card.edition.key.source
                            val channel = ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
                            val isSel = card.edition.id in state.selected
                            ComicPosterCard(
                                card = card,
                                imageLoader = imageLoaderFor(channel),
                                showSourceBadge = true,
                                coverVeil = coverVeil,
                                shelfMode = true,
                                managing = state.managing,
                                selected = isSel,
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
                        item(span = { GridItemSpan(maxLineSpan) }, key = "shelf_pager") {
                            GridAlignedPagerBar(
                                pager = pager,
                                sourceAccent = state.source,
                                onAction = { onIntent(BookshelfIntent.Browse(FeedAction.Page(it))) },
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }
        }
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
                Button(
                    onClick = { onIntent(BookshelfIntent.Confirm(plan.token)) },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Danger, contentColor = Color.White),
                ) {
                    Text("确认删除", fontWeight = FontWeight.Bold)
                }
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
            onDismiss = { queueSheetOpen = false },
            onIntent = onIntent,
        )
    }
}

@Composable
private fun ShelfDockBar(
    selected: Shelf,
    onSelect: (Shelf) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val items = listOf(
        Triple(Shelf.FAVORITES, "收藏", "fav" to BrandColors.Jm),
        Triple(Shelf.HISTORY, "历史观看", "history" to BrandColors.Pica),
        Triple(Shelf.DOWNLOADED, "已下载", "downloaded" to BrandColors.Eh),
    )
    val activeIdx = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val gliderColor = items[activeIdx].third.second

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tabW = maxWidth / 3f
        val gliderOffset by animateDpAsState(
            targetValue = tabW * activeIdx + (tabW - 26.dp) / 2f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "shelfGlider",
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { (shelf, label, pair) ->
                    val (kind, accent) = pair
                    val active = shelf == selected
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(shelf) },
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShelfDockIcon(kind = kind, active = active, tint = colors.textSecondary, size = 18.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            fontSize = 13.5.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (active) accent else colors.textSecondary,
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                Box(
                    modifier = Modifier
                        .offset(x = gliderOffset)
                        .width(26.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(gliderColor),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadQueueSheet(
    queue: List<DownloadTask>,
    onDismiss: () -> Unit,
    onIntent: (BookshelfIntent) -> Unit,
) {
    val colors = LocalManbanColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.cardSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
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
            Spacer(modifier = Modifier.height(6.dp))
            if (queue.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                    Text("当前下载队列为空", color = colors.textMuted, fontSize = 13.5.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    items(queue, key = { it.id }) { task ->
                        val ratio = task.total?.takeIf { it > 0 }?.let { task.done.toFloat() / it.toFloat() } ?: 0f
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.inputBg)
                                .padding(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "离线任务 #${task.editionId}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                when (task.status) {
                                    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> TextButton(
                                        onClick = { onIntent(BookshelfIntent.Pause(task.id)) },
                                    ) { Text("暂停", fontSize = 12.sp) }
                                    DownloadStatus.PAUSED, DownloadStatus.FAILED -> TextButton(
                                        onClick = { onIntent(BookshelfIntent.Resume(task.id)) },
                                    ) { Text("继续", fontSize = 12.sp, color = BrandColors.Eh) }
                                    DownloadStatus.COMPLETED -> Text("已完成", fontSize = 12.sp, color = BrandColors.Eh, fontWeight = FontWeight.Bold)
                                    DownloadStatus.REMOVING -> Text("清理中", fontSize = 12.sp, color = colors.textMuted)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = when (task.status) {
                                    DownloadStatus.PAUSED -> BrandColors.Warning
                                    DownloadStatus.FAILED -> BrandColors.Danger
                                    else -> BrandColors.Eh
                                },
                                trackColor = colors.divider,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = task.error ?: "${task.status.name} · ${task.done}/${task.total ?: "?"} 页",
                                fontSize = 11.sp,
                                color = if (task.error != null) BrandColors.Danger else colors.textMuted,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
