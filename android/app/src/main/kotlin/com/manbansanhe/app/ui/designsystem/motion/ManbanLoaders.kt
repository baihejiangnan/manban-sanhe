package com.manbansanhe.app.ui.designsystem.motion

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

val ConcreteReaderStyles: List<ReaderLoadStyle> = listOf(
    ReaderLoadStyle.LEVEL_BARS,
    ReaderLoadStyle.TREFOIL,
    ReaderLoadStyle.BOOK,
    ReaderLoadStyle.ORBIT,
    ReaderLoadStyle.PANELS,
    ReaderLoadStyle.DROPS,
)

fun ReaderLoadStyle.labelZh(): String = when (this) {
    ReaderLoadStyle.LEVEL_BARS -> "电平律动"
    ReaderLoadStyle.TREFOIL -> "漫瓣三叶旋"
    ReaderLoadStyle.BOOK -> "精装翻页册"
    ReaderLoadStyle.ORBIT -> "三源引力环"
    ReaderLoadStyle.PANELS -> "漫画分镜波"
    ReaderLoadStyle.DROPS -> "液态融合水滴"
    ReaderLoadStyle.RANDOM -> "随机切换"
}

@Composable
private fun isReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (_: Throwable) {
            1f
        }
        scale == 0f
    }
}

