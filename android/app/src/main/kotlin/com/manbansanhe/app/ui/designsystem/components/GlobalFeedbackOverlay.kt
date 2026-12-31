package com.manbansanhe.app.ui.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 全应用分级液态玻璃弹窗覆层（挂载在 AppRoot 顶层）：
 * 1. 底部 Dock 正上方悬浮玻璃胶囊（toast）：避开顶部原子岛与顶栏、大拇指顺手可点重试、支持左右滑动关闭；
 * 2. 居中液态玻璃结果弹窗（alert）：使用 Dialog 永远浮于所有页面与 BottomSheet 之上；
 * 3. 居中液态玻璃二次确认弹窗（confirm）：用于清理缓存、清理词库、退出账号等防误触操作。
 */
@Composable
fun GlobalFeedbackOverlay() {
    val state by GlobalFeedbackBus.state.collectAsStateWithLifecycle()
    val bottomLiftDp by GlobalFeedbackBus.toastBottomLiftDp.collectAsStateWithLifecycle()
    val animatedBottomLift by animateDpAsState(
        targetValue = bottomLiftDp.dp,
        animationSpec = tween(180),
        label = "toastBottomLift",
    )
    val colors = LocalManbanColors.current
    val density = LocalDensity.current

    val activeToast = state.toast
    val toastId = activeToast?.id ?: 0L
    val toastDuration = activeToast?.durationMs ?: 2200L

    LaunchedEffect(toastId) {
        if (toastId != 0L) {
            delay(toastDuration.coerceIn(1000L, 6000L))
            GlobalFeedbackBus.dismissToast(toastId)
        }
    }

    // 1. 底部悬浮液态玻璃提示胶囊（位于 Dock 正上方 / 底部安全区上方，支持左右划走，不拦截下方手势）
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = animatedBottomLift, start = 18.dp, end = 18.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = activeToast != null,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it + 28 },
            ) + fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
            exit = slideOutVertically(
                animationSpec = tween(200),
                targetOffsetY = { it + 24 },
            ) + fadeOut(tween(180)) + scaleOut(targetScale = 0.95f, animationSpec = tween(180)),
        ) {
            activeToast?.let { toast ->
                val toneColor = toast.tone.resolveColor(colors.accent)
                val actionLabel = toast.actionLabel
                val hasPrimary = !actionLabel.isNullOrBlank() && toast.onAction != null
                val secondaryLabel = toast.secondaryActionLabel
                val hasSecondary = !secondaryLabel.isNullOrBlank() && toast.onSecondaryAction != null
                val dualActions = hasPrimary && hasSecondary
                val pillShape = if (dualActions) RoundedCornerShape(22.dp) else CircleShape
                var dragOffsetX by remember(toast.id) { mutableFloatStateOf(0f) }
                val animatedDragX by animateFloatAsState(
                    targetValue = dragOffsetX,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                    label = "toastSwipeX",
                )
                val dismissThresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
                val containerModifier = Modifier
                    .widthIn(max = 356.dp)
                    .graphicsLayer {
                        translationX = animatedDragX
                        alpha = (1f - abs(animatedDragX) / (dismissThresholdPx * 2.2f)).coerceIn(0.25f, 1f)
                    }
                    .pointerInput(toast.id, dismissThresholdPx) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (abs(dragOffsetX) >= dismissThresholdPx) {
                                    GlobalFeedbackBus.dismissToast(toast.id)
                                } else {
                                    dragOffsetX = 0f
                                }
                            },
                            onDragCancel = { dragOffsetX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount
                            },
                        )
                    }
                    .shadow(
                        elevation = 14.dp,
                        shape = pillShape,
                        ambientColor = toneColor.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.16f),
                    )
                    .clip(pillShape)
                    .background(colors.glassStrong)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.90f),
                                toneColor.copy(alpha = 0.28f),
                            ),
                        ),
                        shape = pillShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { GlobalFeedbackBus.dismissToast(toast.id) }

                if (dualActions) {
                    Column(
                        modifier = containerModifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(toneColor),
                            )
                            Text(
                                text = toast.message,
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                lineHeight = 17.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.inputBg)
                                    .border(0.75.dp, colors.divider, CircleShape)
                                    .clickable { GlobalFeedbackBus.triggerToastSecondaryAction(toast.id) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = secondaryLabel!!,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(toneColor.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                    .border(0.75.dp, toneColor.copy(alpha = 0.42f), CircleShape)
                                    .clickable { GlobalFeedbackBus.triggerToastAction(toast.id) }
                                    .padding(horizontal = 11.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = actionLabel!!,
                                    color = toneColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = containerModifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(toneColor),
                        )
                        Text(
                            text = toast.message,
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (hasPrimary) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(toneColor.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                    .border(0.75.dp, toneColor.copy(alpha = 0.42f), CircleShape)
                                    .clickable { GlobalFeedbackBus.triggerToastAction(toast.id) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = actionLabel!!,
                                    color = toneColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        } else if (hasSecondary) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.inputBg)
                                    .border(0.75.dp, colors.divider, CircleShape)
                                    .clickable { GlobalFeedbackBus.triggerToastSecondaryAction(toast.id) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = secondaryLabel!!,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 2. 居中液态玻璃结果弹窗（Alert）
    state.alert?.let { alert ->
        val toneColor = alert.tone.resolveColor(colors.accent)
        Dialog(
            onDismissRequest = { GlobalFeedbackBus.dismissAlert(alert.id) },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val cardShape = RoundedCornerShape(ManbanRadius.Xl)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 360.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = cardShape,
                        ambientColor = toneColor.copy(alpha = 0.24f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.22f),
                    )
                    .clip(cardShape)
                    .background(colors.glassStrong)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.95f),
                                colors.glassBorder,
                            ),
                        ),
                        shape = cardShape,
                    )
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FeedbackToneBadge(tone = alert.tone, accent = colors.accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = alert.title,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = alert.message,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                val actionLabel = alert.actionLabel
                if (!actionLabel.isNullOrBlank() && alert.onAction != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(colors.inputBg)
                                .border(1.dp, colors.divider, CircleShape)
                                .clickable { GlobalFeedbackBus.dismissAlert(alert.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = alert.confirmLabel,
                                color = colors.textSecondary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(toneColor, toneColor.copy(alpha = 0.86f)),
                                    ),
                                )
                                .clickable { GlobalFeedbackBus.triggerAlertAction(alert.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            val btnTextColor = if (alert.tone == FeedbackTone.INFO) colors.onAccent else Color.White
                            Text(
                                text = actionLabel,
                                color = btnTextColor,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(toneColor, toneColor.copy(alpha = 0.86f)),
                                ),
                            )
                            .clickable { GlobalFeedbackBus.dismissAlert(alert.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val btnTextColor = if (alert.tone == FeedbackTone.INFO) colors.onAccent else Color.White
                        Text(
                            text = alert.confirmLabel,
                            color = btnTextColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }

    // 3. 居中液态玻璃二次确认弹窗（Confirm）
    state.confirm?.let { confirm ->
        val actionColor = if (confirm.dangerous) BrandColors.Danger else colors.accent
        val tone = if (confirm.dangerous) FeedbackTone.WARNING else FeedbackTone.INFO
        Dialog(
            onDismissRequest = { GlobalFeedbackBus.resolveConfirm(false) },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val cardShape = RoundedCornerShape(ManbanRadius.Xl)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 360.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = cardShape,
                        ambientColor = actionColor.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.22f),
                    )
                    .clip(cardShape)
                    .background(colors.glassStrong)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.95f),
                                colors.glassBorder,
                            ),
                        ),
                        shape = cardShape,
                    )
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FeedbackToneBadge(tone = tone, accent = colors.accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = confirm.title,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = confirm.message,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(colors.inputBg)
                            .border(1.dp, colors.divider, CircleShape)
                            .clickable { GlobalFeedbackBus.resolveConfirm(false) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirm.cancelLabel,
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(actionColor)
                            .clickable { GlobalFeedbackBus.resolveConfirm(true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirm.confirmLabel,
                            color = if (confirm.dangerous) Color.White else colors.onAccent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}

private fun FeedbackTone.resolveColor(accent: Color): Color = when (this) {
    FeedbackTone.INFO -> accent
    FeedbackTone.SUCCESS -> BrandColors.Eh
    FeedbackTone.WARNING -> BrandColors.Warning
    FeedbackTone.DANGER -> BrandColors.Danger
}

@Composable
private fun FeedbackToneBadge(tone: FeedbackTone, accent: Color) {
    val tint = tone.resolveColor(accent)
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.30f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when (tone) {
            FeedbackTone.SUCCESS -> ManbanGlyph(ManbanIconKey.CHECK, tint, size = 22.dp)
            FeedbackTone.INFO -> ManbanGlyph(ManbanIconKey.ABOUT, tint, size = 21.dp)
            FeedbackTone.WARNING, FeedbackTone.DANGER -> {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val cx = size.width / 2f
                    drawLine(
                        color = tint,
                        start = Offset(cx, size.height * 0.20f),
                        end = Offset(cx, size.height * 0.62f),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = tint,
                        radius = 1.6.dp.toPx(),
                        center = Offset(cx, size.height * 0.80f),
                    )
                }
            }
        }
    }
}

/**
 * 绯红折光「丝带书签」手绘矢量图标（替代与收藏星标雷同的五角星）：
 * - 已标记：珊瑚粉 → 绯红线性渐变燕尾书签丝带 + 顶部微光织纹横线；
 * - 未标记：极简细线圆角镂空书签轮廓。
 */
@Composable
fun ChapterRibbonBookmarkIcon(
    marked: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    inactiveTint: Color = LocalManbanColors.current.textMuted,
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f

        val ribbonPath = Path().apply {
            moveTo(6.5f * sx, 4.2f * sy)
            cubicTo(6.5f * sx, 3.1f * sy, 7.4f * sx, 2.2f * sy, 8.5f * sx, 2.2f * sy)
            lineTo(15.5f * sx, 2.2f * sy)
            cubicTo(16.6f * sx, 2.2f * sy, 17.5f * sx, 3.1f * sy, 17.5f * sx, 4.2f * sy)
            lineTo(17.5f * sx, 20.5f * sy)
            cubicTo(17.5f * sx, 21.25f * sy, 16.7f * sx, 21.65f * sy, 16.1f * sx, 21.25f * sy)
            lineTo(12f * sx, 18.35f * sy)
            lineTo(7.9f * sx, 21.25f * sy)
            cubicTo(7.3f * sx, 21.65f * sy, 6.5f * sx, 21.25f * sy, 6.5f * sx, 20.5f * sy)
            close()
        }

        if (marked) {
            // 丝带折光渐变主体
            drawPath(
                path = ribbonPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFB7185), Color(0xFFE11D48)),
                    start = Offset(5f * sx, 2f * sy),
                    end = Offset(19f * sx, 22f * sy),
                ),
                style = Fill,
            )
            // 顶部细腻白金织纹高光线
            drawLine(
                color = Color.White.copy(alpha = 0.72f),
                start = Offset(9.3f * sx, 6.2f * sy),
                end = Offset(14.7f * sx, 6.2f * sy),
                strokeWidth = 1.6f * sx,
                cap = StrokeCap.Round,
            )
        } else {
            drawPath(
                path = ribbonPath,
                color = inactiveTint,
                style = Stroke(width = 1.85f * sx, join = StrokeJoin.Round, cap = StrokeCap.Round),
            )
        }
    }
}
