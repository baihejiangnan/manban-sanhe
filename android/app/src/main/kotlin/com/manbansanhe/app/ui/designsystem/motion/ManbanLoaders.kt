package com.manbansanhe.app.ui.designsystem.motion

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.data.prefs.MotionPrefsStore
import com.manbansanhe.app.data.prefs.RefreshMotionStyle
import com.manbansanhe.app.data.prefs.SearchMotionStyle
import com.manbansanhe.app.data.prefs.SplashMotionStyle
import com.manbansanhe.app.data.prefs.resolveConcreteSplashStyle
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 阅读器翻页加载动效（冻结契约槽位无损复用）：
 * - PANELS -> M2 极简胶囊心跳
 * - BOOK   -> M3 莫比乌斯流光
 * - RANDOM -> 二选一随机轮换
 */
val ConcreteReaderStyles: List<ReaderLoadStyle> = listOf(
    ReaderLoadStyle.PANELS,
    ReaderLoadStyle.BOOK,
)

val ReaderPickStyles: List<ReaderLoadStyle> = ConcreteReaderStyles

fun normalizeReaderLoadStyle(style: ReaderLoadStyle): ReaderLoadStyle = when (style) {
    ReaderLoadStyle.PANELS, ReaderLoadStyle.BOOK, ReaderLoadStyle.RANDOM -> style
    else -> ReaderLoadStyle.PANELS
}

fun ReaderLoadStyle.labelZh(): String = when (this) {
    ReaderLoadStyle.PANELS -> "极简胶囊心跳"
    ReaderLoadStyle.BOOK -> "莫比乌斯流光"
    ReaderLoadStyle.RANDOM -> "随机切换"
    else -> "极简胶囊心跳"
}

/**
 * 自动跟随「我的 → 调色板」并做深浅底护底的三阶动效配色解析器（纯函数，支持 JVM 单测）：
 * - 开启「三源流光 / 跟随平台色」：取当前釉彩三源色 [JM, Pica, EH]；
 * - 极简墨白（无饱和度黑白灰）：深色画布自动转银白三阶，浅色画布转墨灰三阶；
 * - 其余单色主题（靛蓝/松石/琥珀/紫藤等）：从主强调色派生 [高亮提白 / 主色 / 深调] 三阶。
 */
fun resolveLoaderTriColors(
    accent: Color,
    followPlatformAccent: Boolean,
    jm: Color,
    pica: Color,
    eh: Color,
    onDarkCanvas: Boolean,
): List<Color> {
    if (followPlatformAccent) {
        return listOf(jm, pica, eh)
    }
    val maxCh = max(accent.red, max(accent.green, accent.blue))
    val minCh = min(accent.red, min(accent.green, accent.blue))
    val isNeutralMonochrome = (maxCh - minCh) < 0.08f
    if (isNeutralMonochrome) {
        return if (onDarkCanvas) {
            listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF64748B))
        } else {
            listOf(Color(0xFF18181B), Color(0xFF52525B), Color(0xFF94A3B8))
        }
    }
    val lightTint = lerp(accent, Color.White, if (onDarkCanvas) 0.44f else 0.36f)
    val deepShade = lerp(accent, if (onDarkCanvas) Color(0xFF1E293B) else Color(0xFF0F172A), 0.28f)
    return listOf(lightTint, accent, deepShade)
}

@Composable
fun rememberLoaderTriColors(onDarkCanvas: Boolean): List<Color> {
    val colors = LocalManbanColors.current
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh
    return remember(colors.accent, brandPrefs.followPlatformAccent, jm, pica, eh, onDarkCanvas) {
        resolveLoaderTriColors(
            accent = colors.accent,
            followPlatformAccent = brandPrefs.followPlatformAccent,
            jm = jm,
            pica = pica,
            eh = eh,
            onDarkCanvas = onDarkCanvas,
        )
    }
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

private fun easeInOutQuad(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f).pow(2) / 2f
}

private fun easeInOutCubic(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
}

private fun easeOutCubic(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return 1f - (1f - t).pow(3)
}

private fun easeOutQuart(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return 1f - (1f - t).pow(4)
}

private fun easeOutQuint(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return 1f - (1f - t).pow(5)
}

private fun springEase(x: Float, damping: Float = 0.62f): Float {
    val t = x.coerceIn(0f, 1f)
    if (t <= 0f || t >= 1f) return t
    val omega = 9.5f
    val decay = exp((-damping * omega * t).toDouble()).toFloat()
    val w = omega * sqrt((1f - damping * damping).toDouble()).toFloat()
    return 1f - decay * (cos((w * t).toDouble()).toFloat() + (damping * omega / w) * sin((w * t).toDouble()).toFloat())
}

/**
 * 四场景统一原生 Canvas 加载器：
 * - SPLASH -> 基于 72dp 品牌三瓣标的 5 款开屏动效（+ 随机轮换），统一锁死跟随三源釉彩色组
 * - LIST / DETAIL / REFRESH -> 三叶玫瑰形变 (N5) / 星尘追逐点阵 (M4)
 * - SEARCH -> 棱镜呼吸光环 (N1) / 液态呼吸光弧 (M1)
 * - READER -> 极简胶囊心跳 (M2 / PANELS) / 莫比乌斯流光 (M3 / BOOK) / 随机切换
 */
