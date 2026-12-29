package com.manbansanhe.app.ui.screen.reader

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.manbansanhe.app.data.prefs.ReaderPageTurnEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * 单页翻页几何与光影参数（纯数据、无 Android 依赖，支持独立 JVM 单测）。
 */
data class PageTurnTransform(
    val translationXFraction: Float = 0f,
    val scale: Float = 1f,
    val alpha: Float = 1f,
    val rotationY: Float = 0f,
    val pivotX: Float = 0.5f,
    val zIndex: Float = 0f,
    val dimScrimAlpha: Float = 0f,
    val edgeShadowAlpha: Float = 0f,
    val edgeShadowOnRight: Boolean = true,
    val creaseHighlightAlpha: Float = 0f,
    val creasePosFraction: Float = 0.5f,
)

/**
 * 计算阅读器 5 种翻页特效在任意拖拽/动画进度下的几何与光影参数：
 *
 * `rawOffset = (pageIndex - currentPage) - currentPageOffsetFraction`：
 * - `rawOffset == 0f`：当前静止展示页；
 * - `rawOffset in [-1f, 0f)`：正在翻走（或拉回）的上层页；
 * - `rawOffset in (0f, 1f]`：正在显露（或盖住）的下层页。
 */
fun computePageTurnTransform(
    effect: ReaderPageTurnEffect,
    rawOffset: Float,
    rtl: Boolean,
): PageTurnTransform {
    val clamped = rawOffset.coerceIn(-1.5f, 1.5f)
    val absOff = abs(clamped).coerceIn(0f, 1f)
    val dir = if (rtl) -1f else 1f
    val arc = sin(absOff * PI).toFloat().coerceIn(0f, 1f)

    return when (effect) {
        ReaderPageTurnEffect.SLIDE -> PageTurnTransform()

        ReaderPageTurnEffect.COVER_DEPTH -> {
            if (clamped <= 0f) {
                // 上层页随手势自然滑出，尾缘投射柔和纸边阴影
                PageTurnTransform(
                    translationXFraction = 0f,
                    scale = 1f,
                    alpha = 1f,
                    zIndex = 2f,
                    edgeShadowAlpha = arc * 0.46f,
                    edgeShadowOnRight = !rtl,
                )
            } else {
                // 下层页微视差固定在底端，从 0.93x + 暗场景深中平滑浮现
                PageTurnTransform(
                    translationXFraction = -clamped * dir * 0.86f,
                    scale = 1f - 0.07f * absOff,
                    alpha = 1f,
                    zIndex = 1f,
                    dimScrimAlpha = 0.42f * absOff,
                )
            }
        }

        ReaderPageTurnEffect.PAPER_CURL -> {
            if (clamped <= 0f) {
                // 上层书页以书脊为轴做 3D 翻折，配动态折痕高光带与纸缘软影
                val fadeOut = if (absOff <= 0.85f) 1f else ((1f - absOff) / 0.15f).coerceIn(0f, 1f)
                val creasePos = if (rtl) absOff.coerceIn(0.08f, 0.92f) else (1f - absOff).coerceIn(0.08f, 0.92f)
                PageTurnTransform(
                    translationXFraction = -clamped * dir,
                    scale = 1f,
                    alpha = fadeOut,
                    rotationY = -dir * absOff * 92f,
                    pivotX = if (rtl) 1f else 0f,
                    zIndex = 2f,
                    dimScrimAlpha = 0.30f * absOff,
                    edgeShadowAlpha = arc * 0.50f,
                    edgeShadowOnRight = !rtl,
                    creaseHighlightAlpha = arc * 0.34f,
                    creasePosFraction = creasePos,
                )
            } else {
                // 下层书页平铺承接上页投射的翻折阴影
                PageTurnTransform(
                    translationXFraction = -clamped * dir,
                    scale = 1f - 0.015f * absOff,
                    alpha = 1f,
                    zIndex = 1f,
                    dimScrimAlpha = 0.36f * absOff,
                    edgeShadowAlpha = 0.24f * absOff,
                    edgeShadowOnRight = rtl,
                )
            }
        }

        ReaderPageTurnEffect.BOOK_3D -> {
            val outgoing = clamped <= 0f
            val pivotX = if (outgoing) {
                if (rtl) 0f else 1f
            } else {
                if (rtl) 1f else 0f
            }
            val angle = if (outgoing) -dir * absOff * 60f else dir * absOff * 60f
            PageTurnTransform(
                translationXFraction = 0f,
                scale = 1f - 0.045f * absOff,
                alpha = (1f - absOff * 0.25f).coerceIn(0f, 1f),
                rotationY = angle,
                pivotX = pivotX,
                zIndex = 1f - absOff,
                dimScrimAlpha = 0.32f * absOff,
                creaseHighlightAlpha = arc * 0.16f,
                creasePosFraction = pivotX,
            )
        }

        ReaderPageTurnEffect.SOFT_FADE -> {
            PageTurnTransform(
                translationXFraction = -clamped * dir,
                scale = 1f - 0.045f * absOff,
                alpha = (1f - absOff).coerceIn(0f, 1f),
                zIndex = 1f - absOff,
            )
        }
    }
}

