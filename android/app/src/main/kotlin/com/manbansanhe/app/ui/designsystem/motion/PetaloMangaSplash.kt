package com.manbansanhe.app.ui.designsystem.motion

import android.content.Context
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.manbansanhe.app.data.prefs.MotionPrefsStore
import com.manbansanhe.app.data.prefs.SplashMotionStyle
import com.manbansanhe.app.data.prefs.resolveConcreteSplashStyle
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 漫画分镜拼贴格定义（坐标均为屏幕宽高的 0..1 归一化比例）。
 * - tileIndex 0..4 严格对应用户指定的主展示图（1.jpg, 2.jpg, 3.png, 4.png, 5.png），
 *   置于围绕 PETALO 字标的核心视觉黄金位，保持各自原始横竖比例与高权重清晰度；
 * - tileIndex 5..24 铺满顶部、两侧、字背衬底与底部，确保全机型零留白死角。
 */
@Immutable
data class MangaCollageSlot(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val z: Int,
    val depth: Float,
    val tileIndex: Int,
    val cropBiasY: Float = 0.22f,
) {
    val cx: Float get() = x + w * 0.5f
    val cy: Float get() = y + h * 0.5f
    val distFromCenter: Float get() = hypot((cx - 0.5f) * 1.05f, (cy - 0.5f) * 1.65f)
    val sweepOrder: Float get() = cx * 0.82f + cy * 0.18f
}

internal const val SPLASH_PANEL_COUNT = 25

/**
 * 27 格主次分明的漫画分镜墙排版（已按 z 从低到高排序）：
 * - 核心展示位：
 *   - 0 (1.jpg, 1.50 横幅)：左上核心主展区（PETALO 正上方左侧）
 *   - 1 (2.jpg, 0.83 竖幅)：右上核心主展区（PETALO 正上方右侧）
 *   - 4 (5.png, 3.51 宽眼部特写)：PETALO 正上方标志性横条视窗
 *   - 2 (3.png, 0.86 竖幅)：左下核心主展区（PETALO 正下方左侧）
 *   - 3 (4.png, 1.15 方宽幅)：右下核心主展区（PETALO 正下方右侧）
 */
