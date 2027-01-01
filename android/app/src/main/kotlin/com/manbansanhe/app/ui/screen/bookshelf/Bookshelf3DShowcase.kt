package com.manbansanhe.app.ui.screen.bookshelf

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size as CoilSize
import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.presentation.FolioSlot
import com.manbansanhe.app.presentation.computeFolioSlots
import com.manbansanhe.app.presentation.folioBookIndexToSlotIndex
import com.manbansanhe.app.presentation.folioSlotToBookIndex
import com.manbansanhe.app.presentation.resolveCardProgressPercent
import com.manbansanhe.app.presentation.resolveCardProgressRatio
import com.manbansanhe.app.presentation.resolveCoverProgressBadge
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class FolioLanding { FIRST, LAST }

private val FolioCoverDecodeSize = CoilSize(360, 506)

private fun buildFolioCoverRequest(
    context: android.content.Context,
    coverUrl: String?,
    forceRefresh: Boolean = false,
): ImageRequest = ImageRequest.Builder(context)
    .data(coverUrl)
    .size(FolioCoverDecodeSize)
    .precision(Precision.INEXACT)
    .crossfade(false)
    .memoryCacheKey(coverUrl?.let { "$it@360x506" })
    .diskCacheKey(coverUrl)
    .apply {
        if (forceRefresh) {
            memoryCachePolicy(CachePolicy.WRITE_ONLY)
        }
    }
    .build()

