package com.manbansanhe.app.ui.designsystem.icons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.IconVisualStyle
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlinx.coroutines.launch

enum class ManbanIconKey {
    SEARCH, BACK, CHEVRON_LEFT, CHEVRON_RIGHT, CHEVRON_DOWN,
    FILTER, SLIDERS, CATEGORY_DROP, CLOSE, CHECK,
    EYE_OFF, SUN, MOON,
    STAR, STAR_FILLED, DOWNLOAD, PAUSE, PLAY, EXPORT,
    COMMENTS, TAGS, SETTINGS, ABOUT,
    THEME, ICON_STYLE, COLUMNS, GLASS,
    MOTION, VOLUME, CLIPBOARD,
    SOURCES, HOTFIX,
    LOCK, SHIELD, BG_GUARD, FLAG_SECURE,
    BACKUP, PATH, CLEAR_CACHE,
    BOOK, TOC, SWITCH_SOURCE, DIAL_RULER, REFRESH, SHUFFLE,
}

/* ============================================================================
   1. HANDCRAFTED BOTTOM NAVIGATION ICONS (1:1 PORT OF proto.dom.html:641-745)
   ============================================================================ */

@Composable
fun BottomNavExploreIcon(
    active: Boolean,
    showBackToTop: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    bounceTick: Int = 0,
) {
    val outlineColor = if (active) Color(0xFF0F172A) else tint
    val isDark = LocalManbanColors.current.isDark
    val activeStroke = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh

    val sxAnim = remember { Animatable(1f) }
    val syAnim = remember { Animatable(1f) }
    val rotAnim = remember { Animatable(0f) }
    val tyAnim = remember { Animatable(0f) }
    val fanAnim = remember { Animatable(if (active) 1f else 0f) }
    val rippleAnim = remember { Animatable(0f) }

    LaunchedEffect(active, bounceTick, showBackToTop) {
        if (active) {
            launch {
                sxAnim.animateTo(1f, keyframes {
                    durationMillis = 460
                    1f at 0; 1.22f at 95; 0.86f at 240; 1.06f at 350; 1f at 460
                })
            }
            launch {
                syAnim.animateTo(1f, keyframes {
                    durationMillis = 460
                    1f at 0; 0.72f at 95; 1.18f at 240; 0.94f at 350; 1f at 460
                })
            }
            launch {
                rotAnim.animateTo(0f, keyframes {
                    durationMillis = 460
                    0f at 0; -14f at 95; 9f at 240; -3f at 350; 0f at 460
                })
            }
            launch {
                tyAnim.animateTo(0f, keyframes {
                    durationMillis = 460
                    0f at 0; 2.2f at 95; -3.8f at 240; 0.6f at 350; 0f at 460
                })
            }
            launch {
                fanAnim.snapTo(0.15f)
                fanAnim.animateTo(1f, keyframes {
                    durationMillis = 440
                    0.15f at 0; 1.16f at 215; 0.96f at 340; 1f at 440
                })
            }
            launch {
                rippleAnim.snapTo(0f)
                rippleAnim.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
        } else {
            fanAnim.snapTo(0f)
            sxAnim.snapTo(1f); syAnim.snapTo(1f); rotAnim.snapTo(0f); tyAnim.snapTo(0f)
        }
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        if (active && rippleAnim.value in 0.01f..0.99f) {
            Canvas(modifier = Modifier.size(size + 8.dp)) {
                val p = rippleAnim.value
                drawCircle(
                    color = jm.copy(alpha = (1f - p) * 0.34f),
                    radius = this.size.minDimension * (0.24f + 0.36f * p),
                )
            }
        }
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.82f)
                    scaleX = sxAnim.value
                    scaleY = syAnim.value
                    rotationZ = if (showBackToTop) 0f else rotAnim.value
                    translationY = tyAnim.value.dp.toPx()
                },
        ) {
            val sx = this.size.width / 28f
            val sy = this.size.height / 28f
            fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
            val sw = 1.5f * sx

            if (active && showBackToTop) {
                val shaft = Path().apply {
                    moveTo(14f * sx, 4.6f * sy)
                    cubicTo(10.8f * sx, 10f * sy, 10.2f * sx, 22.5f * sy, 14f * sx, 24.6f * sy)
                    cubicTo(17.8f * sx, 22.5f * sy, 17.2f * sx, 10f * sy, 14f * sx, 4.6f * sy)
                    close()
                }
                val leftWing = Path().apply {
                    moveTo(14f * sx, 3.2f * sy)
                    cubicTo(7.2f * sx, 4.1f * sy, 2.4f * sx, 10.9f * sy, 3.1f * sx, 15f * sy)
                    cubicTo(7.8f * sx, 15f * sy, 13.3f * sx, 10.2f * sy, 14f * sx, 3.2f * sy)
                    close()
                }
                val rightWing = Path().apply {
                    moveTo(14f * sx, 3.2f * sy)
                    cubicTo(20.8f * sx, 4.1f * sy, 25.6f * sx, 10.9f * sy, 24.9f * sx, 15f * sy)
                    cubicTo(20.2f * sx, 15f * sy, 14.7f * sx, 10.2f * sy, 14f * sx, 3.2f * sy)
                    close()
                }
                drawPath(shaft, pica, style = Fill)
                drawPath(shaft, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
                drawPath(leftWing, jm, style = Fill)
                drawPath(leftWing, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
                drawPath(rightWing, eh, style = Fill)
                drawPath(rightWing, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
                return@Canvas
            }

            if (active) {
                val f = fanAnim.value
                val trailShift = (1f - f.coerceAtMost(1f)) * 2.8f
                translate(left = -trailShift * sx, top = trailShift * sy) {
                    drawLine(jm, p(1.8f, 22.8f), p(6.0f, 19.3f), strokeWidth = 2.2f * sx, cap = StrokeCap.Round)
                    drawLine(pica, p(4.4f, 25.4f), p(7.8f, 22.4f), strokeWidth = 2.2f * sx, cap = StrokeCap.Round)
                }

                rotate((1f - f) * 20f, pivot = p(14.2f, 22.6f)) {
                    val petalJm = Path().apply {
                        moveTo(14.2f * sx, 22.8f * sy)
                        cubicTo(8.2f * sx, 21.8f * sy, 3.8f * sx, 16.8f * sy, 4.4f * sx, 12.1f * sy)
                        cubicTo(4.9f * sx, 9.1f * sy, 8.6f * sx, 9.0f * sy, 11.8f * sx, 12.9f * sy)
                        cubicTo(13.5f * sx, 15.0f * sy, 14.4f * sx, 18.8f * sy, 14.2f * sx, 22.8f * sy)
                        close()
                    }
                    drawPath(petalJm, jm, style = Fill)
                    drawPath(petalJm, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
                }

                translate(top = (1f - f) * 4.0f * sy) {
                    val petalPica = Path().apply {
                        moveTo(14.2f * sx, 22.2f * sy)
                        cubicTo(10.4f * sx, 17.4f * sy, 10.0f * sx, 9.8f * sy, 11.6f * sx, 5.4f * sy)
                        cubicTo(12.4f * sx, 3.2f * sy, 16.0f * sx, 3.2f * sy, 16.8f * sx, 5.4f * sy)
                        cubicTo(18.4f * sx, 9.8f * sy, 18.0f * sx, 17.4f * sy, 14.2f * sx, 22.2f * sy)
                        close()
                    }
                    drawPath(petalPica, pica, style = Fill)
                    drawPath(petalPica, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
                }

                rotate(-(1f - f) * 20f, pivot = p(14.2f, 22.6f)) {
                    val petalEh = Path().apply {
                        moveTo(14.2f * sx, 22.8f * sy)
                        cubicTo(14.0f * sx, 18.8f * sy, 14.9f * sx, 15.0f * sy, 16.6f * sx, 12.9f * sy)
                        cubicTo(19.8f * sx, 9.0f * sy, 23.5f * sx, 9.1f * sy, 24.0f * sx, 12.1f * sy)
                        cubicTo(24.6f * sx, 16.8f * sy, 20.2f * sx, 21.8f * sy, 14.2f * sx, 22.8f * sy)
                        close()
                    }
                    drawPath(petalEh, eh, style = Fill)
                    drawPath(petalEh, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
                }

                // White translucent center smile
                val center = Path().apply {
                    moveTo(9.4f * sx, 19.2f * sy)
                    quadraticTo(14.2f * sx, 14.6f * sy, 19.0f * sx, 19.2f * sy)
                    quadraticTo(14.2f * sx, 23.2f * sy, 9.4f * sx, 19.2f * sy)
                    close()
                }
                drawPath(center, Color.White.copy(alpha = 0.92f), style = Fill)
                drawPath(center, activeStroke, style = Stroke(1.25f * sx, join = StrokeJoin.Round))
                val smile = Path().apply {
                    moveTo(12.3f * sx, 18.8f * sy)
                    quadraticTo(14.2f * sx, 20.4f * sy, 16.1f * sx, 18.8f * sy)
                }
                drawPath(smile, Color(0xFF0F172A), style = Stroke(1.5f * sx, cap = StrokeCap.Round))
            } else {
                drawLine(outlineColor, p(2.2f, 22.8f), p(5.6f, 19.8f), strokeWidth = 1.9f * sx, cap = StrokeCap.Round)
                drawLine(outlineColor, p(4.4f, 25.2f), p(7.2f, 22.6f), strokeWidth = 1.9f * sx, cap = StrokeCap.Round)
                val outline = Path().apply {
                    moveTo(14.2f * sx, 22.8f * sy)
                    cubicTo(8.8f * sx, 21.8f * sy, 5.2f * sx, 17.5f * sy, 5.4f * sx, 13.0f * sy)
                    cubicTo(5.6f * sx, 10.6f * sy, 7.8f * sx, 9.8f * sy, 10.4f * sx, 11.4f * sy)
                    cubicTo(10.0f * sx, 7.4f * sy, 11.8f * sx, 4.4f * sy, 14.3f * sx, 4.4f * sy)
                    cubicTo(16.8f * sx, 4.4f * sy, 18.6f * sx, 7.4f * sy, 18.2f * sx, 11.4f * sy)
                    cubicTo(20.8f * sx, 9.8f * sy, 23.0f * sx, 10.6f * sy, 23.2f * sx, 13.0f * sy)
                    cubicTo(23.4f * sx, 17.5f * sy, 19.6f * sx, 21.8f * sy, 14.2f * sx, 22.8f * sy)
                    close()
                }
                drawPath(outline, outlineColor, style = Stroke(1.85f * sx, join = StrokeJoin.Round))
                val smile = Path().apply {
                    moveTo(12.2f * sx, 16.4f * sy)
                    quadraticTo(14.2f * sx, 18.0f * sy, 16.2f * sx, 16.4f * sy)
                }
                drawPath(smile, outlineColor, style = Stroke(1.65f * sx, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun BottomNavBookshelfIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    bounceTick: Int = 0,
) {
    val isDark = LocalManbanColors.current.isDark
    val strokeColor = if (active) (if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)) else tint
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh

    val sxAnim = remember { Animatable(1f) }
    val syAnim = remember { Animatable(1f) }
    val tyAnim = remember { Animatable(0f) }
    val tabKickAnim = remember { Animatable(if (active) 1f else 0f) }
    val smileScaleAnim = remember { Animatable(if (active) 1f else 0f) }
    val rippleAnim = remember { Animatable(0f) }

    LaunchedEffect(active, bounceTick) {
        if (active) {
            launch {
                sxAnim.animateTo(1f, keyframes {
                    durationMillis = 460
                    1f at 0; 1.26f at 110; 0.84f at 245; 1.06f at 360; 1f at 460
                })
            }
            launch {
                syAnim.animateTo(1f, keyframes {
                    durationMillis = 460
                    1f at 0; 0.68f at 110; 1.20f at 245; 0.94f at 360; 1f at 460
                })
            }
            launch {
                tyAnim.animateTo(0f, keyframes {
                    durationMillis = 460
                    0f at 0; 1.6f at 110; -3.2f at 245; 0.5f at 360; 0f at 460
                })
            }
            launch {
                tabKickAnim.snapTo(0f)
                tabKickAnim.animateTo(1f, keyframes {
                    durationMillis = 420
                    0f at 0; 0f at 60; 1.28f at 210; 0.95f at 330; 1f at 420
                })
            }
            launch {
                smileScaleAnim.snapTo(0f)
                smileScaleAnim.animateTo(1f, keyframes {
                    durationMillis = 440
                    0f at 0; 0f at 110; 1.22f at 270; 1f at 440
                })
            }
            launch {
                rippleAnim.snapTo(0f)
                rippleAnim.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
        } else {
            tabKickAnim.snapTo(0f); smileScaleAnim.snapTo(0f)
            sxAnim.snapTo(1f); syAnim.snapTo(1f); tyAnim.snapTo(0f)
        }
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        if (active && rippleAnim.value in 0.01f..0.99f) {
            Canvas(modifier = Modifier.size(size + 8.dp)) {
                val p = rippleAnim.value
                drawCircle(eh.copy(alpha = (1f - p) * 0.34f), radius = this.size.minDimension * (0.24f + 0.36f * p))
            }
        }
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.92f)
                    scaleX = sxAnim.value
                    scaleY = syAnim.value
                    translationY = tyAnim.value.dp.toPx()
                },
        ) {
            val sx = this.size.width / 28f
            val sy = this.size.height / 28f
            val sw = 1.9f * sx

            if (active) {
                val pa = tabKickAnim.value.coerceIn(0f, 1f)
                drawRoundRect(jm.copy(alpha = 0.14f * pa), Offset(6f * sx, 5.6f * sy), Size(14.8f * sx, 14.2f * sy), CornerRadius(3f * sx))
                drawRoundRect(pica.copy(alpha = 0.24f * pa), Offset(7.8f * sx, 7.2f * sy), Size(5.2f * sx, 5.2f * sy), CornerRadius(1.2f * sx))
                drawRoundRect(pica.copy(alpha = 0.45f * pa), Offset(7.8f * sx, 7.2f * sy), Size(5.2f * sx, 5.2f * sy), CornerRadius(1.2f * sx), style = Stroke(0.9f * sx))
                drawRoundRect(eh.copy(alpha = 0.24f * pa), Offset(14.2f * sx, 7.2f * sy), Size(4.8f * sx, 5.2f * sy), CornerRadius(1.2f * sx))
                drawRoundRect(eh.copy(alpha = 0.48f * pa), Offset(14.2f * sx, 7.2f * sy), Size(4.8f * sx, 5.2f * sy), CornerRadius(1.2f * sx), style = Stroke(0.9f * sx))
            } else {
                drawLine(tint.copy(alpha = 0.55f), Offset(8.6f * sx, 9.6f * sy), Offset(18.2f * sx, 9.6f * sy), strokeWidth = 1.5f * sx, cap = StrokeCap.Round)
            }

            drawRoundRect(strokeColor, Offset(5.2f * sx, 4.8f * sy), Size(16.4f * sx, 18.4f * sy), CornerRadius(4.2f * sx), style = Stroke(sw))
            drawLine(strokeColor, Offset(5.6f * sx, 19.6f * sy), Offset(21.2f * sx, 19.6f * sy), strokeWidth = sw, cap = StrokeCap.Round)

            if (active) {
                val kick = tabKickAnim.value
                if (kick > 0.02f) {
                    val tabOffsetX = (kick - 1f) * 2.2f * sx - (1f - kick.coerceAtMost(1f)) * 3.5f * sx
                    translate(left = tabOffsetX) {
                        drawRoundRect(eh, Offset(21.4f * sx, 10.4f * sy), Size(3.4f * sx * kick.coerceIn(0.2f, 1.25f), 4.8f * sy), CornerRadius(1.4f * sx))
                        drawRoundRect(strokeColor, Offset(21.4f * sx, 10.4f * sy), Size(3.4f * sx * kick.coerceIn(0.2f, 1.25f), 4.8f * sy), CornerRadius(1.4f * sx), style = Stroke(1.4f * sx))
                    }
                }
                val sm = smileScaleAnim.value
                if (sm > 0.05f) {
                    scale(sm, sm, pivot = Offset(13.4f * sx, 16.0f * sy)) {
                        val smile = Path().apply {
                            moveTo(10.8f * sx, 15.2f * sy)
                            quadraticTo(13.4f * sx, 17.5f * sy, 16.0f * sx, 15.2f * sy)
                        }
                        drawPath(smile, jm, style = Stroke(2.1f * sx, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

@Composable
fun BottomNavMineIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    bounceTick: Int = 0,
) {
    val isDark = LocalManbanColors.current.isDark
    val strokeColor = if (active) (if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)) else tint
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh

    val sxAnim = remember { Animatable(1f) }
    val syAnim = remember { Animatable(1f) }
    val rotAnim = remember { Animatable(0f) }
    val tyAnim = remember { Animatable(0f) }
    val facePopAnim = remember { Animatable(if (active) 1f else 0f) }
    val particleAnim = remember { Animatable(if (active) 1f else 0f) }
    val rippleAnim = remember { Animatable(0f) }

    LaunchedEffect(active, bounceTick) {
        if (active) {
            launch {
                sxAnim.animateTo(1f, keyframes {
                    durationMillis = 480
                    1f at 0; 1.28f at 115; 0.82f at 250; 1.06f at 370; 1f at 480
                })
            }
            launch {
                syAnim.animateTo(1f, keyframes {
                    durationMillis = 480
                    1f at 0; 0.65f at 115; 1.22f at 250; 0.94f at 370; 1f at 480
                })
            }
            launch {
                rotAnim.animateTo(0f, keyframes {
                    durationMillis = 480
                    0f at 0; 4f at 115; -8f at 250; 2f at 370; 0f at 480
                })
            }
            launch {
                tyAnim.animateTo(0f, keyframes {
                    durationMillis = 480
                    0f at 0; 2.0f at 115; -3.6f at 250; 0.5f at 370; 0f at 480
                })
            }
            launch {
                facePopAnim.snapTo(0f)
                facePopAnim.animateTo(1f, keyframes {
                    durationMillis = 460
                    0f at 0; 0.12f at 150; 1.18f at 310; 1f at 460
                })
            }
            launch {
                particleAnim.snapTo(0f)
                particleAnim.animateTo(1f, keyframes {
                    durationMillis = 500
                    0f at 0; 0f at 120; 1.22f at 330; 1f at 500
                })
            }
            launch {
                rippleAnim.snapTo(0f)
                rippleAnim.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
        } else {
            facePopAnim.snapTo(0f); particleAnim.snapTo(0f)
            sxAnim.snapTo(1f); syAnim.snapTo(1f); rotAnim.snapTo(0f); tyAnim.snapTo(0f)
        }
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        if (active && rippleAnim.value in 0.01f..0.99f) {
            Canvas(modifier = Modifier.size(size + 8.dp)) {
                val p = rippleAnim.value
                drawCircle(pica.copy(alpha = (1f - p) * 0.34f), radius = this.size.minDimension * (0.24f + 0.36f * p))
            }
        }
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.88f)
                    scaleX = sxAnim.value
                    scaleY = syAnim.value
                    rotationZ = rotAnim.value
                    translationY = tyAnim.value.dp.toPx()
                },
        ) {
            val sx = this.size.width / 28f
            val sy = this.size.height / 28f
            val sw = 1.9f * sx

            val face = Path().apply {
                moveTo(13.6f * sx, 5.0f * sy)
                cubicTo(8.4f * sx, 5.0f * sy, 4.6f * sx, 8.9f * sy, 4.6f * sx, 14.0f * sy)
                cubicTo(4.6f * sx, 19.1f * sy, 8.4f * sx, 23.0f * sy, 13.6f * sx, 23.0f * sy)
                cubicTo(16.3f * sx, 23.0f * sy, 18.6f * sx, 22.0f * sy, 20.3f * sx, 21.8f * sy)
                cubicTo(21.8f * sx, 21.6f * sy, 22.9f * sx, 22.1f * sy, 23.0f * sx, 21.4f * sy)
                cubicTo(23.1f * sx, 20.6f * sy, 21.8f * sx, 19.5f * sy, 22.1f * sx, 17.5f * sy)
                cubicTo(22.4f * sx, 16.4f * sy, 22.6f * sx, 15.2f * sy, 22.6f * sx, 14.0f * sy)
                cubicTo(22.6f * sx, 8.9f * sy, 18.8f * sx, 5.0f * sy, 13.6f * sx, 5.0f * sy)
                close()
            }
            if (active) {
                drawPath(face, pica.copy(alpha = 0.14f), style = Fill)
            }
            drawPath(face, strokeColor, style = Stroke(sw, join = StrokeJoin.Round))

            if (active) {
                val pt = particleAnim.value
                if (pt > 0.05f) {
                    val shift = 1f - pt.coerceAtMost(1f)
                    translate(left = -shift * 3.5f * sx, top = shift * 4.5f * sy) {
                        scale(pt.coerceIn(0.2f, 1.25f), pt.coerceIn(0.2f, 1.25f), pivot = Offset(23.2f * sx, 6.6f * sy)) {
                            val heartParticle = Path().apply {
                                moveTo(22.2f * sx, 6.8f * sy)
                                cubicTo(22.2f * sx, 5.6f * sy, 23.7f * sx, 5.2f * sy, 24.3f * sx, 6.2f * sy)
                                cubicTo(24.9f * sx, 5.2f * sy, 26.4f * sx, 5.6f * sy, 26.4f * sx, 6.8f * sy)
                                cubicTo(26.4f * sx, 8.1f * sy, 24.3f * sx, 9.4f * sy, 24.3f * sx, 9.4f * sy)
                                cubicTo(24.3f * sx, 9.4f * sy, 22.2f * sx, 8.1f * sy, 22.2f * sx, 6.8f * sy)
                                close()
                            }
                            drawPath(heartParticle, jm, style = Fill)
                            drawCircle(eh, 1.4f * sx, Offset(20.4f * sx, 4.0f * sy))
                        }
                    }
                }

                val fp = facePopAnim.value.coerceIn(0.1f, 1.2f)
                scale(fp, fp, pivot = Offset(13.5f * sx, 14.5f * sy)) {
                    drawCircle(strokeColor, 1.45f * sx, Offset(10.4f * sx, 12.5f * sy))
                    val rightHeart = Path().apply {
                        moveTo(14.7f * sx, 11.9f * sy)
                        cubicTo(14.7f * sx, 11.0f * sy, 15.8f * sx, 10.7f * sy, 16.3f * sx, 11.4f * sy)
                        cubicTo(16.8f * sx, 10.7f * sy, 17.9f * sx, 11.0f * sy, 17.9f * sx, 11.9f * sy)
                        cubicTo(17.9f * sx, 12.9f * sy, 16.3f * sx, 14.0f * sy, 16.3f * sx, 14.0f * sy)
                        cubicTo(16.3f * sx, 14.0f * sy, 14.7f * sx, 12.9f * sy, 14.7f * sx, 11.9f * sy)
                        close()
                    }
                    drawPath(rightHeart, pica, style = Fill)
                    val mouth = Path().apply {
                        moveTo(9.9f * sx, 15.8f * sy)
                        quadraticTo(13.5f * sx, 20.0f * sy, 17.1f * sx, 15.8f * sy)
                        close()
                    }
                    drawPath(mouth, jm.copy(alpha = 0.28f), style = Fill)
                    drawPath(mouth, strokeColor, style = Stroke(1.65f * sx, join = StrokeJoin.Round))
                }
            } else {
                val lEye = Path().apply { moveTo(9.8f * sx, 12.6f * sy); quadraticTo(10.8f * sx, 11.4f * sy, 11.8f * sx, 12.6f * sy) }
                val rEye = Path().apply { moveTo(15.0f * sx, 12.6f * sy); quadraticTo(16.0f * sx, 11.4f * sy, 17.0f * sx, 12.6f * sy) }
                val mouth = Path().apply { moveTo(10.4f * sx, 16.2f * sy); quadraticTo(13.4f * sx, 18.8f * sy, 16.4f * sx, 16.2f * sy) }
                drawPath(lEye, strokeColor, style = Stroke(1.6f * sx, cap = StrokeCap.Round))
                drawPath(rEye, strokeColor, style = Stroke(1.6f * sx, cap = StrokeCap.Round))
                drawPath(mouth, strokeColor, style = Stroke(1.6f * sx, cap = StrokeCap.Round))
            }
        }
    }
}

/* ============================================================================
   2. SOURCE DOCK & BOOKSHELF DOCK HANDCRAFTED ICONS (proto.dom.html:98-305)
   ============================================================================ */

@Composable
fun SourceDockIcon(
    kind: String, // "all", "jm", "pica", "eh"
    active: Boolean,
    tint: Color,
    isEx: Boolean = false,
    size: Dp = 19.dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val sx = this.size.width / 22f
        val sy = this.size.height / 22f
        when (kind) {
            "all" -> {
                val p1 = Path().apply {
                    moveTo(11f * sx, 17.5f * sy)
                    cubicTo(7.5f * sx, 16.5f * sy, 3.6f * sx, 13.4f * sy, 4.4f * sx, 9.6f * sy)
                    cubicTo(4.9f * sx, 7.4f * sy, 9.2f * sx, 9.8f * sy, 11f * sx, 17.5f * sy)
                    close()
                }
                val p2 = Path().apply {
                    moveTo(11f * sx, 17.5f * sy)
                    cubicTo(8.6f * sx, 13.2f * sy, 7.8f * sx, 6.4f * sy, 11f * sx, 4.6f * sy)
                    cubicTo(14.2f * sx, 6.4f * sy, 13.4f * sx, 13.2f * sy, 11f * sx, 17.5f * sy)
                    close()
                }
                val p3 = Path().apply {
                    moveTo(11f * sx, 17.5f * sy)
                    cubicTo(12.8f * sx, 9.8f * sy, 17.1f * sx, 7.4f * sy, 17.6f * sx, 9.6f * sy)
                    cubicTo(18.4f * sx, 13.4f * sy, 14.5f * sx, 16.5f * sy, 11f * sx, 17.5f * sy)
                    close()
                }
                if (active) {
                    drawPath(p1, BrandColors.Jm)
                    drawPath(p2, BrandColors.Pica.copy(alpha = 0.92f))
                    drawPath(p3, BrandColors.Eh)
                    drawCircle(BrandColors.Pica, 1.2f * sx, Offset(11f * sx, 2.6f * sy))
                } else {
                    val st = Stroke(1.65f * sx, join = StrokeJoin.Round)
                    drawPath(p1, tint, style = st)
                    drawPath(p2, tint, style = st)
                    drawPath(p3, tint, style = st)
                }
            }
            "jm" -> {
                val flame = Path().apply {
                    moveTo(11f * sx, 19.2f * sy)
                    cubicTo(6.6f * sx, 18.4f * sy, 4.2f * sx, 14.8f * sy, 4.8f * sx, 10.6f * sy)
                    cubicTo(5.2f * sx, 7.8f * sy, 7.5f * sx, 6.4f * sy, 9.0f * sx, 4.0f * sy)
                    cubicTo(10.6f * sx, 5.6f * sy, 11.4f * sx, 7.6f * sy, 11.6f * sx, 8.8f * sy)
                    cubicTo(12.8f * sx, 7.4f * sy, 13.8f * sx, 5.6f * sy, 14.0f * sx, 3.6f * sy)
                    cubicTo(16.6f * sx, 6.2f * sy, 17.6f * sx, 9.8f * sy, 17.0f * sx, 13.4f * sy)
                    cubicTo(16.4f * sx, 16.8f * sy, 14.0f * sx, 18.8f * sy, 11f * sx, 19.2f * sy)
                    close()
                }
                if (active) {
                    drawPath(flame, BrandColors.Jm)
                    drawPath(flame, Color(0xFFC2410C), style = Stroke(1.35f * sx, join = StrokeJoin.Round))
                    val inner = Path().apply {
                        moveTo(10.9f * sx, 16.8f * sy)
                        cubicTo(9.0f * sx, 16.2f * sy, 8.4f * sx, 14.4f * sy, 9.1f * sx, 12.6f * sy)
                        cubicTo(9.6f * sx, 11.3f * sy, 10.7f * sx, 10.6f * sy, 11.2f * sx, 9.4f * sy)
                        cubicTo(12.4f * sx, 10.9f * sy, 13.3f * sx, 12.6f * sy, 12.9f * sx, 14.6f * sy)
                        cubicTo(12.6f * sx, 16.0f * sy, 11.8f * sx, 16.6f * sy, 10.9f * sx, 16.8f * sy)
                        close()
                    }
                    drawPath(inner, Color(0xFFFFEDD5))
                } else {
                    drawPath(flame, tint, style = Stroke(1.75f * sx, join = StrokeJoin.Round))
                }
            }
            "pica" -> {
                val cat = Path().apply {
                    moveTo(5.2f * sx, 9.2f * sy)
                    lineTo(4.6f * sx, 4.4f * sy)
                    lineTo(8.6f * sx, 6.6f * sy)
                    cubicTo(9.8f * sx, 6.3f * sy, 12.2f * sx, 6.3f * sy, 13.4f * sx, 6.6f * sy)
                    lineTo(17.4f * sx, 4.4f * sy)
                    lineTo(16.8f * sx, 9.2f * sy)
                    cubicTo(18.0f * sx, 10.6f * sy, 18.4f * sx, 12.6f * sy, 17.8f * sx, 14.6f * sy)
                    cubicTo(16.8f * sx, 17.4f * sy, 14.2f * sx, 19.0f * sy, 11.0f * sx, 19.0f * sy)
                    cubicTo(7.8f * sx, 19.0f * sy, 5.2f * sx, 17.4f * sy, 4.2f * sx, 14.6f * sy)
                    cubicTo(3.6f * sx, 12.6f * sy, 4.0f * sx, 10.6f * sy, 5.2f * sx, 9.2f * sy)
                    close()
                }
                if (active) {
                    drawPath(cat, BrandColors.Pica)
                    drawPath(cat, Color(0xFFBE185D), style = Stroke(1.3f * sx, join = StrokeJoin.Round))
                    drawCircle(Color.White, 1.2f * sx, Offset(8.6f * sx, 12.2f * sy))
                    drawCircle(Color.White, 1.2f * sx, Offset(13.4f * sx, 12.2f * sy))
                    val sm = Path().apply {
                        moveTo(9.6f * sx, 14.8f * sy)
                        quadraticTo(11.0f * sx, 16.0f * sy, 12.4f * sx, 14.8f * sy)
                    }
                    drawPath(sm, Color.White, style = Stroke(1.45f * sx, cap = StrokeCap.Round))
                } else {
                    drawPath(cat, tint, style = Stroke(1.75f * sx, join = StrokeJoin.Round))
                }
            }
            "eh" -> {
                val leaf = Path().apply {
                    moveTo(5.4f * sx, 17.8f * sy)
                    cubicTo(5.0f * sx, 11.4f * sy, 8.6f * sx, 5.8f * sy, 17.0f * sx, 4.6f * sy)
                    cubicTo(17.8f * sx, 12.2f * sy, 13.6f * sx, 17.8f * sy, 5.4f * sx, 17.8f * sy)
                    close()
                }
                val vein = Path().apply {
                    moveTo(6.0f * sx, 17.2f * sy)
                    quadraticTo(10.4f * sx, 12.4f * sy, 14.0f * sx, 8.6f * sy)
                }
                if (active) {
                    drawPath(leaf, if (isEx) BrandColors.Ex else BrandColors.Eh)
                    drawPath(leaf, Color(0xFF047857), style = Stroke(1.35f * sx, join = StrokeJoin.Round))
                    drawPath(vein, Color(0xFFD1FAE5), style = Stroke(1.5f * sx, cap = StrokeCap.Round))
                    drawLine(Color(0xFFD1FAE5), Offset(10.4f * sx, 12.6f * sy), Offset(13.4f * sx, 12.4f * sy), strokeWidth = 1.3f * sx, cap = StrokeCap.Round)
                } else {
                    drawPath(leaf, tint, style = Stroke(1.75f * sx, join = StrokeJoin.Round))
                    drawPath(vein, tint, style = Stroke(1.5f * sx, cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
fun ShelfDockIcon(
    kind: String, // "fav", "history", "downloaded"
    active: Boolean,
    tint: Color,
    size: Dp = 19.dp,
) {
    val colors = LocalManbanColors.current
    val mono = colors.isMonochrome
    val monoFill = colors.accent
    val monoInner = colors.onAccent
    Canvas(modifier = Modifier.size(size)) {
        val sx = this.size.width / 22f
        val sy = this.size.height / 22f
        when (kind) {
            "fav" -> {
                val star = Path().apply {
                    moveTo(11f * sx, 3.6f * sy)
                    lineTo(13.4f * sx, 8.3f * sy)
                    lineTo(18.6f * sx, 9.1f * sy)
                    lineTo(14.8f * sx, 12.8f * sy)
                    lineTo(15.7f * sx, 18.0f * sy)
                    lineTo(11f * sx, 15.5f * sy)
                    lineTo(6.3f * sx, 18.0f * sy)
                    lineTo(7.2f * sx, 12.8f * sy)
                    lineTo(3.4f * sx, 9.1f * sy)
                    lineTo(8.6f * sx, 8.3f * sy)
                    close()
                }
                if (active) {
                    if (mono) {
                        drawPath(star, monoFill)
                        drawCircle(monoInner, 1.8f * sx, Offset(11f * sx, 11.2f * sy))
                    } else {
                        drawPath(star, BrandColors.Jm)
                        drawPath(star, Color(0xFFC2410C), style = Stroke(1.35f * sx, join = StrokeJoin.Round))
                        drawCircle(Color(0xFFFFEDD5), 2.0f * sx, Offset(11f * sx, 11.2f * sy))
                    }
                } else {
                    drawPath(star, tint, style = Stroke(1.75f * sx, join = StrokeJoin.Round))
                }
            }
            "history" -> {
                val hands = Path().apply {
                    moveTo(11f * sx, 6.8f * sy)
                    lineTo(11f * sx, 11.2f * sy)
                    lineTo(14.2f * sx, 13.2f * sy)
                }
                if (active) {
                    if (mono) {
                        drawCircle(monoFill, 7.5f * sx, Offset(11f * sx, 11f * sy))
                        drawPath(hands, monoInner, style = Stroke(1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    } else {
                        drawCircle(BrandColors.Pica, 7.5f * sx, Offset(11f * sx, 11f * sy))
                        drawCircle(Color(0xFFBE185D), 7.5f * sx, Offset(11f * sx, 11f * sy), style = Stroke(1.35f * sx))
                        drawPath(hands, Color.White, style = Stroke(1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                } else {
                    drawCircle(tint, 7.5f * sx, Offset(11f * sx, 11f * sy), style = Stroke(1.75f * sx))
                    drawPath(hands, tint, style = Stroke(1.75f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            "downloaded" -> {
                if (active) {
                    val chk = Path().apply {
                        moveTo(7.6f * sx, 11.2f * sy)
                        lineTo(10.2f * sx, 13.8f * sy)
                        lineTo(14.6f * sx, 8.8f * sy)
                    }
                    if (mono) {
                        drawRoundRect(monoFill, Offset(4.0f * sx, 4.2f * sy), Size(14f * sx, 14f * sy), CornerRadius(4.2f * sx))
                        drawPath(chk, monoInner, style = Stroke(2.0f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    } else {
                        drawRoundRect(BrandColors.Eh, Offset(4.0f * sx, 4.2f * sy), Size(14f * sx, 14f * sy), CornerRadius(4.2f * sx))
                        drawRoundRect(Color(0xFF047857), Offset(4.0f * sx, 4.2f * sy), Size(14f * sx, 14f * sy), CornerRadius(4.2f * sx), style = Stroke(1.35f * sx))
                        drawPath(chk, Color.White, style = Stroke(2.0f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                } else {
                    val tray = Path().apply {
                        moveTo(5.2f * sx, 14.4f * sy)
                        lineTo(5.2f * sx, 16.6f * sy)
                        quadraticTo(5.2f * sx, 18.4f * sy, 7f * sx, 18.4f * sy)
                        lineTo(15f * sx, 18.4f * sy)
                        quadraticTo(16.8f * sx, 18.4f * sy, 16.8f * sx, 16.6f * sy)
                        lineTo(16.8f * sx, 14.4f * sy)
                    }
                    drawPath(tray, tint, style = Stroke(1.75f * sx, cap = StrokeCap.Round))
                    drawLine(tint, Offset(11f * sx, 4.4f * sy), Offset(11f * sx, 13.4f * sy), strokeWidth = 1.75f * sx, cap = StrokeCap.Round)
                    val arr = Path().apply {
                        moveTo(7.8f * sx, 10.6f * sy)
                        lineTo(11f * sx, 13.8f * sy)
                        lineTo(14.2f * sx, 10.6f * sy)
                    }
                    drawPath(arr, tint, style = Stroke(1.75f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

/* ============================================================================
   3. SETTINGS ROW ICON BADGE (4 CURATED STYLES: 双色微点 / 极细纯线 / 柔光晕点 / 磨砂浮雕)
   ============================================================================ */

private fun triFlowGlazeForIcon(key: ManbanIconKey): Color = when (key) {
    ManbanIconKey.COMMENTS, ManbanIconKey.ABOUT, ManbanIconKey.THEME,
    ManbanIconKey.MOTION, ManbanIconKey.GLASS, ManbanIconKey.SHIELD,
    ManbanIconKey.VOLUME -> BrandColors.Pica
    ManbanIconKey.ICON_STYLE, ManbanIconKey.CLIPBOARD,
    ManbanIconKey.COLUMNS, ManbanIconKey.LOCK, ManbanIconKey.BG_GUARD,
    ManbanIconKey.SOURCES, ManbanIconKey.PATH -> BrandColors.Eh
    else -> BrandColors.Jm
}

private fun iconPalettePair(key: ManbanIconKey, style: Icons): Pair<Color, Color> {
    if (style == Icons.BASALT) return Color(0xFF475569) to Color(0xFF94A3B8)
    if (style == Icons.TRI_COLOR) {
        val base = triFlowGlazeForIcon(key)
        return base to base.copy(alpha = 0.78f)
    }
    // Icons.FROST (磨砂浮雕 — exact ICON_PALETTE_GLASS colors from proto.js:7145)
    return when (key) {
        ManbanIconKey.COMMENTS, ManbanIconKey.ICON_STYLE, ManbanIconKey.MOTION, ManbanIconKey.GLASS -> Color(0xFF7C3AED) to Color(0xFFA78BFA)
        ManbanIconKey.TAGS, ManbanIconKey.HOTFIX -> Color(0xFFEA580C) to Color(0xFFFB923C)
        ManbanIconKey.SETTINGS, ManbanIconKey.COLUMNS -> Color(0xFF2563EB) to Color(0xFF60A5FA)
        ManbanIconKey.ABOUT, ManbanIconKey.CLIPBOARD, ManbanIconKey.BACKUP -> Color(0xFF0284C7) to Color(0xFF38BDF8)
        ManbanIconKey.THEME, ManbanIconKey.FLAG_SECURE -> Color(0xFF4F46E5) to Color(0xFF818CF8)
        ManbanIconKey.VOLUME, ManbanIconKey.SHIELD -> Color(0xFFDB2777) to Color(0xFFF472B6)
        ManbanIconKey.CLEAR_CACHE -> Color(0xFFDC2626) to Color(0xFFF87171)
        else -> Color(0xFF059669) to Color(0xFF34D399)
    }
}

@Composable
fun RowIconBadge(
    icon: ManbanIconKey,
    style: Icons,
    modifier: Modifier = Modifier,
    boxSize: Dp = 34.dp,
    overrideVisualStyle: IconVisualStyle? = null,
) {
    val colors = LocalManbanColors.current
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val visualStyle = overrideVisualStyle ?: brandPrefs.iconVisualStyle
    val accent = if (colors.isTriFlowNeutral) triFlowGlazeForIcon(icon) else colors.accent
    val primaryInk = if (colors.isDark) Color(0xFFEAECEF) else Color(0xFF20222A)

    when (visualStyle) {
        // I1 · 无框双色微点（默认推荐）：无外框，墨色主线 + 强调色轻染与右下微光点
        IconVisualStyle.BARE_DUOTONE -> {
            Box(
                modifier = modifier.size(boxSize),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(
                    icon = icon,
                    tint = primaryInk,
                    size = 21.dp,
                    filledHint = true,
                    accentFill = accent,
                    strokeScale = 0.94f,
                )
                Canvas(modifier = Modifier.size(boxSize)) {
                    val dotR = 2.1.dp.toPx()
                    drawCircle(
                        color = accent,
                        radius = dotR,
                        center = Offset(size.width * 0.78f, size.height * 0.76f),
                    )
                }
            }
        }

        // I2 · 无框极细纯线：零外框零填色，极致克制单色细线
        IconVisualStyle.BARE_LINE -> {
            Box(
                modifier = modifier.size(boxSize),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(
                    icon = icon,
                    tint = primaryInk.copy(alpha = 0.86f),
                    size = 20.5.dp,
                    filledHint = false,
                    strokeScale = 0.82f,
                )
            }
        }

        // I4 · 无框柔光晕点：无方框，轻盈径向强调色光晕承托清晰线稿
        IconVisualStyle.BARE_HALO -> {
            Box(
                modifier = modifier.size(boxSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(boxSize)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (colors.isDark) 0.30f else 0.18f),
                                accent.copy(alpha = if (colors.isDark) 0.08f else 0.04f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension * 0.52f,
                        ),
                        radius = size.minDimension * 0.52f,
                        center = Offset(size.width / 2f, size.height / 2f),
                    )
                }
                ManbanGlyph(
                    icon = icon,
                    tint = primaryInk,
                    size = 20.dp,
                    filledHint = true,
                    accentFill = accent,
                    strokeScale = 0.92f,
                )
            }
        }

        // 保留经典：磨砂浮雕（同步单色调色板与三源流光）
        IconVisualStyle.FROST -> {
            val shape = RoundedCornerShape(10.dp)
            if (colors.isMonochrome) {
                val bgBrush = Brush.linearGradient(
                    if (colors.isDark) {
                        listOf(accent.copy(alpha = 0.20f), Color(0xCC111827))
                    } else {
                        listOf(accent.copy(alpha = 0.13f), Color(0xE8FFFFFF))
                    },
                )
                val borderCol = accent.copy(alpha = if (colors.isDark) 0.30f else 0.20f)
                Box(
                    modifier = modifier
                        .size(boxSize)
                        .clip(shape)
                        .background(bgBrush)
                        .border(0.9.dp, borderCol, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(
                        icon = icon,
                        tint = accent,
                        size = 18.dp,
                        filledHint = true,
                        accentFill = accent,
                    )
                }
            } else {
                val (lightC, darkC) = iconPalettePair(icon, Icons.FROST)
                val tint = if (colors.isDark) darkC else lightC
                val bgBrush = if (colors.isDark) {
                    Brush.linearGradient(listOf(lightC.copy(alpha = 0.24f), Color(0xCC0F172A)))
                } else {
                    Brush.linearGradient(listOf(lightC.copy(alpha = 0.16f), Color(0xE6FFFFFF)))
                }
                val borderColor = if (colors.isDark) lightC.copy(alpha = 0.34f) else lightC.copy(alpha = 0.24f)
                Box(
                    modifier = modifier
                        .size(boxSize)
                        .shadow(
                            elevation = if (colors.isDark) 4.dp else 3.dp,
                            shape = shape,
                            ambientColor = lightC.copy(alpha = 0.24f),
                            spotColor = lightC.copy(alpha = 0.24f),
                        )
                        .clip(shape)
                        .background(bgBrush)
                        .border(1.dp, borderColor, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(icon = icon, tint = tint, size = 18.dp, filledHint = true)
                }
            }
        }
    }
}

/* ============================================================================
   4. UNIFIED 24x24 VECTOR GLYPHS (PORTED FROM UNIFIED_ICONS & PROTOTYPE SVGs)
   ============================================================================ */

@Composable
fun ManbanGlyph(
    icon: ManbanIconKey,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    filledHint: Boolean = false,
    accentFill: Color? = null,
    strokeScale: Float = 1f,
) {
    Canvas(modifier = modifier.size(size)) {
        drawGlyph(icon, tint, filledHint, accentFill, strokeScale)
    }
}

private fun DrawScope.drawGlyph(
    icon: ManbanIconKey,
    tint: Color,
    filledHint: Boolean,
    accentFill: Color? = null,
    strokeScale: Float = 1f,
) {
    val sx = size.width / 24f
    val sy = size.height / 24f
    val sw = 1.9f * strokeScale * sx
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val softFill = (accentFill ?: tint).copy(alpha = if (filledHint) 0.18f else 0f)
    fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

    when (icon) {
        ManbanIconKey.SEARCH -> {
            drawCircle(tint, 7.5f * sx, p(11f, 11f), style = stroke)
            drawLine(tint, p(16.4f, 16.4f), p(20.5f, 20.5f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.BACK, ManbanIconKey.CHEVRON_LEFT -> {
            val path = Path().apply { moveTo(15f * sx, 6f * sy); lineTo(9f * sx, 12f * sy); lineTo(15f * sx, 18f * sy) }
            drawPath(path, tint, style = Stroke(2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ManbanIconKey.CHEVRON_RIGHT -> {
            val path = Path().apply { moveTo(9f * sx, 6f * sy); lineTo(15f * sx, 12f * sy); lineTo(9f * sx, 18f * sy) }
            drawPath(path, tint, style = Stroke(2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ManbanIconKey.CHEVRON_DOWN -> {
            val path = Path().apply { moveTo(6f * sx, 9f * sy); lineTo(12f * sx, 15f * sy); lineTo(18f * sx, 9f * sy) }
            drawPath(path, tint, style = Stroke(2.1f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ManbanIconKey.EYE_OFF -> {
            // 优雅闭眼防窥图标（柔弧下弯眼睑 + 3 根轻盈舒展睫毛，告别粗暴斜杠）
            val lashStroke = Stroke(width = 1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val lid = Path().apply {
                moveTo(3.4f * sx, 9.8f * sy)
                cubicTo(7.2f * sx, 15.0f * sy, 16.8f * sx, 15.0f * sy, 20.6f * sx, 9.8f * sy)
            }
            drawPath(lid, tint, style = lashStroke)
            // 左、中、右三根精致短睫毛
            drawLine(tint, p(7.6f, 13.0f), p(6.1f, 16.2f), strokeWidth = 1.7f * sx, cap = StrokeCap.Round)
            drawLine(tint, p(12.0f, 13.8f), p(12.0f, 17.3f), strokeWidth = 1.7f * sx, cap = StrokeCap.Round)
            drawLine(tint, p(16.4f, 13.0f), p(17.9f, 16.2f), strokeWidth = 1.7f * sx, cap = StrokeCap.Round)
        }
        ManbanIconKey.SLIDERS -> {
            drawLine(tint, p(4f, 7f), p(14f, 7f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(tint, 2f * sx, p(17f, 7f), style = stroke)
            drawLine(tint, p(4f, 12f), p(8f, 12f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(tint, 2f * sx, p(11f, 12f), style = stroke)
            drawLine(tint, p(13f, 12f), p(20f, 12f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(4f, 17f), p(12f, 17f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(tint, 2f * sx, p(15f, 17f), style = stroke)
            drawLine(tint, p(17f, 17f), p(20f, 17f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.CATEGORY_DROP -> {
            drawLine(tint, p(3f, 6f), p(20f, 6f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(3f, 12f), p(10f, 12f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(3f, 18f), p(10f, 18f), strokeWidth = sw, cap = StrokeCap.Round)
            val arr = Path().apply { moveTo(13f * sx, 11f * sy); lineTo(17f * sx, 15f * sy); lineTo(21f * sx, 11f * sy) }
            drawPath(arr, tint, style = stroke)
        }
        ManbanIconKey.FILTER -> {
            drawLine(tint, p(4f, 6f), p(20f, 6f), strokeWidth = 2.1f * sx, cap = StrokeCap.Round)
            drawLine(tint, p(7f, 12f), p(17f, 12f), strokeWidth = 2.1f * sx, cap = StrokeCap.Round)
            drawLine(tint, p(10f, 18f), p(14f, 18f), strokeWidth = 2.1f * sx, cap = StrokeCap.Round)
        }
        ManbanIconKey.CLOSE -> {
            drawLine(tint, p(6.5f, 6.5f), p(17.5f, 17.5f), strokeWidth = 2.1f * sx, cap = StrokeCap.Round)
            drawLine(tint, p(17.5f, 6.5f), p(6.5f, 17.5f), strokeWidth = 2.1f * sx, cap = StrokeCap.Round)
        }
        ManbanIconKey.CHECK -> {
            val path = Path().apply { moveTo(5f * sx, 12.5f * sy); lineTo(10f * sx, 17.2f * sy); lineTo(19.5f * sx, 7.2f * sy) }
            drawPath(path, tint, style = Stroke(2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ManbanIconKey.SUN -> {
            drawCircle(tint, 4.5f * sx, p(12f, 12f), style = stroke)
            val rays = listOf(
                p(12f, 2.5f) to p(12f, 4.5f), p(12f, 19.5f) to p(12f, 21.5f),
                p(2.5f, 12f) to p(4.5f, 12f), p(19.5f, 12f) to p(21.5f, 12f),
                p(4.9f, 4.9f) to p(6.4f, 6.4f), p(17.6f, 17.6f) to p(19.1f, 19.1f),
                p(4.9f, 19.1f) to p(6.4f, 17.6f), p(17.6f, 6.4f) to p(19.1f, 4.9f),
            )
            rays.forEach { (a, b) -> drawLine(tint, a, b, strokeWidth = sw, cap = StrokeCap.Round) }
        }
        ManbanIconKey.MOON -> {
            val moon = Path().apply {
                moveTo(20.5f * sx, 13.0f * sy)
                cubicTo(19.5f * sx, 17.8f * sy, 15.2f * sx, 21f * sy, 10.5f * sx, 20.5f * sy)
                cubicTo(5.6f * sx, 19.9f * sy, 2.4f * sx, 15.3f * sy, 3.3f * sx, 10.4f * sy)
                cubicTo(4.0f * sx, 6.6f * sy, 7.2f * sx, 3.8f * sy, 11.1f * sx, 3.4f * sy)
                cubicTo(9.2f * sx, 7.4f * sy, 11.3f * sx, 12.2f * sy, 15.6f * sx, 13.4f * sy)
                cubicTo(17.3f * sx, 13.8f * sy, 19.0f * sx, 13.6f * sy, 20.5f * sx, 13.0f * sy)
                close()
            }
            drawPath(moon, tint, style = stroke)
        }
        ManbanIconKey.STAR, ManbanIconKey.STAR_FILLED -> {
            val star = Path().apply {
                moveTo(12f * sx, 2.6f * sy)
                lineTo(14.9f * sx, 8.5f * sy)
                lineTo(21.4f * sx, 9.4f * sy)
                lineTo(16.7f * sx, 14.0f * sy)
                lineTo(17.8f * sx, 20.5f * sy)
                lineTo(12f * sx, 17.4f * sy)
                lineTo(6.2f * sx, 20.5f * sy)
                lineTo(7.3f * sx, 14.0f * sy)
                lineTo(2.6f * sx, 9.4f * sy)
                lineTo(9.1f * sx, 8.5f * sy)
                close()
            }
            if (icon == ManbanIconKey.STAR_FILLED) drawPath(star, tint, style = Fill)
            drawPath(star, tint, style = stroke)
        }
        ManbanIconKey.COMMENTS -> {
            val bubble = Path().apply {
                moveTo(7.5f * sx, 3.5f * sy)
                lineTo(16.5f * sx, 3.5f * sy)
                quadraticTo(20f * sx, 3.5f * sy, 20f * sx, 7f * sy)
                lineTo(20f * sx, 12.5f * sy)
                quadraticTo(20f * sx, 16f * sy, 16.5f * sx, 16f * sy)
                lineTo(11f * sx, 16f * sy)
                lineTo(6.5f * sx, 19.5f * sy)
                lineTo(6.5f * sx, 16f * sy)
                quadraticTo(4f * sx, 16f * sy, 4f * sx, 12.5f * sy)
                lineTo(4f * sx, 7f * sy)
                quadraticTo(4f * sx, 3.5f * sy, 7.5f * sx, 3.5f * sy)
                close()
            }
            if (filledHint) drawPath(bubble, softFill)
            drawPath(bubble, tint, style = stroke)
            drawLine(tint, p(8.5f, 8.5f), p(15.5f, 8.5f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(8.5f, 11.8f), p(13f, 11.8f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.SETTINGS -> {
            drawLine(tint, p(4f, 7f), p(11f, 7f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(16f, 7f), p(20f, 7f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(4f, 17f), p(8f, 17f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(13f, 17f), p(20f, 17f), strokeWidth = sw, cap = StrokeCap.Round)
            if (filledHint) {
                drawCircle(tint.copy(alpha = 0.24f), 2.7f * sx, p(13.5f, 7f))
                drawCircle(tint.copy(alpha = 0.24f), 2.7f * sx, p(10.5f, 17f))
            }
            drawCircle(tint, 2.7f * sx, p(13.5f, 7f), style = stroke)
            drawCircle(tint, 2.7f * sx, p(10.5f, 17f), style = stroke)
        }
        ManbanIconKey.ABOUT -> {
            if (filledHint) drawRoundRect(softFill, p(3.5f, 3.5f), Size(17f * sx, 17f * sy), CornerRadius(5.5f * sx))
            drawRoundRect(tint, p(3.5f, 3.5f), Size(17f * sx, 17f * sy), CornerRadius(5.5f * sx), style = stroke)
            drawLine(tint, p(12f, 11.2f), p(12f, 15.8f), strokeWidth = 2f * sx, cap = StrokeCap.Round)
            drawCircle(tint, 1.25f * sx, p(12f, 8.1f))
        }
        ManbanIconKey.THEME -> {
            if (filledHint) drawCircle(softFill, 8.2f * sx, p(12f, 12f))
            drawCircle(tint, 8.2f * sx, p(12f, 12f), style = stroke)
            drawArc(tint.copy(alpha = 0.45f), startAngle = -90f, sweepAngle = 180f, useCenter = true, topLeft = p(3.8f, 3.8f), size = Size(16.4f * sx, 16.4f * sy))
        }
        ManbanIconKey.ICON_STYLE -> {
            if (filledHint) drawRoundRect(softFill, p(4f, 4f), Size(16f * sx, 16f * sy), CornerRadius(4.5f * sx))
            drawRoundRect(tint, p(4f, 4f), Size(16f * sx, 16f * sy), CornerRadius(4.5f * sx), style = stroke)
            val spark = Path().apply {
                moveTo(12f * sx, 7.4f * sy); lineTo(13.3f * sx, 10.6f * sy); lineTo(16.5f * sx, 12f * sy)
                lineTo(13.3f * sx, 13.3f * sy); lineTo(12f * sx, 16.6f * sy); lineTo(10.7f * sx, 13.3f * sy)
                lineTo(7.5f * sx, 12f * sy); lineTo(10.7f * sx, 10.6f * sy); close()
            }
            drawPath(spark, tint.copy(alpha = 0.35f))
            drawPath(spark, tint, style = Stroke(1.4f * sx, join = StrokeJoin.Round))
        }
        ManbanIconKey.COLUMNS -> {
            val cells = listOf(p(4f, 4f) to 0.24f, p(13.2f, 4f) to 0.14f, p(4f, 13.2f) to 0.14f, p(13.2f, 13.2f) to 0.24f)
            cells.forEach { (pos, a) ->
                if (filledHint) drawRoundRect(tint.copy(alpha = a), pos, Size(6.8f * sx, 6.8f * sy), CornerRadius(2f * sx))
                drawRoundRect(tint, pos, Size(6.8f * sx, 6.8f * sy), CornerRadius(2f * sx), style = stroke)
            }
        }
        ManbanIconKey.GLASS -> {
            if (filledHint) drawRoundRect(softFill, p(4.5f, 4.5f), Size(15f * sx, 15f * sy), CornerRadius(4.2f * sx))
            drawRoundRect(tint, p(4.5f, 4.5f), Size(15f * sx, 15f * sy), CornerRadius(4.2f * sx), style = stroke)
            drawLine(tint, p(8f, 15f), p(15f, 8f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(12f, 16f), p(16f, 12f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.MOTION -> {
            if (filledHint) drawRoundRect(softFill, p(3.5f, 5f), Size(17f * sx, 14f * sy), CornerRadius(3.5f * sx))
            drawRoundRect(tint, p(3.5f, 5f), Size(17f * sx, 14f * sy), CornerRadius(3.5f * sx), style = stroke)
            val tri = Path().apply { moveTo(10f * sx, 9f * sy); lineTo(15.5f * sx, 12f * sy); lineTo(10f * sx, 15f * sy); close() }
            drawPath(tri, tint)
        }
        ManbanIconKey.VOLUME -> {
            val spk = Path().apply {
                moveTo(5f * sx, 10f * sy); lineTo(8.5f * sx, 10f * sy); lineTo(13f * sx, 6.4f * sy)
                lineTo(13f * sx, 17.6f * sy); lineTo(8.5f * sx, 14f * sy); lineTo(5f * sx, 14f * sy); close()
            }
            if (filledHint) drawPath(spk, softFill)
            drawPath(spk, tint, style = stroke)
            drawArc(tint, -42f, 84f, false, p(12.5f, 8f), Size(6f * sx, 8f * sy), style = stroke)
            drawArc(tint, -45f, 90f, false, p(14f, 5.5f), Size(8f * sx, 13f * sy), style = stroke)
        }
        ManbanIconKey.CLIPBOARD -> {
            if (filledHint) drawRoundRect(softFill, p(5f, 4.5f), Size(14f * sx, 16f * sy), CornerRadius(3.2f * sx))
            drawRoundRect(tint, p(5f, 4.5f), Size(14f * sx, 16f * sy), CornerRadius(3.2f * sx), style = stroke)
            drawRoundRect(tint, p(9f, 2.5f), Size(6f * sx, 3.2f * sy), CornerRadius(1.2f * sx))
            drawLine(tint, p(8.8f, 11f), p(15.2f, 11f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(8.8f, 14.5f), p(13f, 14.5f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.SOURCES -> {
            if (filledHint) drawCircle(softFill, 8.5f * sx, p(12f, 12f))
            drawCircle(tint, 8.5f * sx, p(12f, 12f), style = stroke)
            drawOval(tint, p(8.2f, 3.5f), Size(7.6f * sx, 17f * sy), style = Stroke(1.65f * sx))
            drawLine(tint, p(4f, 12f), p(20f, 12f), strokeWidth = 1.65f * sx)
        }
        ManbanIconKey.HOTFIX -> {
            if (filledHint) drawCircle(tint.copy(alpha = 0.28f), 3f * sx, p(12f, 12f))
            drawCircle(tint, 3f * sx, p(12f, 12f), style = stroke)
            drawArc(tint, 135f, 90f, false, p(4.8f, 4.8f), Size(14.4f * sx, 14.4f * sy), style = stroke)
            drawArc(tint, -45f, 90f, false, p(4.8f, 4.8f), Size(14.4f * sx, 14.4f * sy), style = stroke)
        }
        ManbanIconKey.LOCK -> {
            if (filledHint) drawRoundRect(softFill, p(5f, 10.5f), Size(14f * sx, 10f * sy), CornerRadius(3.2f * sx))
            drawRoundRect(tint, p(5f, 10.5f), Size(14f * sx, 10f * sy), CornerRadius(3.2f * sx), style = stroke)
            drawArc(tint, 180f, 180f, false, p(8.2f, 4.2f), Size(7.6f * sx, 7.6f * sy), style = stroke)
            drawLine(tint, p(8.2f, 8f), p(8.2f, 10.5f), strokeWidth = sw)
            drawLine(tint, p(15.8f, 8f), p(15.8f, 10.5f), strokeWidth = sw)
            drawCircle(tint, 1.4f * sx, p(12f, 15.3f))
        }
        ManbanIconKey.SHIELD -> {
            val sh = Path().apply {
                moveTo(12f * sx, 3.2f * sy); lineTo(19f * sx, 6f * sy); lineTo(19f * sx, 11.4f * sy)
                cubicTo(19f * sx, 16f * sy, 16f * sx, 19.8f * sy, 12f * sx, 21f * sy)
                cubicTo(8f * sx, 19.8f * sy, 5f * sx, 16f * sy, 5f * sx, 11.4f * sy)
                lineTo(5f * sx, 6f * sy); close()
            }
            if (filledHint) drawPath(sh, softFill)
            drawPath(sh, tint, style = stroke)
            val chk = Path().apply { moveTo(9.2f * sx, 12f * sy); lineTo(11.2f * sx, 14f * sy); lineTo(15f * sx, 10f * sy) }
            drawPath(chk, tint, style = stroke)
        }
        ManbanIconKey.BG_GUARD -> {
            if (filledHint) drawRoundRect(softFill, p(4f, 5f), Size(16f * sx, 14f * sy), CornerRadius(3.5f * sx))
            drawRoundRect(tint, p(4f, 5f), Size(16f * sx, 14f * sy), CornerRadius(3.5f * sx), style = stroke)
            val eye = Path().apply {
                moveTo(8.5f * sx, 12f * sy)
                quadraticTo(12f * sx, 8.8f * sy, 15.5f * sx, 12f * sy)
                quadraticTo(12f * sx, 15.2f * sy, 8.5f * sx, 12f * sy)
                close()
            }
            drawPath(eye, tint, style = Stroke(1.65f * sx))
            drawCircle(tint, 1.2f * sx, p(12f, 12f))
        }
        ManbanIconKey.FLAG_SECURE -> {
            if (filledHint) drawRoundRect(softFill, p(5f, 3.5f), Size(14f * sx, 17f * sy), CornerRadius(3.2f * sx))
            drawRoundRect(tint, p(5f, 3.5f), Size(14f * sx, 17f * sy), CornerRadius(3.2f * sx), style = stroke)
            drawLine(tint, p(9.5f, 9.5f), p(14.5f, 14.5f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(14.5f, 9.5f), p(9.5f, 14.5f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.BACKUP -> {
            if (filledHint) drawRoundRect(softFill, p(4f, 8f), Size(16f * sx, 10.5f * sy), CornerRadius(5f * sx))
            drawRoundRect(tint, p(4f, 8.5f), Size(16f * sx, 10f * sy), CornerRadius(5f * sx), style = stroke)
            drawLine(tint, p(12f, 10.5f), p(12f, 15.5f), strokeWidth = sw, cap = StrokeCap.Round)
            val arr = Path().apply { moveTo(9.8f * sx, 13.3f * sy); lineTo(12f * sx, 15.5f * sy); lineTo(14.2f * sx, 13.3f * sy) }
            drawPath(arr, tint, style = stroke)
        }
        ManbanIconKey.PATH -> {
            val folder = Path().apply {
                moveTo(3.5f * sx, 7.5f * sy)
                quadraticTo(3.5f * sx, 5f * sy, 6f * sx, 5f * sy)
                lineTo(9.8f * sx, 5f * sy); lineTo(11.8f * sx, 7f * sy); lineTo(18f * sx, 7f * sy)
                quadraticTo(20.5f * sx, 7f * sy, 20.5f * sx, 9.5f * sy)
                lineTo(20.5f * sx, 16.5f * sy)
                quadraticTo(20.5f * sx, 19f * sy, 18f * sx, 19f * sy)
                lineTo(6f * sx, 19f * sy)
                quadraticTo(3.5f * sx, 19f * sy, 3.5f * sx, 16.5f * sy); close()
            }
            if (filledHint) drawPath(folder, softFill)
            drawPath(folder, tint, style = stroke)
        }
        ManbanIconKey.CLEAR_CACHE -> {
            drawLine(tint, p(5f, 7f), p(19f, 7f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(9.5f, 4.5f), p(14.5f, 4.5f), strokeWidth = sw, cap = StrokeCap.Round)
            val bin = Path().apply {
                moveTo(6.8f * sx, 7f * sy); lineTo(7.7f * sx, 18.2f * sy)
                quadraticTo(7.9f * sx, 20f * sy, 9.9f * sx, 20f * sy)
                lineTo(14.1f * sx, 20f * sy)
                quadraticTo(16.1f * sx, 20f * sy, 16.3f * sx, 18.2f * sy)
                lineTo(17.2f * sx, 7f * sy); close()
            }
            if (filledHint) drawPath(bin, softFill)
            drawPath(bin, tint, style = stroke)
        }
        ManbanIconKey.DOWNLOAD -> {
            drawLine(tint, p(12f, 4f), p(12f, 15f), strokeWidth = sw, cap = StrokeCap.Round)
            val arr = Path().apply { moveTo(7.5f * sx, 11f * sy); lineTo(12f * sx, 15.5f * sy); lineTo(16.5f * sx, 11f * sy) }
            drawPath(arr, tint, style = stroke)
            val tray = Path().apply { moveTo(4.5f * sx, 16f * sy); lineTo(4.5f * sx, 19.5f * sy); lineTo(19.5f * sx, 19.5f * sy); lineTo(19.5f * sx, 16f * sy) }
            drawPath(tray, tint, style = stroke)
        }
        ManbanIconKey.PAUSE -> {
            drawRoundRect(tint, p(6.5f, 5f), Size(3.6f * sx, 14f * sy), CornerRadius(1.5f * sx))
            drawRoundRect(tint, p(13.9f, 5f), Size(3.6f * sx, 14f * sy), CornerRadius(1.5f * sx))
        }
        ManbanIconKey.PLAY -> {
            val tri = Path().apply { moveTo(7.5f * sx, 5f * sy); lineTo(19.5f * sx, 12f * sy); lineTo(7.5f * sx, 19f * sy); close() }
            drawPath(tri, tint)
        }
        ManbanIconKey.EXPORT -> {
            drawLine(tint, p(12f, 15f), p(12f, 4.5f), strokeWidth = sw, cap = StrokeCap.Round)
            val arr = Path().apply { moveTo(8f * sx, 8.5f * sy); lineTo(12f * sx, 4.5f * sy); lineTo(16f * sx, 8.5f * sy) }
            drawPath(arr, tint, style = stroke)
            val tray = Path().apply { moveTo(4.5f * sx, 14.5f * sy); lineTo(4.5f * sx, 19.5f * sy); lineTo(19.5f * sx, 19.5f * sy); lineTo(19.5f * sx, 14.5f * sy) }
            drawPath(tray, tint, style = stroke)
        }
        ManbanIconKey.TOC -> {
            drawLine(tint, p(9f, 5f), p(21f, 5f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(9f, 12f), p(21f, 12f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(9f, 19f), p(21f, 19f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(tint, 1.3f * sx, p(4f, 5f))
            drawCircle(tint, 1.3f * sx, p(4f, 12f))
            drawCircle(tint, 1.3f * sx, p(4f, 19f))
        }
        ManbanIconKey.SWITCH_SOURCE -> {
            val top = Path().apply { moveTo(3f * sx, 8f * sy); lineTo(20f * sx, 8f * sy); lineTo(16f * sx, 4f * sy) }
            val bot = Path().apply { moveTo(21f * sx, 16f * sy); lineTo(4f * sx, 16f * sy); lineTo(8f * sx, 20f * sy) }
            drawPath(top, tint, style = stroke)
            drawPath(bot, tint, style = stroke)
        }
        ManbanIconKey.DIAL_RULER -> {
            drawLine(tint, p(3f, 18f), p(3f, 10f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(7.5f, 18f), p(7.5f, 13f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(12f, 18f), p(12f, 5f), strokeWidth = 2.3f * sx, cap = StrokeCap.Round)
            drawLine(tint, p(16.5f, 18f), p(16.5f, 13f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(21f, 18f), p(21f, 10f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        ManbanIconKey.BOOK -> {
            val leftPage = Path().apply {
                moveTo(12f * sx, 6.2f * sy)
                quadraticTo(8.5f * sx, 4.8f * sy, 4.2f * sx, 5.8f * sy)
                lineTo(4.2f * sx, 17.8f * sy)
                quadraticTo(8.5f * sx, 16.8f * sy, 12f * sx, 18.6f * sy)
                close()
            }
            val rightPage = Path().apply {
                moveTo(12f * sx, 6.2f * sy)
                quadraticTo(15.5f * sx, 4.8f * sy, 19.8f * sx, 5.8f * sy)
                lineTo(19.8f * sx, 17.8f * sy)
                quadraticTo(15.5f * sx, 16.8f * sy, 12f * sx, 18.6f * sy)
                close()
            }
            if (filledHint) {
                drawPath(leftPage, softFill)
                drawPath(rightPage, softFill)
            }
            drawPath(leftPage, tint, style = stroke)
            drawPath(rightPage, tint, style = stroke)
        }
        ManbanIconKey.REFRESH -> {
            drawArc(tint, -40f, 290f, false, p(4.5f, 4.5f), Size(15f * sx, 15f * sy), style = stroke)
            val arr = Path().apply { moveTo(17.5f * sx, 4.5f * sy); lineTo(20f * sx, 8.2f * sy); lineTo(15.5f * sx, 8.6f * sy) }
            drawPath(arr, tint, style = stroke)
        }
        ManbanIconKey.SHUFFLE -> {
            val topHead = Path().apply { moveTo(16f * sx, 4f * sy); lineTo(20f * sx, 4f * sy); lineTo(20f * sx, 8f * sy) }
            val botHead = Path().apply { moveTo(20f * sx, 16f * sy); lineTo(20f * sx, 20f * sy); lineTo(16f * sx, 20f * sy) }
            drawPath(topHead, tint, style = stroke)
            drawPath(botHead, tint, style = stroke)
            drawLine(tint, p(4f, 20f), p(20f, 4f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(4f, 4f), p(9.5f, 9.5f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(tint, p(14.5f, 14.5f), p(20f, 20f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        else -> {
            drawCircle(tint, 7f * sx, p(12f, 12f), style = stroke)
        }
    }
}

/* ============================================================================
   5. EMBLEM (WOODFISH — EXACT SVG PATHS FROM proto.js:195)
   ============================================================================ */

@Composable
fun WoodfishEmblem(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 64f
        val sy = this.size.height / 64f
        drawRoundRect(BrandColors.WoodfishBg, Offset.Zero, this.size, CornerRadius(15f * sx))
        val body = Path().apply {
            moveTo(13f * sx, 33f * sy)
            quadraticTo(15f * sx, 18f * sy, 31f * sx, 20f * sy)
            quadraticTo(47f * sx, 22f * sy, 52f * sx, 36f * sy)
            quadraticTo(54f * sx, 51f * sy, 34f * sx, 52f * sy)
            quadraticTo(14f * sx, 53f * sy, 13f * sx, 33f * sy)
            close()
        }
        drawPath(body, BrandColors.WoodfishBody)
        val groove = Path().apply {
            moveTo(14f * sx, 39f * sy)
            quadraticTo(29f * sx, 34f * sy, 44f * sx, 39f * sy)
        }
        drawPath(groove, BrandColors.WoodfishGroove, style = Stroke(5f * sx, cap = StrokeCap.Round))
        drawLine(BrandColors.WoodfishMallet, Offset(26f * sx, 12f * sy), Offset(54f * sx, 22f * sy), strokeWidth = 4f * sx, cap = StrokeCap.Round)
        drawCircle(BrandColors.WoodfishMallet, 6f * sx, Offset(24f * sx, 11f * sy))
    }
}