internal val PetaloMangaCollageSlots: List<MangaCollageSlot> = listOf(
    // ===== 顶部边缘带（状态栏至主展区上方） =====
    MangaCollageSlot(x = -0.02f, y = -0.01f, w = 0.28f, h = 0.165f, z = 2, depth = 0.78f, tileIndex = 13),
    MangaCollageSlot(x = 0.24f, y = -0.01f, w = 0.26f, h = 0.160f, z = 3, depth = 0.84f, tileIndex = 14),
    MangaCollageSlot(x = 0.48f, y = -0.01f, w = 0.27f, h = 0.155f, z = 2, depth = 0.80f, tileIndex = 16),
    MangaCollageSlot(x = 0.73f, y = -0.01f, w = 0.29f, h = 0.165f, z = 3, depth = 0.82f, tileIndex = 18),

    // ===== 两侧承托与文字背底带 =====
    MangaCollageSlot(x = -0.02f, y = 0.140f, w = 0.19f, h = 0.185f, z = 3, depth = 0.76f, tileIndex = 6),
    MangaCollageSlot(x = -0.02f, y = 0.315f, w = 0.21f, h = 0.185f, z = 4, depth = 0.78f, tileIndex = 10),
    MangaCollageSlot(x = 0.83f, y = 0.345f, w = 0.19f, h = 0.175f, z = 4, depth = 0.78f, tileIndex = 17),

    // 文字背后柔化过渡层（压低存在感，确保 PETALO 清晰通透）
    MangaCollageSlot(x = 0.12f, y = 0.455f, w = 0.28f, h = 0.125f, z = 2, depth = 0.62f, tileIndex = 19),
    MangaCollageSlot(x = 0.38f, y = 0.455f, w = 0.28f, h = 0.125f, z = 2, depth = 0.62f, tileIndex = 20),
    MangaCollageSlot(x = 0.64f, y = 0.455f, w = 0.26f, h = 0.125f, z = 2, depth = 0.65f, tileIndex = 21),
    MangaCollageSlot(x = -0.02f, y = 0.485f, w = 0.18f, h = 0.165f, z = 3, depth = 0.74f, tileIndex = 15),
    MangaCollageSlot(x = 0.85f, y = 0.500f, w = 0.17f, h = 0.175f, z = 3, depth = 0.74f, tileIndex = 12),

    // ===== 底部外围补格带 =====
    MangaCollageSlot(x = -0.02f, y = 0.640f, w = 0.18f, h = 0.185f, z = 4, depth = 0.76f, tileIndex = 7),
    MangaCollageSlot(x = 0.84f, y = 0.665f, w = 0.18f, h = 0.175f, z = 4, depth = 0.78f, tileIndex = 8),
    MangaCollageSlot(x = -0.02f, y = 0.805f, w = 0.26f, h = 0.205f, z = 5, depth = 0.84f, tileIndex = 22),
    MangaCollageSlot(x = 0.22f, y = 0.785f, w = 0.25f, h = 0.135f, z = 5, depth = 0.82f, tileIndex = 5),
    MangaCollageSlot(x = 0.46f, y = 0.765f, w = 0.27f, h = 0.145f, z = 5, depth = 0.84f, tileIndex = 9),
    MangaCollageSlot(x = 0.71f, y = 0.775f, w = 0.31f, h = 0.235f, z = 5, depth = 0.86f, tileIndex = 23),
    MangaCollageSlot(x = 0.22f, y = 0.895f, w = 0.26f, h = 0.120f, z = 6, depth = 0.82f, tileIndex = 11),
    MangaCollageSlot(x = 0.46f, y = 0.880f, w = 0.27f, h = 0.135f, z = 6, depth = 0.84f, tileIndex = 24),

    // 小幅点缀叠格（复刻参考图灵动的杂志拼贴层次）
    MangaCollageSlot(x = 0.40f, y = 0.115f, w = 0.16f, h = 0.088f, z = 7, depth = 0.78f, tileIndex = 15),
    MangaCollageSlot(x = 0.39f, y = 0.795f, w = 0.19f, h = 0.112f, z = 7, depth = 0.84f, tileIndex = 16),

    // ===== ★ 5 大主展示核心格（图片 1, 2, 3, 4, 5）围绕 PETALO 黄金视觉中心 =====
    // 图片 1 (1.jpg, 1.50 横幅) — 左上主展位
    MangaCollageSlot(x = 0.03f, y = 0.178f, w = 0.51f, h = 0.180f, z = 8, depth = 1.06f, tileIndex = 0, cropBiasY = 0.35f),
    // 图片 2 (2.jpg, 0.83 竖幅) — 右上主展位
    MangaCollageSlot(x = 0.53f, y = 0.135f, w = 0.43f, h = 0.235f, z = 9, depth = 1.06f, tileIndex = 1, cropBiasY = 0.20f),
    // 图片 3 (3.png, 0.86 竖幅) — 左下主展位
    MangaCollageSlot(x = 0.04f, y = 0.552f, w = 0.45f, h = 0.236f, z = 9, depth = 1.06f, tileIndex = 2, cropBiasY = 0.28f),
    // 图片 4 (4.png, 1.15 宽方幅) — 右下主展位
    MangaCollageSlot(x = 0.48f, y = 0.558f, w = 0.48f, h = 0.212f, z = 9, depth = 1.06f, tileIndex = 3, cropBiasY = 0.24f),
    // 图片 5 (5.png, 3.51 超宽眼部横条) — PETALO 正上方电影视窗主展位
    MangaCollageSlot(x = 0.11f, y = 0.368f, w = 0.78f, h = 0.092f, z = 10, depth = 1.04f, tileIndex = 4, cropBiasY = 0.50f),
).sortedBy { it.z }

/**
 * 进程级启动分镜图缓存（25 张灰度 WebP 总计 ~445 KB，解码耗时约 20~35ms）。
 * 在 Application.onCreate 后台预热，首帧冷启动即刻就绪零闪烁。
 */
object SplashPanelAssetCache {
    @Volatile
    private var cachedBitmaps: List<ImageBitmap?>? = null
    private val loading = AtomicBoolean(false)

    fun peek(): List<ImageBitmap?>? = cachedBitmaps

    fun preloadAsync(context: Context) {
        if (cachedBitmaps != null || !loading.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        Thread(
            {
                try {
                    loadInternal(appCtx)
                } finally {
                    loading.set(false)
                }
            },
            "petalo-splash-preload",
        ).apply {
            isDaemon = true
            start()
        }
    }

    suspend fun load(context: Context): List<ImageBitmap?> {
        cachedBitmaps?.let { return it }
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            cachedBitmaps ?: loadInternal(appCtx)
        }
    }

    private fun loadInternal(appCtx: Context): List<ImageBitmap?> {
        val am = appCtx.assets
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        val list = List(SPLASH_PANEL_COUNT) { idx ->
            val path = "splash_panels/p%02d.webp".format(idx)
            try {
                am.open(path).use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            } catch (_: Throwable) {
                null
            }
        }
        cachedBitmaps = list
        return list
    }
}

/* ============================================================================
   PETALO「花瓣流线」手绘矢量字形（1:1 复刻原型 viewBox="0 0 424 72"）
   ============================================================================ */

private const val WORDMARK_VB_W = 424f
private const val WORDMARK_VB_H = 72f