/**
 * 书架展册模式 v2（炫酷实用升级版）：
 * - 3D CoverFlow 立体扇形景深 + 精装书脊折痕光影 + 极简磨砂玻璃展台；
 * - 底部实体磁吸刻度拨轮（Tactile Scrubber Wheel）：按三源品牌微色渲染波浪刻度齿，一推 60fps 极速切书，伴随定位书名浮标与清脆触觉震动；
 * - 零误触双重无缝换页：① 本页首尾紧接半透明玻璃「回到上一页 / 翻到下一页」翻页卡，轻点无缝续翻（回上一页落焦末本，进下一页落焦首本）；② 拨轮两端 ‹/› 按钮 + 页码快速跳页面板。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Bookshelf3DShowcase(
    cards: List<Card>,
    realm: Realm,
    pager: Pager?,
    sourceAccent: Source?,
    onOpenDetail: (Long) -> Unit,
    onRandomRead: (() -> Unit)? = null,
    randomReadBusy: Boolean = false,
    onPageAction: (PageAction) -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current

    if (cards.isEmpty()) return

    val slots = remember(cards, pager) { computeFolioSlots(cards, pager) }
    val firstBookSlot = remember(slots) { folioBookIndexToSlotIndex(0, slots) }
    val pagerState = rememberPagerState(initialPage = firstBookSlot, pageCount = { slots.size })

    var pendingLanding by remember { mutableStateOf(FolioLanding.FIRST) }
    var jumpSheetOpen by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var lastHapticSlot by remember { mutableIntStateOf(firstBookSlot) }

    // 页面切换加载到新一批作品时，自动落焦到首本或末本，保证跨页阅读动线连续不断裂
    val pageSignature = remember(cards, pager) {
        val pageKey = when (pager) {
            is Pager.Indexed -> "idx_${pager.page}_${pager.total}"
            is Pager.Cursor -> "cur_${pager.canPrev}_${pager.canNext}"
            null -> "none"
        }
        "${pageKey}_${cards.firstOrNull()?.edition?.id ?: 0L}_${cards.size}"
    }
    LaunchedEffect(pageSignature) {
        val targetBookIdx = if (pendingLanding == FolioLanding.LAST) cards.lastIndex else 0
        val targetSlot = folioBookIndexToSlotIndex(targetBookIdx, slots)
        pendingLanding = FolioLanding.FIRST
        if (pagerState.currentPage != targetSlot) {
            pagerState.scrollToPage(targetSlot)
        }
        lastHapticSlot = targetSlot
    }

    val safeSlotIndex = pagerState.currentPage.coerceIn(0, slots.lastIndex)
    val activeSlot = slots[safeSlotIndex]
    val activeBookIdx = folioSlotToBookIndex(safeSlotIndex, slots, cards.size)
    val activeCard = cards[activeBookIdx.coerceIn(0, cards.lastIndex)]
    val activeSource = activeCard.edition.key.source
    val activeBrand = activeSource.brandColor(realm == Realm.EX)
    val effectiveAccent = if (activeSlot is FolioSlot.Book) activeBrand else (sourceAccent?.brandColor(realm == Realm.EX) ?: colors.accent)

    // 切书时的清脆触觉反馈
    LaunchedEffect(safeSlotIndex) {
        if (safeSlotIndex != lastHapticSlot) {
            lastHapticSlot = safeSlotIndex
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // 预热当前及左右各 3 本书封面到共享缓存（与网格模式完全共用 360x506 内存键与磁盘键），滑入视野零白屏
    LaunchedEffect(activeBookIdx, cards, realm) {
        if (cards.isEmpty()) return@LaunchedEffect
        val start = (activeBookIdx - 3).coerceAtLeast(0)
        val end = (activeBookIdx + 3).coerceAtMost(cards.lastIndex)
        for (i in start..end) {
            val c = cards[i]
            val url = c.edition.cover?.takeIf { it.isNotBlank() } ?: continue
            val src = c.edition.key.source
            val channel = ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
            imageLoaderFor(channel).enqueue(buildFolioCoverRequest(ctx, url))
        }
    }

    val canPrev = when (pager) {
        is Pager.Indexed -> pager.page > 1
        is Pager.Cursor -> pager.canPrev
        null -> false
    }
    val canNext = when (pager) {
        is Pager.Indexed -> pager.page < pager.total
        is Pager.Cursor -> pager.canNext
        null -> false
    }

    fun triggerTurnPrev() {
        if (!canPrev) return
        pendingLanding = FolioLanding.LAST
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onPageAction(PageAction.Prev)
    }

    fun triggerTurnNext() {
        if (!canNext) return
        pendingLanding = FolioLanding.FIRST
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onPageAction(PageAction.Next)
    }

    fun triggerJumpTo(targetPage: Int) {
        pendingLanding = FolioLanding.FIRST
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onPageAction(PageAction.Jump(targetPage))
    }

    // 连续浮点书本位置，驱动底部刻度拨轮波浪起伏
    val leadOffset = if (slots.firstOrNull() is FolioSlot.PrevPage) 1f else 0f
    val continuousBookPos = (pagerState.currentPage + pagerState.currentPageOffsetFraction - leadOffset)
        .coerceIn(0f, (cards.lastIndex).coerceAtLeast(0).toFloat())

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 柔焦流光氛围背幕（复用与前景完全一致的 360x506 缓存键，零重复网络抢占）
        Crossfade(
            targetState = activeCard to effectiveAccent,
            animationSpec = tween(220),
            label = "gallery_ambient_backdrop",
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp)
                .align(Alignment.TopCenter),
        ) { (bgCard, bgBrand) ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !bgCard.edition.cover.isNullOrBlank()) {
                    val bgSrc = bgCard.edition.key.source
                    val bgChannel = remember(bgSrc, realm) {
                        ChannelKey(bgSrc, if (bgSrc == Source.EH) realm else Realm.STANDARD)
                    }
                    val bgLoader = remember(bgChannel) { imageLoaderFor(bgChannel) }
                    val bgRequest = remember(ctx, bgCard.edition.cover) {
                        buildFolioCoverRequest(ctx, bgCard.edition.cover)
                    }
                    AsyncImage(
                        model = bgRequest,
                        imageLoader = bgLoader,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(54.dp)
                            .graphicsLayer { alpha = if (colors.isDark) 0.24f else 0.16f },
                    )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                bgBrand.copy(alpha = if (colors.isDark) 0.24f else 0.13f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.40f),
                            radius = size.width * 0.62f,
                        ),
                        radius = size.width * 0.62f,
                        center = Offset(size.width * 0.5f, size.height * 0.40f),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to colors.screenBg.copy(alpha = 0.70f),
                                    0.22f to Color.Transparent,
                                    0.74f to colors.screenBg.copy(alpha = 0.54f),
                                    1.00f to colors.screenBg,
                                ),
                            ),
                        ),
                )
            }
        }

        // 2. 自适应单屏净空纵列：严格预留 navigationBarsPadding + 94dp 液态玻璃 Dock 净空，确保「开始阅读」永远稳悬底栏上方绝不重叠
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(bottom = 94.dp),
        ) {
            val safeHeight = maxHeight
            val coverFlowHeight = (safeHeight * 0.44f).coerceIn(188.dp, 244.dp)
            val cardWidth = (coverFlowHeight * 0.62f).coerceIn(124.dp, 152.dp)
            val needVerticalScroll = safeHeight < 420.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (needVerticalScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (needVerticalScroll) Arrangement.Top else Arrangement.SpaceEvenly,
            ) {
                // --- 2A. 3D CoverFlow 精装画册 + 磨砂玻璃展台 ---
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(coverFlowHeight),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(36.dp)

                    MinimalGlassShelfLedge(
                        accent = effectiveAccent,
                        isDark = colors.isDark,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 5.dp),
                    )

                HorizontalPager(
                    state = pagerState,
                    key = { idx ->
                        when (val s = slots.getOrNull(idx)) {
                            is FolioSlot.Book -> "book_${s.card.edition.id}"
                            is FolioSlot.PrevPage -> "prev_${s.targetPage}"
                            is FolioSlot.NextPage -> "next_${s.targetPage}"
                            null -> "empty_$idx"
                        }
                    },
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    pageSpacing = 10.dp,
                    beyondViewportPageCount = 3,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 16.dp),
                ) { pageIdx ->
                    val slot = slots[pageIdx]
                    val isCurrentFocused by remember(pageIdx) {
                        derivedStateOf { pagerState.currentPage == pageIdx }
                    }
                    val zOrder by remember(pageIdx) {
                        derivedStateOf {
                            val d = abs(pageIdx - pagerState.currentPage).coerceAtMost(5)
                            10f - d.toFloat()
                        }
                    }
                    val pageOffsetProvider = remember(pageIdx) {
                        { (pageIdx - pagerState.currentPage) - pagerState.currentPageOffsetFraction }
                    }

                    Box(
                        modifier = Modifier
                            .zIndex(zOrder)
                            .fillMaxSize(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            when (slot) {
                                is FolioSlot.Book -> {
                                    FolioHardcoverCard(
                                        card = slot.card,
                                        realm = realm,
                                        cardWidth = cardWidth,
                                        isFocused = isCurrentFocused,
                                        pageOffsetProvider = pageOffsetProvider,
                                        density = density,
                                        imageLoaderFor = imageLoaderFor,
                                        onClick = {
                                            if (pageIdx == pagerState.currentPage) {
                                                onOpenDetail(slot.card.edition.id)
                                            } else {
                                                scope.launch { pagerState.animateScrollToPage(pageIdx) }
                                            }
                                        },
                                    )
                                }
                                is FolioSlot.PrevPage -> {
                                    FolioTurnPageGlassCard(
                                        isNext = false,
                                        targetPage = slot.targetPage,
                                        totalPages = slot.totalPages,
                                        accent = effectiveAccent,
                                        cardWidth = cardWidth,
                                        pageOffsetProvider = pageOffsetProvider,
                                        density = density,
                                        onClick = { triggerTurnPrev() },
                                    )
                                }
                                is FolioSlot.NextPage -> {
                                    FolioTurnPageGlassCard(
                                        isNext = true,
                                        targetPage = slot.targetPage,
                                        totalPages = slot.totalPages,
                                        accent = effectiveAccent,
                                        cardWidth = cardWidth,
                                        pageOffsetProvider = pageOffsetProvider,
                                        density = density,
                                        onClick = { triggerTurnNext() },
                                    )
                                }
                            }

                            // 书底接触阴影（仅在 Draw 阶段读取偏移，零重组）
                            Canvas(
                                modifier = Modifier
                                    .width(cardWidth * 0.86f)
                                    .height(7.dp)
                                    .graphicsLayer {
                                        val absOff = abs(pageOffsetProvider()).coerceIn(0f, 2.8f)
                                        val focus = (1f - absOff).coerceIn(0f, 1f)
                                        val scaleVal = (1f - absOff * 0.16f).coerceIn(0.74f, 1f)
                                        scaleX = scaleVal
                                        alpha = focus * 0.85f
                                    },
                            ) {
                                drawOval(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = if (colors.isDark) 0.62f else 0.26f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.width * 0.52f,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // --- 2B. 实体磁吸刻度拨轮 + 定位气球 + 双端翻页键 + 跳页胶囊 ---
            FolioTactileScrubberBar(
                cards = cards,
                realm = realm,
                pager = pager,
                activeBookIdx = activeBookIdx,
                continuousBookPos = continuousBookPos,
                activeCard = activeCard,
                activeBrand = activeBrand,
                canPrev = canPrev,
                canNext = canNext,
                scrubbing = scrubbing,
                onScrubbingChange = { scrubbing = it },
                onScrubToBookIndex = { targetBookIdx ->
                    val targetSlot = folioBookIndexToSlotIndex(targetBookIdx, slots)
                    if (pagerState.currentPage != targetSlot) {
                        scope.launch { pagerState.scrollToPage(targetSlot) }
                    }
                },
                onPrevPage = { triggerTurnPrev() },
                onNextPage = { triggerTurnNext() },
                onOpenJumpSheet = {
                    if (pager is Pager.Indexed && pager.total > 1) {
                        jumpSheetOpen = true
                    }
                },
            )

            Spacer(modifier = Modifier.height(6.dp))

            // --- 2C. 杂志级居中作品信息区（或头尾翻页卡引导） ---
            AnimatedContent(
                targetState = activeSlot,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "editorial_shelf_meta",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            ) { slot ->
                when (slot) {
                    is FolioSlot.Book -> {
                        EditorialBookMetadata(
                            card = slot.card,
                            isEx = realm == Realm.EX,
                            onOpenDetail = { onOpenDetail(slot.card.edition.id) },
                            onRandomRead = onRandomRead,
                            randomReadBusy = randomReadBusy,
                        )
                    }
                    is FolioSlot.PrevPage -> {
                        EditorialTurnPageMetadata(
                            isNext = false,
                            targetPage = slot.targetPage,
                            totalPages = slot.totalPages,
                            accent = effectiveAccent,
                            onConfirm = { triggerTurnPrev() },
                        )
                    }
                    is FolioSlot.NextPage -> {
                        EditorialTurnPageMetadata(
                            isNext = true,
                            targetPage = slot.targetPage,
                            totalPages = slot.totalPages,
                            accent = effectiveAccent,
                            onConfirm = { triggerTurnNext() },
                        )
                    }
                }
            }
            }
        }
    }

    // 快速跳页面板（仅 Pager.Indexed 且总页数 > 1 时可打开）
    if (jumpSheetOpen && pager is Pager.Indexed && pager.total > 1) {
        ManbanBottomSheet(
            onDismissRequest = { jumpSheetOpen = false },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "展册快速跳页（共 ${pager.total} 页）",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "当前第 ${pager.page} 页",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = effectiveAccent,
                    )
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val total = pager.total.coerceAtMost(60)
                    for (p in 1..total) {
                        val isCur = p == pager.page
                        Box(
                            modifier = Modifier
                                .widthIn(min = 52.dp)
                                .clip(RoundedCornerShape(ManbanRadius.Sm))
                                .background(if (isCur) effectiveAccent else colors.inputBg)
                                .border(
                                    1.dp,
                                    if (isCur) effectiveAccent else colors.divider,
                                    RoundedCornerShape(ManbanRadius.Sm),
                                )
                                .clickable {
                                    jumpSheetOpen = false
                                    if (!isCur) triggerJumpTo(p)
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "P$p",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCur) Color.White else colors.textPrimary,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun FolioHardcoverCard(
    card: Card,
    realm: Realm,
    cardWidth: androidx.compose.ui.unit.Dp,
    isFocused: Boolean,
    pageOffsetProvider: () -> Float,
    density: Float,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val src = card.edition.key.source
    val brand = src.brandColor(realm == Realm.EX)
    val channel = remember(src, realm) {
        ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
    }
    val imageLoader = remember(channel) { imageLoaderFor(channel) }
    val coverUrl = card.edition.cover

    var retryNonce by remember(card.edition.id, coverUrl) { mutableIntStateOf(0) }
    var autoRetryCount by remember(card.edition.id, coverUrl) { mutableIntStateOf(0) }
    var loadFailed by remember(card.edition.id, coverUrl) { mutableStateOf(false) }

    // 若封面先前因滑动取消或网络波动加载失败，滑回居中聚焦时自动静默重试（最多 2 次）
    LaunchedEffect(isFocused, loadFailed, coverUrl) {
        if (isFocused && loadFailed && !coverUrl.isNullOrBlank() && autoRetryCount < 2) {
            autoRetryCount++
            loadFailed = false
            retryNonce++
        }
    }

    val coverRequest = remember(ctx, coverUrl, retryNonce) {
        buildFolioCoverRequest(ctx, coverUrl, forceRefresh = retryNonce > 0)
    }
    val bookShape = remember {
        RoundedCornerShape(
            topStart = 6.dp,
            bottomStart = 6.dp,
            topEnd = 14.dp,
            bottomEnd = 14.dp,
        )
    }
    val badge = resolveCoverProgressBadge(card)
    val dimScrimBaseColor = remember(colors.isDark) {
        Color(if (colors.isDark) 0xFF0A0F1A else 0xFF0F172A)
    }
    val dimScrimMaxAlpha = if (colors.isDark) 0.36f else 0.18f
    val cardSpotShadowColor = Color.Black.copy(alpha = if (colors.isDark) 0.58f else 0.24f)

    // 单层 RenderNode 同时完成 3D CoverFlow 旋转、圆角裁剪与阴影，消除双层硬件离屏闪烁与每帧重组
    Box(
        modifier = Modifier
            .width(cardWidth)
            .aspectRatio(0.71f)
            .graphicsLayer {
                val pageOffset = pageOffsetProvider()
                val absOff = abs(pageOffset).coerceIn(0f, 2.8f)
                val focus = (1f - absOff).coerceIn(0f, 1f)
                val scaleVal = (1f - absOff * 0.16f).coerceIn(0.74f, 1f)
                val rotY = (-pageOffset * 26f).coerceIn(-34f, 34f)
                val shiftY = (absOff * 11f) * density
                val alphaVal = (1f - absOff * 0.30f).coerceIn(0.36f, 1f)

                scaleX = scaleVal
                scaleY = scaleVal
                rotationY = rotY
                translationY = shiftY
                cameraDistance = 14f * density
                alpha = alphaVal
                shadowElevation = (6f + 16f * focus) * density
                shape = bookShape
                clip = true
                ambientShadowColor = if (focus > 0.5f) brand.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.22f)
                spotShadowColor = cardSpotShadowColor
            }
            .background(colors.inputBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (loadFailed && isFocused && !coverUrl.isNullOrBlank()) {
                        loadFailed = false
                        retryNonce++
                    } else {
                        onClick()
                    }
                },
            ),
    ) {
        if (!coverUrl.isNullOrBlank()) {
            key(card.edition.id, coverUrl, retryNonce) {
                AsyncImage(
                    model = coverRequest,
                    imageLoader = imageLoader,
                    contentDescription = card.work.title,
                    contentScale = ContentScale.Crop,
                    onState = { st ->
                        when (st) {
                            is AsyncImagePainter.State.Success -> loadFailed = false
                            is AsyncImagePainter.State.Error -> loadFailed = true
                            else -> Unit
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (coverUrl.isNullOrBlank() || loadFailed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                brand.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
                                colors.cardSolid,
                            ),
                        ),
                    )
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = card.work.title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (loadFailed && !coverUrl.isNullOrBlank()) {
                        Text(
                            text = if (isFocused) "封面加载失败 · 轻点重试" else "封面待加载",
                            fontSize = 10.sp,
                            color = colors.textMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // 左上极简来源点标
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 13.dp, top = 7.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(brand.copy(alpha = 0.90f))
                .padding(horizontal = 5.dp, vertical = 1.5.dp),
        ) {
            Text(src.shortNameZh(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }

        // 右下角统一进度/状态角标（P.12 / ✓ 已读 / 离线，绝无「条漫」）
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC0F172A))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(badge, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 精装书脊折痕微光影
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(11.dp)
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black.copy(alpha = 0.28f),
                            0.28f to Color.White.copy(alpha = 0.24f),
                            0.50f to Color.Black.copy(alpha = 0.14f),
                            0.70f to Color.White.copy(alpha = 0.10f),
                            1.00f to Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isFocused) 0.44f else 0.18f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.15f),
                        ),
                    ),
                    shape = bookShape,
                ),
        )

        // 侧册柔和景深暗化层（纯 graphicsLayer alpha 驱动，滑动 0 重组）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val absOff = abs(pageOffsetProvider()).coerceIn(0f, 2.8f)
                    val focus = (1f - absOff).coerceIn(0f, 1f)
                    alpha = if (focus < 0.96f) (1f - focus) * dimScrimMaxAlpha else 0f
                }
                .background(dimScrimBaseColor),
        )
    }
}

/**
 * 头尾无缝衔接半透明液态玻璃翻页卡（滑到本页头尾自动出现，轻点切页零误触）
 */
