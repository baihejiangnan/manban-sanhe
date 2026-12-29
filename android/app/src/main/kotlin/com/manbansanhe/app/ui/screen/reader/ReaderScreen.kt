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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    var useDialRuler by remember { mutableStateOf(true) }
    var directoryOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var switcherOpen by remember { mutableStateOf(false) }
    var pageActionTarget by remember { mutableStateOf<PageRef?>(null) }
    var retryNonces by remember(state.anchor?.editionId, state.anchor?.chapterId) {
        mutableStateOf<Map<Int, Int>>(emptyMap())
    }
    var customBrightness by remember { mutableFloatStateOf(-1f) }
    var autoScrollEnabled by remember { mutableStateOf(false) }
    var readerToast by remember { mutableStateOf<String?>(null) }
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

    val exitReader: () -> Unit = {
        autoScrollEnabled = false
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
        val target = state.anchor?.pageIndex ?: return@LaunchedEffect
        if (totalPages <= 0) return@LaunchedEffect
        val clamped = target.coerceIn(0, totalPages - 1)
        val scopeKey = "${state.anchor?.editionId}:${state.anchor?.chapterId}:${state.prefs.mode}"
        val sameScope = lastSyncedScopeKey == scopeKey
        lastSyncedScopeKey = scopeKey
        if (state.prefs.mode == ReadingMode.WEBTOON) {
            if (listState.firstVisibleItemIndex != clamped) {
                listState.scrollToItem(clamped)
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
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                if (webtoonUserDragged) {
                    webtoonUserDragged = false
                    val page = state.pages.getOrNull(listState.firstVisibleItemIndex) ?: return@collect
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
                if (consumed <= 0.1f && !listState.canScrollForward) {
                    autoScrollEnabled = false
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
    val currChTitle = state.chapters.firstOrNull { it.chapterId == state.anchor?.chapterId }?.title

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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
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
                                    }
                                },
                                onTapPrev = {
                                    if (autoScrollEnabled) {
                                        autoScrollEnabled = false
                                        readerToast = "已暂停自动滚屏"
                                    } else {
                                        hudVisible = !hudVisible
                                    }
                                },
                                onTapNext = {
                                    if (autoScrollEnabled) {
                                        autoScrollEnabled = false
                                        readerToast = "已暂停自动滚屏"
                                    } else {
                                        hudVisible = !hudVisible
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
                val topShape = RoundedCornerShape(ManbanRadius.Lg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(12.dp, topShape)
                        .clip(topShape)
                        .background(ReaderHudGlass)
                        .border(1.dp, ReaderHudBorder, topShape)
                        .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(ManbanSize.Md)
                                .clip(CircleShape)
                                .clickable(onClick = exitReader),
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.BACK, Color.White, size = ManbanSize.Sm)
                        }
                        Spacer(modifier = Modifier.width(ManbanSpace.Xs))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currChTitle ?: "${activeEdition?.key?.source?.fullNameZh() ?: "漫瓣"} · 阅读",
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.prefs.mode == ReadingMode.WEBTOON && totalPages > 1) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (autoScrollEnabled) Color(0x3810B981) else Color(0x20FFFFFF))
                                    .border(
                                        1.dp,
                                        if (autoScrollEnabled) Color(0x706EE7B7) else Color(0x26FFFFFF),
                                        CircleShape,
                                    )
                                    .clickable {
                                        autoScrollEnabled = !autoScrollEnabled
                                        if (autoScrollEnabled) hudVisible = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ManbanGlyph(
                                    if (autoScrollEnabled) ManbanIconKey.PAUSE else ManbanIconKey.PLAY,
                                    if (autoScrollEnabled) ReaderMint else Color.White,
                                    size = 12.dp,
                                )
                                Text(
                                    text = if (autoScrollEnabled) "滚动中" else "滚屏",
                                    color = if (autoScrollEnabled) ReaderMint else Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (state.versions.size > 1) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x2E10B981))
                                    .border(1.dp, Color(0x526EE7B7), CircleShape)
                                    .clickable { switcherOpen = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                ManbanGlyph(ManbanIconKey.SWITCH_SOURCE, ReaderMint, size = 14.dp)
                                Text("换源", color = ReaderMint, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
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
            val panelShape = RoundedCornerShape(ManbanRadius.Xl)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = ManbanSpace.PageHorizontal, vertical = ManbanSpace.Sm)
                    .shadow(16.dp, panelShape)
                    .clip(panelShape)
                    .background(ReaderHudGlass)
                    .border(1.dp, ReaderHudBorder, panelShape)
                    .padding(ManbanSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.prefs.mode == ReadingMode.WEBTOON) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (autoScrollEnabled) ReaderMint else Color(0x22FFFFFF))
                                        .border(1.dp, if (autoScrollEnabled) ReaderMint else Color(0x24FFFFFF), CircleShape)
                                        .clickable {
                                            autoScrollEnabled = !autoScrollEnabled
                                            if (autoScrollEnabled) {
                                                hudVisible = false
                                                readerToast = "已开启自动滚屏，轻触暂停"
                                            }
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = if (autoScrollEnabled) "滚屏中" else "自动滚屏",
                                        color = if (autoScrollEnabled) ReaderMintInk else Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x22FFFFFF))
                                    .border(1.dp, Color(0x24FFFFFF), CircleShape)
                                    .clickable { useDialRuler = !useDialRuler }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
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
                            .clip(RoundedCornerShape(16.dp))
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
                                    .clip(RoundedCornerShape(12.dp))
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
        ModalBottomSheet(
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
                Spacer(modifier = Modifier.height(8.dp))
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
                                .padding(horizontal = 12.dp, vertical = 8.dp),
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
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
) {
    val colors = LocalManbanColors.current
    val prefs = state.prefs
    val activeSource = state.channel?.source
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("阅读器设置", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)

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
