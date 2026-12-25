package com.manbansanhe.app.ui.screen.reader

import android.app.Activity
import android.graphics.Rect
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.contract.ReaderIntent
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.ReaderState
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Region
import com.manbansanhe.app.contract.Tile
import com.manbansanhe.app.contract.Turn
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.motion.labelZh
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private val ReaderHudGlass = Color(0xEB141A28)
private val ReaderHudBorder = Color(0x28FFFFFF)
private val ReaderMint = Color(0xFF6EE7B7)
private val ReaderMintInk = Color(0xFF0F172A)

/**
 * 1:1 Prototype Fullscreen Immersive Reader Screen (matching 19_reader_loaded.png):
 * - Webtoon vertical scroll (with BitmapRegionDecoder Tile rendering for tall strips), Manga RTL & LTR;
 * - Permanently hides corner status badge during immersive reading;
 * - Floating dark frosted top capsule ("← Title / Source · 第 X / Y 页" + mint "⇄ 换源" pill);
 * - Floating dark frosted bottom panel:
 *   Row 1: "第 X 页 / Y · P%" + "滑条 / 刻度" toggle;
 *   Row 2: Draggable Horizontal Precision Dial Ruler with fading ticks + glowing mint needle (or Slider);
 *   Row 3: 4-slot quick jump ("首页 | -10 页 | +10 页 | 末页");
 *   Row 4: "目录 | [右翻 | 左翻 | 条漫] | 设置";
 * - Preserves ALL security & hardware fixes (explicit Exit, volumeKeys gating, DragInteraction Settled).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    state: ReaderState,
    onIntent: (ReaderIntent) -> Unit,
    onBindVolume: (dialogOpen: Boolean, turn: ((Turn) -> Unit)?) -> Unit,
    onBack: () -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hudVisible by remember { mutableStateOf(true) }
    var useDialRuler by remember { mutableStateOf(true) }
    var directoryOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var switcherOpen by remember { mutableStateOf(false) }
    val anyDialogOpen = directoryOpen || settingsOpen || switcherOpen

    val exitReader: () -> Unit = {
        onIntent(ReaderIntent.Exit)
        onBack()
    }

    BackHandler {
        if (anyDialogOpen) {
            directoryOpen = false
            settingsOpen = false
            switcherOpen = false
        } else {
            exitReader()
        }
    }

    // Keep screen on ONLY while reader is mounted and keepOn enabled
    DisposableEffect(state.prefs.keepOn) {
        val window = (context as? Activity)?.window
        if (state.prefs.keepOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Bind hardware volume keys ONLY when enabled and reader is mounted;
    // NEVER emit ReaderIntent.Exit from key-change disposals (dialogs / setting toggles).
    DisposableEffect(anyDialogOpen, state.prefs.volumeKeys) {
        val turnCallback: ((Turn) -> Unit)? = if (state.prefs.volumeKeys) {
            { turn -> onIntent(ReaderIntent.Step(turn)) }
        } else {
            null
        }
        onBindVolume(anyDialogOpen, turnCallback)
        onDispose {
            onBindVolume(false, null)
        }
    }

    val canvasBg = if (state.prefs.oled) Color.Black else Color(0xFF0E121B)
    val channel = state.channel
    val imageLoader = remember(channel) { channel?.let(imageLoaderFor) }
    val totalPages = state.pages.size
    val currentPageIndex = (state.anchor?.pageIndex ?: 0).coerceIn(0, (totalPages - 1).coerceAtLeast(0))

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(
        initialPage = currentPageIndex,
        pageCount = { totalPages.coerceAtLeast(1) },
    )

    // Sync programmatic anchor changes into list/pager without marking userMoved
    LaunchedEffect(state.anchor?.editionId, state.anchor?.chapterId, state.anchor?.pageIndex, state.prefs.mode, totalPages) {
        val target = state.anchor?.pageIndex ?: return@LaunchedEffect
        if (totalPages <= 0) return@LaunchedEffect
        val clamped = target.coerceIn(0, totalPages - 1)
        if (state.prefs.mode == ReadingMode.WEBTOON) {
            if (listState.firstVisibleItemIndex != clamped) {
                listState.scrollToItem(clamped)
            }
        } else {
            if (pagerState.currentPage != clamped) {
                pagerState.scrollToPage(clamped)
            }
        }
    }

    // Report visible regions & user-driven settle in Webtoon mode
    LaunchedEffect(listState, state.pages, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.index } }
            .distinctUntilChanged()
            .collect { visibleIndices ->
                val regions = visibleIndices.mapNotNull { idx ->
                    val page = state.pages.getOrNull(idx) ?: return@mapNotNull null
                    val w = page.width ?: 1080
                    val h = page.height ?: 1600
                    Region(page = page, bounds = Rect(0, 0, w, h), scale = 1f)
                }
                if (regions.isNotEmpty()) {
                    onIntent(ReaderIntent.Visible(regions))
                }
            }
    }

    val latestAnchorIndex by rememberUpdatedState(state.anchor?.pageIndex)
    var webtoonUserDragged by remember(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        mutableStateOf(false)
    }
    LaunchedEffect(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                webtoonUserDragged = true
            }
        }
    }
    LaunchedEffect(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemIndex }
            .collect { (scrolling, firstIdx) ->
                if (!scrolling && webtoonUserDragged) {
                    webtoonUserDragged = false
                    val page = state.pages.getOrNull(firstIdx) ?: return@collect
                    onIntent(
                        ReaderIntent.Settled(
                            at = ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, 0.0),
                            userMoved = true,
                        ),
                    )
                }
            }
    }

    // Report visible region & user-driven page settle in Horizontal Pager (RTL / LTR) modes
    var pagerUserDragged by remember(pagerState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        mutableStateOf(false)
    }
    LaunchedEffect(pagerState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode == ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                pagerUserDragged = true
            }
        }
    }
    LaunchedEffect(pagerState, state.pages, state.prefs.mode) {
        if (state.prefs.mode == ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .filter { it in state.pages.indices }
            .collect { idx ->
                val page = state.pages[idx]
                val w = page.width ?: 1080
                val h = page.height ?: 1600
                onIntent(ReaderIntent.Visible(listOf(Region(page, Rect(0, 0, w, h), 1f))))
            }
    }
    LaunchedEffect(pagerState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode == ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
            .collect { (scrolling, idx) ->
                if (!scrolling && pagerUserDragged) {
                    pagerUserDragged = false
                    val page = state.pages.getOrNull(idx) ?: return@collect
                    if (idx != latestAnchorIndex) {
                        onIntent(
                            ReaderIntent.Settled(
                                at = ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, 0.0),
                                userMoved = true,
                            ),
                        )
                    }
                }
            }
    }

    val tilesByPage = remember(state.tiles) { state.tiles.groupBy { it.spec.page } }
    val activeEdition = remember(state.versions, state.anchor?.editionId) {
        state.versions.firstOrNull { it.edition.id == state.anchor?.editionId }?.edition
    }
    val sourceLabel = activeEdition?.key?.source?.shortNameZh() ?: "漫瓣"
    val currChTitle = state.chapters.firstOrNull { it.chapterId == state.anchor?.chapterId }?.title

    fun jumpToPageIndex(targetIndex: Int) {
        if (totalPages <= 0) return
        val clamped = targetIndex.coerceIn(0, totalPages - 1)
        val page = state.pages.getOrNull(clamped) ?: return
        onIntent(ReaderIntent.Jump(ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, 0.0)))
        scope.launch {
            if (state.prefs.mode == ReadingMode.WEBTOON) {
                listState.scrollToItem(clamped)
            } else {
                pagerState.scrollToPage(clamped)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBg),
    ) {
        // 1. Reader Canvas Area
        when {
            state.loading && state.pages.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ManbanLoader(
                        scene = LoadScene.READER,
                        readerStyle = state.prefs.style,
                        loadId = state.loadId,
                        active = state.loading,
                        size = 50.dp,
                        label = "正在载入漫画页",
                        onDarkCanvas = true,
                    )
                }
            }
            state.error != null && state.pages.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(state.error.message, color = Color(0xFFFCA5A5), fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = { onIntent(ReaderIntent.Retry) }) {
                        Text("重试加载", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            state.prefs.mode == ReadingMode.WEBTOON -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { hudVisible = !hudVisible },
                ) {
                    itemsIndexed(state.pages, key = { _, p -> "${p.editionId}:${p.chapterId.orEmpty()}:${p.pageIndex}" }) { _, page ->
                        ReaderPageItem(
                            page = page,
                            tiles = tilesByPage[page].orEmpty(),
                            imageLoader = imageLoader,
                            loaderStyle = state.prefs.style,
                            loadId = state.loadId + page.pageIndex,
                            fillHeight = false,
                        )
                    }
                }
            }
            else -> {
                val rtl = state.prefs.mode == ReadingMode.MANGA_RTL
                HorizontalPager(
                    state = pagerState,
                    reverseLayout = rtl,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { hudVisible = !hudVisible },
                ) { idx ->
                    val page = state.pages.getOrNull(idx)
                    if (page != null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ReaderPageItem(
                                page = page,
                                tiles = tilesByPage[page].orEmpty(),
                                imageLoader = imageLoader,
                                loaderStyle = state.prefs.style,
                                loadId = state.loadId + page.pageIndex,
                                fillHeight = true,
                            )
                        }
                    }
                }
            }
        }

        // Loading overlay when switching chapter/source over existing pages
        if (state.loading && state.pages.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ReaderHudGlass)
                    .border(1.dp, ReaderHudBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                ManbanLoader(
                    scene = LoadScene.READER,
                    readerStyle = state.prefs.style,
                    loadId = state.loadId,
                    active = true,
                    size = 44.dp,
                    label = "正在切换画面",
                    onDarkCanvas = true,
                )
            }
        }

        // 2. Eye-Care Dimmer Veil (non-intercepting)
        if (state.prefs.dim > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (state.prefs.dim * 0.72f).coerceIn(0f, 0.72f))),
            )
        }

        // NOTE: Corner status badge is PERMANENTLY HIDDEN during immersive reading.

        // 3. Floating Dark Frosted Top Capsule (19_reader_loaded.png)
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val topShape = RoundedCornerShape(18.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(12.dp, topShape)
                        .clip(topShape)
                        .background(ReaderHudGlass)
                        .border(1.dp, ReaderHudBorder, topShape)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(onClick = exitReader),
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.BACK, Color.White, size = 19.dp)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currChTitle ?: "${activeEdition?.key?.source?.fullNameZh() ?: "漫瓣三合"} · 阅读",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (totalPages > 0) "$sourceLabel · 第 ${currentPageIndex + 1} / $totalPages 页" else "$sourceLabel · 准备中",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    if (state.versions.size > 1) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x2E10B981))
                                .border(1.dp, Color(0x526EE7B7), CircleShape)
                                .clickable { switcherOpen = true }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            ManbanGlyph(ManbanIconKey.SWITCH_SOURCE, ReaderMint, size = 14.dp)
                            Text("换源", color = ReaderMint, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Non-destructive preview-mapped source indicator banner
                state.mapping?.let { mapRes ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xEB2A1E0C))
                            .border(1.dp, BrandColors.Warning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "跨源映射预览中 · 翻页前不覆写本源进度",
                            color = Color(0xFFFDE68A),
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "返回原源",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { onIntent(ReaderIntent.Switch(mapRes.from.editionId, preview = false)) }
                                .padding(start = 8.dp),
                        )
                    }
                }
            }
        }

        // 4. Floating Dark Frosted Bottom Control Panel (19_reader_loaded.png)
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            var scrubPage by remember(currentPageIndex, totalPages) {
                mutableFloatStateOf(currentPageIndex.toFloat())
            }
            val displayPage1 = (scrubPage.roundToInt().coerceIn(0, (totalPages - 1).coerceAtLeast(0))) + 1
            val pct = if (totalPages > 0) ((displayPage1 * 100) / totalPages).coerceIn(0, 100) else 0
            val panelShape = RoundedCornerShape(22.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .shadow(16.dp, panelShape)
                    .clip(panelShape)
                    .background(ReaderHudGlass)
                    .border(1.dp, ReaderHudBorder, panelShape)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                if (totalPages > 1) {
                    // Row 1: "第 64 页 / 186 · 34%" + right "滑条 / 刻度" toggle pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "第 $displayPage1 页",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "/ $totalPages · $pct%",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x22FFFFFF))
                                .border(1.dp, Color(0x24FFFFFF), CircleShape)
                                .clickable { useDialRuler = !useDialRuler }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            ManbanGlyph(
                                icon = if (useDialRuler) ManbanIconKey.SLIDERS else ManbanIconKey.DIAL_RULER,
                                tint = ReaderMint,
                                size = 13.dp,
                            )
                            Text(
                                text = if (useDialRuler) "滑条" else "刻度",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // Row 2: Precision Horizontal Dial Ruler OR Slider (19_reader_loaded.png)
                    if (useDialRuler) {
                        PrecisionDialRuler(
                            value = scrubPage,
                            totalPages = totalPages,
                            onValueChange = { scrubPage = it },
                            onValueChangeFinished = {
                                jumpToPageIndex(scrubPage.roundToInt())
                            },
                        )
                    } else {
                        Slider(
                            value = scrubPage,
                            onValueChange = { scrubPage = it },
                            onValueChangeFinished = { jumpToPageIndex(scrubPage.roundToInt()) },
                            valueRange = 0f..(totalPages - 1).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = ReaderMint,
                                activeTrackColor = ReaderMint,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                            ),
                        )
                    }

                    // Row 3: 4-slot Quick Jump Capsule ("首页 | -10 页 | +10 页 | 末页")
                    val quickSteps = listOf(
                        "首页" to 0,
                        "-10 页" to (currentPageIndex - 10).coerceAtLeast(0),
                        "+10 页" to (currentPageIndex + 10).coerceAtMost(totalPages - 1),
                        "末页" to (totalPages - 1),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color(0x16FFFFFF))
                            .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(13.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        quickSteps.forEachIndexed { idx, (label, target) ->
                            if (idx > 0) {
                                Box(modifier = Modifier.width(1.dp).height(16.dp).background(Color(0x22FFFFFF)))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { jumpToPageIndex(target) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // Row 4: Primary Bar ("目录 | [右翻 | 左翻 | 条漫] | 设置") (19_reader_loaded.png)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReaderHudActionPill(
                        icon = ManbanIconKey.TOC,
                        label = "目录",
                        onClick = { directoryOpen = true },
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x18FFFFFF))
                            .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(14.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val modes = listOf(
                            ReadingMode.MANGA_RTL to "右翻",
                            ReadingMode.MANGA_LTR to "左翻",
                            ReadingMode.WEBTOON to "条漫",
                        )
                        modes.forEach { (m, label) ->
                            val selected = state.prefs.mode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) ReaderMint else Color.Transparent)
                                    .clickable { onIntent(ReaderIntent.Preferences(state.prefs.copy(mode = m))) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selected) ReaderMintInk else Color(0xFFCBD5E1),
                                )
                            }
                        }
                    }

                    ReaderHudActionPill(
                        icon = ManbanIconKey.SLIDERS,
                        label = "设置",
                        onClick = { settingsOpen = true },
                    )
                }
            }
        }
    }

    // Directory Sheet
    if (directoryOpen) {
        val colors = LocalManbanColors.current
        ModalBottomSheet(onDismissRequest = { directoryOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
            ) {
                Text("章节目录", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.chapters.isEmpty()) {
                    Text("单本画廊（共 $totalPages 页）", fontSize = 13.sp, color = colors.textSecondary)
                } else {
                    state.chapters.forEach { ch ->
                        val active = state.anchor?.chapterId == ch.chapterId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) colors.accentSoft else Color.Transparent)
                                .clickable {
                                    directoryOpen = false
                                    onIntent(ReaderIntent.Jump(ReadingAnchor(ch.editionId, ch.chapterId, 0, 0.0)))
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                ch.title,
                                color = if (active) colors.accent else colors.textPrimary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp,
                            )
                            Text(ch.pageCount?.let { "$it 页" } ?: "", color = colors.textMuted, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Source Switcher Sheet
    if (switcherOpen) {
        val colors = LocalManbanColors.current
        ModalBottomSheet(onDismissRequest = { switcherOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("阅读中换源（映射预览）", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text("切到其他源会以映射位置预览，在你实际翻页前不会覆盖目标源原有进度。", fontSize = 12.sp, color = colors.textMuted)
                state.versions.forEach { row ->
                    val current = row.edition.id == state.anchor?.editionId
                    val src = row.edition.key.source
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (current) src.brandColor().copy(alpha = 0.16f) else colors.cardSolid)
                            .border(1.dp, if (current) src.brandColor() else colors.cardBorder, RoundedCornerShape(14.dp))
                            .clickable(enabled = !current) {
                                switcherOpen = false
                                onIntent(ReaderIntent.Switch(row.edition.id, preview = true))
                            }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(src.fullNameZh(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = src.brandColor())
                            Text(
                                text = row.actual?.let { "本源进度：第 ${it.anchor.pageIndex + 1} 页" }
                                    ?: row.mapped?.candidate?.let { "可映射到第 ${it.pageIndex + 1} 页" }
                                    ?: "未读",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                            )
                        }
                        Text(if (current) "当前" else "预览切换 ›", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Reader Settings Sheet
    if (settingsOpen) {
        ReaderSettingsSheet(
            state = state,
            onDismiss = { settingsOpen = false },
            onUpdate = { onIntent(ReaderIntent.Preferences(it)) },
        )
    }
}

@Composable
private fun ReaderHudActionPill(
    icon: ManbanIconKey,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ManbanGlyph(icon, Color.White, size = 15.dp)
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
    }
}

/* ============================================================================
   HORIZONTAL PRECISION DIAL RULER (1:1 Port of 19_reader_loaded.png)
   ============================================================================ */

