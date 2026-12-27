package com.manbansanhe.app.ui.designsystem.motion

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 5+1 定稿加载动效列表（去除电平律动与三源引力环，保留 5 款 + 随机）：
 * 1. 漫瓣三叶旋 (TREFOIL)
 * 2. 精装翻页册 (BOOK)
 * 3. 漫画分镜波 (PANELS)
 * 4. 液态融合水滴 (DROPS)
 * 5. 丝带书签波 (复用 LEVEL_BARS 槽位以保持后端契约与备份 v5 零破坏兼容)
 */
val ConcreteReaderStyles: List<ReaderLoadStyle> = listOf(
    ReaderLoadStyle.TREFOIL,
    ReaderLoadStyle.BOOK,
    ReaderLoadStyle.PANELS,
    ReaderLoadStyle.DROPS,
    ReaderLoadStyle.LEVEL_BARS,
)

val ReaderPickStyles: List<ReaderLoadStyle> = listOf(
    ReaderLoadStyle.BOOK,
    ReaderLoadStyle.PANELS,
)

fun ReaderLoadStyle.labelZh(): String = when (this) {
    ReaderLoadStyle.LEVEL_BARS -> "丝带书签波"
    ReaderLoadStyle.TREFOIL -> "扇形三叶旋"
    ReaderLoadStyle.BOOK -> "精装翻页册"
    ReaderLoadStyle.ORBIT -> "扇形三叶旋"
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
            LoadScene.READER -> when (readerStyle) {
                ReaderLoadStyle.RANDOM -> {
                    val idx = Math.floorMod(loadId * 31L + 7L, ReaderPickStyles.size.toLong()).toInt()
                    ReaderPickStyles[idx]
                }
                ReaderLoadStyle.BOOK, ReaderLoadStyle.PANELS -> readerStyle
                else -> ReaderLoadStyle.BOOK
            }
        }
    }
    val colors = LocalManbanColors.current
    val textColor = if (onDarkCanvas) Color(0xFFD1D5DB) else colors.textSecondary
    val desc = label ?: "正在加载"

    Column(
        modifier = modifier.semantics { contentDescription = desc },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            scene == LoadScene.SPLASH -> SplashFanSpinCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
            resolvedStyle == ReaderLoadStyle.LEVEL_BARS -> BookmarkWaveCanvas(
                size = size,
                active = active,
                onDarkCanvas = onDarkCanvas,
            )
            resolvedStyle == ReaderLoadStyle.TREFOIL || resolvedStyle == ReaderLoadStyle.ORBIT ->
                SplashFanSpinCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
            resolvedStyle == ReaderLoadStyle.BOOK -> HardcoverBookCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
            resolvedStyle == ReaderLoadStyle.PANELS -> MangaPanelsWaveCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
            resolvedStyle == ReaderLoadStyle.DROPS -> LiquidDropsCanvas(size = size, active = active)
            else -> HardcoverBookCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas)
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
 * 1. 丝带书签波 (Bookmark Wave) —— 三条圆角燕尾书签丝带错峰律动，轻载/列表/详情默认指示器。
 */
