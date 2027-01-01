package com.manbansanhe.app.ui.screen.reader

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Dimension
import coil3.size.Precision
import coil3.size.Size
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.ReaderIntent
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.ReaderState
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Region
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourcePrefs
import com.manbansanhe.app.contract.Tile
import com.manbansanhe.app.contract.Turn
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ColorFilter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.request.transformations
import com.manbansanhe.app.data.network.CropBordersTransformation
import com.manbansanhe.app.data.prefs.ReaderEnhancePrefs
import com.manbansanhe.app.data.prefs.ReaderEnhanceStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.autoScrollPxPerSecond
import com.manbansanhe.app.data.prefs.buildReaderSpreadSlots
import com.manbansanhe.app.data.prefs.findSpreadSlotIndexForPage
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.formatFriendlyError
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.motion.labelZh
import com.manbansanhe.app.ui.designsystem.motion.ConcreteReaderStyles
import com.manbansanhe.app.ui.designsystem.motion.normalizeReaderLoadStyle
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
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
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    val appSettings by remember(graph) {
        graph?.settingsStore?.settings ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var hudVisible by remember { mutableStateOf(true) }
    var scrubberOpen by remember { mutableStateOf(false) }
    var useDialRuler by remember { mutableStateOf(false) }
    var directoryOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var switcherOpen by remember { mutableStateOf(false) }
    var pageActionTarget by remember { mutableStateOf<PageRef?>(null) }
    var isFavorite by remember { mutableStateOf(false) }
    var favPopTrigger by remember { mutableStateOf(0) }
    var readerToast by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current

    // 同步当前漫画的书架收藏态
    val favEditionId = state.anchor?.editionId
    LaunchedEffect(favEditionId, graph) {
        if (favEditionId == null || graph == null) return@LaunchedEffect
        isFavorite = withContext(Dispatchers.IO) {
            runCatching { graph.db.library().favorite(favEditionId) != null }.getOrDefault(false)
        }
    }

    fun toggleReaderFavorite() {
        val id = favEditionId ?: return
        val g = graph ?: return
        val next = !isFavorite
        isFavorite = next
        favPopTrigger++
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        readerToast = if (next) "已加入书架收藏" else "已从书架移除收藏"
        scope.launch(Dispatchers.IO) {
            runCatching { g.library.favorite(id, next) }
        }
    }
    var retryNonces by remember(state.anchor?.editionId, state.anchor?.chapterId) {
        mutableStateOf<Map<Int, Int>>(emptyMap())
    }
    var customBrightness by remember { mutableFloatStateOf(-1f) }
    var autoScrollEnabled by remember { mutableStateOf(false) }
    var channelVersion by remember { mutableStateOf(0) }
    val enhancePrefs by ReaderEnhanceStore.prefs.collectAsState()
    val activeColorFilter = remember(enhancePrefs.colorFilter) { readerColorFilterFor(enhancePrefs.colorFilter) }
    val anyDialogOpen = directoryOpen || settingsOpen || switcherOpen || pageActionTarget != null

    val errSummary = remember(state.error) {
        formatFriendlyError(state.error?.message, state.error?.source)
    }
    var lastNotifiedErrorSig by remember { mutableStateOf("") }
    LaunchedEffect(state.error?.message, state.pages.isEmpty()) {
        val err = state.error
        if (err != null && state.pages.isEmpty()) {
            val sig = "${err.source?.name ?: "ALL"}|${err.message}"
            if (sig != lastNotifiedErrorSig) {
                lastNotifiedErrorSig = sig
                GlobalFeedbackBus.alert(
                    title = errSummary.title,
                    message = errSummary.dialogMessage,
                    tone = if (errSummary.isNetworkIssue) FeedbackTone.WARNING else FeedbackTone.DANGER,
                    confirmLabel = "知道了",
                    actionLabel = "重试加载",
                    onAction = { onIntent(ReaderIntent.Retry) },
                )
            }
        } else {
            lastNotifiedErrorSig = ""
        }
    }

    LaunchedEffect(readerToast) {
        if (readerToast != null) {
            delay(2200L)
            readerToast = null
        }
    }

    val flushProgressBeforeExit = remember { mutableStateOf<(() -> Unit)?>(null) }
    val exitReader: () -> Unit = {
        autoScrollEnabled = false
        flushProgressBeforeExit.value?.invoke()
        onIntent(ReaderIntent.Exit)
        onBack()
    }

    BackHandler {
        if (anyDialogOpen) {
            directoryOpen = false
            settingsOpen = false
            switcherOpen = false
            pageActionTarget = null
        } else {
            exitReader()
        }
    }

    // 独立阅读器屏幕亮度：仅在阅读器内生效，退出后自动恢复系统亮度
    DisposableEffect(customBrightness) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = if (customBrightness >= 0f) {
                customBrightness.coerceIn(0.05f, 1f)
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = lp
        }
        onDispose {
            if (window != null && customBrightness >= 0f) {
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
        }
    }

    // Keep screen on ONLY while reader is mounted and keepOn enabled
    val keepScreenOnEffective = state.prefs.keepOn || enhancePrefs.keepScreenOn
    DisposableEffect(keepScreenOnEffective) {
        val window = (context as? Activity)?.window
        if (keepScreenOnEffective) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // 纯本地前台阅读计时（仅在 RESUMED 前台活跃且有页面时每 5 秒累加一次，退后台自动暂停）
    val readerLifecycleOwner = LocalLifecycleOwner.current
    val statsSource = state.channel?.source
    LaunchedEffect(readerLifecycleOwner, statsSource, state.pages.isNotEmpty()) {
        if (state.pages.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            if (readerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                ReadingStatsStore.recordReadingTime(5L, statsSource)
            }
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
    val imageLoader = remember(channel, channelVersion) { channel?.let(imageLoaderFor) }
    val totalPages = state.pages.size
    val currentPageIndex = (state.anchor?.pageIndex ?: 0).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val readerConfig = LocalConfiguration.current
    val readerDensity = LocalDensity.current
    val useDoublePage = state.prefs.mode != ReadingMode.WEBTOON &&
        enhancePrefs.doublePageLandscape &&
        readerConfig.screenWidthDp >= 600 &&
        readerConfig.screenWidthDp > readerConfig.screenHeightDp
    val spreadSlots = remember(state.pages, useDoublePage, enhancePrefs.doublePageCoverSingle) {
        buildReaderSpreadSlots(
            pages = state.pages,
            doublePage = useDoublePage,
            coverSingle = enhancePrefs.doublePageCoverSingle,
        )
    }

    var lastCountedPageKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.anchor?.editionId, state.anchor?.chapterId, currentPageIndex, totalPages) {
        if (totalPages <= 0) return@LaunchedEffect
        val key = "${state.anchor?.editionId}:${state.anchor?.chapterId}:$currentPageIndex"
        if (lastCountedPageKey != null && lastCountedPageKey != key) {
            ReadingStatsStore.recordPageTurn(1)
        }
        lastCountedPageKey = key
    }

    // 进入漫画与翻页时按用户设定的「预加载页数」主动预热后续图片到 Coil 内存/磁盘缓存
    val preloadWidthPx = remember(readerConfig.screenWidthDp, readerDensity.density) {
        (readerConfig.screenWidthDp * readerDensity.density * 1.5f).toInt().coerceIn(720, 2160)
    }
    LaunchedEffect(
        currentPageIndex,
        state.pages,
        enhancePrefs.preloadAheadPages,
        enhancePrefs.cropBorders,
        imageLoader,
    ) {
        val loader = imageLoader ?: return@LaunchedEffect
        val count = enhancePrefs.preloadAheadPages.coerceIn(0, 20)
        if (count <= 0 || state.pages.isEmpty()) return@LaunchedEffect
        val startIdx = (currentPageIndex + 1).coerceAtMost(state.pages.size)
        val endIdx = (currentPageIndex + count).coerceAtMost(state.pages.lastIndex)
        val disposables = mutableListOf<coil3.request.Disposable>()
        try {
            for (i in startIdx..endIdx) {
                val page = state.pages.getOrNull(i) ?: continue
                val baseKey = "rp_${page.editionId}_${page.chapterId.orEmpty()}_${page.pageIndex}"
                val keyWithCrop = if (enhancePrefs.cropBorders) "${baseKey}_crop" else baseKey
                val builder = ImageRequest.Builder(context)
                    .data(page)
                    .memoryCacheKey(keyWithCrop)
                    .size(Size(Dimension.Pixels(preloadWidthPx), Dimension.Pixels(4096)))
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                if (enhancePrefs.cropBorders) {
                    builder.allowHardware(false)
                    builder.transformations(CropBordersTransformation)
                }
                disposables.add(loader.enqueue(builder.build()))
                delay(60L)
            }
            kotlinx.coroutines.awaitCancellation()
        } finally {
            // 翻页或退出阅读器时立即取消仍在排队的过时预加载请求，确保当前页抢占最高解码优先级
            disposables.forEach { it.dispose() }
        }
    }

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(
        initialPage = findSpreadSlotIndexForPage(spreadSlots, currentPageIndex),
        pageCount = { spreadSlots.size.coerceAtLeast(1) },
    )

    fun reloadSinglePage(page: PageRef) {
        val ch = channel ?: return
        scope.launch {
            readerToast = if (ch.source == Source.EH) {
                "正在切换节点重载第 ${page.pageIndex + 1} 页…"
            } else {
                "正在重新加载第 ${page.pageIndex + 1} 页…"
            }
            runCatching { graph?.networks?.invalidatePage(ch, page) }
            retryNonces = retryNonces + (page.pageIndex to ((retryNonces[page.pageIndex] ?: 0) + 1))
        }
    }

    fun savePageToGallery(page: PageRef) {
        val ch = channel ?: return
        scope.launch {
            readerToast = "正在保存第 ${page.pageIndex + 1} 页…"
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val file = graph?.networks?.existingOrFetchPageFile(ch, page)
                        ?: error("当前通道不可用")
                    saveFileToPicturesGallery(
                        context = context,
                        srcFile = file,
                        displayName = "Petalo_${ch.source.name}_${page.editionId}_p${page.pageIndex + 1}",
                    )
                }
            }
            readerToast = saved.fold(
                onSuccess = { "已保存到相册 Pictures/Petalo" },
                onFailure = { "保存失败：${it.message ?: "请稍后重试"}" },
            )
        }
    }

    fun applyQuickSourcePrefs(nextPrefs: SourcePrefs, toastText: String) {
        val ch = channel ?: return
        val g = graph ?: return
        scope.launch {
            runCatching {
                g.networks.configure(ch, nextPrefs)
                val latest = g.settingsStore.settings.let { flow ->
                    var latestValue = appSettings
                    if (latestValue != null) {
                        g.updateSettingsCache(latestValue.copy(sources = latestValue.sources + (ch.source to nextPrefs)))
                    }
                    latestValue
                }
                channelVersion++
                // 递增所有已展示页的重载计数，使新画质/分流立即作用于当前页
                val bumped = retryNonces.toMutableMap()
                state.pages.forEach { p -> bumped[p.pageIndex] = (bumped[p.pageIndex] ?: 0) + 1 }
                retryNonces = bumped
                readerToast = toastText
            }.onFailure { err ->
                readerToast = "切换失败：${err.message ?: "参数异常"}"
            }
        }
    }

    // Sync programmatic anchor changes into list/pager without marking userMoved
    var lastSyncedScopeKey by remember { mutableStateOf<String?>(null) }
    var pageTurnAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    LaunchedEffect(state.anchor?.editionId, state.anchor?.chapterId, state.anchor?.pageIndex, state.prefs.mode, totalPages) {
        val anchor = state.anchor ?: return@LaunchedEffect
        val target = anchor.pageIndex
        if (totalPages <= 0) return@LaunchedEffect
        val clamped = target.coerceIn(0, totalPages - 1)
        val scopeKey = "${anchor.editionId}:${anchor.chapterId}:${state.prefs.mode}"
        val sameScope = lastSyncedScopeKey == scopeKey
        lastSyncedScopeKey = scopeKey
        if (state.prefs.mode == ReadingMode.WEBTOON) {
            if (!sameScope || listState.firstVisibleItemIndex != clamped) {
                listState.scrollToItem(clamped, 0)
                val targetOffset = anchor.normalizedOffset.coerceIn(0.0, 0.99)
                if (!sameScope && targetOffset > 0.01) {
                    withFrameNanos { }
                    val itemHeight = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == clamped }?.size ?: 0
                    if (itemHeight > 0) {
                        val pxOffset = (itemHeight * targetOffset).toInt().coerceAtLeast(0)
                        if (pxOffset > 0) listState.scrollToItem(clamped, pxOffset)
                    }
                }
            }
        } else {
            val slotIdx = findSpreadSlotIndexForPage(spreadSlots, clamped)
            if (pagerState.currentPage != slotIdx) {
                if (sameScope && abs(slotIdx - pagerState.currentPage) == 1) {
                    pagerState.animateScrollToPage(
                        page = slotIdx,
                        animationSpec = pageTurnAnimationSpec(enhancePrefs.pageTurnEffect),
                    )
                } else {
                    pagerState.scrollToPage(slotIdx)
                }
            }
        }
    }

    // Report visible regions & user-driven settle in Webtoon mode
    LaunchedEffect(listState, state.pages, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.index } }
            .distinctUntilChanged()
            .debounce(100)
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

    fun captureCurrentAnchor(): ReadingAnchor? {
        if (state.pages.isEmpty()) return null
        return if (state.prefs.mode == ReadingMode.WEBTOON) {
            val idx = listState.firstVisibleItemIndex.coerceIn(0, state.pages.lastIndex)
            val page = state.pages[idx]
            val itemHeight = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == idx }?.size ?: 0
            val offset = if (itemHeight > 0) {
                (listState.firstVisibleItemScrollOffset.toDouble() / itemHeight.toDouble()).coerceIn(0.0, 0.99)
            } else {
                0.0
            }
            ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, offset)
        } else {
            val page = spreadSlots.getOrNull(pagerState.currentPage)?.firstOrNull() ?: return null
            ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, 0.0)
        }
    }

    val latestAnchor by rememberUpdatedState(state.anchor)
    val latestAnchorIndex by rememberUpdatedState(state.anchor?.pageIndex)
    var webtoonUserDragged by remember(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        mutableStateOf(false)
    }
    var webtoonEverMoved by remember(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        mutableStateOf(false)
    }
    LaunchedEffect(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                webtoonUserDragged = true
                webtoonEverMoved = true
            }
        }
    }
    // 条漫滚动中跨页即实时落盘（防惯性滑动或自动滚屏中途直接按返回导致丢进度）
    LaunchedEffect(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect {
                if (webtoonUserDragged || autoScrollEnabled) {
                    val anchor = captureCurrentAnchor() ?: return@collect
                    onIntent(ReaderIntent.Settled(at = anchor, userMoved = true))
                }
            }
    }
    LaunchedEffect(listState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode != ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                if (webtoonUserDragged) {
                    webtoonUserDragged = false
                    val anchor = captureCurrentAnchor() ?: return@collect
                    onIntent(ReaderIntent.Settled(at = anchor, userMoved = true))
                }
            }
    }

    // Report visible region & user-driven page settle in Horizontal Pager (RTL / LTR) modes
    var pagerUserDragged by remember(pagerState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        mutableStateOf(false)
    }
    var pagerEverMoved by remember(pagerState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        mutableStateOf(false)
    }
    LaunchedEffect(pagerState, state.pages, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode == ReadingMode.WEBTOON || state.pages.isEmpty()) return@LaunchedEffect
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                pagerUserDragged = true
                pagerEverMoved = true
            }
        }
    }
    LaunchedEffect(pagerState, spreadSlots, state.prefs.mode) {
        if (state.prefs.mode == ReadingMode.WEBTOON || spreadSlots.isEmpty()) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .filter { it in spreadSlots.indices }
            .collect { slotIdx ->
                val regions = spreadSlots[slotIdx].map { page ->
                    val w = page.width ?: 1080
                    val h = page.height ?: 1600
                    Region(page, Rect(0, 0, w, h), 1f)
                }
                if (regions.isNotEmpty()) {
                    onIntent(ReaderIntent.Visible(regions))
                }
            }
    }
    LaunchedEffect(pagerState, spreadSlots, state.anchor?.editionId, state.prefs.mode) {
        if (state.prefs.mode == ReadingMode.WEBTOON || spreadSlots.isEmpty()) return@LaunchedEffect
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
            .collect { (scrolling, slotIdx) ->
                if (!scrolling && pagerUserDragged) {
                    pagerUserDragged = false
                    val page = spreadSlots.getOrNull(slotIdx)?.firstOrNull() ?: return@collect
                    if (page.pageIndex != latestAnchorIndex) {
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

    // 绑定退出前最后一次精准进度刷盘钩子（包含惯性滑动中/页内偏移/自动滚屏位置）
    flushProgressBeforeExit.value = {
        val current = captureCurrentAnchor()
        val moved = webtoonUserDragged || webtoonEverMoved || pagerUserDragged || pagerEverMoved || autoScrollEnabled
        if (current != null && (moved || (latestAnchor != null && current != latestAnchor))) {
            onIntent(ReaderIntent.Settled(at = current, userMoved = true))
        }
    }

    // 条漫模式按帧同步自动滚屏（withFrameNanos 丝滑无抖动，手指拖拽/点击/触底自动暂停）
    LaunchedEffect(autoScrollEnabled, enhancePrefs.autoScrollSpeedLevel, state.prefs.mode, anyDialogOpen, totalPages) {
        if (!autoScrollEnabled || state.prefs.mode != ReadingMode.WEBTOON || anyDialogOpen || totalPages <= 0) {
            return@LaunchedEffect
        }
        val pxPerSec = autoScrollPxPerSecond(enhancePrefs.autoScrollSpeedLevel, readerDensity.density)
        var lastFrameNs = 0L
        while (autoScrollEnabled) {
            if (webtoonUserDragged) {
                autoScrollEnabled = false
                readerToast = "已暂停自动滚屏"
                break
            }
            val deltaPx = withFrameNanos { frameNs ->
                val prev = lastFrameNs
                lastFrameNs = frameNs
                if (prev == 0L) 0f else ((frameNs - prev) / 1_000_000_000f).coerceIn(0f, 0.05f) * pxPerSec
            }
            if (deltaPx > 0.01f) {
                val consumed = listState.scrollBy(deltaPx)
                if (consumed > 0.1f) {
                    webtoonEverMoved = true
                }
                if (consumed <= 0.1f && !listState.canScrollForward) {
                    autoScrollEnabled = false
                    captureCurrentAnchor()?.let { onIntent(ReaderIntent.Settled(at = it, userMoved = true)) }
                    readerToast = "已到达本话末尾"
                    break
                }
            }
        }
    }

    val tilesByPage = remember(state.tiles) { state.tiles.groupBy { it.spec.page } }
    val activeEdition = remember(state.versions, state.anchor?.editionId) {
        state.versions.firstOrNull { it.edition.id == state.anchor?.editionId }?.edition
    }
    val sourceLabel = activeEdition?.key?.source?.shortNameZh() ?: "漫瓣"
    val currChIdx = remember(state.chapters, state.anchor?.chapterId) {
        state.chapters.indexOfFirst { it.chapterId == state.anchor?.chapterId }
    }
    val prevChapter = if (currChIdx > 0) state.chapters[currChIdx - 1] else null
    val nextChapter = if (currChIdx >= 0 && currChIdx + 1 < state.chapters.size) state.chapters[currChIdx + 1] else null
    val currChTitle = state.chapters.getOrNull(currChIdx)?.title

    fun jumpToChapter(ch: com.manbansanhe.app.contract.Chapter) {
        autoScrollEnabled = false
        onIntent(ReaderIntent.Jump(ReadingAnchor(ch.editionId, ch.chapterId, 0, 0.0)))
        readerToast = "已切换至 ${ch.title}"
    }

    fun jumpToPageIndex(targetIndex: Int, animated: Boolean = false) {
        if (totalPages <= 0) return
        val clamped = targetIndex.coerceIn(0, totalPages - 1)
        val page = state.pages.getOrNull(clamped) ?: return
        onIntent(ReaderIntent.Jump(ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, 0.0)))
        pageTurnAnimJob?.cancel()
        pageTurnAnimJob = scope.launch {
            if (state.prefs.mode == ReadingMode.WEBTOON) {
                listState.scrollToItem(clamped)
            } else {
                val targetSlot = findSpreadSlotIndexForPage(spreadSlots, clamped)
                if (animated && abs(targetSlot - pagerState.currentPage) == 1) {
                    pagerState.animateScrollToPage(
                        page = targetSlot,
                        animationSpec = pageTurnAnimationSpec(enhancePrefs.pageTurnEffect),
                    )
                } else {
                    pagerState.scrollToPage(targetSlot)
                }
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = errSummary.title,
                        color = Color(0xFFFCA5A5),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errSummary.toastMessage,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { onIntent(ReaderIntent.Retry) }) {
                        Text("重试加载", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            state.prefs.mode == ReadingMode.WEBTOON -> {
                var webtoonScale by remember(state.anchor?.editionId, state.anchor?.chapterId) { mutableFloatStateOf(1f) }
                var webtoonOffsetX by remember(state.anchor?.editionId, state.anchor?.chapterId) { mutableFloatStateOf(0f) }
                val animatedWebtoonScale by animateFloatAsState(
                    targetValue = webtoonScale,
                    animationSpec = tween(durationMillis = 160),
                    label = "webtoonScale",
                )

                // 条漫模式末页继续上拉弹性加载下一话（松手自动跳转）
                val pullNextOffset = remember(state.anchor?.editionId, state.anchor?.chapterId) { Animatable(0f) }
                val pullThresholdPx = with(readerDensity) { 76.dp.toPx() }
                val maxPullPx = with(readerDensity) { 124.dp.toPx() }
                var pullArmedHaptic by remember(state.anchor?.editionId, state.anchor?.chapterId) { mutableStateOf(false) }
                var pullSwitching by remember(state.anchor?.editionId, state.anchor?.chapterId) { mutableStateOf(false) }
                val latestNextChapter by rememberUpdatedState(nextChapter)

                val pullNextConnection = remember(
                    state.anchor?.editionId,
                    state.anchor?.chapterId,
                    pullThresholdPx,
                    maxPullPx,
                ) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            val cur = pullNextOffset.value
                            if (cur > 0.5f && available.y > 0f) {
                                val nextVal = (cur - available.y * 0.85f).coerceAtLeast(0f)
                                if (nextVal < pullThresholdPx) pullArmedHaptic = false
                                scope.launch { pullNextOffset.snapTo(nextVal) }
                                return Offset(0f, available.y)
                            }
                            return Offset.Zero
                        }

                        override fun onPostScroll(
                            consumed: Offset,
                            available: Offset,
                            source: NestedScrollSource,
                        ): Offset {
                            if (source == NestedScrollSource.UserInput &&
                                available.y < 0f &&
                                !listState.canScrollForward &&
                                !pullSwitching &&
                                state.pages.isNotEmpty()
                            ) {
                                val nextVal = (pullNextOffset.value + (-available.y) * 0.56f).coerceIn(0f, maxPullPx)
                                if (latestNextChapter != null && nextVal >= pullThresholdPx && !pullArmedHaptic) {
                                    pullArmedHaptic = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (nextVal < pullThresholdPx) {
                                    pullArmedHaptic = false
                                }
                                scope.launch { pullNextOffset.snapTo(nextVal) }
                                return Offset(0f, available.y)
                            }
                            return Offset.Zero
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            val cur = pullNextOffset.value
                            if (cur > 0.5f) {
                                val targetCh = latestNextChapter
                                pullArmedHaptic = false
                                if (cur >= pullThresholdPx && targetCh != null && !pullSwitching) {
                                    pullSwitching = true
                                    pullNextOffset.animateTo(0f, tween(durationMillis = 180))
                                    jumpToChapter(targetCh)
                                } else {
                                    pullNextOffset.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.78f, stiffness = 420f),
                                    )
                                }
                                return available
                            }
                            return Velocity.Zero
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .nestedScroll(pullNextConnection)
                        .pointerInput(state.anchor?.editionId, state.anchor?.chapterId) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                do {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2 || webtoonScale > 1.02f) {
                                        val zoom = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        val nextScale = (webtoonScale * zoom).coerceIn(1f, 2.8f)
                                        webtoonScale = nextScale
                                        if (nextScale <= 1.02f) {
                                            webtoonOffsetX = 0f
                                        } else {
                                            val maxX = (size.width * (nextScale - 1f)) / 2f
                                            webtoonOffsetX = (webtoonOffsetX + pan.x).coerceIn(-maxX, maxX)
                                        }
                                        if (pressedCount >= 2 || abs(pan.x) > abs(pan.y) * 1.15f) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = animatedWebtoonScale
                                scaleY = animatedWebtoonScale
                                translationX = webtoonOffsetX
                                translationY = -pullNextOffset.value * 0.48f
                            },
                    ) {
                        itemsIndexed(
                            items = state.pages,
                            key = { _, p -> "${p.editionId}:${p.chapterId.orEmpty()}:${p.pageIndex}" },
                            contentType = { _, _ -> "reader_page" },
                        ) { _, page ->
                            ReaderPageItem(
                                page = page,
                                retryNonce = retryNonces[page.pageIndex] ?: 0,
                                tiles = tilesByPage[page].orEmpty(),
                                imageLoader = imageLoader,
                                loaderStyle = state.prefs.style,
                                loadId = state.loadId + page.pageIndex,
                                fillHeight = false,
                                isEhSource = channel?.source == Source.EH,
                                colorFilter = activeColorFilter,
                                cropBorders = enhancePrefs.cropBorders,
                                onTapCenter = {
                                    if (autoScrollEnabled) {
                                        autoScrollEnabled = false
                                        readerToast = "已暂停自动滚屏"
                                    } else {
                                        hudVisible = !hudVisible
                                        if (!hudVisible) scrubberOpen = false
                                    }
                                },
                                onTapPrev = {
                                    if (autoScrollEnabled) {
                                        autoScrollEnabled = false
                                        readerToast = "已暂停自动滚屏"
                                    } else {
                                        hudVisible = !hudVisible
                                        if (!hudVisible) scrubberOpen = false
                                    }
                                },
                                onTapNext = {
                                    if (autoScrollEnabled) {
                                        autoScrollEnabled = false
                                        readerToast = "已暂停自动滚屏"
                                    } else {
                                        hudVisible = !hudVisible
                                        if (!hudVisible) scrubberOpen = false
                                    }
                                },
                                onDoubleTapWebtoon = {
                                    if (webtoonScale > 1.05f) {
                                        webtoonScale = 1f
                                        webtoonOffsetX = 0f
                                    } else {
                                        webtoonScale = 2.0f
                                    }
                                },
                                onZoomChanged = {},
                                onLongPress = { pageActionTarget = page },
                                onReloadPage = { reloadSinglePage(page) },
                            )
                        }

                        if (state.pages.isNotEmpty() && state.chapters.size > 1) {
                            item(key = "webtoon_pull_next_footer", contentType = "pull_next_footer") {
                                WebtoonPullNextChapterFooter(
                                    nextChapterTitle = nextChapter?.title,
                                    pullFraction = (pullNextOffset.value / pullThresholdPx).coerceIn(0f, 1f),
                                    switching = pullSwitching,
                                    onClickNext = { nextChapter?.let(::jumpToChapter) },
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                val rtl = state.prefs.mode == ReadingMode.MANGA_RTL
                var activePageZoomed by remember(state.anchor?.editionId, state.anchor?.chapterId) {
                    mutableStateOf(false)
                }
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.settledPage }
                        .distinctUntilChanged()
                        .collect { activePageZoomed = false }
                }
                HorizontalPager(
                    state = pagerState,
                    reverseLayout = rtl,
                    userScrollEnabled = !activePageZoomed,
                    key = { idx ->
                        spreadSlots.getOrNull(idx)?.joinToString("|") { "${it.editionId}:${it.chapterId}:${it.pageIndex}" } ?: idx
                    },
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { idx ->
                    val slot = spreadSlots.getOrNull(idx).orEmpty()
                    val pageEffectModifier = Modifier.readerPageTurnEffect(
                        pagerState = pagerState,
                        pageIndex = idx,
                        effect = enhancePrefs.pageTurnEffect,
                        rtl = rtl,
                    )
                    if (slot.size == 2) {
                        val ordered = if (rtl) listOf(slot[1], slot[0]) else slot
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(pageEffectModifier)
                                .background(canvasBg),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ordered.forEach { page ->
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ReaderPageItem(
                                        page = page,
                                        retryNonce = retryNonces[page.pageIndex] ?: 0,
                                        tiles = tilesByPage[page].orEmpty(),
                                        imageLoader = imageLoader,
                                        loaderStyle = state.prefs.style,
                                        loadId = state.loadId + page.pageIndex,
                                        fillHeight = true,
                                        isEhSource = channel?.source == Source.EH,
                                        colorFilter = activeColorFilter,
                                        cropBorders = enhancePrefs.cropBorders,
                                        onTapCenter = { hudVisible = !hudVisible },
                                        onTapPrev = {
                                            val nextSlot = if (rtl) idx + 1 else idx - 1
                                            val target = spreadSlots.getOrNull(nextSlot)?.firstOrNull()?.pageIndex
                                            if (target != null) jumpToPageIndex(target, animated = true)
                                        },
                                        onTapNext = {
                                            val nextSlot = if (rtl) idx - 1 else idx + 1
                                            val target = spreadSlots.getOrNull(nextSlot)?.firstOrNull()?.pageIndex
                                            if (target != null) jumpToPageIndex(target, animated = true)
                                        },
                                        onDoubleTapWebtoon = {},
                                        onZoomChanged = { zoomed ->
                                            if (idx == pagerState.currentPage) {
                                                activePageZoomed = zoomed
                                            }
                                        },
                                        onLongPress = { pageActionTarget = page },
                                        onReloadPage = { reloadSinglePage(page) },
                                    )
                                }
                            }
                        }
                    } else if (slot.size == 1) {
                        val page = slot[0]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(pageEffectModifier)
                                .background(canvasBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            ReaderPageItem(
                                page = page,
                                retryNonce = retryNonces[page.pageIndex] ?: 0,
                                tiles = tilesByPage[page].orEmpty(),
                                imageLoader = imageLoader,
                                loaderStyle = state.prefs.style,
                                loadId = state.loadId + page.pageIndex,
                                fillHeight = true,
                                isEhSource = channel?.source == Source.EH,
                                colorFilter = activeColorFilter,
                                cropBorders = enhancePrefs.cropBorders,
                                onTapCenter = { hudVisible = !hudVisible },
                                onTapPrev = {
                                    val nextSlot = if (rtl) idx + 1 else idx - 1
                                    val target = spreadSlots.getOrNull(nextSlot)?.firstOrNull()?.pageIndex
                                    if (target != null) jumpToPageIndex(target, animated = true)
                                },
                                onTapNext = {
                                    val nextSlot = if (rtl) idx - 1 else idx + 1
                                    val target = spreadSlots.getOrNull(nextSlot)?.firstOrNull()?.pageIndex
                                    if (target != null) jumpToPageIndex(target, animated = true)
                                },
                                onDoubleTapWebtoon = {},
                                onZoomChanged = { zoomed ->
                                    if (idx == pagerState.currentPage) {
                                        activePageZoomed = zoomed
                                    }
                                },
                                onLongPress = { pageActionTarget = page },
                                onReloadPage = { reloadSinglePage(page) },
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(ReaderHudGlass)
                    .border(1.dp, ReaderHudBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                ManbanLoader(
                    scene = LoadScene.READER,
                    readerStyle = state.prefs.style,
                    loadId = state.loadId,
                    active = true,
                    size = 40.dp,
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

        // 3. 无界沉浸顶栏（纯暗角渐隐 + ← / 居中杂志衬线章节名 / 右上角设置滑块）
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xBC000000),
                            0.58f to Color(0x56000000),
                            1.0f to Color.Transparent,
                        ),
                    )
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ReaderBareIconButton(
                        contentDescription = "返回",
                        onClick = exitReader,
                    ) {
                        ReaderThinBackIcon()
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = currChTitle ?: activeEdition?.title ?: "${activeEdition?.key?.source?.fullNameZh() ?: "漫瓣"}",
                            style = TextStyle(
                                color = Color.White.copy(alpha = 0.96f),
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Serif,
                                letterSpacing = 0.4.sp,
                                shadow = Shadow(
                                    color = Color(0x88000000),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 6f,
                                ),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        if (scrubberOpen && totalPages > 0) {
                            Text(
                                text = "${currentPageIndex + 1} / $totalPages",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    ReaderBareIconButton(
                        contentDescription = "阅读设置",
                        onClick = { settingsOpen = true },
                    ) {
                        ReaderThinSlidersIcon()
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
                            .padding(horizontal = 12.dp, vertical = 8.dp),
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

        // 4. 无界沉浸底栏（纯暗角渐隐 + 按需展开磨砂进度胶囊 + 极简 5 枚裸图标：< □ ♡ |—○—| >）
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 4 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            var scrubPage by remember(currentPageIndex, totalPages) {
                mutableFloatStateOf(currentPageIndex.toFloat())
            }
            val displayPage1 = (scrubPage.roundToInt().coerceIn(0, (totalPages - 1).coerceAtLeast(0))) + 1

            val favPopScale = remember { Animatable(1f) }
            LaunchedEffect(favPopTrigger) {
                if (favPopTrigger > 0) {
                    favPopScale.snapTo(1f)
                    favPopScale.animateTo(1.30f, tween(110))
                    favPopScale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.42f to Color(0x6E000000),
                            1.0f to Color(0xD8000000),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 30.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 按需滑出的极简半透明磨砂进度胶囊（点击底栏第 4 个「进度调节」图标显隐）
                AnimatedVisibility(
                    visible = scrubberOpen && totalPages > 1,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xB80C0F16))
                            .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(22.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "$displayPage1",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (useDialRuler) {
                                Box(modifier = Modifier.weight(1f)) {
                                    PrecisionDialRuler(
                                        value = scrubPage,
                                        totalPages = totalPages,
                                        onValueChange = { scrubPage = it },
                                        onValueChangeFinished = { jumpToPageIndex(scrubPage.roundToInt()) },
                                    )
                                }
                            } else {
                                Slider(
                                    value = scrubPage,
                                    onValueChange = { scrubPage = it },
                                    onValueChangeFinished = { jumpToPageIndex(scrubPage.roundToInt()) },
                                    valueRange = 0f..(totalPages - 1).toFloat(),
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                                    ),
                                )
                            }
                            Text(
                                text = "$totalPages",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // 5 枚均匀排布的极简裸图标：<（上一话） · □（目录） · ♡（居中收藏） · |—○—|（进度调节） · >（下一话）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    ReaderBareIconButton(
                        contentDescription = "上一话",
                        enabled = prevChapter != null,
                        onClick = { prevChapter?.let(::jumpToChapter) },
                    ) {
                        ReaderThinChevronIcon(pointingRight = false, alpha = if (prevChapter != null) 0.94f else 0.30f)
                    }

                    ReaderBareIconButton(
                        contentDescription = "章节目录",
                        onClick = { directoryOpen = true },
                    ) {
                        ReaderThinTocSquareIcon()
                    }

                    ReaderBareIconButton(
                        contentDescription = if (isFavorite) "取消收藏" else "收藏漫画",
                        onClick = { toggleReaderFavorite() },
                    ) {
                        ReaderThinHeartIcon(
                            filled = isFavorite,
                            modifier = Modifier.graphicsLayer {
                                scaleX = favPopScale.value
                                scaleY = favPopScale.value
                            },
                        )
                    }

                    ReaderBareIconButton(
                        contentDescription = "进度调节",
                        enabled = totalPages > 1,
                        onClick = { scrubberOpen = !scrubberOpen },
                    ) {
                        ReaderThinProgressIcon(
                            active = scrubberOpen,
                            alpha = if (totalPages > 1) 0.94f else 0.32f,
                        )
                    }

                    ReaderBareIconButton(
                        contentDescription = "下一话",
                        enabled = nextChapter != null,
                        onClick = { nextChapter?.let(::jumpToChapter) },
                    ) {
                        ReaderThinChevronIcon(pointingRight = true, alpha = if (nextChapter != null) 0.94f else 0.30f)
                    }
                }
            }
        }
        // 底部迷你状态条（沉浸阅读隐藏 HUD 时展示页码 / 时间 / 电量）
        if (enhancePrefs.showMiniStatusBar && !hudVisible && totalPages > 0) {
            ReaderMiniStatusOverlay(
                currentPage1 = currentPageIndex + 1,
                totalPages = totalPages,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }

        // 条漫自动滚屏悬浮微控条
        if (autoScrollEnabled && state.prefs.mode == ReadingMode.WEBTOON && !hudVisible) {
            ReaderAutoScrollFloatingBar(
                running = autoScrollEnabled,
                speedLevel = enhancePrefs.autoScrollSpeedLevel,
                onToggle = { autoScrollEnabled = !autoScrollEnabled },
                onSpeedChange = { ReaderEnhanceStore.setAutoScrollSpeed(it) },
                onClose = { autoScrollEnabled = false },
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }

        // 轻提示胶囊（保存相册 / 切节点重载 / 切画质）
        AnimatedVisibility(
            visible = readerToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 72.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xEB111827))
                    .border(1.dp, Color(0x386EE7B7), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = readerToast.orEmpty(),
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    // 单页长按操作面板（保存相册 / 强制重载）
    pageActionTarget?.let { targetPage ->
        val colors = LocalManbanColors.current
        ManbanBottomSheet(
            onDismissRequest = { pageActionTarget = null },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "第 ${targetPage.pageIndex + 1} 页操作",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                pageActionTarget = null
                                reloadSinglePage(targetPage)
                            }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ManbanGlyph(ManbanIconKey.REFRESH, colors.accent, size = 16.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (channel?.source == Source.EH) "换节点重载" else "重新加载本页",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accent)
                            .clickable {
                                pageActionTarget = null
                                savePageToGallery(targetPage)
                            }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ManbanGlyph(ManbanIconKey.DOWNLOAD, Color.White, size = 16.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "保存到相册",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Directory Sheet（弹出时自动将当前在读话定位至列表正中央，清晰展示上下话数）
    if (directoryOpen) {
        val colors = LocalManbanColors.current
        val activeChapterIdx = remember(state.chapters, state.anchor?.chapterId) {
            state.chapters.indexOfFirst { it.chapterId == state.anchor?.chapterId }
        }
        val dirListState = rememberLazyListState(
            initialFirstVisibleItemIndex = if (activeChapterIdx >= 0) {
                (activeChapterIdx - 3).coerceAtLeast(0)
            } else {
                0
            },
        )
        val densityLocal = LocalDensity.current
        LaunchedEffect(activeChapterIdx, state.chapters.size) {
            if (activeChapterIdx < 0 || state.chapters.isEmpty()) return@LaunchedEffect
            val viewportHeight = snapshotFlow {
                val info = dirListState.layoutInfo
                info.viewportEndOffset - info.viewportStartOffset
            }.first { it > 0 }
            val fallbackItemPx = with(densityLocal) { 46.dp.roundToPx() }
            val itemHeight = dirListState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == activeChapterIdx }?.size
                ?: dirListState.layoutInfo.visibleItemsInfo.firstOrNull()?.size
                ?: fallbackItemPx
            val centerScrollOffset = -((viewportHeight - itemHeight) / 2).coerceAtLeast(0)
            dirListState.scrollToItem(index = activeChapterIdx, scrollOffset = centerScrollOffset)
        }

        ManbanBottomSheet(
            onDismissRequest = { directoryOpen = false },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "章节目录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    if (state.chapters.isNotEmpty()) {
                        val posText = if (activeChapterIdx >= 0) {
                            "第 ${activeChapterIdx + 1} / ${state.chapters.size} 话"
                        } else {
                            "共 ${state.chapters.size} 话"
                        }
                        Text(
                            text = posText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textMuted,
                        )
                    }
                }
                if (state.chapters.isEmpty()) {
                    Text(
                        text = "单本画廊（共 $totalPages 页）",
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 20.dp),
                    )
                } else {
                    LazyColumn(
                        state = dirListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itemsIndexed(
                            items = state.chapters,
                            key = { _, ch -> "${ch.editionId}_${ch.chapterId}" },
                        ) { _, ch ->
                            val active = state.anchor?.chapterId == ch.chapterId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.accentSoft else Color.Transparent)
                                    .border(
                                        width = if (active) 1.dp else 0.dp,
                                        color = if (active) colors.accent.copy(alpha = 0.28f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        directoryOpen = false
                                        onIntent(ReaderIntent.Jump(ReadingAnchor(ch.editionId, ch.chapterId, 0, 0.0)))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (active) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(colors.accent),
                                        )
                                    }
                                    Text(
                                        text = ch.title,
                                        color = if (active) colors.accent else colors.textPrimary,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (active) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.accent.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "在读",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent,
                                            )
                                        }
                                    }
                                    ch.pageCount?.let {
                                        Text("$it 页", color = colors.textMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Source Switcher Sheet
    if (switcherOpen) {
        val colors = LocalManbanColors.current
        ManbanBottomSheet(onDismissRequest = { switcherOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("阅读中换源（映射预览）", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text("切到其他源会以映射位置预览，在你实际翻页前不会覆盖目标源原有进度。", fontSize = 12.sp, color = colors.textMuted)
                state.versions.forEach { row ->
                    val current = row.edition.id == state.anchor?.editionId
                    val src = row.edition.key.source
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (current) src.brandColor().copy(alpha = 0.16f) else colors.cardSolid)
                            .border(1.dp, if (current) src.brandColor() else colors.cardBorder, RoundedCornerShape(14.dp))
                            .clickable(enabled = !current) {
                                switcherOpen = false
                                onIntent(ReaderIntent.Switch(row.edition.id, preview = true))
                            }
                            .padding(16.dp),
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
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Reader Settings Sheet
    if (settingsOpen) {
        ReaderSettingsSheet(
            state = state,
            sourcePrefs = channel?.let { appSettings?.sources?.get(it.source) },
            enhancePrefs = enhancePrefs,
            customBrightness = customBrightness,
            autoScrollEnabled = autoScrollEnabled,
            onDismiss = { settingsOpen = false },
            onUpdate = { onIntent(ReaderIntent.Preferences(it)) },
            onBrightnessChange = { customBrightness = it },
            onAutoScrollChange = { enabled, speedLevel ->
                autoScrollEnabled = enabled
                ReaderEnhanceStore.setAutoScrollSpeed(speedLevel)
            },
            onUpdateSourcePrefs = { next, msg -> applyQuickSourcePrefs(next, msg) },
            onOpenSwitcher = if (state.versions.size > 1) {
                {
                    settingsOpen = false
                    switcherOpen = true
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ReaderBareIconButton(
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ReaderThinBackIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val col = Color.White.copy(alpha = 0.94f)
        drawLine(col, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.46f, h * 0.25f)
            lineTo(w * 0.21f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.75f)
        }
        drawPath(arrow, col, style = stroke)
    }
}

@Composable
private fun ReaderThinSlidersIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.65.dp.toPx()
        val col = Color.White.copy(alpha = 0.94f)
        val r = 2.3.dp.toPx()
        val rows = listOf(0.28f to 0.36f, 0.50f to 0.66f, 0.72f to 0.44f)
        rows.forEach { (yf, xf) ->
            val y = h * yf
            val x = w * xf
            drawLine(col, Offset(w * 0.16f, y), Offset(w * 0.84f, y), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(Color(0xFF0B0D12), radius = r, center = Offset(x, y))
            drawCircle(col, radius = r, center = Offset(x, y), style = Stroke(width = sw))
        }
    }
}

@Composable
private fun ReaderThinChevronIcon(pointingRight: Boolean, alpha: Float) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            if (pointingRight) {
                moveTo(w * 0.38f, h * 0.22f)
                lineTo(w * 0.66f, h * 0.50f)
                lineTo(w * 0.38f, h * 0.78f)
            } else {
                moveTo(w * 0.62f, h * 0.22f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.62f, h * 0.78f)
            }
        }
        drawPath(p, Color.White.copy(alpha = alpha), style = stroke)
    }
}

@Composable
private fun ReaderThinTocSquareIcon() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.65.dp.toPx()
        val col = Color.White.copy(alpha = 0.94f)
        drawRoundRect(
            color = col,
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.68f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.5.dp.toPx()),
            style = Stroke(width = sw),
        )
        drawLine(col, Offset(w * 0.33f, h * 0.40f), Offset(w * 0.67f, h * 0.40f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(col, Offset(w * 0.33f, h * 0.60f), Offset(w * 0.56f, h * 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun ReaderThinHeartIcon(filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.50f, h * 0.84f)
            cubicTo(w * 0.18f, h * 0.62f, w * 0.10f, h * 0.38f, w * 0.22f, h * 0.23f)
            cubicTo(w * 0.31f, h * 0.13f, w * 0.45f, h * 0.16f, w * 0.50f, h * 0.27f)
            cubicTo(w * 0.55f, h * 0.16f, w * 0.69f, h * 0.13f, w * 0.78f, h * 0.23f)
            cubicTo(w * 0.90f, h * 0.38f, w * 0.82f, h * 0.62f, w * 0.50f, h * 0.84f)
            close()
        }
        if (filled) {
            drawPath(heart, Color(0xFFFB7185), style = Fill)
        } else {
            drawPath(
                heart,
                Color.White.copy(alpha = 0.94f),
                style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun ReaderThinProgressIcon(active: Boolean, alpha: Float) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.65.dp.toPx()
        val col = if (active) ReaderMint else Color.White.copy(alpha = alpha)
        val y = h * 0.50f
        drawLine(col.copy(alpha = col.alpha * 0.65f), Offset(w * 0.16f, h * 0.28f), Offset(w * 0.16f, h * 0.72f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col.copy(alpha = col.alpha * 0.65f), Offset(w * 0.84f, h * 0.28f), Offset(w * 0.84f, h * 0.72f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col, Offset(w * 0.16f, y), Offset(w * 0.84f, y), strokeWidth = sw, cap = StrokeCap.Round)
        val r = 2.6.dp.toPx()
        drawCircle(Color(0xFF0B0D12), radius = r, center = Offset(w * 0.56f, y))
        drawCircle(col, radius = r, center = Offset(w * 0.56f, y), style = Stroke(width = sw))
    }
}

@Composable
private fun WebtoonPullNextChapterFooter(
    nextChapterTitle: String?,
    pullFraction: Float,
    switching: Boolean,
    onClickNext: () -> Unit,
) {
    val hasNext = nextChapterTitle != null
    val armed = hasNext && pullFraction >= 0.99f
    val ringColor = if (armed || switching) ReaderMint else Color.White.copy(alpha = 0.90f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF080A0E),
                    1f to Color(0xFF0E121A),
                ),
            )
            .clickable(enabled = hasNext && !switching, onClick = onClickNext)
            .padding(top = 28.dp, bottom = 78.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (hasNext) {
            Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 2.2.dp.toPx()
                    val pad = sw
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - pad * 2, size.height - pad * 2)
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = sw),
                    )
                    val sweep = if (switching) 270f else 360f * pullFraction
                    if (sweep > 1f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round),
                        )
                    }
                    // Upward arrow inside ring
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val arrowW = 4.5.dp.toPx()
                    val arrowH = 5.5.dp.toPx()
                    val arrowPath = Path().apply {
                        moveTo(cx, cy + arrowH * 0.65f)
                        lineTo(cx, cy - arrowH * 0.65f)
                        moveTo(cx - arrowW, cy - arrowH * 0.05f)
                        lineTo(cx, cy - arrowH * 0.68f)
                        lineTo(cx + arrowW, cy - arrowH * 0.05f)
                    }
                    drawPath(
                        arrowPath,
                        ringColor,
                        style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            Text(
                text = when {
                    switching -> "正在切换至下一话…"
                    armed -> "松开手指 · 立即跳转下一话"
                    else -> "继续上拉 · 加载下一话"
                },
                color = if (armed || switching) ReaderMint else Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "下一话：$nextChapterTitle",
                color = Color.White.copy(alpha = 0.48f),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                text = "已是最新一话",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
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
                        fontFamily = HarmonyOsSansFontFamily,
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
    retryNonce: Int,
    tiles: List<Tile>,
    imageLoader: ImageLoader?,
    loaderStyle: ReaderLoadStyle,
    loadId: Long,
    fillHeight: Boolean,
    isEhSource: Boolean,
    colorFilter: ColorFilter? = null,
    cropBorders: Boolean = false,
    onTapCenter: () -> Unit,
    onTapPrev: () -> Unit,
    onTapNext: () -> Unit,
    onDoubleTapWebtoon: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onLongPress: () -> Unit,
    onReloadPage: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val maxWidthPx = remember(configuration.screenWidthDp, density.density) {
        val screenWidthPx = (configuration.screenWidthDp * density.density).toInt()
        (screenWidthPx * 1.5f).toInt().coerceIn(720, 2160)
    }
    val fallbackRatio = remember(page.width, page.height) {
        val w = page.width
        val h = page.height
        if (w != null && h != null && w > 0 && h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.08f, 4f) else 0.72f
    }
    var resolvedRatio by remember(page, retryNonce) { mutableFloatStateOf(fallbackRatio) }
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = tween(durationMillis = 140),
        label = "pageScale",
    )

    val latestTapCenter by rememberUpdatedState(onTapCenter)
    val latestTapPrev by rememberUpdatedState(onTapPrev)
    val latestTapNext by rememberUpdatedState(onTapNext)
    val latestDoubleTapWebtoon by rememberUpdatedState(onDoubleTapWebtoon)
    val latestZoomChanged by rememberUpdatedState(onZoomChanged)
    val latestLongPress by rememberUpdatedState(onLongPress)

    LaunchedEffect(scale, fillHeight) {
        if (fillHeight) {
            latestZoomChanged(scale > 1.02f)
        }
    }

    // 单页模式：Initial 通道优先捕获双指缩放/放大态平移（不与 HorizontalPager 打架），
    // 未放大单指放行给 detectTapGestures（双击 1x<->2.2x、长按存图、三区点击翻页/HUD）
    val gestureModifier = if (fillHeight) {
        Modifier
            .pointerInput(page) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || scale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 3.2f)
                            scale = nextScale
                            if (nextScale <= 1.02f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val maxX = (size.width * (nextScale - 1f)) / 2f
                                val maxY = (size.height * (nextScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                            }
                            if (pointerCount >= 2 || abs(panChange.x) > 2f || abs(panChange.y) > 2f) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(page) {
                detectTapGestures(
                    onDoubleTap = { tapPos ->
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val targetScale = 2.2f
                            scale = targetScale
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val maxX = (size.width * (targetScale - 1f)) / 2f
                            val maxY = (size.height * (targetScale - 1f)) / 2f
                            offset = Offset(
                                x = ((centerX - tapPos.x) * (targetScale - 1f)).coerceIn(-maxX, maxX),
                                y = ((centerY - tapPos.y) * (targetScale - 1f)).coerceIn(-maxY, maxY),
                            )
                        }
                    },
                    onLongPress = { latestLongPress() },
                    onTap = { pos ->
                        if (scale > 1.05f) {
                            latestTapCenter()
                        } else {
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            when {
                                pos.x < w * 0.28f -> latestTapPrev()
                                pos.x > w * 0.72f -> latestTapNext()
                                else -> latestTapCenter()
                            }
                        }
                    },
                )
            }
    } else {
        Modifier.pointerInput(page) {
            detectTapGestures(
                onDoubleTap = { latestDoubleTapWebtoon() },
                onTap = { latestTapCenter() },
                onLongPress = { latestLongPress() },
            )
        }
    }

    if (tiles.isNotEmpty()) {
        val renderedTiles = remember(tiles) {
            tiles.sortedBy { it.spec.top }.mapNotNull { tile ->
                val bmp = tile.bitmap
                if (bmp.isRecycled) null else bmp.asImageBitmap()
            }
        }
        Column(modifier = Modifier.fillMaxWidth().then(gestureModifier)) {
            renderedTiles.forEach { imageBitmap ->
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "第 ${page.pageIndex + 1} 页分片",
                    contentScale = ContentScale.FillWidth,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else if (imageLoader != null) {
        val request = remember(page, retryNonce, maxWidthPx, cropBorders) {
            val baseKey = "rp_${page.editionId}_${page.chapterId.orEmpty()}_${page.pageIndex}"
            val keyWithCrop = if (cropBorders) "${baseKey}_crop" else baseKey
            val builder = ImageRequest.Builder(context)
                .data(page)
                .memoryCacheKey(if (retryNonce > 0) "${keyWithCrop}_r$retryNonce" else keyWithCrop)
                .size(Size(Dimension.Pixels(maxWidthPx), Dimension.Pixels(4096)))
                .precision(Precision.INEXACT)
                .crossfade(false)
            if (cropBorders) {
                builder.allowHardware(false)
                builder.transformations(CropBordersTransformation)
            }
            builder.build()
        }
        var painterState by remember(request) {
            mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
        }
        Box(
            modifier = (if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(resolvedRatio))
                .clipToBounds()
                .then(gestureModifier),
            contentAlignment = Alignment.Center,
        ) {
            // 将 graphicsLayer 直接挂在 AsyncImage 外层容器上，保持缩放/平移状态稳定
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (fillHeight) {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            translationX = offset.x
                            translationY = offset.y
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = request,
                    imageLoader = imageLoader,
                    contentDescription = "第 ${page.pageIndex + 1} 页",
                    contentScale = if (fillHeight) ContentScale.Fit else ContentScale.FillWidth,
                    colorFilter = colorFilter,
                    onState = { newState ->
                        painterState = newState
                        if (newState is AsyncImagePainter.State.Success) {
                            val s = newState.painter.intrinsicSize
                            if (s.width > 1f && s.height > 1f) {
                                val r = (s.width / s.height).coerceIn(0.08f, 4f)
                                if (abs(r - resolvedRatio) > 0.01f) {
                                    resolvedRatio = r
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                when (val currentState = painterState) {
                    is AsyncImagePainter.State.Error -> {
                        val errMsg = currentState.result.throwable.message?.take(60) ?: "图片加载失败"
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(ReaderHudGlass)
                                .border(1.dp, ReaderHudBorder, RoundedCornerShape(18.dp))
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "第 ${page.pageIndex + 1} 页加载失败",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = errMsg,
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ReaderMint)
                                    .clickable(onClick = onReloadPage)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ManbanGlyph(ManbanIconKey.REFRESH, ReaderMintInk, size = 14.dp)
                                Text(
                                    text = if (isEhSource) "换节点重载" else "重试本页",
                                    color = ReaderMintInk,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                    is AsyncImagePainter.State.Loading, AsyncImagePainter.State.Empty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x33141A28)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "第 ${page.pageIndex + 1} 页",
                                color = Color(0x99FFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    is AsyncImagePainter.State.Success -> Unit
                }
            }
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
                size = 40.dp,
                onDarkCanvas = true,
            )
        }
    }
}

private fun saveFileToPicturesGallery(context: Context, srcFile: File, displayName: String) {
    val ext = srcFile.extension.lowercase().ifBlank { "jpg" }
    val mime = when (ext) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/jpeg"
    }
    val fileName = "${displayName}_${System.currentTimeMillis() % 10000}.$ext"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Petalo")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建相册条目")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                srcFile.inputStream().use { inp -> inp.copyTo(out) }
            } ?: error("无法写入图片流")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Petalo")
        if (!dir.exists()) dir.mkdirs()
        srcFile.copyTo(File(dir, fileName), overwrite = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReaderSettingsSheet(
    state: ReaderState,
    sourcePrefs: SourcePrefs?,
    enhancePrefs: ReaderEnhancePrefs,
    customBrightness: Float,
    autoScrollEnabled: Boolean,
    onDismiss: () -> Unit,
    onUpdate: (com.manbansanhe.app.contract.ReaderPrefs) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onAutoScrollChange: (Boolean, Int) -> Unit,
    onUpdateSourcePrefs: (SourcePrefs, String) -> Unit,
    onOpenSwitcher: (() -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    val prefs = state.prefs
    val activeSource = state.channel?.source
    ManbanBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("阅读器设置", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                if (onOpenSwitcher != null) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentSoft)
                            .clickable(onClick = onOpenSwitcher)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ManbanGlyph(ManbanIconKey.SWITCH_SOURCE, colors.accent, size = 14.dp)
                        Text("切换站点源", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 0. 阅读方向（条漫 / 日漫右翻 / 左向右翻）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardSolid)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val modes = listOf(
                    ReadingMode.WEBTOON to "条漫模式",
                    ReadingMode.MANGA_RTL to "日漫右翻",
                    ReadingMode.MANGA_LTR to "左向右翻",
                )
                modes.forEach { (m, label) ->
                    val selected = prefs.mode == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) colors.pillActiveBg else Color.Transparent)
                            .clickable { onUpdate(prefs.copy(mode = m)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) colors.pillActiveText else colors.textSecondary,
                        )
                    }
                }
            }

            // 1. 当前源画质与通道直切
            if (activeSource != null && sourcePrefs != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${activeSource.fullNameZh()} · 画质与通道快捷切换",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeSource.brandColor(),
                    )
                    when (activeSource) {
                        Source.PICA -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    Quality.LOW to "低",
                                    Quality.STANDARD to "标准",
                                    Quality.HIGH to "高清",
                                    Quality.ORIGINAL to "原图",
                                ).forEach { (q, label) ->
                                    val selected = sourcePrefs.quality == q
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) activeSource.brandColor() else colors.inputBg)
                                            .clickable {
                                                onUpdateSourcePrefs(sourcePrefs.copy(quality = q), "哔咔已切为「$label」画质")
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) colors.onAccent else colors.textPrimary,
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("channel1" to "分流 1", "channel2" to "分流 2", "channel3" to "分流 3").forEach { (id, label) ->
                                    val selected = sourcePrefs.apiRoute.equals(id, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) colors.accent else colors.inputBg)
                                            .clickable {
                                                onUpdateSourcePrefs(sourcePrefs.copy(apiRoute = id), "哔咔已切换至$label")
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) colors.onAccent else colors.textSecondary,
                                        )
                                    }
                                }
                            }
                        }
                        Source.EH -> {
                            ReaderSwitchRow(
                                label = "优先加载原始原图（会额外消耗配额）",
                                checked = sourcePrefs.original,
                            ) { enabled ->
                                onUpdateSourcePrefs(
                                    sourcePrefs.copy(original = enabled),
                                    if (enabled) "E站已开启原图优先" else "E站已切回省流重采样图",
                                )
                            }
                        }
                        Source.JM -> {
                            Text("JM 服务器固定分辨率，支持一键切换图片 CDN 分流：", fontSize = 11.5.sp, color = colors.textMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("route1" to "分流 1", "route2" to "分流 2", "route3" to "分流 3").forEach { (id, label) ->
                                    val selected = sourcePrefs.imageRoute.equals(id, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) activeSource.brandColor() else colors.inputBg)
                                            .clickable {
                                                onUpdateSourcePrefs(sourcePrefs.copy(imageRoute = id), "JM 图床已切换至$label")
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) colors.onAccent else colors.textPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 独立屏幕亮度调节（仅在阅读器内生效）
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("阅读器独立亮度", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (customBrightness < 0f) "跟随系统" else "${(customBrightness * 100).roundToInt()}%",
                            fontSize = 12.sp,
                            color = colors.textMuted,
                        )
                        if (customBrightness >= 0f) {
                            Text(
                                text = "恢复系统",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.clickable { onBrightnessChange(-1f) },
                            )
                        }
                    }
                }
                Slider(
                    value = if (customBrightness < 0f) 0.5f else customBrightness,
                    onValueChange = { onBrightnessChange(it.coerceIn(0.05f, 1f)) },
                    valueRange = 0.05f..1f,
                )
            }

            // 3. 护眼暗化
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

            // 4. 条漫自动滚屏速度（5 档丝滑帧同步）
            if (prefs.mode == ReadingMode.WEBTOON) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderSwitchRow("条漫自动滚屏（轻触/拖拽暂停）", autoScrollEnabled) {
                        onAutoScrollChange(it, enhancePrefs.autoScrollSpeedLevel)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "慢", 2 to "舒适", 3 to "适中", 4 to "快", 5 to "极速").forEach { (lvl, label) ->
                            val selected = enhancePrefs.autoScrollSpeedLevel == lvl
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.accent else colors.inputBg)
                                    .clickable { onAutoScrollChange(autoScrollEnabled, lvl) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // 5. 进阶阅读与护眼（5 款翻页特效 / 4 档滤镜 / 屏幕常亮 / 迷你状态条 / 自动切白边 / 横屏双页）
            ReaderEnhanceSettingsCard(
                prefs = enhancePrefs,
                onKeepScreenOn = {
                    ReaderEnhanceStore.setKeepScreenOn(it)
                    onUpdate(prefs.copy(keepOn = it))
                },
                onMiniStatusBar = { ReaderEnhanceStore.setShowMiniStatusBar(it) },
                onColorFilter = { ReaderEnhanceStore.setColorFilter(it) },
                onPageTurnEffect = { ReaderEnhanceStore.setPageTurnEffect(it) },
                onCropBorders = { ReaderEnhanceStore.setCropBorders(it) },
                onDoublePageLandscape = { ReaderEnhanceStore.setDoublePageLandscape(it) },
                onDoublePageCoverSingle = { ReaderEnhanceStore.setDoublePageCoverSingle(it) },
                onPreloadAheadPages = { ReaderEnhanceStore.setPreloadAheadPages(it) },
            )

            ReaderSwitchRow("OLED 纯黑底色", prefs.oled) { onUpdate(prefs.copy(oled = it)) }
            ReaderSwitchRow("实体音量键翻页（屏蔽系统音量条）", prefs.volumeKeys) { onUpdate(prefs.copy(volumeKeys = it)) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("页面加载动效（2 款 + 随机）", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (ConcreteReaderStyles + ReaderLoadStyle.RANDOM).forEach { style ->
                        val active = normalizeReaderLoadStyle(prefs.style) == style
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) colors.accent else colors.inputBg)
                                .clickable { onUpdate(prefs.copy(style = style)) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = style.labelZh(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) colors.onAccent else colors.textPrimary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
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