@Composable
private fun PrecisionDialRuler(
    value: Float,
    totalPages: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val stepDp = if (totalPages <= 15) 26.dp else 13.dp
    val stepPx = with(density) { stepDp.toPx() }
    val majorEvery = if (totalPages <= 20) 5 else 10
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .pointerInput(totalPages, stepPx) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (latestValue - dragAmount / stepPx).coerceIn(0f, (totalPages - 1).toFloat())
                        latestOnValueChange(next)
                    },
                    onDragEnd = { latestOnValueChangeFinished() },
                    onDragCancel = { latestOnValueChangeFinished() },
                )
            },
    ) {
        val centerX = size.width / 2f
        val baselineY = size.height - with(density) { 4.dp.toPx() }
        val minorH = with(density) { 10.dp.toPx() }
        val midH = with(density) { 16.dp.toPx() }
        val majorH = with(density) { 22.dp.toPx() }
        val maxVisibleDist = size.width * 0.49f

        val minIdx = ((value - maxVisibleDist / stepPx).toInt() - 1).coerceAtLeast(0)
        val maxIdx = ((value + maxVisibleDist / stepPx).toInt() + 1).coerceAtMost(totalPages - 1)

        for (i in minIdx..maxIdx) {
            val dx = (i - value) * stepPx
            val x = centerX + dx
            val edgeAlpha = (1f - (abs(dx) / maxVisibleDist)).coerceIn(0f, 1f)
            if (edgeAlpha <= 0.04f) continue

            val pageNum = i + 1
            val isMajor = pageNum == 1 || pageNum == totalPages || pageNum % majorEvery == 0
            val isMid = !isMajor && (majorEvery >= 10 && pageNum % 5 == 0)
            val tickH = when {
                isMajor -> majorH
                isMid -> midH
                else -> minorH
            }
            val tickAlpha = edgeAlpha * when {
                isMajor -> 0.85f
                isMid -> 0.48f
                else -> 0.28f
            }
            drawLine(
                color = Color.White.copy(alpha = tickAlpha),
                start = Offset(x, baselineY - tickH),
                end = Offset(x, baselineY),
                strokeWidth = with(density) { (if (isMajor) 2.dp else 1.3.dp).toPx() },
                cap = StrokeCap.Round,
            )

            if (isMajor && abs(dx) > with(density) { 16.dp.toPx() }) {
                val layout = textMeasurer.measure(
                    text = pageNum.toString(),
                    style = TextStyle(
                        color = Color(0xFFCBD5E1).copy(alpha = edgeAlpha * 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = x - layout.size.width / 2f,
                        y = (baselineY - majorH - layout.size.height - with(density) { 4.dp.toPx() }).coerceAtLeast(0f),
                    ),
                )
            }
        }

        // Fixed glowing mint center needle (19_reader_loaded.png)
        val needleTop = baselineY - with(density) { 29.dp.toPx() }
        drawLine(
            color = ReaderMint.copy(alpha = 0.28f),
            start = Offset(centerX, needleTop),
            end = Offset(centerX, baselineY + with(density) { 2.dp.toPx() }),
            strokeWidth = with(density) { 8.dp.toPx() },
            cap = StrokeCap.Round,
        )
        drawLine(
            color = ReaderMint,
            start = Offset(centerX, needleTop),
            end = Offset(centerX, baselineY + with(density) { 2.dp.toPx() }),
            strokeWidth = with(density) { 2.6.dp.toPx() },
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = ReaderMint,
            radius = with(density) { 3.2.dp.toPx() },
            center = Offset(centerX, needleTop),
        )
    }
}