@Composable
private fun FolioTurnPageGlassCard(
    isNext: Boolean,
    targetPage: Int,
    totalPages: Int?,
    accent: Color,
    cardWidth: androidx.compose.ui.unit.Dp,
    pageOffsetProvider: () -> Float,
    density: Float,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val cardShape = remember { RoundedCornerShape(16.dp) }
    val spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.16f)
    Box(
        modifier = Modifier
            .width(cardWidth)
            .aspectRatio(0.71f)
            .graphicsLayer {
                val pageOffset = pageOffsetProvider()
                val absOff = abs(pageOffset).coerceIn(0f, 2.8f)
                val focus = (1f - absOff).coerceIn(0f, 1f)
                scaleX = (1f - absOff * 0.16f).coerceIn(0.74f, 1f)
                scaleY = (1f - absOff * 0.16f).coerceIn(0.74f, 1f)
                rotationY = (-pageOffset * 26f).coerceIn(-34f, 34f)
                translationY = (absOff * 11f) * density
                cameraDistance = 14f * density
                alpha = (1f - absOff * 0.30f).coerceIn(0.36f, 1f)
                shadowElevation = (4f + 12f * focus) * density
                shape = cardShape
                clip = true
                ambientShadowColor = accent.copy(alpha = 0.24f)
                spotShadowColor = spotColor
            }
            .background(colors.glassStrong)
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (colors.isDark) 0.26f else 0.92f),
                        accent.copy(alpha = 0.35f),
                    ),
                ),
                shape = cardShape,
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(lerp(accent, Color.White, 0.16f), accent),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(
                    if (isNext) ManbanIconKey.CHEVRON_RIGHT else ManbanIconKey.CHEVRON_LEFT,
                    Color.White,
                    size = 20.dp,
                )
            }
            Text(
                text = if (isNext) "翻到下一页" else "回到上一页",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            if (targetPage > 0) {
                Text(
                    text = if (totalPages != null && totalPages > 0) "第 $targetPage / $totalPages 页" else "第 $targetPage 页",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "轻点切换",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
        }
    }
}

