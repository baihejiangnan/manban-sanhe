package com.manbansanhe.app.ui.designsystem.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors

enum class ManbanIconKey {
    EXPLORE, BOOKSHELF, MINE,
    SEARCH, BACK, CHEVRON_LEFT, CHEVRON_RIGHT, CHEVRON_DOWN,
    FILTER, SLIDERS, CATEGORY_DROP, CLOSE, CHECK, MORE,
    EYE, EYE_OFF, SUN, MOON,
    STAR, STAR_FILLED, DOWNLOAD, PAUSE, PLAY, TRASH, EXPORT,
    COMMENTS, TAGS, SETTINGS, ABOUT,
    THEME, ICON_STYLE, COLUMNS, GLASS,
    MOTION, SPLASH, VOLUME, CLIPBOARD,
    SOURCES, HOTFIX, SLOW_NET,
    LOCK, DISGUISE, SHIELD, BG_GUARD, FLAG_SECURE,
    BACKUP, PATH, CLEAR_CACHE,
    BOOK, TOC, SWITCH_SOURCE, DIAL_RULER, REFRESH,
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
    size: Dp = 26.dp,
) {
    val outlineColor = if (active) Color(0xFF0F172A) else tint
    val isDark = LocalManbanColors.current.isDark
    val activeStroke = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 28f
        val sy = this.size.height / 28f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        val sw = 1.5f * sx

        if (active && showBackToTop) {
            // bnav-top-badge: 3-petal upward arrow!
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
            drawPath(shaft, BrandColors.Pica, style = Fill)
            drawPath(shaft, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
            drawPath(leftWing, BrandColors.Jm, style = Fill)
            drawPath(leftWing, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
            drawPath(rightWing, BrandColors.Eh, style = Fill)
            drawPath(rightWing, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
            return@Canvas
        }

        if (active) {
            // Speed trails bottom-left (orange & pink)
            drawLine(BrandColors.Jm, p(1.8f, 22.8f), p(6.0f, 19.3f), strokeWidth = 2.2f * sx, cap = StrokeCap.Round)
            drawLine(BrandColors.Pica, p(4.4f, 25.4f), p(7.8f, 22.4f), strokeWidth = 2.2f * sx, cap = StrokeCap.Round)

            // 3 blooming petals
            val petalJm = Path().apply {
                moveTo(14.2f * sx, 22.8f * sy)
                cubicTo(8.2f * sx, 21.8f * sy, 3.8f * sx, 16.8f * sy, 4.4f * sx, 12.1f * sy)
                cubicTo(4.9f * sx, 9.1f * sy, 8.6f * sx, 9.0f * sy, 11.8f * sx, 12.9f * sy)
                cubicTo(13.5f * sx, 15.0f * sy, 14.4f * sx, 18.8f * sy, 14.2f * sx, 22.8f * sy)
                close()
            }
            val petalPica = Path().apply {
                moveTo(14.2f * sx, 22.2f * sy)
                cubicTo(10.4f * sx, 17.4f * sy, 10.0f * sx, 9.8f * sy, 11.6f * sx, 5.4f * sy)
                cubicTo(12.4f * sx, 3.2f * sy, 16.0f * sx, 3.2f * sy, 16.8f * sx, 5.4f * sy)
                cubicTo(18.4f * sx, 9.8f * sy, 18.0f * sx, 17.4f * sy, 14.2f * sx, 22.2f * sy)
                close()
            }
            val petalEh = Path().apply {
                moveTo(14.2f * sx, 22.8f * sy)
                cubicTo(14.0f * sx, 18.8f * sy, 14.9f * sx, 15.0f * sy, 16.6f * sx, 12.9f * sy)
                cubicTo(19.8f * sx, 9.0f * sy, 23.5f * sx, 9.1f * sy, 24.0f * sx, 12.1f * sy)
                cubicTo(24.6f * sx, 16.8f * sy, 20.2f * sx, 21.8f * sy, 14.2f * sx, 22.8f * sy)
                close()
            }
            drawPath(petalJm, BrandColors.Jm, style = Fill)
            drawPath(petalJm, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
            drawPath(petalPica, BrandColors.Pica, style = Fill)
            drawPath(petalPica, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))
            drawPath(petalEh, BrandColors.Eh, style = Fill)
            drawPath(petalEh, activeStroke, style = Stroke(sw, join = StrokeJoin.Round))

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
            // Muted outline + trails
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

@Composable
fun BottomNavBookshelfIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val isDark = LocalManbanColors.current.isDark
    val strokeColor = if (active) (if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)) else tint

    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 28f
        val sy = this.size.height / 28f
        val sw = 1.9f * sx

        if (active) {
            // Comic panel tints inside book cover
            drawRoundRect(BrandColors.Jm.copy(alpha = 0.14f), Offset(6f * sx, 5.6f * sy), Size(14.8f * sx, 14.2f * sy), CornerRadius(3f * sx))
            drawRoundRect(BrandColors.Pica.copy(alpha = 0.24f), Offset(7.8f * sx, 7.2f * sy), Size(5.2f * sx, 5.2f * sy), CornerRadius(1.2f * sx))
            drawRoundRect(BrandColors.Pica.copy(alpha = 0.45f), Offset(7.8f * sx, 7.2f * sy), Size(5.2f * sx, 5.2f * sy), CornerRadius(1.2f * sx), style = Stroke(0.9f * sx))
            drawRoundRect(BrandColors.Eh.copy(alpha = 0.24f), Offset(14.2f * sx, 7.2f * sy), Size(4.8f * sx, 5.2f * sy), CornerRadius(1.2f * sx))
            drawRoundRect(BrandColors.Eh.copy(alpha = 0.48f), Offset(14.2f * sx, 7.2f * sy), Size(4.8f * sx, 5.2f * sy), CornerRadius(1.2f * sx), style = Stroke(0.9f * sx))
            // Right bookmark tab kicking out
            drawRoundRect(BrandColors.Eh, Offset(21.4f * sx, 10.4f * sy), Size(3.4f * sx, 4.8f * sy), CornerRadius(1.4f * sx))
            drawRoundRect(strokeColor, Offset(21.4f * sx, 10.4f * sy), Size(3.4f * sx, 4.8f * sy), CornerRadius(1.4f * sx), style = Stroke(1.4f * sx))
            // Orange smile arc
            val smile = Path().apply {
                moveTo(10.8f * sx, 15.2f * sy)
                quadraticTo(13.4f * sx, 17.5f * sy, 16.0f * sx, 15.2f * sy)
            }
            drawPath(smile, BrandColors.Jm, style = Stroke(2.1f * sx, cap = StrokeCap.Round))
        } else {
            drawLine(tint.copy(alpha = 0.55f), Offset(8.6f * sx, 9.6f * sy), Offset(18.2f * sx, 9.6f * sy), strokeWidth = 1.5f * sx, cap = StrokeCap.Round)
        }

        // Main rounded book outline + bottom lip
        drawRoundRect(strokeColor, Offset(5.2f * sx, 4.8f * sy), Size(16.4f * sx, 18.4f * sy), CornerRadius(4.2f * sx), style = Stroke(sw))
        drawLine(strokeColor, Offset(5.6f * sx, 19.6f * sy), Offset(21.2f * sx, 19.6f * sy), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun BottomNavMineIcon(
    active: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val isDark = LocalManbanColors.current.isDark
    val strokeColor = if (active) (if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)) else tint

    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 28f
        val sy = this.size.height / 28f
        val sw = 1.9f * sx

        if (active) {
            // Floating top-right dual particles (orange heart + green dot)
            val heartParticle = Path().apply {
                moveTo(22.2f * sx, 6.8f * sy)
                cubicTo(22.2f * sx, 5.6f * sy, 23.7f * sx, 5.2f * sy, 24.3f * sx, 6.2f * sy)
                cubicTo(24.9f * sx, 5.2f * sy, 26.4f * sx, 5.6f * sy, 26.4f * sx, 6.8f * sy)
                cubicTo(26.4f * sx, 8.1f * sy, 24.3f * sx, 9.4f * sy, 24.3f * sx, 9.4f * sy)
                cubicTo(24.3f * sx, 9.4f * sy, 22.2f * sx, 8.1f * sy, 22.2f * sx, 6.8f * sy)
                close()
            }
            drawPath(heartParticle, BrandColors.Jm, style = Fill)
            drawCircle(BrandColors.Eh, 1.4f * sx, Offset(20.4f * sx, 4.0f * sy))
        }

        // Cute speech-bubble face silhouette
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
        drawPath(face, strokeColor, style = Stroke(sw, join = StrokeJoin.Round))

        if (active) {
            // Left dot eye
            drawCircle(strokeColor, 1.45f * sx, Offset(10.4f * sx, 12.5f * sy))
            // Right pink heart eye
            val rightHeart = Path().apply {
                moveTo(14.7f * sx, 11.9f * sy)
                cubicTo(14.7f * sx, 11.0f * sy, 15.8f * sx, 10.7f * sy, 16.3f * sx, 11.4f * sy)
                cubicTo(16.8f * sx, 10.7f * sy, 17.9f * sx, 11.0f * sy, 17.9f * sx, 11.9f * sy)
                cubicTo(17.9f * sx, 12.9f * sy, 16.3f * sx, 14.0f * sy, 16.3f * sx, 14.0f * sy)
                cubicTo(16.3f * sx, 14.0f * sy, 14.7f * sx, 12.9f * sy, 14.7f * sx, 11.9f * sy)
                close()
            }
            drawPath(rightHeart, BrandColors.Pica, style = Fill)
            // Wide laughing mouth
            val mouth = Path().apply {
                moveTo(9.9f * sx, 15.8f * sy)
                quadraticTo(13.5f * sx, 20.0f * sy, 17.1f * sx, 15.8f * sy)
                close()
            }
            drawPath(mouth, BrandColors.Jm.copy(alpha = 0.28f), style = Fill)
            drawPath(mouth, strokeColor, style = Stroke(1.65f * sx, join = StrokeJoin.Round))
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
                    drawPath(star, BrandColors.Jm)
                    drawPath(star, Color(0xFFC2410C), style = Stroke(1.35f * sx, join = StrokeJoin.Round))
                    drawCircle(Color(0xFFFFEDD5), 2.0f * sx, Offset(11f * sx, 11.2f * sy))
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
                    drawCircle(BrandColors.Pica, 7.5f * sx, Offset(11f * sx, 11f * sy))
                    drawCircle(Color(0xFFBE185D), 7.5f * sx, Offset(11f * sx, 11f * sy), style = Stroke(1.35f * sx))
                    drawPath(hands, Color.White, style = Stroke(1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                    drawCircle(tint, 7.5f * sx, Offset(11f * sx, 11f * sy), style = Stroke(1.75f * sx))
                    drawPath(hands, tint, style = Stroke(1.75f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            "downloaded" -> {
                if (active) {
                    drawRoundRect(BrandColors.Eh, Offset(4.0f * sx, 4.2f * sy), Size(14f * sx, 14f * sy), CornerRadius(4.2f * sx))
                    drawRoundRect(Color(0xFF047857), Offset(4.0f * sx, 4.2f * sy), Size(14f * sx, 14f * sy), CornerRadius(4.2f * sx), style = Stroke(1.35f * sx))
                    val chk = Path().apply {
                        moveTo(7.6f * sx, 11.2f * sy)
                        lineTo(10.2f * sx, 13.8f * sy)
                        lineTo(14.6f * sx, 8.8f * sy)
                    }
                    drawPath(chk, Color.White, style = Stroke(2.0f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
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
   3. SETTINGS ROW ICON BADGE (EXACT 3 STYLES: 磨砂浮雕 / 磨砂浮雕三原色 / 深岩灰极简)
   ============================================================================ */

private fun iconPalettePair(key: ManbanIconKey, style: Icons): Pair<Color, Color> {
    if (style == Icons.BASALT) return Color(0xFF475569) to Color(0xFF94A3B8)
    if (style == Icons.TRI_COLOR) {
        return when (key) {
            ManbanIconKey.COMMENTS, ManbanIconKey.ABOUT, ManbanIconKey.THEME,
            ManbanIconKey.MOTION, ManbanIconKey.GLASS, ManbanIconKey.SHIELD,
            ManbanIconKey.SLOW_NET, ManbanIconKey.VOLUME -> Color(0xFFEC4899) to Color(0xFFF472B6)
            ManbanIconKey.DISGUISE, ManbanIconKey.ICON_STYLE, ManbanIconKey.CLIPBOARD,
            ManbanIconKey.COLUMNS, ManbanIconKey.LOCK, ManbanIconKey.BG_GUARD,
            ManbanIconKey.SOURCES, ManbanIconKey.PATH -> Color(0xFF10B981) to Color(0xFF34D399)
            else -> Color(0xFFF97316) to Color(0xFFFB923C)
        }
    }
    // Icons.FROST (磨砂浮雕 — exact ICON_PALETTE_GLASS colors from proto.js:7145)
    return when (key) {
        ManbanIconKey.COMMENTS, ManbanIconKey.ICON_STYLE, ManbanIconKey.MOTION, ManbanIconKey.GLASS -> Color(0xFF7C3AED) to Color(0xFFA78BFA)
        ManbanIconKey.TAGS, ManbanIconKey.SPLASH, ManbanIconKey.HOTFIX, ManbanIconKey.SLOW_NET -> Color(0xFFEA580C) to Color(0xFFFB923C)
        ManbanIconKey.SETTINGS, ManbanIconKey.COLUMNS -> Color(0xFF2563EB) to Color(0xFF60A5FA)
        ManbanIconKey.ABOUT, ManbanIconKey.CLIPBOARD, ManbanIconKey.BACKUP -> Color(0xFF0284C7) to Color(0xFF38BDF8)
        ManbanIconKey.THEME, ManbanIconKey.FLAG_SECURE -> Color(0xFF4F46E5) to Color(0xFF818CF8)
        ManbanIconKey.VOLUME, ManbanIconKey.SHIELD -> Color(0xFFDB2777) to Color(0xFFF472B6)
        ManbanIconKey.CLEAR_CACHE, ManbanIconKey.TRASH -> Color(0xFFDC2626) to Color(0xFFF87171)
        else -> Color(0xFF059669) to Color(0xFF34D399)
    }
}

@Composable
fun RowIconBadge(
    icon: ManbanIconKey,
    style: Icons,
    modifier: Modifier = Modifier,
    boxSize: Dp = 34.dp,
) {
    val colors = LocalManbanColors.current
    val (lightC, darkC) = iconPalettePair(icon, style)
    val tint = if (colors.isDark) darkC else lightC
    val shape = RoundedCornerShape(10.dp)

    val bgBrush = when {
        style == Icons.BASALT -> Brush.linearGradient(
            listOf(tint.copy(alpha = if (colors.isDark) 0.16f else 0.13f), tint.copy(alpha = if (colors.isDark) 0.16f else 0.13f)),
        )
        colors.isDark -> Brush.linearGradient(
            listOf(lightC.copy(alpha = 0.24f), Color(0xCC0F172A)),
        )
        else -> Brush.linearGradient(
            listOf(lightC.copy(alpha = 0.16f), Color(0xE6FFFFFF)),
        )
    }
    val borderColor = when {
        style == Icons.BASALT -> tint.copy(alpha = if (colors.isDark) 0.26f else 0.22f)
        colors.isDark -> lightC.copy(alpha = 0.34f)
        else -> lightC.copy(alpha = 0.24f)
    }

    Box(
        modifier = modifier
            .size(boxSize)
            .then(
                if (style != Icons.BASALT) Modifier.shadow(
                    elevation = if (colors.isDark) 4.dp else 3.dp,
                    shape = shape,
                    ambientColor = lightC.copy(alpha = 0.28f),
                    spotColor = lightC.copy(alpha = 0.28f),
                ) else Modifier,
            )
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        ManbanGlyph(icon = icon, tint = tint, size = 18.dp, filledHint = true)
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
) {
    Canvas(modifier = modifier.size(size)) {
        drawGlyph(icon, tint, filledHint)
    }
}

private fun DrawScope.drawGlyph(icon: ManbanIconKey, tint: Color, filledHint: Boolean) {
    val sx = size.width / 24f
    val sy = size.height / 24f
    val sw = 1.9f * sx
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val softFill = tint.copy(alpha = if (filledHint) 0.18f else 0f)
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
        ManbanIconKey.EYE -> {
            val eye = Path().apply {
                moveTo(1.8f * sx, 12f * sy)
                cubicTo(5.6f * sx, 4.8f * sy, 18.4f * sx, 4.8f * sy, 22.2f * sx, 12f * sy)
                cubicTo(18.4f * sx, 19.2f * sy, 5.6f * sx, 19.2f * sy, 1.8f * sx, 12f * sy)
                close()
            }
            drawPath(eye, tint, style = stroke)
            drawCircle(tint, 3f * sx, p(12f, 12f), style = stroke)
        }
        ManbanIconKey.EYE_OFF -> {
            val eye = Path().apply {
                moveTo(1.8f * sx, 12f * sy)
                cubicTo(5.6f * sx, 4.8f * sy, 18.4f * sx, 4.8f * sy, 22.2f * sx, 12f * sy)
                cubicTo(18.4f * sx, 19.2f * sy, 5.6f * sx, 19.2f * sy, 1.8f * sx, 12f * sy)
                close()
            }
            drawPath(eye, tint, style = stroke)
            drawCircle(tint, 3f * sx, p(12f, 12f), style = stroke)
            drawLine(tint, p(3f, 3f), p(21f, 21f), strokeWidth = 2.1f * sx, cap = StrokeCap.Round)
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
        ManbanIconKey.SPLASH -> {
            val star = Path().apply {
                moveTo(12f * sx, 3.5f * sy); lineTo(14.2f * sx, 8.8f * sy); lineTo(19.5f * sx, 11f * sy)
                lineTo(14.2f * sx, 13.2f * sy); lineTo(12f * sx, 18.5f * sy); lineTo(9.8f * sx, 13.2f * sy)
                lineTo(4.5f * sx, 11f * sy); lineTo(9.8f * sx, 8.8f * sy); close()
            }
            if (filledHint) drawPath(star, softFill)
            drawPath(star, tint, style = stroke)
            drawCircle(tint, 1.5f * sx, p(18f, 17.5f))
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
        ManbanIconKey.DISGUISE -> {
            if (filledHint) drawRoundRect(softFill, p(3.5f, 3.5f), Size(17f * sx, 17f * sy), CornerRadius(5f * sx))
            drawRoundRect(tint, p(3.5f, 3.5f), Size(17f * sx, 17f * sy), CornerRadius(5f * sx), style = stroke)
            drawCircle(tint, 1.25f * sx, p(9f, 10f))
            drawCircle(tint, 1.25f * sx, p(15f, 10f))
            val sm = Path().apply { moveTo(8.2f * sx, 14.2f * sy); quadraticTo(12f * sx, 17f * sy, 15.8f * sx, 14.2f * sy) }
            drawPath(sm, tint, style = stroke)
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
        ManbanIconKey.CLEAR_CACHE, ManbanIconKey.TRASH -> {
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
        else -> {
            drawCircle(tint, 7f * sx, p(12f, 12f), style = stroke)
        }
    }
}

/* ============================================================================
   5. EMBLEMS (TREFOIL & WOODFISH — EXACT SVG PATHS FROM proto.js:195)
   ============================================================================ */

@Composable
fun TrefoilEmblem(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 48f
        val sy = this.size.height / 48f
        val cx = 24f * sx
        val cy = 24f * sy
        val colors = listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh)
        val angles = listOf(-40f, 0f, 40f)
        for (i in 0..2) {
            val rad = Math.toRadians(angles[i].toDouble())
            val dx = (Math.sin(rad) * 8.5 * sx).toFloat()
            val dy = (-Math.cos(rad) * 8.5 * sy).toFloat()
            drawCircle(colors[i].copy(alpha = 0.88f), 8.2f * sx, Offset(cx + dx, cy + dy))
        }
        drawCircle(Color.White.copy(alpha = 0.92f), 4.2f * sx, Offset(cx, cy))
    }
}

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