@Composable
fun ManbanLoader(
    scene: LoadScene,
    modifier: Modifier = Modifier,
    readerStyle: ReaderLoadStyle = ReaderLoadStyle.PANELS,
    loadId: Long = 0L,
    active: Boolean = true,
    size: Dp = 44.dp,
    label: String? = null,
    onDarkCanvas: Boolean = false,
) {
    val motionPrefs by MotionPrefsStore.prefs.collectAsState()
    val colors = LocalManbanColors.current
    val effectiveDark = onDarkCanvas || colors.isDark
    val textColor = if (onDarkCanvas) Color(0xFFD1D5DB) else colors.textSecondary
    val desc = label ?: "正在加载"

    val resolvedReader = remember(readerStyle, loadId) {
        when (normalizeReaderLoadStyle(readerStyle)) {
            ReaderLoadStyle.RANDOM -> {
                val idx = Math.floorMod(loadId * 31L + 7L, ReaderPickStyles.size.toLong()).toInt()
                ReaderPickStyles[idx]
            }
            ReaderLoadStyle.BOOK -> ReaderLoadStyle.BOOK
            else -> ReaderLoadStyle.PANELS
        }
    }

    Column(
        modifier = modifier.semantics { contentDescription = desc },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (scene) {
            LoadScene.SPLASH -> ThreePetalSplashPreviewCanvas(
                style = resolveConcreteSplashStyle(motionPrefs.splashStyle, loadId),
                logoSize = size,
                active = active,
                onDarkCanvas = effectiveDark,
            )
            LoadScene.LIST, LoadScene.DETAIL, LoadScene.REFRESH -> when (motionPrefs.refreshStyle) {
                RefreshMotionStyle.ROSE_MORPH ->
                    TrefoilRoseMorphCanvas(size = size, active = active, onDarkCanvas = effectiveDark)
                RefreshMotionStyle.ORBIT_DOTS ->
                    OrbitDotsCanvas(size = size, active = active, onDarkCanvas = effectiveDark)
            }
            LoadScene.SEARCH -> when (motionPrefs.searchStyle) {
                SearchMotionStyle.AURA_RING ->
                    HarmonicAuraRingCanvas(size = size, active = active, onDarkCanvas = effectiveDark)
                SearchMotionStyle.LIQUID_ARC ->
                    LiquidArcRingCanvas(size = size, active = active, onDarkCanvas = effectiveDark)
            }
            LoadScene.READER -> when (resolvedReader) {
                ReaderLoadStyle.BOOK ->
                    InfinityRibbonCanvas(size = size, active = active, onDarkCanvas = effectiveDark)
                else ->
                    CapsulePulseCanvas(size = size, active = active, onDarkCanvas = effectiveDark)
            }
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

/* ============================================================================
   1. 品牌开屏 5 款紧凑三瓣动效（+ 随机轮换），全部 1:1 沿用 72dp 原版三瓣标与三源釉彩色组
   ============================================================================ */

private fun buildThreePetalPath(index: Int, sx: Float, sy: Float): Path = Path().apply {
    when (index) {
        0 -> { // 左瓣 (JM)
            moveTo(14.2f * sx, 22.6f * sy)
            cubicTo(8.4f * sx, 21.6f * sy, 4.2f * sx, 16.8f * sy, 4.8f * sx, 12.2f * sy)
            cubicTo(5.3f * sx, 9.3f * sy, 8.8f * sx, 9.2f * sy, 11.9f * sx, 13.0f * sy)
            cubicTo(13.5f * sx, 15.0f * sy, 14.4f * sx, 18.7f * sy, 14.2f * sx, 22.6f * sy)
            close()
        }
        1 -> { // 中瓣 (哔咔)
            moveTo(14.2f * sx, 22.0f * sy)
            cubicTo(10.6f * sx, 17.3f * sy, 10.2f * sx, 9.9f * sy, 11.7f * sx, 5.7f * sy)
            cubicTo(12.5f * sx, 3.6f * sy, 15.9f * sx, 3.6f * sy, 16.7f * sx, 5.7f * sy)
            cubicTo(18.2f * sx, 9.9f * sy, 17.8f * sx, 17.3f * sy, 14.2f * sx, 22.0f * sy)
            close()
        }
        else -> { // 右瓣 (E站)
            moveTo(14.2f * sx, 22.6f * sy)
            cubicTo(14.0f * sx, 18.7f * sy, 14.9f * sx, 15.0f * sy, 16.5f * sx, 13.0f * sy)
            cubicTo(19.6f * sx, 9.2f * sy, 23.1f * sx, 9.3f * sy, 23.6f * sx, 12.2f * sy)
            cubicTo(24.2f * sx, 16.8f * sy, 20.0f * sx, 21.6f * sy, 14.2f * sx, 22.6f * sy)
            close()
        }
    }
}

private fun DrawScope.drawSingleBrandPetal(
    index: Int,
    logoPx: Float,
    color: Color,
    strokeColor: Color,
    fillAlpha: Float = 1f,
    strokeAlpha: Float = 0.28f,
) {
    val sx = logoPx / 28f
    val path = buildThreePetalPath(index, sx, sx)
    val baseFillAlpha = if (index == 1) 0.94f else 1f
    if (fillAlpha > 0.005f) {
        drawPath(path = path, color = color.copy(alpha = (baseFillAlpha * fillAlpha).coerceIn(0f, 1f)))
    }
    if (strokeAlpha > 0.005f) {
        drawPath(
            path = path,
            color = strokeColor.copy(alpha = strokeAlpha.coerceIn(0f, 1f)),
            style = Stroke(width = 1.45f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun DrawScope.drawThreeColorSplashAura(
    cx: Float,
    cy: Float,
    auraPx: Float,
    tri: List<Color>,
    onDarkCanvas: Boolean,
    rotDeg: Float,
    alphaMul: Float,
) {
    if (alphaMul <= 0.005f) return
    val r = auraPx / 2f
    val baseAlpha = (if (onDarkCanvas) 0.30f else 0.20f) * alphaMul.coerceIn(0f, 1f)
    rotate(degrees = rotDeg, pivot = Offset(cx, cy)) {
        val degs = doubleArrayOf(270.0, 30.0, 150.0)
        for (i in 0 until 3) {
            val rad = degs[i] * PI / 180.0
            val p = Offset(
                cx + (r * 0.22f * cos(rad)).toFloat(),
                cy + (r * 0.22f * sin(rad)).toFloat(),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tri[i].copy(alpha = baseAlpha), Color.Transparent),
                    center = p,
                    radius = r * 0.78f,
                ),
                radius = r * 0.78f,
                center = p,
            )
        }
    }
}

/**
 * 1:1 保留原版扇形宽花瓣三色品牌 Logo（`ThreePetalLogo`）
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
        val logoPx = this.size.minDimension
        drawSingleBrandPetal(0, logoPx, jm, strokeColor, 1f, 0.28f)
        drawSingleBrandPetal(1, logoPx, pica, strokeColor, 1f, 0.28f)
        drawSingleBrandPetal(2, logoPx, eh, strokeColor, 1f, 0.28f)
    }
}

/**
 * 原版扇形三瓣花匀速旋转指示器（保持经典原味）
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
 * 5 款紧凑三瓣开屏核心画布（严格锁定三源釉彩色组 BrandColors.Jm / Pica / Eh）：
 * - FAN_SPIN         -> 原版·扇形三叶旋
 * - PETAL_BLOOM      -> R1·三瓣轻绽
 * - ORBITAL_CONVERGE -> R2·旋汇成瓣
 * - GLAZE_SKETCH     -> R3·浮光勾瓣
 * - SPIN_SETTLE      -> R4·轻旋定瓣
 */
@Composable
fun ThreePetalSplashCanvas(
    concreteStyle: SplashMotionStyle,
    logoSize: Dp,
    elapsedSec: Float,
    onDarkCanvas: Boolean,
    showAura: Boolean = true,
    masterAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh
    val tri = remember(jm, pica, eh) { listOf(jm, pica, eh) }
    val strokeHex = if (onDarkCanvas) Color(0xFFF4F4F6) else Color(0xFF18181B)
    val canvasSize = if (showAura) logoSize * 1.84f else logoSize * 1.55f

    Canvas(modifier = modifier.size(canvasSize)) {
        val alphaAll = masterAlpha.coerceIn(0f, 1f)
        if (alphaAll <= 0.005f) return@Canvas
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val logoPx = logoSize.toPx()
        val auraPx = logoPx * 1.83f
        val sx = logoPx / 28f
        val stemX = 14.2f * sx
        val stemY = 22.4f * sx
        val sec = elapsedSec.coerceAtLeast(0f)

        when (concreteStyle) {
            SplashMotionStyle.FAN_SPIN, SplashMotionStyle.RANDOM -> {
                val enter = springEase(sec / 0.85f, 0.62f)
                val rotDeg = (sec / 1.5f) * 360f
                if (showAura) {
                    drawThreeColorSplashAura(cx, cy, auraPx, tri, onDarkCanvas, -rotDeg * 0.35f, alphaAll)
                }
                val s = 0.55f + 0.45f * enter
                val a = (enter.coerceIn(0f, 1f)) * alphaAll
                withTransform({
                    translate(cx, cy)
                    rotate(degrees = rotDeg, pivot = Offset.Zero)
                    scale(scaleX = s, scaleY = s, pivot = Offset.Zero)
                    translate(-logoPx / 2f, -logoPx / 2f)
                }) {
                    for (i in 0 until 3) {
                        drawSingleBrandPetal(i, logoPx, tri[i], strokeHex, a, 0.28f * a)
                    }
                }
            }

            SplashMotionStyle.PETAL_BLOOM -> {
                val midP = springEase(sec / 0.68f, 0.66f)
                val sideP = springEase((sec - 0.14f) / 0.78f, 0.60f)
                val breathe = if (sec > 0.95f) sin(((sec - 0.95f) * 2.4f).toDouble()).toFloat() * 0.025f else 0f
                val auraA = easeOutCubic(sec / 0.75f) * alphaAll
                if (showAura) {
                    drawThreeColorSplashAura(cx, cy, auraPx * (0.78f + 0.22f * easeOutCubic(sec / 0.75f)), tri, onDarkCanvas, -sec * 12.6f, auraA)
                }
                val liftY = (1f - easeOutCubic(sec / 0.55f)) * (logoPx * 0.095f)
                val wholeScale = 0.62f + 0.38f * easeOutCubic(sec / 0.50f) + breathe * 0.5f

                withTransform({
                    translate(cx - logoPx / 2f, cy - logoPx / 2f + liftY)
                    scale(scaleX = wholeScale, scaleY = wholeScale, pivot = Offset(stemX, stemY))
                }) {
                    val sideAlpha = ((sec - 0.12f) / 0.30f).coerceIn(0f, 1f) * alphaAll
                    if (sideAlpha > 0.01f) {
                        val scSide = 0.72f + 0.28f * sideP.coerceIn(0f, 1f)
                        val leftDeg = 34f * (1f - sideP) - breathe * 42f
                        withTransform({
                            rotate(degrees = leftDeg, pivot = Offset(stemX, stemY))
                            scale(scaleX = scSide, scaleY = scSide, pivot = Offset(stemX, stemY))
                        }) {
                            drawSingleBrandPetal(0, logoPx, tri[0], strokeHex, sideAlpha, 0.28f * sideAlpha)
                        }
                        val rightDeg = -34f * (1f - sideP) + breathe * 42f
                        withTransform({
                            rotate(degrees = rightDeg, pivot = Offset(stemX, stemY))
                            scale(scaleX = scSide, scaleY = scSide, pivot = Offset(stemX, stemY))
                        }) {
                            drawSingleBrandPetal(2, logoPx, tri[2], strokeHex, sideAlpha, 0.28f * sideAlpha)
                        }
                    }

                    val midAlpha = (sec / 0.26f).coerceIn(0f, 1f) * alphaAll
                    val scMid = 0.45f + 0.55f * midP
                    withTransform({
                        scale(scaleX = scMid, scaleY = scMid, pivot = Offset(stemX, stemY))
                    }) {
                        drawSingleBrandPetal(1, logoPx, tri[1], strokeHex, midAlpha, 0.28f * midAlpha)
                    }

                    // Settled diagonal glass sheen sweep across the 3 petals
                    if (sec in 0.62f..1.35f) {
                        val sp = (sec - 0.62f) / 0.73f
                        val unionPath = Path().apply {
                            addPath(buildThreePetalPath(0, sx, sx))
                            addPath(buildThreePetalPath(1, sx, sx))
                            addPath(buildThreePetalPath(2, sx, sx))
                        }
                        val gx = (-0.4f + sp * 1.8f) * logoPx
                        val band = logoPx * 0.20f
                        clipPath(unionPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = (if (onDarkCanvas) 0.36f else 0.58f) * alphaAll),
                                        Color.Transparent,
                                    ),
                                    start = Offset(gx - band, 0f),
                                    end = Offset(gx + band, logoPx),
                                ),
                                topLeft = Offset.Zero,
                                size = Size(logoPx, logoPx),
                            )
                        }
                    }
                }
            }

            SplashMotionStyle.ORBITAL_CONVERGE -> {
                val settle = springEase((sec - 0.56f) / 0.55f, 0.62f)
                val auraProgress = easeOutCubic((sec - 0.25f) / 0.65f)
                if (showAura) {
                    drawThreeColorSplashAura(cx, cy, auraPx * (0.72f + 0.28f * auraProgress), tri, onDarkCanvas, -sec * 15f, auraProgress * alphaAll)
                }

                // Expanding micro-ripple right when the 3 petals unite
                if (sec in 0.56f..1.38f) {
                    val rp = easeOutCubic((sec - 0.56f) / 0.82f)
                    val ripR = logoPx * (0.28f + 0.52f * rp)
                    drawCircle(
                        color = tri[1].copy(alpha = (1f - rp) * (if (onDarkCanvas) 0.42f else 0.32f) * alphaAll),
                        radius = ripR,
                        center = Offset(cx, cy),
                        style = Stroke(width = (1.6f - 1.0f * rp).dp.toPx()),
                    )
                }

                val indices = intArrayOf(0, 2, 1)
                val radii = floatArrayOf(logoPx * 0.48f, logoPx * 0.48f, logoPx * 0.44f)
                val startAngs = doubleArrayOf(PI * 0.88, PI * 0.12, -PI * 0.50)
                val spinDegs = floatArrayOf(-52f, 52f, -26f)
                val delays = floatArrayOf(0.00f, 0.04f, 0.02f)

                for (k in 0 until 3) {
                    val idx = indices[k]
                    val p = easeOutQuart((sec - delays[k]) / 0.74f)
                    val rem = 1f - p
                    val alpha = ((sec - delays[k]) / 0.22f).coerceIn(0f, 1f) * alphaAll
                    if (alpha <= 0.01f) continue

                    val ang = startAngs[k] + rem * 0.75
                    val ox = (cos(ang) * radii[k] * rem).toFloat()
                    val oy = (sin(ang) * radii[k] * rem).toFloat()
                    val rot = spinDegs[k] * rem
                    val sc = (0.68f + 0.32f * p) * (if (sec > 0.56f) 1f + (settle - 1f) * 0.08f else 1f)

                    // Soft translucent trailing ghost echo
                    if (rem > 0.05f) {
                        val remEcho = min(1f, rem + 0.14f)
                        val eAng = startAngs[k] + remEcho * 0.75
                        withTransform({
                            translate(cx + (cos(eAng) * radii[k] * remEcho).toFloat(), cy + (sin(eAng) * radii[k] * remEcho).toFloat())
                            rotate(degrees = spinDegs[k] * remEcho, pivot = Offset.Zero)
                            scale(scaleX = sc * 0.94f, scaleY = sc * 0.94f, pivot = Offset.Zero)
                            translate(-logoPx / 2f, -logoPx / 2f)
                        }) {
                            drawSingleBrandPetal(idx, logoPx, tri[idx], strokeHex, alpha * rem * 0.26f, 0f)
                        }
                    }

                    withTransform({
                        translate(cx + ox, cy + oy)
                        rotate(degrees = rot, pivot = Offset.Zero)
                        scale(scaleX = sc, scaleY = sc, pivot = Offset.Zero)
                        translate(-logoPx / 2f, -logoPx / 2f)
                    }) {
                        drawSingleBrandPetal(idx, logoPx, tri[idx], strokeHex, alpha, 0.28f * alpha)
                    }
                }
            }

            SplashMotionStyle.GLAZE_SKETCH -> {
                val fillRise = easeInOutCubic((sec - 0.36f) / 0.62f)
                val auraA = easeOutCubic((sec - 0.25f) / 0.75f) * alphaAll
                val floatY = if (sec > 0.95f) sin(((sec - 0.95f) * 2.3f).toDouble()).toFloat() * 1.6.dp.toPx() else 0f
                if (showAura) {
                    drawThreeColorSplashAura(cx, cy + floatY, auraPx, tri, onDarkCanvas, -sec * 11.5f, auraA)
                }

                val order = intArrayOf(0, 2, 1)
                val delays = floatArrayOf(0.00f, 0.08f, 0.04f)
                val measure = PathMeasure()
                val segPath = Path()

                withTransform({
                    translate(cx - logoPx / 2f, cy - logoPx / 2f + floatY)
                }) {
                    // 1. Rising glaze color wash clipped smoothly inside each petal
                    if (fillRise > 0.005f) {
                        for (idx in order) {
                            val pPath = buildThreePetalPath(idx, sx, sx)
                            val baseAlpha = (if (idx == 1) 0.94f else 1f) * alphaAll
                            val topY = logoPx * (0.86f - 0.86f * fillRise)
                            clipPath(pPath) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.18f to tri[idx].copy(alpha = (baseAlpha * min(1f, fillRise * 1.15f)).coerceIn(0f, 1f)),
                                            1.0f to tri[idx].copy(alpha = (baseAlpha * min(1f, fillRise * 1.25f)).coerceIn(0f, 1f)),
                                        ),
                                        startY = (topY - 6f).coerceAtMost(logoPx * 0.86f),
                                        endY = logoPx * 0.92f,
                                    ),
                                    topLeft = Offset(0f, (topY - 8f).coerceAtLeast(0f)),
                                    size = Size(logoPx, logoPx),
                                )
                            }
                        }
                    }

                    // 2. Luminous contour trace via PathMeasure + glowing pen tip -> settles to subtle stroke
                    for (k in 0 until 3) {
                        val idx = order[k]
                        val traceP = easeInOutCubic((sec - delays[k]) / 0.58f)
                        if (traceP <= 0.005f) continue
                        val pPath = buildThreePetalPath(idx, sx, sx)
                        val glowFade = (1f - easeOutCubic((sec - 0.65f) / 0.45f)) * alphaAll
                        if (glowFade > 0.02f) {
                            measure.setPath(pPath, forceClosed = true)
                            val stopD = measure.length * traceP
                            segPath.reset()
                            measure.getSegment(0f, stopD, segPath, startWithMoveTo = true)
                            drawPath(
                                path = segPath,
                                color = tri[idx].copy(alpha = (0.92f * glowFade).coerceIn(0f, 1f)),
                                style = Stroke(width = 1.75f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                            if (traceP in 0.03f..0.96f) {
                                val tip = measure.getPosition(stopD)
                                val tipR = 5.4f * sx
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = (0.95f * glowFade).coerceIn(0f, 1f)),
                                            tri[idx].copy(alpha = (0.72f * glowFade).coerceIn(0f, 1f)),
                                            Color.Transparent,
                                        ),
                                        center = tip,
                                        radius = tipR,
                                    ),
                                    radius = tipR,
                                    center = tip,
                                )
                            }
                        }
                        if (fillRise > 0.15f) {
                            val finA = (((fillRise - 0.15f) / 0.85f).coerceIn(0f, 1f)) * 0.28f * alphaAll
                            drawPath(
                                path = pPath,
                                color = strokeHex.copy(alpha = finA),
                                style = Stroke(width = 1.45f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }
            }

            SplashMotionStyle.SPIN_SETTLE -> {
                val spinP = easeOutQuint(sec / 0.96f)
                val scaleP = springEase(sec / 0.72f, 0.68f)
                val unfoldP = easeOutQuart((sec - 0.08f) / 0.72f)
                val rotDeg = -360f * (1f - spinP)
                val breathe = if (sec > 0.98f) sin(((sec - 0.98f) * 2.2f).toDouble()).toFloat() * 0.02f else 0f

                if (showAura) {
                    drawThreeColorSplashAura(
                        cx, cy, auraPx, tri, onDarkCanvas,
                        -rotDeg * 0.30f - sec * 6.8f,
                        easeOutCubic(sec / 0.55f) * alphaAll,
                    )
                }

                // Delicate orbital trail arc sweeping once as logo brakes cleanly to upright 0°
                if (sec in 0.05f..1.15f) {
                    val ringP = easeOutQuart((sec - 0.05f) / 0.85f)
                    val ringFade = if (sec < 0.75f) ((sec - 0.05f) / 0.25f).coerceIn(0f, 1f) else ((1.15f - sec) / 0.40f).coerceIn(0f, 1f)
                    val rRing = logoPx * (0.58f + 0.09f * ringP)
                    drawArc(
                        color = tri[1].copy(alpha = ringFade * (if (onDarkCanvas) 0.36f else 0.28f) * alphaAll),
                        startAngle = -90f + rotDeg * 0.5f,
                        sweepAngle = 260f * ringP,
                        useCenter = false,
                        topLeft = Offset(cx - rRing, cy - rRing),
                        size = Size(rRing * 2f, rRing * 2f),
                        style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                val sc = (0.52f + 0.48f * scaleP) * (1f + breathe)
                val a = (sec / 0.22f).coerceIn(0f, 1f) * alphaAll
                withTransform({
                    translate(cx, cy)
                    rotate(degrees = rotDeg, pivot = Offset.Zero)
                    scale(scaleX = sc, scaleY = sc, pivot = Offset.Zero)
                    translate(-logoPx / 2f, -logoPx / 2f)
                }) {
                    withTransform({
                        rotate(degrees = 18f * (1f - unfoldP), pivot = Offset(stemX, stemY))
                    }) {
                        drawSingleBrandPetal(0, logoPx, tri[0], strokeHex, a, 0.28f * a)
                    }
                    withTransform({
                        rotate(degrees = -18f * (1f - unfoldP), pivot = Offset(stemX, stemY))
                    }) {
                        drawSingleBrandPetal(2, logoPx, tri[2], strokeHex, a, 0.28f * a)
                    }
                    drawSingleBrandPetal(1, logoPx, tri[1], strokeHex, a, 0.28f * a)
                }
            }
        }
    }
}

/**
 * 预览展台专用自循环开屏画布（每次切换款式或点击重播立即归零完整演绎，周期末尾柔滑淡出续播）
 */
@Composable
fun ThreePetalSplashPreviewCanvas(
    style: SplashMotionStyle,
    logoSize: Dp = 56.dp,
    active: Boolean = true,
    onDarkCanvas: Boolean = false,
    replayKey: Int = 0,
    cycleSec: Float = 2.8f,
    modifier: Modifier = Modifier,
) {
    val reduced = isReducedMotion()
    var elapsedSec by remember(style, replayKey) { mutableFloatStateOf(if (reduced) 1.05f else 0f) }

    LaunchedEffect(style, active, replayKey, reduced) {
        if (!active || reduced) {
            elapsedSec = 1.05f
            return@LaunchedEffect
        }
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            elapsedSec = ((nowNs - startNs) / 1_000_000_000f) % cycleSec
        }
    }

    val masterAlpha = if (!active || reduced) {
        1f
    } else if (elapsedSec > cycleSec - 0.34f) {
        ((cycleSec - elapsedSec) / 0.34f).coerceIn(0f, 1f)
    } else {
        (elapsedSec / 0.12f).coerceIn(0f, 1f)
    }

    ThreePetalSplashCanvas(
        concreteStyle = if (style == SplashMotionStyle.RANDOM) SplashMotionStyle.FAN_SPIN else style,
        logoSize = logoSize,
        elapsedSec = elapsedSec,
        onDarkCanvas = onDarkCanvas,
        showAura = true,
        masterAlpha = masterAlpha,
        modifier = modifier,
    )
}