/**
 * 底部实体磁吸刻度拨轮 + 拖拽定位气球 + 左右翻页键 + 页码快跳胶囊
 */
@Composable
private fun FolioTactileScrubberBar(
    cards: List<Card>,
    realm: Realm,
    pager: Pager?,
    activeBookIdx: Int,
    continuousBookPos: Float,
    activeCard: Card,
    activeBrand: Color,
    canPrev: Boolean,
    canNext: Boolean,
    scrubbing: Boolean,
    onScrubbingChange: (Boolean) -> Unit,
    onScrubToBookIndex: (Int) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenJumpSheet: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val currentCards by rememberUpdatedState(cards)
    val currentOnScrub by rememberUpdatedState(onScrubToBookIndex)
    val currentOnScrubbing by rememberUpdatedState(onScrubbingChange)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val density = LocalDensity.current
    val padPx = with(density) { 14.dp.toPx() }
    fun xToBookIndex(x: Float): Int {
        val list = currentCards
        if (list.size <= 1) return 0
        val usable = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
        val ratio = ((x - padPx) / usable).coerceIn(0f, 1f)
        return (ratio * list.lastIndex).roundToInt().coerceIn(0, list.lastIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // 拖拽快切时的浮动定位书名气球（不占位跳动：固定 26dp 轻盈悬浮槽）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = scrubbing,
                enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f, animationSpec = tween(120)),
                exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)),
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .clip(CircleShape)
                        .background(colors.glassStrong)
                        .border(1.dp, activeBrand.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(activeBrand),
                    )
                    Text(
                        text = "#${activeBookIdx + 1}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = activeBrand,
                    )
                    Text(
                        text = activeCard.work.title,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!scrubbing) {
                // 非拖动时居中展示极简可点页码快跳胶囊
                val pageSummary = when (pager) {
                    is Pager.Indexed -> "第 ${pager.page}/${pager.total} 页 · 本页 ${activeBookIdx + 1}/${cards.size}"
                    is Pager.Cursor -> "本页 ${activeBookIdx + 1}/${cards.size}"
                    null -> "${activeBookIdx + 1}/${cards.size}"
                }
                val canJump = pager is Pager.Indexed && pager.total > 1
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.glassStrong.copy(alpha = if (colors.isDark) 0.78f else 0.86f))
                        .border(0.8.dp, colors.divider, CircleShape)
                        .clickable(enabled = canJump, onClick = onOpenJumpSheet)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = pageSummary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    if (canJump) {
                        ManbanGlyph(ManbanIconKey.CHEVRON_DOWN, colors.textMuted, size = 11.dp)
                    }
                }
            }
        }

        // 主拨轮行：[‹ 上页] [ ====== 实体磁吸波浪刻度轨道 ====== ] [下页 ›]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            ScrubberPageButton(
                icon = ManbanIconKey.CHEVRON_LEFT,
                enabled = canPrev,
                onClick = onPrevPage,
            )

            // 实体磁吸波浪刻度轨
            val trackShape = RoundedCornerShape(16.dp)
            val frac = if (cards.size > 1) {
                (continuousBookPos / cards.lastIndex.toFloat()).coerceIn(0f, 1f)
            } else {
                0.5f
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(trackShape)
                    .background(colors.glassStrong.copy(alpha = if (colors.isDark) 0.78f else 0.86f))
                    .border(
                        width = if (scrubbing) 1.2.dp else 0.9.dp,
                        color = if (scrubbing) activeBrand.copy(alpha = 0.55f) else colors.glassBorder,
                        shape = trackShape,
                    )
                    .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(cards.size) {
                        detectTapGestures { offset ->
                            currentOnScrub(xToBookIndex(offset.x))
                        }
                    }
                    .pointerInput(cards.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                currentOnScrubbing(true)
                                currentOnScrub(xToBookIndex(startOffset.x))
                            },
                            onDragEnd = { currentOnScrubbing(false) },
                            onDragCancel = { currentOnScrubbing(false) },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                currentOnScrub(xToBookIndex(change.position.x))
                            },
                        )
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                // 三源品牌微色波浪起伏刻度齿
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                ) {
                    val count = cards.size
                    if (count == 0) return@Canvas
                    val step = if (count > 1) size.width / (count - 1).toFloat() else 0f
                    val tickW = 2.8.dp.toPx()
                    val centerY = size.height / 2f
                    for (i in 0 until count) {
                        val x = if (count > 1) i * step else size.width / 2f
                        val dist = abs(i - continuousBookPos)
                        val lift = (1f - dist / 2.6f).coerceIn(0f, 1f)
                        val tickH = (7.dp + (13.dp * lift)).toPx()
                        val tickColor = cards[i].edition.key.source.brandColor(realm == Realm.EX)
                            .copy(alpha = 0.30f + lift * 0.70f)
                        drawRoundRect(
                            color = tickColor,
                            topLeft = Offset(x - tickW / 2f, centerY - tickH / 2f),
                            size = Size(tickW, tickH),
                            cornerRadius = CornerRadius(tickW / 2f, tickW / 2f),
                        )
                    }
                }

                // 发光玻璃悬浮滑块
                val thumbW = 18.dp
                val thumbHalfPx = with(density) { (thumbW / 2f).toPx() }
                val usable = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
                val thumbOffsetX = (padPx + frac * usable - thumbHalfPx).roundToInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(thumbOffsetX, 0) }
                        .width(thumbW)
                        .height(26.dp)
                        .shadow(6.dp, CircleShape, ambientColor = activeBrand.copy(alpha = 0.45f))
                        .clip(CircleShape)
                        .background(activeBrand)
                        .border(1.8.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(11.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.92f)),
                    )
                }
            }

            ScrubberPageButton(
                icon = ManbanIconKey.CHEVRON_RIGHT,
                enabled = canNext,
                onClick = onNextPage,
            )
        }
    }
}