@Composable
fun BookmarkWaveCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1100)
    val rad = phase * (2.0 * PI).toFloat()
    val cols = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh)

    Canvas(modifier = modifier.size(width = size * 0.92f, height = size * 0.86f)) {
        val w = this.size.width
        val h = this.size.height
        val gap = 4.dp.toPx()
        val ribbonW = (w - gap * 2f) / 3f
        val strokeColor = if (onDarkCanvas) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f)

        cols.forEachIndexed { idx, col ->
            val wave = (sin(rad - idx * 1.05f) + 1f) / 2f
            val rH = h * (0.46f + 0.42f * wave)
            val x = idx * (ribbonW + gap)
            val topY = h * 0.08f
            val notch = ribbonW * 0.34f

            val ribbon = Path().apply {
                moveTo(x + ribbonW * 0.25f, topY)
                lineTo(x + ribbonW * 0.75f, topY)
                quadraticTo(x + ribbonW, topY, x + ribbonW, topY + ribbonW * 0.25f)
                lineTo(x + ribbonW, topY + rH)
                lineTo(x + ribbonW / 2f, topY + rH - notch)
                lineTo(x, topY + rH)
                lineTo(x, topY + ribbonW * 0.25f)
                quadraticTo(x, topY, x + ribbonW * 0.25f, topY)
                close()
            }
            drawPath(ribbon, col.copy(alpha = 0.68f + 0.32f * wave))
            drawPath(ribbon, strokeColor, style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

/**
 * 1:1 还原老版本扇形宽花瓣三色品牌 Logo（`ThreePetalLogo`）
 */
@Composable
fun ThreePetalBrandLogo(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
    strokeColor: Color = LocalManbanColors.current.textPrimary,
) {
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 28f
        val sy = this.size.height / 28f
        val left = Path().apply {
            moveTo(14.2f * sx, 22.6f * sy)
            cubicTo(8.4f * sx, 21.6f * sy, 4.2f * sx, 16.8f * sy, 4.8f * sx, 12.2f * sy)
            cubicTo(5.3f * sx, 9.3f * sy, 8.8f * sx, 9.2f * sy, 11.9f * sx, 13.0f * sy)
            cubicTo(13.5f * sx, 15.0f * sy, 14.4f * sx, 18.7f * sy, 14.2f * sx, 22.6f * sy)
            close()
        }
        val mid = Path().apply {
            moveTo(14.2f * sx, 22.0f * sy)
            cubicTo(10.6f * sx, 17.3f * sy, 10.2f * sx, 9.9f * sy, 11.7f * sx, 5.7f * sy)
            cubicTo(12.5f * sx, 3.6f * sy, 15.9f * sx, 3.6f * sy, 16.7f * sx, 5.7f * sy)
            cubicTo(18.2f * sx, 9.9f * sy, 17.8f * sx, 17.3f * sy, 14.2f * sx, 22.0f * sy)
            close()
        }
        val right = Path().apply {
            moveTo(14.2f * sx, 22.6f * sy)
            cubicTo(14.0f * sx, 18.7f * sy, 14.9f * sx, 15.0f * sy, 16.5f * sx, 13.0f * sy)
            cubicTo(19.6f * sx, 9.2f * sy, 23.1f * sx, 9.3f * sy, 23.6f * sx, 12.2f * sy)
            cubicTo(24.2f * sx, 16.8f * sy, 20.0f * sx, 21.6f * sy, 14.2f * sx, 22.6f * sy)
            close()
        }
        val stroke = Stroke(width = 1.45f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(left, jm)
        drawPath(mid, pica.copy(alpha = 0.94f))
        drawPath(right, eh)
        drawPath(left, strokeColor.copy(alpha = 0.28f), style = stroke)
        drawPath(mid, strokeColor.copy(alpha = 0.28f), style = stroke)
        drawPath(right, strokeColor.copy(alpha = 0.28f), style = stroke)
    }
}

/**
 * 扇形三瓣花匀速旋转指示器（与开屏动画完全同源）
 */
@Composable
fun SplashFanSpinCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1500)
    val strokeCol = if (onDarkCanvas) Color.White else LocalManbanColors.current.textPrimary
    ThreePetalBrandLogo(
        size = size,
        strokeColor = strokeCol,
        modifier = modifier.graphicsLayer { rotationZ = phase * 360f },
    )
}

/**
 * 老版扇形三瓣花 Logo 匀速滚动开屏动效（三色柔光反向慢旋 + 弹簧入场 + 轻触跳过）
 */