@Composable
private fun ReaderPageItem(
    page: PageRef,
    tiles: List<Tile>,
    imageLoader: ImageLoader?,
    loaderStyle: ReaderLoadStyle,
    loadId: Long,
    fillHeight: Boolean,
) {
    val ratio = remember(page.width, page.height) {
        val w = page.width
        val h = page.height
        if (w != null && h != null && w > 0 && h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.12f, 3f) else 0.72f
    }

    if (tiles.isNotEmpty()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            tiles.sortedBy { it.spec.top }.forEach { tile ->
                val bmp = tile.bitmap
                if (!bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "第 ${page.pageIndex + 1} 页分片",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    } else if (imageLoader != null) {
        Box(
            modifier = if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(ratio),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = page,
                imageLoader = imageLoader,
                contentDescription = "第 ${page.pageIndex + 1} 页",
                contentScale = if (fillHeight) ContentScale.Fit else ContentScale.FillWidth,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp),
            contentAlignment = Alignment.Center,
        ) {
            ManbanLoader(
                scene = LoadScene.READER,
                readerStyle = loaderStyle,
                loadId = loadId,
                size = 38.dp,
                onDarkCanvas = true,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReaderSettingsSheet(
    state: ReaderState,
    onDismiss: () -> Unit,
    onUpdate: (com.manbansanhe.app.contract.ReaderPrefs) -> Unit,
) {
    val colors = LocalManbanColors.current
    val prefs = state.prefs
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("阅读器设置", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("护眼暗化强度", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("${(prefs.dim * 100).toInt()}%", fontSize = 12.sp, color = colors.textMuted)
                }
                Slider(
                    value = prefs.dim,
                    onValueChange = { onUpdate(prefs.copy(dim = it)) },
                    valueRange = 0f..1f,
                )
            }

            ReaderSwitchRow("OLED 纯黑底色", prefs.oled) { onUpdate(prefs.copy(oled = it)) }
            ReaderSwitchRow("阅读时屏幕常亮", prefs.keepOn) { onUpdate(prefs.copy(keepOn = it)) }
            ReaderSwitchRow("实体音量键翻页（屏蔽系统音量条）", prefs.volumeKeys) { onUpdate(prefs.copy(volumeKeys = it)) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("翻页加载动效（6 款 + 随机）", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReaderLoadStyle.entries.forEach { style ->
                        val active = prefs.style == style
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) colors.accent else colors.inputBg)
                                .clickable { onUpdate(prefs.copy(style = style)) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = style.labelZh(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else colors.textPrimary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ReaderSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 13.5.sp, color = colors.textPrimary)
        ProtoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