@Composable
private fun rememberLoopPhase(active: Boolean, durationMs: Int): Float {
    val reduced = isReducedMotion()
    if (!active || reduced) return 0.25f
    val transition = rememberInfiniteTransition(label = "manbanLoaderPhase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    return phase
}

/**
 * Scene-aware native Canvas loader obeying HANDOFF.md & ARCHITECTURE_CONTRACT §3.4:
 * - SPLASH -> TREFOIL
 * - SEARCH -> DROPS
 * - DETAIL / LIST / REFRESH -> LEVEL_BARS (tri-tone 5 bars, MIT UI Moments inspiration)
 * - READER -> chosen concrete style, or stable random pick per loadId
 */
@Composable
fun ManbanLoader(
    scene: LoadScene,
    modifier: Modifier = Modifier,
    readerStyle: ReaderLoadStyle = ReaderLoadStyle.LEVEL_BARS,
    loadId: Long = 0L,
    active: Boolean = true,
    size: Dp = 44.dp,
    label: String? = null,
    onDarkCanvas: Boolean = false,
) {
    val resolvedStyle = remember(scene, readerStyle, loadId) {
        when (scene) {
            LoadScene.SPLASH -> ReaderLoadStyle.TREFOIL
            LoadScene.SEARCH -> ReaderLoadStyle.DROPS
            LoadScene.DETAIL, LoadScene.LIST, LoadScene.REFRESH -> ReaderLoadStyle.LEVEL_BARS
            LoadScene.READER -> if (readerStyle == ReaderLoadStyle.RANDOM) {
                val idx = Math.floorMod(loadId * 31L + 7L, ConcreteReaderStyles.size.toLong()).toInt()
                ConcreteReaderStyles[idx]
            } else {
                readerStyle
            }
        }
    }
    val triToneBars = scene != LoadScene.READER
    val colors = LocalManbanColors.current
    val textColor = if (onDarkCanvas) Color(0xFFD1D5DB) else colors.textSecondary
    val desc = label ?: "正在加载"

    Column(
        modifier = modifier.semantics { contentDescription = desc },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (resolvedStyle) {
            ReaderLoadStyle.LEVEL_BARS -> LevelBarsCanvas(
                size = size,
                active = active,
                triTone = triToneBars,
                onDarkCanvas = onDarkCanvas,
            )
            ReaderLoadStyle.TREFOIL -> TrefoilSpinCanvas(size = size, active = active)
            ReaderLoadStyle.BOOK -> HardcoverBookCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
            ReaderLoadStyle.ORBIT -> TriSourceOrbitCanvas(size = size, active = active)
            ReaderLoadStyle.PANELS -> MangaPanelsWaveCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
            ReaderLoadStyle.DROPS -> LiquidDropsCanvas(size = size, active = active)
            ReaderLoadStyle.RANDOM -> LevelBarsCanvas(size = size, active = active, triTone = triToneBars, onDarkCanvas = onDarkCanvas)
        }
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/**
 * 1. Level Bars (5-bar audio-level wave inspired by UI Moments Level Bars, MIT License).
 * Tri-tone (JM / Pica / EH) for Detail, List, and Pull-to-Refresh; pure #FAFAFA for Reader.
 */
@Composable
fun LevelBarsCanvas(
    size: Dp,
    active: Boolean,
    triTone: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1150)
    val palette = if (triTone) {
        listOf(
            BrandColors.Jm,
            Color(0xFFF25C54),
            BrandColors.Pica,
            Color(0xFF7B8CDE),
            BrandColors.Eh,
        )
    } else {
        val c = if (onDarkCanvas) Color(0xFFFAFAFA) else LocalManbanColors.current.textPrimary
        List(5) { c }
    }
    val delays = floatArrayOf(0f, 0.14f, 0.28f, 0.42f, 0.56f)

    Canvas(modifier = modifier.size(width = size * 1.15f, height = size * 0.85f)) {
        val count = 5
        val gap = this.size.width * 0.08f
        val barWidth = (this.size.width - gap * (count - 1)) / count
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until count) {
            val local = ((phase - delays[i] + 1f) % 1f)
            val wave = (sin(local * 2.0 * PI).toFloat() + 1f) * 0.5f
            val ratio = 0.26f + 0.74f * wave
            val h = this.size.height * ratio
            val x = i * (barWidth + gap)
            val y = (this.size.height - h) / 2f
            drawRoundRect(
                color = palette[i],
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = radius,
            )
        }
    }
}

/** 2. 漫瓣三叶旋 (Three-petal rotating brand mark). */
@Composable
fun TrefoilSpinCanvas(
    size: Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1500)
    val rotationDeg = phase * 360f
    val pulse = 0.90f + 0.10f * sin(phase * 2.0 * PI).toFloat()

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.34f * pulse
        val colors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh)
        rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
            colors.forEachIndexed { idx, color ->
                rotate(degrees = idx * 120f, pivot = Offset(cx, cy)) {
                    val path = Path().apply {
                        moveTo(cx, cy)
                        cubicTo(
                            cx - r * 0.65f, cy - r * 0.45f,
                            cx - r * 0.35f, cy - r * 1.38f,
                            cx, cy - r * 1.30f,
                        )
                        cubicTo(
                            cx + r * 0.35f, cy - r * 1.38f,
                            cx + r * 0.65f, cy - r * 0.45f,
                            cx, cy,
                        )
                        close()
                    }
                    drawPath(path = path, color = color)
                }
            }
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = this.size.minDimension * 0.08f,
            center = Offset(cx, cy),
        )
    }
}