private fun buildPetaloFlowingFillPaths(sx: Float, sy: Float, ox: Float, oy: Float): List<Path> {
    fun x(v: Float) = ox + v * sx
    fun y(v: Float) = oy + v * sy

    // P
    val p = Path().apply {
        fillType = PathFillType.EvenOdd
        moveTo(x(11f), y(61f))
        cubicTo(x(11f), y(40f), x(11f), y(24f), x(14f), y(14f))
        cubicTo(x(24f), y(10f), x(42f), y(10f), x(54f), y(13f))
        cubicTo(x(66f), y(16f), x(70f), y(25f), x(65f), y(34f))
        cubicTo(x(60f), y(42f), x(48f), y(45f), x(31f), y(44f))
        cubicTo(x(37f), y(38f), x(49f), y(36f), x(53f), y(31f))
        cubicTo(x(57f), y(26f), x(54f), y(21f), x(44f), y(19f))
        cubicTo(x(35f), y(18f), x(26f), y(19f), x(22f), y(21f))
        lineTo(x(22f), y(55f))
        cubicTo(x(22f), y(59f), x(17f), y(62f), x(11f), y(61f))
        close()
    }

    // E (外弧 + 独立悬浮柳叶中横)
    val e = Path().apply {
        fillType = PathFillType.EvenOdd
        moveTo(x(136f), y(14f))
        cubicTo(x(122f), y(10f), x(102f), y(10f), x(89f), y(17f))
        cubicTo(x(79f), y(23f), x(76f), y(34f), x(79f), y(45f))
        cubicTo(x(83f), y(56f), x(96f), y(62f), x(113f), y(62f))
        cubicTo(x(124f), y(62f), x(133f), y(59f), x(138f), y(55f))
        cubicTo(x(128f), y(54f), x(116f), y(54f), x(106f), y(52f))
        cubicTo(x(94f), y(50f), x(88f), y(43f), x(89f), y(34f))
        cubicTo(x(90f), y(25f), x(97f), y(20f), x(110f), y(19f))
        cubicTo(x(120f), y(18f), x(129f), y(19f), x(136f), y(14f))
        close()

        moveTo(x(98f), y(37f))
        cubicTo(x(107f), y(31f), x(122f), y(30f), x(135f), y(35f))
        cubicTo(x(123f), y(41f), x(108f), y(42f), x(98f), y(37f))
        close()
    }

    // T (舒展双翼花瓣顶 + 收锋主干)
    val t = Path().apply {
        fillType = PathFillType.EvenOdd
        moveTo(x(144f), y(19f))
        cubicTo(x(158f), y(10f), x(194f), y(10f), x(210f), y(19f))
        cubicTo(x(194f), y(21f), x(184f), y(22f), x(177f), y(22f))
        cubicTo(x(168f), y(22f), x(158f), y(21f), x(144f), y(19f))
        close()

        moveTo(x(173f), y(25f))
        cubicTo(x(176f), y(25f), x(180f), y(25f), x(183f), y(25f))
        cubicTo(x(182f), y(38f), x(182f), y(51f), x(177f), y(62f))
        cubicTo(x(173f), y(51f), x(173f), y(38f), x(173f), y(25f))
        close()
    }

    // A (双瓣合拢尖拱 + 悬浮花瓣横画)
    val a = Path().apply {
        fillType = PathFillType.EvenOdd
        moveTo(x(244f), y(8f))
        cubicTo(x(231f), y(20f), x(220f), y(39f), x(213f), y(61f))
        cubicTo(x(220f), y(60f), x(224f), y(57f), x(227f), y(51f))
        cubicTo(x(232f), y(38f), x(238f), y(27f), x(245f), y(19f))
        cubicTo(x(251f), y(28f), x(257f), y(41f), x(261f), y(55f))
        cubicTo(x(263f), y(60f), x(268f), y(62f), x(274f), y(61f))
        cubicTo(x(267f), y(38f), x(257f), y(19f), x(244f), y(8f))
        close()

        moveTo(x(231f), y(44f))
        cubicTo(x(240f), y(39f), x(250f), y(39f), x(258f), y(44f))
        cubicTo(x(250f), y(49f), x(240f), y(49f), x(231f), y(44f))
        close()
    }

    // L (书法立干 + 舒展叶尾)
    val l = Path().apply {
        fillType = PathFillType.EvenOdd
        moveTo(x(288f), y(12f))
        cubicTo(x(294f), y(13f), x(298f), y(16f), x(298f), y(22f))
        lineTo(x(298f), y(46f))
        cubicTo(x(298f), y(51f), x(302f), y(53f), x(310f), y(53f))
        cubicTo(x(321f), y(53f), x(331f), y(51f), x(341f), y(48f))
        cubicTo(x(334f), y(57f), x(321f), y(62f), x(305f), y(62f))
        cubicTo(x(292f), y(62f), x(286f), y(55f), x(286f), y(44f))
        lineTo(x(286f), y(20f))
        cubicTo(x(286f), y(16f), x(286f), y(13f), x(288f), y(12f))
        close()
    }

    // O (斜立对角尖圆经典花瓣轮廓)
    val o = Path().apply {
        fillType = PathFillType.EvenOdd
        moveTo(x(353f), y(13f))
        cubicTo(x(374f), y(9f), x(398f), y(14f), x(409f), y(27f))
        cubicTo(x(419f), y(39f), x(418f), y(52f), x(414f), y(61f))
        cubicTo(x(392f), y(65f), x(369f), y(59f), x(357f), y(46f))
        cubicTo(x(347f), y(34f), x(348f), y(21f), x(353f), y(13f))
        close()

        moveTo(x(364f), y(23f))
        cubicTo(x(360f), y(30f), x(361f), y(38f), x(368f), y(45f))
        cubicTo(x(376f), y(52f), x(390f), y(54f), x(403f), y(52f))
        cubicTo(x(407f), y(45f), x(406f), y(36f), x(399f), y(29f))
        cubicTo(x(391f), y(22f), x(377f), y(20f), x(364f), y(23f))
        close()
    }

    return listOf(p, e, t, a, l, o)
}