/**
 * 为点击左右边缘 / 音量键翻页提供匹配特效节奏的平滑动画曲线。
 */
fun pageTurnAnimationSpec(effect: ReaderPageTurnEffect): AnimationSpec<Float> = when (effect) {
    ReaderPageTurnEffect.PAPER_CURL -> tween(durationMillis = 340, easing = FastOutSlowInEasing)
    ReaderPageTurnEffect.BOOK_3D -> tween(durationMillis = 320, easing = FastOutSlowInEasing)
    ReaderPageTurnEffect.COVER_DEPTH -> tween(durationMillis = 280, easing = FastOutSlowInEasing)
    ReaderPageTurnEffect.SOFT_FADE -> tween(durationMillis = 250, easing = FastOutSlowInEasing)
    ReaderPageTurnEffect.SLIDE -> tween(durationMillis = 240, easing = FastOutSlowInEasing)
}

/**
 * 零逐帧重组的高性能翻页特效修饰符：
 * - 静态按书页堆叠顺序分配 zIndex（前页恒在后页之上），滑动过程中零组合开销；
 * - 所有位移、3D 透视旋转、景深暗幕、纸缘阴影与折痕高光均在 GPU graphicsLayer / draw 阶段完成。
 */
fun Modifier.readerPageTurnEffect(
    pagerState: PagerState,
    pageIndex: Int,
    effect: ReaderPageTurnEffect,
    rtl: Boolean,
): Modifier {
    if (effect == ReaderPageTurnEffect.SLIDE) return this

    val stackZ = when (effect) {
        ReaderPageTurnEffect.COVER_DEPTH, ReaderPageTurnEffect.PAPER_CURL -> -pageIndex.toFloat()
        else -> 0f
    }

    return this
        .zIndex(stackZ)
        .graphicsLayer {
            val rawOffset = (pageIndex - pagerState.currentPage) - pagerState.currentPageOffsetFraction
            val t = computePageTurnTransform(effect, rawOffset, rtl)
            translationX = t.translationXFraction * size.width
            scaleX = t.scale
            scaleY = t.scale
            alpha = t.alpha
            rotationY = t.rotationY
            transformOrigin = TransformOrigin(t.pivotX, 0.5f)
            cameraDistance = 16f * density
        }
        .drawWithContent {
            drawContent()
            val rawOffset = (pageIndex - pagerState.currentPage) - pagerState.currentPageOffsetFraction
            if (abs(rawOffset) <= 0.002f) return@drawWithContent
            val t = computePageTurnTransform(effect, rawOffset, rtl)

            // 1. 景深暗化幕（下层页浮现 / 书页转角背光）
            if (t.dimScrimAlpha > 0.005f) {
                drawRect(color = Color.Black.copy(alpha = t.dimScrimAlpha.coerceIn(0f, 0.72f)))
            }

            // 2. 仿真折痕流光带（仅折页/3D 翻书时呈现）
            if (t.creaseHighlightAlpha > 0.005f) {
                val bandW = (size.width * 0.18f).coerceAtLeast(36f)
                val cx = (size.width * t.creasePosFraction).coerceIn(0f, size.width)
                val startX = (cx - bandW * 0.5f).coerceAtLeast(0f)
                val endX = (cx + bandW * 0.5f).coerceAtMost(size.width)
                if (endX > startX) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = t.creaseHighlightAlpha.coerceIn(0f, 0.42f)),
                                Color.Black.copy(alpha = (t.creaseHighlightAlpha * 0.45f).coerceIn(0f, 0.22f)),
                                Color.Transparent,
                            ),
                            startX = startX,
                            endX = endX,
                        ),
                        topLeft = Offset(startX, 0f),
                        size = Size(endX - startX, size.height),
                    )
                }
            }

            // 3. 纸张边缘柔光投影（覆盖抽拉 / 仿真折页尾缘）
            if (t.edgeShadowAlpha > 0.005f) {
                val shadowW = (size.width * 0.085f).coerceIn(22f, 88f)
                val edgeAlpha = t.edgeShadowAlpha.coerceIn(0f, 0.6f)
                if (t.edgeShadowOnRight) {
                    val left = size.width - shadowW
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = edgeAlpha)),
                            startX = left,
                            endX = size.width,
                        ),
                        topLeft = Offset(left, 0f),
                        size = Size(shadowW, size.height),
                    )
                } else {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Black.copy(alpha = edgeAlpha), Color.Transparent),
                            startX = 0f,
                            endX = shadowW,
                        ),
                        topLeft = Offset.Zero,
                        size = Size(shadowW, size.height),
                    )
                }
            }
        }
}