/** 3. 精装翻页册 (Hardcover book with flipping pages). */
@Composable
fun HardcoverBookCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1350)
    val spineColor = if (onDarkCanvas) Color(0xFFF8FAFC) else LocalManbanColors.current.textPrimary
    val pageBg = if (onDarkCanvas) Color(0xFF1F2937) else Color.White

    Canvas(modifier = modifier.size(width = size * 1.25f, height = size * 0.9f)) {
        val w = this.size.width
        val h = this.size.height
        val padX = w * 0.08f
        val padY = h * 0.14f
        val midX = w / 2f
        val bookH = h - padY * 2f
        val halfW = (w - padX * 2f) / 2f
        val stroke = Stroke(width = w * 0.045f, cap = StrokeCap.Round)

        // Left & right hardcover base
        drawRoundRect(
            color = pageBg,
            topLeft = Offset(padX, padY),
            size = Size(halfW, bookH),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
            color = pageBg,
            topLeft = Offset(midX, padY),
            size = Size(halfW, bookH),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
            color = spineColor.copy(alpha = 0.85f),
            topLeft = Offset(padX, padY),
            size = Size(halfW * 2f, bookH),
            cornerRadius = CornerRadius(6f, 6f),
            style = stroke,
        )
        // Center spine
        drawLine(
            color = spineColor,
            start = Offset(midX, padY),
            end = Offset(midX, padY + bookH),
            strokeWidth = w * 0.04f,
        )

        // Flipping colored page
        val flipCos = cos(phase * PI).toFloat() // 1 -> -1
        val pageWidth = halfW * 0.88f * flipCos
        val pageColor = when {
            phase < 0.33f -> BrandColors.Jm
            phase < 0.66f -> BrandColors.Pica
            else -> BrandColors.Eh
        }
        val lift = sin(phase * PI).toFloat() * h * 0.14f
        val flipPath = Path().apply {
            moveTo(midX, padY + 2f)
            lineTo(midX + pageWidth, padY + 2f - lift)
            lineTo(midX + pageWidth, padY + bookH - 2f - lift * 0.5f)
            lineTo(midX, padY + bookH - 2f)
            close()
        }
        drawPath(flipPath, color = pageColor.copy(alpha = 0.85f))
    }
}

/** 4. 三源引力环 (Tri-source orbital gradient ring with 3 orbiting nodes). */
@Composable
fun TriSourceOrbitCanvas(
    size: Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1700)
    val sweep = Brush.sweepGradient(
        colors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh, BrandColors.Jm),
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.40f
        val innerR = this.size.minDimension * 0.25f

        rotate(degrees = phase * 360f, pivot = Offset(cx, cy)) {
            drawCircle(
                brush = sweep,
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = this.size.minDimension * 0.065f, cap = StrokeCap.Round),
            )
            val nodeColors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh)
            nodeColors.forEachIndexed { idx, col ->
                val rad = (idx * 120.0) * PI / 180.0
                val nx = cx + outerR * cos(rad).toFloat()
                val ny = cy + outerR * sin(rad).toFloat()
                drawCircle(color = col, radius = this.size.minDimension * 0.09f, center = Offset(nx, ny))
            }
        }
        rotate(degrees = -phase * 360f * 0.7f, pivot = Offset(cx, cy)) {
            drawArc(
                color = BrandColors.Pica.copy(alpha = 0.45f),
                startAngle = 0f,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = Offset(cx - innerR, cy - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = this.size.minDimension * 0.045f, cap = StrokeCap.Round),
            )
        }
    }
}

/** 5. 漫画分镜波 (3 slanted manga panels pulsing in staggered wave). */
@Composable
fun MangaPanelsWaveCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1200)
    val panelColors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh)
    val frameStroke = if (onDarkCanvas) Color(0xCCFFFFFF) else Color(0xCC0F172A)

    Canvas(modifier = modifier.size(width = size * 1.3f, height = size * 0.85f)) {
        val count = 3
        val gap = this.size.width * 0.07f
        val panelW = (this.size.width - gap * (count + 1)) / count
        val baseH = this.size.height * 0.72f
        val skew = panelW * 0.22f

        for (i in 0 until count) {
            val local = ((phase - i * 0.22f + 1f) % 1f)
            val wave = (sin(local * 2.0 * PI).toFloat() + 1f) * 0.5f
            val lift = (wave - 0.5f) * this.size.height * 0.20f
            val x = gap + i * (panelW + gap)
            val y = (this.size.height - baseH) / 2f - lift
            val path = Path().apply {
                moveTo(x + skew, y)
                lineTo(x + panelW + skew, y)
                lineTo(x + panelW, y + baseH)
                lineTo(x, y + baseH)
                close()
            }
            drawPath(path = path, color = panelColors[i].copy(alpha = 0.45f + 0.55f * wave))
            drawPath(path = path, color = frameStroke, style = Stroke(width = 2.2f))
        }
    }
}