private fun buildPetaloFlowingStrokePaths(sx: Float, sy: Float, ox: Float, oy: Float): List<Path> {
    fun x(v: Float) = ox + v * sx
    fun y(v: Float) = oy + v * sy

    val p = Path().apply {
        moveTo(x(16f), y(60f))
        lineTo(x(16f), y(18f))
        cubicTo(x(34f), y(14f), x(58f), y(16f), x(61f), y(28f))
        cubicTo(x(63f), y(37f), x(49f), y(41f), x(32f), y(40f))
    }
    val e = Path().apply {
        moveTo(x(136f), y(16f))
        cubicTo(x(110f), y(13f), x(84f), y(18f), x(84f), y(36f))
        cubicTo(x(84f), y(53f), x(108f), y(59f), x(136f), y(56f))
        moveTo(x(100f), y(37f))
        lineTo(x(133f), y(37f))
    }
    val t = Path().apply {
        moveTo(x(146f), y(18f))
        cubicTo(x(168f), y(13f), x(188f), y(13f), x(208f), y(18f))
        moveTo(x(178f), y(24f))
        lineTo(x(178f), y(60f))
    }
    val a = Path().apply {
        moveTo(x(218f), y(60f))
        cubicTo(x(226f), y(38f), x(235f), y(22f), x(244f), y(12f))
        cubicTo(x(254f), y(22f), x(262f), y(38f), x(269f), y(60f))
        moveTo(x(232f), y(44f))
        lineTo(x(257f), y(44f))
    }
    val l = Path().apply {
        moveTo(x(292f), y(14f))
        lineTo(x(292f), y(46f))
        cubicTo(x(292f), y(56f), x(306f), y(58f), x(338f), y(52f))
    }
    val o = Path().apply {
        moveTo(x(356f), y(16f))
        cubicTo(x(376f), y(13f), x(398f), y(18f), x(407f), y(30f))
        cubicTo(x(415f), y(41f), x(413f), y(52f), x(410f), y(58f))
        cubicTo(x(390f), y(61f), x(369f), y(56f), x(360f), y(44f))
        cubicTo(x(352f), y(33f), x(353f), y(22f), x(356f), y(16f))
        close()
    }
    return listOf(p, e, t, a, l, o)
}

/* ============================================================================
   Easing Helpers & ColorMatrix Filters
   ============================================================================ */

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun easeOutCubicM(t: Float): Float = 1f - (1f - clamp01(t)).pow(3)
private fun easeOutQuartM(t: Float): Float = 1f - (1f - clamp01(t)).pow(4)
private fun easeOutQuintM(t: Float): Float = 1f - (1f - clamp01(t)).pow(5)
private fun easeInOutCubicM(t: Float): Float {
    val c = clamp01(t)
    return if (c < 0.5f) 4f * c * c * c else 1f - (-2f * c + 2f).pow(3) / 2f
}

private val LightMangaColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.08f, 0f, 0f, 0f, -6f,
            0f, 1.08f, 0f, 0f, -6f,
            0f, 0f, 1.08f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private val DarkMangaColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.86f, 0f, 0f, 0f, -14f,
            0f, 0.86f, 0f, 0f, -14f,
            0f, 0f, 0.86f, 0f, -14f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * 核心漫画剪影 + PETALO 艺术字渲染画布（供全屏冷启动与设置页实时展台 1:1 复用）。
 * - 固定字形：花瓣流线（Petalo 专属）
 * - 固定墨色：漫瓣三釉（浅色/深色自动切换对应高光釉彩）
 * - 支持 3 套编排：SWEEP（卷轴横扫）/ ASSEMBLE（分镜拼装）/ BLOOM（气场绽开）
 */