/**
 * 全屏冷启动开屏覆层（完整支持 5 款紧凑三瓣动效 + 随机切换；全部锁死跟随三源釉彩色组，轻触可跳过）
 */
@Composable
fun ManbanLaunchSplashOverlay(
    visible: Boolean,
    onFinish: () -> Unit,
) {
    if (!visible) return
    val colors = LocalManbanColors.current
    val reduced = isReducedMotion()
    val resolvedStyle = remember {
        resolveConcreteSplashStyle(MotionPrefsStore.prefs.value.splashStyle, System.nanoTime())
    }
    val isSpinClassic = resolvedStyle == SplashMotionStyle.FAN_SPIN

    LaunchedEffect(resolvedStyle) {
        delay(if (isSpinClassic) 1150L else 1350L)
        onFinish()
    }

    var elapsedSec by remember(resolvedStyle) { mutableFloatStateOf(if (reduced) 1.05f else 0f) }
    LaunchedEffect(resolvedStyle, reduced) {
        if (reduced) {
            elapsedSec = 1.05f
            return@LaunchedEffect
        }
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            elapsedSec = (nowNs - startNs) / 1_000_000_000f
        }
    }

    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh

    val textDelay = when (resolvedStyle) {
        SplashMotionStyle.FAN_SPIN -> 0.02f
        SplashMotionStyle.ORBITAL_CONVERGE, SplashMotionStyle.GLAZE_SKETCH -> 0.22f
        else -> 0.14f
    }
    val textEnter = easeOutCubic((elapsedSec - textDelay) / 0.55f)
    val subAlpha = ((textEnter - 0.20f) / 0.80f).coerceIn(0f, 1f)
    val dotsAlpha = ((textEnter - 0.35f) / 0.65f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .clickable(onClick = onFinish),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
                ThreePetalSplashCanvas(
                    concreteStyle = resolvedStyle,
                    logoSize = 72.dp,
                    elapsedSec = elapsedSec,
                    onDarkCanvas = colors.isDark,
                    showAura = true,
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
                    alpha = textEnter
                    translationY = (1f - textEnter) * 16f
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
                    alpha = subAlpha
                    translationY = (1f - textEnter) * 10f
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = dotsAlpha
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

/* ============================================================================
   2. 下拉刷新 / 列表轻载双特效：N5「三叶玫瑰形变」 + M4「星尘追逐点阵」
   ============================================================================ */

/**
 * N5. 三叶玫瑰形变 (Trefoil Rose Morph) —— 单根流光线在圆环与三瓣玫瑰线间丝滑呼吸形变。
 */
@Composable
fun TrefoilRoseMorphCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 2400)
    val tri = rememberLoaderTriColors(onDarkCanvas)

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseR = this.size.minDimension * 0.32f
        val t = phase * (2.0 * PI).toFloat()
        val morph = 0.5f - 0.5f * cos(t)
        val rot = t * 0.5f

        // Faint guide curve
        val guide = Path()
        val steps = 64
        for (i in 0..steps) {
            val a = (i.toFloat() / steps) * (2.0 * PI).toFloat()
            val r = baseR * (1f + 0.34f * morph * cos(3f * a))
            val x = cx + cos(a + rot) * r
            val y = cy + sin(a + rot) * r
            if (i == 0) guide.moveTo(x, y) else guide.lineTo(x, y)
        }
        guide.close()
        drawPath(
            path = guide,
            color = if (onDarkCanvas) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.09f),
            style = Stroke(width = (this.size.minDimension * 0.055f).coerceAtLeast(1.5f)),
        )

        // Luminous sweeping arc along the morphing trefoil
        val head = (t * 2f) % (2.0 * PI).toFloat()
        val arcLen = (PI * 1.15).toFloat()
        val segs = 34
        val maxStroke = (this.size.minDimension * 0.088f).coerceAtLeast(2.2f)
        for (i in 0 until segs) {
            val f0 = i.toFloat() / segs
            val f1 = (i + 1).toFloat() / segs
            val a0 = head - arcLen * (1f - f0)
            val a1 = head - arcLen * (1f - f1)
            val r0 = baseR * (1f + 0.34f * morph * cos(3f * a0))
            val r1 = baseR * (1f + 0.34f * morph * cos(3f * a1))
            val col = when {
                f1 < 0.34f -> tri[0]
                f1 < 0.68f -> tri[1]
                else -> tri[2]
            }
            drawLine(
                color = col.copy(alpha = (f1 * 0.96f).coerceIn(0f, 1f)),
                start = Offset(cx + cos(a0 + rot) * r0, cy + sin(a0 + rot) * r0),
                end = Offset(cx + cos(a1 + rot) * r1, cy + sin(a1 + rot) * r1),
                strokeWidth = maxStroke * (0.42f + 0.58f * f1),
                cap = StrokeCap.Round,
            )
        }
        val hr = baseR * (1f + 0.34f * morph * cos(3f * head))
        drawCircle(
            color = if (onDarkCanvas) Color.White else tri[1],
            radius = maxStroke * 0.68f,
            center = Offset(cx + cos(head + rot) * hr, cy + sin(head + rot) * hr),
        )
    }
}