@Composable
private fun ScrubberPageButton(
    icon: ManbanIconKey,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 38.dp)
            .clip(shape)
            .background(colors.glassStrong.copy(alpha = if (colors.isDark) 0.78f else 0.86f))
            .border(0.9.dp, colors.glassBorder, shape)
            .graphicsLayer { alpha = if (enabled) 1f else 0.35f }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ManbanGlyph(icon, colors.textPrimary, size = 16.dp)
    }
}

/**
 * 极简磨砂玻璃展台横条
 */
@Composable
private fun MinimalGlassShelfLedge(
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth(0.86f)
            .height(22.dp),
    ) {
        val w = size.width
        val ledgeTop = 2.dp.toPx()
        val ledgeH = 9.dp.toPx()

        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = if (isDark) 0.44f else 0.11f),
                    Color.Transparent,
                ),
                center = Offset(w / 2f, ledgeTop + ledgeH + 4.dp.toPx()),
                radius = w * 0.46f,
            ),
            topLeft = Offset(w * 0.04f, ledgeTop + ledgeH - 2.dp.toPx()),
            size = Size(w * 0.92f, 11.dp.toPx()),
        )

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.16f to if (isDark) Color(0x1CFFFFFF) else Color(0x88FFFFFF),
                    0.50f to if (isDark) lerp(Color(0x28FFFFFF), accent, 0.18f) else lerp(Color(0xC8FFFFFF), accent, 0.08f),
                    0.84f to if (isDark) Color(0x1CFFFFFF) else Color(0x88FFFFFF),
                    1.00f to Color.Transparent,
                ),
            ),
            topLeft = Offset(0f, ledgeTop),
            size = Size(w, ledgeH),
            cornerRadius = CornerRadius(ledgeH / 2f, ledgeH / 2f),
        )

        drawLine(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.22f to Color.White.copy(alpha = if (isDark) 0.24f else 0.65f),
                    0.50f to Color.White.copy(alpha = if (isDark) 0.52f else 0.95f),
                    0.78f to Color.White.copy(alpha = if (isDark) 0.24f else 0.65f),
                    1.00f to Color.Transparent,
                ),
            ),
            start = Offset(w * 0.06f, ledgeTop + 0.8.dp.toPx()),
            end = Offset(w * 0.94f, ledgeTop + 0.8.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

@Composable
private fun EditorialTurnPageMetadata(
    isNext: Boolean,
    targetPage: Int,
    totalPages: Int?,
    accent: Color,
    onConfirm: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val pageText = when {
        targetPage > 0 && totalPages != null && totalPages > 0 -> "第 $targetPage / $totalPages 页"
        targetPage > 0 -> "第 $targetPage 页"
        else -> if (isNext) "下一页" else "上一页"
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(accent.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
            Text("跨页导航 · $pageText", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = accent)
        }
        Text(
            text = if (isNext) "继续浏览 $pageText 收藏" else "返回浏览 $pageText 收藏",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "滑到这里不会误触，轻点下方按钮或玻璃卡即可无缝续翻",
            fontSize = 11.5.sp,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
        )
        ManbanBeamButton(
            text = if (isNext) "进入下一页" else "回到上一页",
            onClick = onConfirm,
            accentColor = if (colors.isTriFlow) accent else null,
            height = 44.dp,
            modifier = Modifier
                .padding(top = 4.dp)
                .widthIn(min = 176.dp, max = 230.dp),
        )
    }
}

/**
 * 展台下方杂志级极简居中排版（B2 底部彩线光轨主按钮 + 「随缘」一键开看）
 */
@Composable
private fun EditorialBookMetadata(
    card: Card,
    isEx: Boolean,
    onOpenDetail: () -> Unit,
    onRandomRead: (() -> Unit)? = null,
    randomReadBusy: Boolean = false,
) {
    val colors = LocalManbanColors.current
    val src = card.edition.key.source
    val brand = src.brandColor(isEx)
    val pct = resolveCardProgressPercent(card)
    val rawRatio = resolveCardProgressRatio(card)
    val ratio = when {
        card.progress?.finished == true -> 1f
        rawRatio != null -> rawRatio.coerceIn(0.03f, 1f)
        else -> 0f
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(brand.copy(alpha = if (colors.isDark) 0.16f else 0.09f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(brand),
            )
            val badge = resolveCoverProgressBadge(card)
            val statusSuffix = if (badge != null) " · $badge" else ""
            Text(
                text = "${src.fullNameZh(isEx)}$statusSuffix",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = brand,
                maxLines = 1,
            )
        }

        Text(
            text = card.work.title,
            fontSize = 16.sp,
            lineHeight = 20.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val subtitle = buildString {
            card.work.author?.takeIf { it.isNotBlank() }?.let { append(it) }
            if (card.chapterCount > 1) {
                if (isNotEmpty()) append("  ·  ")
                val chIdx = card.currentChapterIndex
                if (card.progress != null && !card.progress.finished && chIdx != null) {
                    append("第 ${chIdx + 1}/${card.chapterCount} 话 · 第 ${card.progress.anchor.pageIndex + 1} 页")
                } else {
                    append("共 ${card.chapterCount} 话")
                    if (card.progress != null && !card.progress.finished) {
                        append("  ·  第 ${card.progress.anchor.pageIndex + 1} 页")
                    }
                }
            } else {
                card.totalPages?.let {
                    if (isNotEmpty()) append("  ·  ")
                    append("${it}P")
                }
                if (card.progress != null && !card.progress.finished) {
                    if (isNotEmpty()) append("  ·  ")
                    append("第 ${card.progress.anchor.pageIndex + 1} 页")
                }
            }
        }
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (ratio > 0f) {
            Row(
                modifier = Modifier.fillMaxWidth(0.66f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0x22FFFFFF) else Color(0x160F172A)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(brand.copy(alpha = 0.72f), brand),
                                ),
                            ),
                    )
                }
                Text(
                    text = if (card.progress?.finished == true) "100%" else "${pct ?: 1}%",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = brand,
                )
            }
        }

        Row(
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ManbanBeamButton(
                text = when {
                    card.progress == null -> "开始阅读"
                    card.progress.finished -> "再看一遍"
                    else -> "继续阅读"
                },
                onClick = onOpenDetail,
                accentColor = if (colors.isTriFlow) brand else null,
                height = 44.dp,
                modifier = if (onRandomRead != null) {
                    Modifier.weight(1f).widthIn(max = 220.dp)
                } else {
                    Modifier.widthIn(min = 176.dp, max = 230.dp)
                },
            )
            if (onRandomRead != null) {
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .clickable(enabled = !randomReadBusy, onClick = onRandomRead)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.SHUFFLE, colors.accent, size = 15.dp)
                    Text(
                        text = if (randomReadBusy) "抽取中" else "随缘",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
