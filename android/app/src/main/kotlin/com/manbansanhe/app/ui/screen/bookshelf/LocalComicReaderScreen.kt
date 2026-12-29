package com.manbansanhe.app.ui.screen.bookshelf

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Dimension
import coil3.size.Precision
import coil3.size.Size
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.data.local.LocalComicStore
import com.manbansanhe.app.data.network.CropBordersTransformation
import com.manbansanhe.app.data.prefs.ReaderEnhanceStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.autoScrollPxPerSecond
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.screen.reader.ReaderAutoScrollFloatingBar
import com.manbansanhe.app.ui.screen.reader.ReaderMiniStatusOverlay
import com.manbansanhe.app.ui.screen.reader.pageTurnAnimationSpec
import com.manbansanhe.app.ui.screen.reader.readerColorFilterFor
import com.manbansanhe.app.ui.screen.reader.readerPageTurnEffect
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * 本地导入漫画专用沉浸阅读器（支持条漫/右翻/左翻、自动滚屏、4 档护眼滤镜、切白边、屏幕常亮与进度记忆）。
 */
@Composable
fun LocalComicReaderScreen(
    comicId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val allEntries by LocalComicStore.entries.collectAsState()
    val comic = remember(allEntries, comicId) { allEntries.firstOrNull { it.id == comicId } }
    val enhancePrefs by ReaderEnhanceStore.prefs.collectAsState()
    val colorFilter = remember(enhancePrefs.colorFilter) { readerColorFilterFor(enhancePrefs.colorFilter) }

    val pages = comic?.pagePaths.orEmpty()
    val totalPages = pages.size
    var mode by remember { mutableStateOf(ReadingMode.WEBTOON) }
    var hudVisible by remember { mutableStateOf(true) }
    var autoScrollEnabled by remember { mutableStateOf(false) }
    var currentPage by remember(comicId) { mutableIntStateOf((comic?.lastReadPage ?: 0).coerceIn(0, (totalPages - 1).coerceAtLeast(0))) }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
    val pagerState = rememberPagerState(initialPage = currentPage, pageCount = { totalPages.coerceAtLeast(1) })

    val maxWidthPx = remember(config.screenWidthDp, density.density) {
        (config.screenWidthDp * density.density * 1.5f).toInt().coerceIn(720, 2160)
    }

    DisposableEffect(enhancePrefs.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (enhancePrefs.keepScreenOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // 同步当前页并持久化本地阅读进度
    LaunchedEffect(listState, mode, totalPages) {
        if (mode != ReadingMode.WEBTOON || totalPages <= 0) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                val clamped = idx.coerceIn(0, totalPages - 1)
                if (clamped != currentPage) {
                    currentPage = clamped
                    ReadingStatsStore.recordPageTurn(1)
                }
                LocalComicStore.updateProgress(comicId, clamped, clamped >= totalPages - 1)
            }
    }
    LaunchedEffect(pagerState, mode, totalPages) {
        if (mode == ReadingMode.WEBTOON || totalPages <= 0) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { idx ->
                val clamped = idx.coerceIn(0, totalPages - 1)
                if (clamped != currentPage) {
                    currentPage = clamped
                    ReadingStatsStore.recordPageTurn(1)
                }
                LocalComicStore.updateProgress(comicId, clamped, clamped >= totalPages - 1)
            }
    }

    // 阅读时长计时（每 5s 记录一次）
    LaunchedEffect(comicId, totalPages) {
        if (totalPages <= 0) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            ReadingStatsStore.recordReadingTime(5L, null)
        }
    }

    // 条漫帧同步自动滚屏
    var userDragged by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) userDragged = true
        }
    }
    LaunchedEffect(autoScrollEnabled, enhancePrefs.autoScrollSpeedLevel, mode, totalPages) {
        if (!autoScrollEnabled || mode != ReadingMode.WEBTOON || totalPages <= 0) return@LaunchedEffect
        userDragged = false
        val pxPerSec = autoScrollPxPerSecond(enhancePrefs.autoScrollSpeedLevel, density.density)
        var lastNs = 0L
        while (autoScrollEnabled) {
            if (userDragged) {
                autoScrollEnabled = false
                break
            }
            val delta = withFrameNanos { ns ->
                val prev = lastNs
                lastNs = ns
                if (prev == 0L) 0f else ((ns - prev) / 1_000_000_000f).coerceIn(0f, 0.05f) * pxPerSec
            }
            if (delta > 0.01f) {
                val consumed = listState.scrollBy(delta)
                if (consumed <= 0.1f && !listState.canScrollForward) {
                    autoScrollEnabled = false
                    break
                }
            }
        }
    }

    BackHandler {
        autoScrollEnabled = false
        onBack()
    }

    var pageTurnAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun jumpTo(target: Int, animated: Boolean = false) {
        if (totalPages <= 0) return
        val clamped = target.coerceIn(0, totalPages - 1)
        currentPage = clamped
        LocalComicStore.updateProgress(comicId, clamped, clamped >= totalPages - 1)
        pageTurnAnimJob?.cancel()
        pageTurnAnimJob = scope.launch {
            if (mode == ReadingMode.WEBTOON) {
                listState.scrollToItem(clamped)
            } else if (animated && abs(clamped - pagerState.currentPage) == 1) {
                pagerState.animateScrollToPage(
                    page = clamped,
                    animationSpec = pageTurnAnimationSpec(enhancePrefs.pageTurnEffect),
                )
            } else {
                pagerState.scrollToPage(clamped)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14)),
    ) {
        if (comic == null || pages.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("本地漫画文件不存在或已被移除", color = Color.White, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text("返回书架", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            return@Box
        }

        if (mode == ReadingMode.WEBTOON) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (autoScrollEnabled) autoScrollEnabled = false
                                else hudVisible = !hudVisible
                            },
                        )
                    },
            ) {
                itemsIndexed(pages, key = { idx, path -> "$idx:$path" }, contentType = { _, _ -> "local_page" }) { idx, path ->
                    val req = remember(path, maxWidthPx, enhancePrefs.cropBorders) {
                        val b = ImageRequest.Builder(context)
                            .data(File(path))
                            .size(Size(Dimension.Pixels(maxWidthPx), Dimension.Undefined))
                            .precision(Precision.INEXACT)
                            .crossfade(false)
                        if (enhancePrefs.cropBorders) b.transformations(CropBordersTransformation)
                        b.build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = "第 ${idx + 1} 页",
                        contentScale = ContentScale.FillWidth,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            val rtl = mode == ReadingMode.MANGA_RTL
            HorizontalPager(
                state = pagerState,
                reverseLayout = rtl,
                beyondViewportPageCount = 1,
                key = { idx -> pages.getOrNull(idx) ?: idx },
                modifier = Modifier.fillMaxSize(),
            ) { idx ->
                val path = pages.getOrNull(idx) ?: return@HorizontalPager
                var zoomScale by remember(path) { mutableFloatStateOf(1f) }
                val req = remember(path, maxWidthPx, enhancePrefs.cropBorders) {
                    val b = ImageRequest.Builder(context)
                        .data(File(path))
                        .size(Size(Dimension.Pixels(maxWidthPx), Dimension.Undefined))
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                    if (enhancePrefs.cropBorders) b.transformations(CropBordersTransformation)
                    b.build()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .readerPageTurnEffect(
                            pagerState = pagerState,
                            pageIndex = idx,
                            effect = enhancePrefs.pageTurnEffect,
                            rtl = rtl,
                        )
                        .background(Color(0xFF0A0D14))
                        .pointerInput(path) {
                            detectTapGestures(
                                onDoubleTap = { zoomScale = if (zoomScale > 1.1f) 1f else 2.2f },
                                onTap = { pos ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    when {
                                        pos.x < w * 0.28f -> jumpTo(if (rtl) currentPage + 1 else currentPage - 1, animated = true)
                                        pos.x > w * 0.72f -> jumpTo(if (rtl) currentPage - 1 else currentPage + 1, animated = true)
                                        else -> hudVisible = !hudVisible
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = req,
                        contentDescription = "第 ${idx + 1} 页",
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                            },
                    )
                }
            }
        }

        // 顶部 HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(CircleShape)
                    .background(Color(0xD60F172A))
                    .border(0.75.dp, Color(0x28FFFFFF), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            autoScrollEnabled = false
                            onBack()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.BACK, Color.White, size = 18.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comic.title,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "本地漫画 · 第 ${currentPage + 1} / $totalPages 页",
                        color = Color(0xB3FFFFFF),
                        fontSize = 11.sp,
                    )
                }
                if (mode == ReadingMode.WEBTOON) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (autoScrollEnabled) Color(0xFF10B981) else Color(0x26FFFFFF))
                            .clickable {
                                autoScrollEnabled = !autoScrollEnabled
                                if (autoScrollEnabled) hudVisible = false
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (autoScrollEnabled) "滚屏中" else "自动滚屏",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // 底部 HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xDC0F172A))
                    .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (totalPages > 1) {
                    var sliderVal by remember(currentPage) { mutableFloatStateOf(currentPage.toFloat()) }
                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        onValueChangeFinished = { jumpTo(sliderVal.roundToInt()) },
                        valueRange = 0f..(totalPages - 1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF34D399),
                            activeTrackColor = Color(0xFF34D399),
                            inactiveTrackColor = Color(0x33FFFFFF),
                        ),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x18FFFFFF))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf(
                        ReadingMode.MANGA_RTL to "右翻",
                        ReadingMode.MANGA_LTR to "左翻",
                        ReadingMode.WEBTOON to "条漫",
                    ).forEach { (m, label) ->
                        val sel = mode == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (sel) Color(0xFF34D399) else Color.Transparent)
                                .clickable {
                                    mode = m
                                    scope.launch {
                                        if (m == ReadingMode.WEBTOON) listState.scrollToItem(currentPage)
                                        else pagerState.scrollToPage(currentPage)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (sel) Color(0xFF06281E) else Color(0xFFCBD5E1),
                            )
                        }
                    }
                }
            }
        }

        if (enhancePrefs.showMiniStatusBar && !hudVisible && totalPages > 0) {
            ReaderMiniStatusOverlay(
                currentPage1 = currentPage + 1,
                totalPages = totalPages,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
        if (autoScrollEnabled && mode == ReadingMode.WEBTOON && !hudVisible) {
            ReaderAutoScrollFloatingBar(
                running = autoScrollEnabled,
                speedLevel = enhancePrefs.autoScrollSpeedLevel,
                onToggle = { autoScrollEnabled = !autoScrollEnabled },
                onSpeedChange = { ReaderEnhanceStore.setAutoScrollSpeed(it) },
                onClose = { autoScrollEnabled = false },
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}