/**
 * M4. 星尘追逐点阵 (Minimal Orbit Dots) —— 四颗圆点按三次方缓动错峰追逐聚散。
 */
@Composable
fun OrbitDotsCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1600)
    val tri = rememberLoaderTriColors(onDarkCanvas)

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.34f
        for (i in 0 until 4) {
            val raw = (phase - i * 0.095f + 1f) % 1f
            val eased = easeInOutCubic(raw)
            val ang = eased * (2.0 * PI).toFloat() - (PI / 2.0).toFloat()
            val x = cx + cos(ang) * r
            val y = cy + sin(ang) * r
            val dr = (r * (0.17f + (1f - i * 0.16f) * 0.11f)).coerceAtLeast(2.2f)
            drawCircle(
                color = tri[i % 3].copy(alpha = (1f - i * 0.14f).coerceIn(0.35f, 1f)),
                radius = dr,
                center = Offset(x, y),
            )
        }
    }
}

/* ============================================================================
   3. 聚合搜索双特效：N1「棱镜呼吸光环」 + M1「液态呼吸光弧」
   ============================================================================ */

/**
 * N1. 棱镜呼吸光环 (Harmonic Aura Ring) —— Apple Intelligence 风格三道有机谐波流体光环。
 */
@Composable
fun HarmonicAuraRingCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 3200)
    val tri = rememberLoaderTriColors(onDarkCanvas)

    Canvas(modifier = modifier.size(size * 1.15f)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseR = this.size.minDimension * 0.34f
        val t = phase * (2.0 * PI).toFloat()

        // Ambient inner aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tri[1].copy(alpha = if (onDarkCanvas) 0.24f else 0.14f),
                    tri[0].copy(alpha = if (onDarkCanvas) 0.10f else 0.06f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = baseR * 1.45f,
            ),
            radius = baseR * 1.45f,
            center = Offset(cx, cy),
        )

        data class RingSpec(
            val col: Color,
            val offset: Float,
            val speed: Float,
            val k1: Int,
            val k2: Int,
            val ampRatio: Float,
            val strokeRatio: Float,
        )
        val specs = listOf(
            RingSpec(tri[0], 0f, 1f, 2, 3, 0.135f, 0.065f),
            RingSpec(tri[1], 2.1f, -1f, 3, 2, 0.15f, 0.072f),
            RingSpec(tri[2], 4.2f, 2f, 2, 4, 0.115f, 0.058f),
        )

        val steps = 64
        for (ring in specs) {
            val path = Path()
            val amp = baseR * ring.ampRatio
            for (i in 0..steps) {
                val a = (i.toFloat() / steps) * (2.0 * PI).toFloat()
                val deform = sin(a * ring.k1 + t * ring.speed + ring.offset) * amp +
                    cos(a * ring.k2 - t * ring.speed + ring.offset) * (amp * 0.50f)
                val r = baseR + deform
                val x = cx + cos(a) * r
                val y = cy + sin(a) * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val lw = (baseR * ring.strokeRatio).coerceAtLeast(1.8f)
            drawPath(
                path = path,
                color = ring.col.copy(alpha = if (onDarkCanvas) 0.24f else 0.18f),
                style = Stroke(width = lw * 2.4f),
            )
            drawPath(
                path = path,
                color = ring.col.copy(alpha = 0.88f),
                style = Stroke(width = lw),
            )
        }
    }
}