@Composable
fun PetaloMangaSplashStage(
    concreteStyle: SplashMotionStyle,
    elapsedSec: Float,
    onDarkCanvas: Boolean,
    totalDurationSec: Float = 1.5f,
    inkOpacity: Float = 0.22f,
    wordmarkWidthFraction: Float = 0.70f,
    reducedMotion: Boolean = false,
    masterAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var panels by remember { mutableStateOf(SplashPanelAssetCache.peek()) }

    LaunchedEffect(Unit) {
        if (panels == null) {
            panels = SplashPanelAssetCache.load(context)
        }
    }

    val canvasBg = if (onDarkCanvas) Color(0xFF090B10) else Color(0xFFFFFFFF)
    val effectiveStyle = if (concreteStyle == SplashMotionStyle.RANDOM) SplashMotionStyle.ASSEMBLE else concreteStyle

    Canvas(
        modifier = modifier.clipToBounds(),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f || masterAlpha <= 0.005f) return@Canvas
        drawRect(color = canvasBg)

        val p = if (reducedMotion) 1f else clamp01(elapsedSec / totalDurationSec)
        val stageAlpha = masterAlpha * (if (reducedMotion) easeOutCubicM(elapsedSec / 0.35f) else 1f)
        val bitmaps = panels

        // ===== 1. 绘制 27 格漫画剪影分镜拼贴墙 =====
        if (bitmaps != null) {
            when (effectiveStyle) {
                SplashMotionStyle.SWEEP -> {
                    val drift = 1f - easeOutQuartM(p)
                    val stageScale = 1.028f - 0.028f * easeOutCubicM(p)
                    val stageTx = -6.dp.toPx() * drift
                    withTransform({
                        translate(left = stageTx)
                        scale(scaleX = stageScale, scaleY = stageScale, pivot = Offset(w * 0.5f, h * 0.5f))
                    }) {
                        drawMangaSlots(
                            bitmaps = bitmaps,
                            w = w,
                            h = h,
                            onDarkCanvas = onDarkCanvas,
                            inkOpacity = inkOpacity,
                            masterAlpha = stageAlpha,
                        ) { slot ->
                            val delay = slot.sweepOrder * 0.40f
                            val local = clamp01((p - delay) / 0.28f)
                            val e = easeOutQuartM(local)
                            SlotAnimTransform(
                                alpha = e,
                                tx = -18.dp.toPx() * (1f - e),
                                ty = 0f,
                                scale = 0.96f + 0.04f * e,
                            )
                        }
                    }
                }

                SplashMotionStyle.ASSEMBLE -> {
                    drawMangaSlots(
                        bitmaps = bitmaps,
                        w = w,
                        h = h,
                        onDarkCanvas = onDarkCanvas,
                        inkOpacity = inkOpacity,
                        masterAlpha = stageAlpha,
                    ) { slot ->
                        val delay = clamp01(slot.distFromCenter * 0.42f)
                        val local = clamp01((p - delay) / 0.30f)
                        val e = easeOutQuartM(local)
                        val dirX = if (slot.x < 0.40f) -10.dp.toPx() else 10.dp.toPx()
                        val dirY = if (slot.y < 0.45f) -10.dp.toPx() else 10.dp.toPx()
                        SlotAnimTransform(
                            alpha = e,
                            tx = dirX * (1f - e),
                            ty = dirY * (1f - e),
                            scale = 0.92f + 0.08f * e,
                        )
                    }
                }

                SplashMotionStyle.BLOOM, SplashMotionStyle.RANDOM -> {
                    val bloomP = if (reducedMotion) 1f else easeOutQuartM(clamp01((p - 0.18f) / 0.56f))
                    val maxRadius = hypot(w * 0.5f, h * 0.5f) * 1.15f
                    val curRadius = maxRadius * bloomP
                    if (curRadius > 1f) {
                        val clipCircle = Path().apply {
                            addOval(
                                Rect(
                                    center = Offset(w * 0.5f, h * 0.5f),
                                    radius = curRadius,
                                ),
                            )
                        }
                        clipPath(clipCircle) {
                            val stageScale = 1.06f - 0.06f * bloomP
                            withTransform({
                                scale(scaleX = stageScale, scaleY = stageScale, pivot = Offset(w * 0.5f, h * 0.5f))
                            }) {
                                drawMangaSlots(
                                    bitmaps = bitmaps,
                                    w = w,
                                    h = h,
                                    onDarkCanvas = onDarkCanvas,
                                    inkOpacity = inkOpacity,
                                    masterAlpha = stageAlpha,
                                ) { slot ->
                                    val local = clamp01((bloomP * 1.35f - slot.distFromCenter * 0.45f) / 0.55f)
                                    val e = easeOutCubicM(local)
                                    SlotAnimTransform(
                                        alpha = e,
                                        tx = 0f,
                                        ty = 0f,
                                        scale = 0.96f + 0.04f * e,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ===== 2. 字标柔和纸面呼吸护底光晕（确保 PETALO 在高密漫画线条上始终锐利通透） =====
        val haloAlpha = when (effectiveStyle) {
            SplashMotionStyle.SWEEP -> clamp01(easeOutQuintM(clamp01((p - 0.12f) / 0.46f)) * 1.1f)
            SplashMotionStyle.ASSEMBLE -> easeOutCubicM(clamp01((p - 0.14f) / 0.38f))
            SplashMotionStyle.BLOOM, SplashMotionStyle.RANDOM -> clamp01(easeOutQuintM(clamp01(p / 0.34f)) * 1.15f)
        } * stageAlpha

        if (haloAlpha > 0.01f) {
            val haloRx = w * 0.46f
            val haloRy = max(h * 0.095f, w * 0.19f)
            val haloBase = if (onDarkCanvas) Color(0xFF090B10) else Color(0xFFFFFFFF)
            withTransform({
                translate(left = w * 0.5f, top = h * 0.5f)
                scale(scaleX = 1f, scaleY = haloRy / max(1f, haloRx), pivot = Offset.Zero)
            }) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to haloBase.copy(alpha = (if (onDarkCanvas) 0.90f else 0.86f) * haloAlpha),
                        0.46f to haloBase.copy(alpha = (if (onDarkCanvas) 0.58f else 0.56f) * haloAlpha),
                        0.82f to Color.Transparent,
                        center = Offset.Zero,
                        radius = haloRx,
                    ),
                    radius = haloRx,
                    center = Offset.Zero,
                )
            }
        }

        // ===== 3. 绘制居中「PETALO」花瓣流线艺术字 + 漫瓣三釉 + 金属扫光 =====
        val targetW = min(w * wordmarkWidthFraction, h * 1.75f)
        val scale = targetW / WORDMARK_VB_W
        val targetH = WORDMARK_VB_H * scale
        val ox = (w - targetW) * 0.5f
        val oy = (h - targetH) * 0.5f

        val fillPaths = buildPetaloFlowingFillPaths(scale, scale, ox, oy)
        val strokePaths = buildPetaloFlowingStrokePaths(scale, scale, ox, oy)

        // 漫瓣三釉（1:1 对应原型 light / dark 渐变色阶）
        val glazeBrush = if (onDarkCanvas) {
            Brush.linearGradient(
                0.00f to Color(0xFFFFD4B8),
                0.35f to Color(0xFFFF9B6A),
                0.65f to Color(0xFFF78AB8),
                1.00f to Color(0xFF6EE7B7),
                start = Offset(ox, oy + targetH * 0.19f),
                end = Offset(ox + targetW, oy + targetH * 0.83f),
            )
        } else {
            Brush.linearGradient(
                0.00f to Color(0xFF1D2233),
                0.28f to Color(0xFFB94B2B),
                0.54f to Color(0xFFB62D6B),
                0.82f to Color(0xFF127C62),
                1.00f to Color(0xFF182A3B),
                start = Offset(ox, oy + targetH * 0.19f),
                end = Offset(ox + targetW, oy + targetH * 0.83f),
            )
        }

        val (logoScaleX, logoScaleY, logoTy) = when (effectiveStyle) {
            SplashMotionStyle.SWEEP -> {
                val lt = easeOutQuintM(clamp01((p - 0.12f) / 0.46f))
                Triple(1.10f - 0.10f * lt, 0.94f + 0.06f * lt, 8.dp.toPx() * (1f - lt))
            }
            SplashMotionStyle.ASSEMBLE -> {
                val s = 0.96f + 0.04f * easeOutQuartM(clamp01(p / 0.65f))
                Triple(s, s, 0f)
            }
            SplashMotionStyle.BLOOM, SplashMotionStyle.RANDOM -> {
                val lt = easeOutQuintM(clamp01(p / 0.34f))
                val s = 0.90f + 0.10f * lt
                Triple(s, s, 0f)
            }
        }

        val sheenProgress = when (effectiveStyle) {
            SplashMotionStyle.SWEEP -> easeInOutCubicM(clamp01((p - 0.54f) / 0.32f))
            SplashMotionStyle.ASSEMBLE -> easeInOutCubicM(clamp01((p - 0.62f) / 0.28f))
            SplashMotionStyle.BLOOM, SplashMotionStyle.RANDOM -> easeInOutCubicM(clamp01((p - 0.58f) / 0.30f))
        }

        withTransform({
            translate(top = logoTy)
            scale(scaleX = logoScaleX, scaleY = logoScaleY, pivot = Offset(w * 0.5f, h * 0.5f))
        }) {
            when (effectiveStyle) {
                SplashMotionStyle.ASSEMBLE -> {
                    val strokeP = easeOutCubicM(clamp01((p - 0.08f) / 0.40f))
                    val fillP = easeOutQuartM(clamp01((p - 0.34f) / 0.34f))
                    val strokeAlpha = clamp01(strokeP * 1.4f * (1f - fillP * 0.85f)) * stageAlpha
                    val strokeWidthPx = max(1.6f, 2.2f * scale)

                    if (strokeAlpha > 0.01f && !reducedMotion) {
                        val pm = PathMeasure()
                        strokePaths.forEachIndexed { idx, sp ->
                            val lt = easeOutCubicM(clamp01((p - (0.06f + idx * 0.03f)) / 0.34f))
                            if (lt > 0.005f) {
                                pm.setPath(sp, false)
                                val seg = Path()
                                pm.getSegment(0f, pm.length * lt, seg, true)
                                drawPath(
                                    path = seg,
                                    brush = glazeBrush,
                                    alpha = strokeAlpha,
                                    style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }
                        }
                    }

                    val effectiveFillAlpha = (if (reducedMotion) 1f else fillP) * stageAlpha
                    if (effectiveFillAlpha > 0.005f) {
                        fillPaths.forEach { fp ->
                            drawPath(path = fp, brush = glazeBrush, alpha = effectiveFillAlpha)
                        }
                    }
                }

                SplashMotionStyle.SWEEP -> {
                    val masterLogoAlpha = clamp01(easeOutQuintM(clamp01((p - 0.12f) / 0.46f)) * 1.25f) * stageAlpha
                    fillPaths.forEachIndexed { idx, fp ->
                        val lt = if (reducedMotion) 1f else easeOutCubicM(clamp01((p - (0.12f + idx * 0.032f)) / 0.32f))
                        val a = lt * masterLogoAlpha
                        if (a > 0.005f) {
                            drawPath(path = fp, brush = glazeBrush, alpha = a)
                        }
                    }
                }

                SplashMotionStyle.BLOOM, SplashMotionStyle.RANDOM -> {
                    val lt = if (reducedMotion) 1f else easeOutQuintM(clamp01(p / 0.34f))
                    val a = lt * stageAlpha
                    if (a > 0.005f) {
                        fillPaths.forEach { fp ->
                            drawPath(path = fp, brush = glazeBrush, alpha = a)
                        }
                    }
                }
            }

            // 细窄斜向金属高光扫过 PETALO 字面（严格裁切在字形内）
            if (!reducedMotion && sheenProgress in 0.01f..0.99f) {
                val combined = Path().apply {
                    fillType = PathFillType.EvenOdd
                    fillPaths.forEach { addPath(it) }
                }
                val bandW = targetW * 0.28f
                val bandStart = ox - bandW * 1.2f + (targetW + bandW * 2.4f) * sheenProgress
                val sheenBrush = Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = 0f),
                    0.42f to Color.White.copy(alpha = 0.16f * stageAlpha),
                    0.50f to Color.White.copy(alpha = 0.72f * stageAlpha),
                    0.58f to Color.White.copy(alpha = 0.16f * stageAlpha),
                    1.00f to Color.White.copy(alpha = 0f),
                    start = Offset(bandStart, oy),
                    end = Offset(bandStart + bandW, oy + targetH),
                )
                clipPath(combined) {
                    drawRect(
                        brush = sheenBrush,
                        topLeft = Offset(ox - 4f, oy - 4f),
                        size = Size(targetW + 8f, targetH + 8f),
                    )
                }
            }
        }
    }
}

private data class SlotAnimTransform(
    val alpha: Float,
    val tx: Float,
    val ty: Float,
    val scale: Float,
)

private inline fun DrawScope.drawMangaSlots(
    bitmaps: List<ImageBitmap?>,
    w: Float,
    h: Float,
    onDarkCanvas: Boolean,
    inkOpacity: Float,
    masterAlpha: Float,
    animForSlot: (MangaCollageSlot) -> SlotAnimTransform,
) {
    val canvasBg = if (onDarkCanvas) Color(0xFF090B10) else Color(0xFFFFFFFF)
    val blend = if (onDarkCanvas) BlendMode.Lighten else BlendMode.Multiply
    val filter = if (onDarkCanvas) DarkMangaColorFilter else LightMangaColorFilter
    val themeMul = if (onDarkCanvas) 0.92f else 1.0f

    for (slot in PetaloMangaCollageSlots) {
        val bmp = bitmaps.getOrNull(slot.tileIndex) ?: continue
        val anim = animForSlot(slot)
        if (anim.alpha <= 0.008f) continue

        val dstLeft = slot.x * w
        val dstTop = slot.y * h
        val dstW = slot.w * w
        val dstH = slot.h * h
        if (dstW < 2f || dstH < 2f) continue

        // 偏上人像防切脸 Cover 裁切（object-fit: cover; object-position: 50% cropBiasY）
        val srcW = bmp.width.toFloat()
        val srcH = bmp.height.toFloat()
        val dstAspect = dstW / dstH
        val srcAspect = srcW / srcH

        val cropW: Float
        val cropH: Float
        val cropX: Float
        val cropY: Float
        if (srcAspect > dstAspect) {
            cropH = srcH
            cropW = srcH * dstAspect
            cropX = (srcW - cropW) * 0.5f
            cropY = 0f
        } else {
            cropW = srcW
            cropH = srcW / dstAspect
            cropX = 0f
            cropY = (srcH - cropH) * slot.cropBiasY
        }

        val finalAlpha = (inkOpacity * themeMul * slot.depth * anim.alpha * masterAlpha).coerceIn(0f, 1f)
        val cx = dstLeft + dstW * 0.5f
        val cy = dstTop + dstH * 0.5f

        withTransform({
            translate(left = anim.tx, top = anim.ty)
            if (anim.scale != 1f) {
                scale(scaleX = anim.scale, scaleY = anim.scale, pivot = Offset(cx, cy))
            }
        }) {
            // 每张分镜自带不透明纸底，避免上下叠格重影，还原干净利落的漫画剪报层次
            drawRect(
                color = canvasBg.copy(alpha = (anim.alpha * masterAlpha).coerceIn(0f, 1f)),
                topLeft = Offset(dstLeft, dstTop),
                size = Size(dstW, dstH),
            )
            drawImage(
                image = bmp,
                srcOffset = IntOffset(cropX.roundToInt().coerceAtLeast(0), cropY.roundToInt().coerceAtLeast(0)),
                srcSize = IntSize(
                    cropW.roundToInt().coerceIn(1, bmp.width),
                    cropH.roundToInt().coerceIn(1, bmp.height),
                ),
                dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
                dstSize = IntSize(dstW.roundToInt().coerceAtLeast(1), dstH.roundToInt().coerceAtLeast(1)),
                alpha = finalAlpha,
                colorFilter = filter,
                blendMode = blend,
            )
        }
    }
}

@Composable
private fun isSplashReducedMotion(): Boolean {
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

/**
 * 设置页「加载与开屏动效」实时试看展台专用循环画布。
 */
@Composable
fun PetaloMangaSplashPreview(
    style: SplashMotionStyle,
    active: Boolean = true,
    onDarkCanvas: Boolean = false,
    replayKey: Int = 0,
    cycleSec: Float = 2.6f,
    modifier: Modifier = Modifier,
) {
    val reduced = isSplashReducedMotion()
    var elapsedSec by remember(style, replayKey) { mutableFloatStateOf(if (reduced) 1.5f else 0f) }

    LaunchedEffect(style, active, replayKey, reduced) {
        if (!active || reduced) {
            elapsedSec = 1.5f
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
    } else if (elapsedSec > cycleSec - 0.32f) {
        ((cycleSec - elapsedSec) / 0.32f).coerceIn(0f, 1f)
    } else {
        (elapsedSec / 0.10f).coerceIn(0f, 1f)
    }

    PetaloMangaSplashStage(
        concreteStyle = if (style == SplashMotionStyle.RANDOM) SplashMotionStyle.ASSEMBLE else style,
        elapsedSec = elapsedSec,
        onDarkCanvas = onDarkCanvas,
        totalDurationSec = 1.5f,
        inkOpacity = 0.22f,
        wordmarkWidthFraction = 0.56f,
        reducedMotion = reduced,
        masterAlpha = masterAlpha,
        modifier = modifier,
    )
}

/**
 * 全屏冷启动开屏覆层（1.5s 完整演绎 + 0.32s 轻盈放大淡出无缝衔接首页；轻触任意处可立即跳过）。
 */
@Composable
fun PetaloMangaLaunchSplashOverlay(
    visible: Boolean,
    onFinish: () -> Unit,
) {
    if (!visible) return
    val colors = LocalManbanColors.current
    val reduced = isSplashReducedMotion()
    val resolvedStyle = remember {
        resolveConcreteSplashStyle(MotionPrefsStore.prefs.value.splashStyle, System.nanoTime())
    }

    val playDurationSec = if (reduced) 0.75f else 1.50f
    val holdSec = if (reduced) 0.10f else 0.18f
    val exitDurationSec = 0.32f
    val totalSec = playDurationSec + holdSec + exitDurationSec

    var elapsedSec by remember(resolvedStyle) { mutableFloatStateOf(0f) }

    LaunchedEffect(resolvedStyle, reduced) {
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val sec = (nowNs - startNs) / 1_000_000_000f
            elapsedSec = sec
            if (sec >= totalSec) {
                onFinish()
                break
            }
        }
    }

    val exitProgress = clamp01((elapsedSec - (playDurationSec + holdSec)) / exitDurationSec)
    val exitEased = easeOutCubicM(exitProgress)
    val overlayAlpha = 1f - exitEased
    val overlayScale = 1f + 0.03f * exitEased

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha
                scaleX = overlayScale
                scaleY = overlayScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onFinish,
            ),
    ) {
        PetaloMangaSplashStage(
            concreteStyle = resolvedStyle,
            elapsedSec = elapsedSec,
            onDarkCanvas = colors.isDark,
            totalDurationSec = playDurationSec,
            inkOpacity = 0.22f,
            wordmarkWidthFraction = 0.70f,
            reducedMotion = reduced,
            masterAlpha = 1f,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