@Composable
fun ManbanLaunchSplashOverlay(
    visible: Boolean,
    onFinish: () -> Unit,
) {
    if (!visible) return
    val colors = LocalManbanColors.current
    LaunchedEffect(Unit) {
        delay(1150)
        onFinish()
    }
    val trans = rememberInfiniteTransition(label = "splash_logo_spin")
    val angle by trans.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "splash_rot",
    )
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
    }
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .clickable(onClick = onFinish),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = -angle * 0.35f },
                ) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension / 2f
                    listOf(jm to 270.0, pica to 30.0, eh to 150.0).forEach { (col, deg) ->
                        val rRad = deg * PI / 180.0
                        val p = Offset(
                            c.x + (r * 0.22f * cos(rRad)).toFloat(),
                            c.y + (r * 0.22f * sin(rRad)).toFloat(),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(col.copy(alpha = if (colors.isDark) 0.30f else 0.20f), Color.Transparent),
                                center = p,
                                radius = r * 0.78f,
                            ),
                            radius = r * 0.78f,
                            center = p,
                        )
                    }
                }
                // 1:1 老版宽花瓣扇形三瓣花 Logo 匀速旋转
                ThreePetalBrandLogo(
                    size = 72.dp,
                    strokeColor = colors.textPrimary,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = angle
                        val s = 0.55f + 0.45f * enter.value
                        scaleX = s
                        scaleY = s
                        alpha = enter.value.coerceIn(0f, 1f)
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "漫瓣",
                color = colors.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = enter.value.coerceIn(0f, 1f)
                    translationY = (1f - enter.value) * 18f
                },
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "PETALO",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = ((enter.value - 0.15f) / 0.85f).coerceIn(0f, 1f)
                    translationY = (1f - enter.value) * 12f
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = ((enter.value - 0.3f) / 0.7f).coerceIn(0f, 1f)
                },
            ) {
                listOf("JM" to jm, "哔咔" to pica, "E站" to eh).forEach { (name, col) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(col))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(name, color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** 1. Legacy alias kept for internal reference if needed. */
@Composable
fun LevelBarsCanvas(
    size: Dp,
    active: Boolean,
    triTone: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    BookmarkWaveCanvas(size = size, active = active, onDarkCanvas = onDarkCanvas, modifier = modifier)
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

/**
 * 漫瓣定制下拉刷新容器：
 * 彻底替换系统默认 Material 圆圈转圈器，改用液态玻璃悬浮胶囊 + 款六「丝带书签波」动效，
 * 下拉进度实时驱动位移/缩放/透明度，松手后平滑律动刷新。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManbanPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ptrState = rememberPullToRefreshState()
    val colors = LocalManbanColors.current

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = ptrState,
        modifier = modifier,
        indicator = {
            val fraction = ptrState.distanceFraction.coerceIn(0f, 1.4f)
            if (isRefreshing || fraction > 0.04f) {
                val visibleProgress = if (isRefreshing) 1f else fraction.coerceIn(0f, 1f)
                val pillBg = if (colors.isDark) {
                    Brush.verticalGradient(listOf(Color(0xEB222C42), Color(0xDF161D2E)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xF5FFFFFF), Color(0xE8F4F7FB)))
                }
                val pillBorder = if (colors.isDark) Color(0x2EFFFFFF) else Color(0x18000000)
                val statusText = when {
                    isRefreshing -> "正在刷新"
                    fraction >= 1f -> "释放刷新"
                    else -> "下拉刷新"
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            val pullOffsetPx = (visibleProgress * 56.dp.toPx()) - 42.dp.toPx()
                            translationY = if (isRefreshing) 14.dp.toPx() else pullOffsetPx
                            val scale = 0.78f + 0.22f * visibleProgress
                            scaleX = scale
                            scaleY = scale
                            alpha = visibleProgress
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .shadow(
                                elevation = if (colors.isDark) 12.dp else 8.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.12f),
                                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.14f),
                            )
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(0.75.dp, pillBorder, CircleShape)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ManbanLoader(
                            scene = LoadScene.REFRESH,
                            size = 20.dp,
                            active = isRefreshing || fraction >= 0.18f,
                        )
                        Text(
                            text = statusText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        content = content,
    )
}