/**
 * M1. 液态呼吸光弧 (Liquid Arc Ring) —— 极细变速伸缩圆环 + 首端高光珠。
 */
@Composable
fun LiquidArcRingCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1550)
    val tri = rememberLoaderTriColors(onDarkCanvas)

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.36f
        val strokeW = (this.size.minDimension * 0.085f).coerceAtLeast(2.2f)

        drawCircle(
            color = if (onDarkCanvas) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.08f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = strokeW),
        )

        val rotRad = phase * (2.0 * PI).toFloat()
        val sweepFrac = 0.24f + 0.56f * (0.5f - 0.5f * cos(rotRad))
        val startRad = rotRad - (PI / 2.0).toFloat()
        val endRad = startRad + sweepFrac * (2.0 * PI).toFloat()
        val segs = 26
        for (i in 0 until segs) {
            val f0 = i.toFloat() / segs
            val f1 = (i + 1).toFloat() / segs
            val a0 = startRad + (endRad - startRad) * f0
            val a1 = startRad + (endRad - startRad) * f1
            val col = when {
                f0 < 0.45f -> tri[0]
                f0 < 0.78f -> tri[1]
                else -> tri[2]
            }
            drawLine(
                color = col.copy(alpha = (0.22f + 0.78f * f1).coerceIn(0f, 1f)),
                start = Offset(cx + cos(a0) * r, cy + sin(a0) * r),
                end = Offset(cx + cos(a1) * r, cy + sin(a1) * r),
                strokeWidth = strokeW * 1.05f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(
            color = if (onDarkCanvas) Color.White else tri[1],
            radius = strokeW * 0.78f,
            center = Offset(cx + cos(endRad) * r, cy + sin(endRad) * r),
        )
    }
}