/** 6. 液态融合水滴 (Three tri-source drops oscillating with gooey bridge). */
@Composable
fun LiquidDropsCanvas(
    size: Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1300)

    Canvas(modifier = modifier.size(width = size * 1.4f, height = size * 0.7f)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val travel = this.size.width * 0.28f * sin(phase * 2.0 * PI).toFloat()
        val r = this.size.height * 0.25f

        val leftCenter = Offset(cx - travel, cy)
        val rightCenter = Offset(cx + travel, cy)
        val bridgeAlpha = (1f - (abs(travel) / (this.size.width * 0.30f))).coerceIn(0f, 1f)

        // Metabolic bridge when droplets are near center
        if (bridgeAlpha > 0.05f) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh),
                    startX = minOf(leftCenter.x, rightCenter.x),
                    endX = maxOf(leftCenter.x, rightCenter.x) + 1f,
                ),
                start = leftCenter,
                end = rightCenter,
                strokeWidth = r * 1.35f * bridgeAlpha,
                cap = StrokeCap.Round,
            )
        }
        withTransform({ scale(scaleX = 1f, scaleY = 1f, pivot = Offset(cx, cy)) }) {
            drawCircle(color = BrandColors.Jm, radius = r * 0.88f, center = leftCenter)
            drawCircle(color = BrandColors.Eh, radius = r * 0.88f, center = rightCenter)
            drawCircle(
                color = BrandColors.Pica,
                radius = r * (0.95f + 0.18f * bridgeAlpha),
                center = Offset(cx, cy),
            )
        }
    }
}

@Composable
fun RandomSwitchPreviewIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    Canvas(modifier = modifier.size(width = size * 1.25f, height = size)) {
        val sx = this.size.width / 56f
        val sy = this.size.height / 44f
        drawRoundRect(
            color = BrandColors.Jm.copy(alpha = 0.22f),
            topLeft = Offset(4f * sx, 6f * sy),
            size = Size(22f * sx, 17f * sy),
            cornerRadius = CornerRadius(3.5f * sx),
        )
        drawRoundRect(
            color = BrandColors.Jm,
            topLeft = Offset(4f * sx, 6f * sy),
            size = Size(22f * sx, 17f * sy),
            cornerRadius = CornerRadius(3.5f * sx),
            style = Stroke(1.8f * sx),
        )
        drawLine(BrandColors.Jm, Offset(15f * sx, 8f * sy), Offset(15f * sx, 21f * sy), strokeWidth = 1.5f * sx)
        drawRoundRect(BrandColors.Jm, Offset(29f * sx, 25f * sy), Size(3f * sx, 10f * sy), CornerRadius(1.5f * sx))
        drawRoundRect(BrandColors.Pica, Offset(34.5f * sx, 20f * sy), Size(3f * sx, 18f * sy), CornerRadius(1.5f * sx))
        drawRoundRect(tint.copy(alpha = 0.72f), Offset(40f * sx, 23f * sy), Size(3f * sx, 13f * sy), CornerRadius(1.5f * sx))
        drawRoundRect(BrandColors.Eh, Offset(45.5f * sx, 21f * sy), Size(3f * sx, 16f * sy), CornerRadius(1.5f * sx))
        val topArc = Path().apply {
            moveTo(31f * sx, 11f * sy)
            quadraticTo(38f * sx, 11f * sy, 42f * sx, 17f * sy)
        }
        val botArc = Path().apply {
            moveTo(25f * sx, 33f * sy)
            quadraticTo(18f * sx, 33f * sy, 14f * sx, 27f * sy)
        }
        drawPath(topArc, tint, style = Stroke(1.8f * sx, cap = StrokeCap.Round))
        drawPath(botArc, tint, style = Stroke(1.8f * sx, cap = StrokeCap.Round))
    }
}