/* ============================================================================
   4. 阅读器加载双特效：M2「极简胶囊心跳」 + M3「莫比乌斯流光」
   ============================================================================ */

/**
 * M2. 极简胶囊心跳 (Capsule Pulse) —— 5 条超细圆角胶囊高斯包络波轻柔呼吸。
 */
@Composable
fun CapsulePulseCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1350)
    val tri = rememberLoaderTriColors(onDarkCanvas)

    Canvas(modifier = modifier.size(width = size * 1.2f, height = size * 0.92f)) {
        val count = 5
        val barW = (this.size.width * 0.085f).coerceAtLeast(2.6f)
        val gap = this.size.width * 0.16f
        val totalSpan = (count - 1) * gap
        val startX = (this.size.width - totalSpan) / 2f
        val cy = this.size.height / 2f

        for (i in 0 until count) {
            val local = (phase - i * 0.11f + 1f) % 1f
            val wave = max(0f, sin(local * PI).toFloat()).pow(2.2f)
            val bh = this.size.height * (0.20f + 0.64f * wave)
            val x = startX + i * gap
            drawRoundRect(
                color = tri[i % 3].copy(alpha = (0.34f + 0.66f * wave).coerceIn(0f, 1f)),
                topLeft = Offset(x - barW / 2f, cy - bh / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/**
 * M3. 莫比乌斯流光 (Infinity Ribbon) —— ∞ 无限利萨如轨迹丝滑流光带循环滑行。
 */
@Composable
fun InfinityRibbonCanvas(
    size: Dp,
    active: Boolean,
    onDarkCanvas: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberLoopPhase(active = active, durationMs = 1750)
    val tri = rememberLoaderTriColors(onDarkCanvas)

    Canvas(modifier = modifier.size(width = size * 1.42f, height = size * 0.84f)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val rx = this.size.width * 0.40f
        val ry = this.size.height * 0.34f
        val trackW = (this.size.height * 0.085f).coerceAtLeast(2.2f)

        val track = Path()
        val trackSteps = 64
        for (i in 0..trackSteps) {
            val a = (i.toFloat() / trackSteps) * (2.0 * PI).toFloat()
            val x = cx + rx * sin(a)
            val y = cy + ry * sin(a * 2f) * 0.85f
            if (i == 0) track.moveTo(x, y) else track.lineTo(x, y)
        }
        drawPath(
            path = track,
            color = if (onDarkCanvas) Color.White.copy(alpha = 0.11f) else Color(0xFF0F172A).copy(alpha = 0.09f),
            style = Stroke(width = trackW, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val head = phase * (2.0 * PI).toFloat()
        val len = (PI * 0.88).toFloat()
        val segs = 32
        for (i in 0 until segs) {
            val f0 = i.toFloat() / segs
            val f1 = (i + 1).toFloat() / segs
            val a0 = head - len * (1f - f0)
            val a1 = head - len * (1f - f1)
            val x0 = cx + rx * sin(a0)
            val y0 = cy + ry * sin(a0 * 2f) * 0.85f
            val x1 = cx + rx * sin(a1)
            val y1 = cy + ry * sin(a1 * 2f) * 0.85f
            val col = when {
                f1 < 0.35f -> tri[0]
                f1 < 0.70f -> tri[1]
                else -> tri[2]
            }
            drawLine(
                color = col.copy(alpha = (f1 * 0.96f).coerceIn(0f, 1f)),
                start = Offset(x0, y0),
                end = Offset(x1, y1),
                strokeWidth = trackW * (0.55f + 0.85f * f1),
                cap = StrokeCap.Round,
            )
        }
    }
}

/* ============================================================================
   5. 漫瓣定制下拉刷新容器（方案 1 · iOS 原生顶推留白纯净裸特效，零胶囊/零边框/零文字）
   ============================================================================ */

private const val PULL_REFRESH_HOLD_DP = 56f

/**
 * 纯函数计算下拉刷新顶推留白高度（单位 dp）：
 * - 0..1 区间线性跟手打开 0..56dp 纯净留白；
 * - 超过 1.0 后施加柔和阻尼回弹（最多柔和伸展至 ~74dp）；
 * - 正在刷新时稳停在至少 56dp 留白位。
 */
fun computePullRefreshPocketDp(rawFraction: Float, isRefreshing: Boolean): Float {
    val f = rawFraction.coerceAtLeast(0f)
    val pullDp = if (f <= 1f) {
        f * PULL_REFRESH_HOLD_DP
    } else {
        val extra = f - 1f
        PULL_REFRESH_HOLD_DP + (extra / (1f + extra * 1.35f)) * 22f
    }
    return if (isRefreshing) max(PULL_REFRESH_HOLD_DP, pullDp) else pullDp
}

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
    val haptic = LocalHapticFeedback.current

    val rawFraction = ptrState.distanceFraction.coerceAtLeast(0f)
    var thresholdCrossed by remember { mutableStateOf(false) }

    LaunchedEffect(rawFraction >= 1f, rawFraction < 0.82f, isRefreshing) {
        if (!isRefreshing && rawFraction >= 1f && !thresholdCrossed) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            thresholdCrossed = true
        } else if (!isRefreshing && rawFraction < 0.82f) {
            thresholdCrossed = false
        }
    }

    val refreshHoldDp by animateDpAsState(
        targetValue = if (isRefreshing) PULL_REFRESH_HOLD_DP.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "ptr_hold_pocket",
    )
    val pocketDp = maxOf(
        computePullRefreshPocketDp(rawFraction, isRefreshing = false).dp,
        refreshHoldDp,
    )
    val thresholdPopScale by animateFloatAsState(
        targetValue = if (!isRefreshing && rawFraction >= 1f) 1.09f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
        label = "ptr_threshold_pop",
    )

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = ptrState,
        modifier = modifier
            .clipToBounds()
            .background(colors.screenBg),
        indicator = {
            if (isRefreshing || pocketDp > 1.dp) {
                val pocketProgress = (pocketDp.value / PULL_REFRESH_HOLD_DP).coerceIn(0f, 1f)
                val appearScale = (0.45f + 0.55f * (pocketProgress / 0.85f).coerceIn(0f, 1f)) * thresholdPopScale
                val appearAlpha = if (isRefreshing) 1f else (pocketProgress / 0.42f).coerceIn(0f, 1f)
                val pullTwistDeg = if (isRefreshing) 0f else rawFraction.coerceAtMost(1.6f) * 75f

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(34.dp)
                        .graphicsLayer {
                            // 始终精确悬浮在顶推留白带的正中
                            translationY = (pocketDp.toPx() - 34.dp.toPx()) / 2f
                            scaleX = appearScale
                            scaleY = appearScale
                            alpha = appearAlpha
                            rotationZ = pullTwistDeg
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanLoader(
                        scene = LoadScene.REFRESH,
                        size = 34.dp,
                        active = isRefreshing || rawFraction >= 0.14f,
                        onDarkCanvas = colors.isDark,
                    )
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = pocketDp.toPx()
                },
        ) {
            content()
        }
    }
}
