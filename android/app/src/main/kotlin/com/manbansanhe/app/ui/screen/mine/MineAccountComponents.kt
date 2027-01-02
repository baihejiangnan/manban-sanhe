package com.manbansanhe.app.ui.screen.mine

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceAccount
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.manbansanhe.app.ui.designsystem.theme.brandColor

/* ============================================================================
   ACCOUNT PETALS STAGE CARD — 1:1 PORT OF proto.css:2093-2375 & 07_mine_home.png
   ============================================================================ */

private val OvalPetalShape = GenericShape { size, _ ->
    addOval(Rect(0f, 0f, size.width, size.height))
}

@Composable
internal fun AccountStageCard(
    bloomed: Boolean,
    accounts: Map<Source, SourceAccount>,
    includedMap: Map<Source, Boolean>,
    isEx: Boolean,
    onToggleBloom: () -> Unit,
    onTapSource: (Source) -> Unit,
) {
    val colors = LocalManbanColors.current
    val density = LocalDensity.current

    val cardHeight by animateDpAsState(
        targetValue = if (bloomed) 192.dp else 72.dp,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "stageHeight",
    )
    val cardRadius by animateDpAsState(
        targetValue = if (bloomed) 24.dp else 22.dp,
        animationSpec = tween(300),
        label = "stageRadius",
    )
    val arcSize by animateDpAsState(
        targetValue = if (bloomed) 84.dp else 72.dp,
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "arcSize",
    )
    val bloomProgress by animateFloatAsState(
        targetValue = if (bloomed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bloomProg",
    )

    val jmAcc = accounts[Source.JM]!!
    val picaAcc = accounts[Source.PICA]!!
    val ehAcc = accounts[Source.EH]!!
    val jmEnabled = includedMap[Source.JM] ?: true
    val picaEnabled = includedMap[Source.PICA] ?: false
    val ehEnabled = includedMap[Source.EH] ?: false
    val enabledCount = listOf(jmEnabled, picaEnabled, ehEnabled).count { it }

    val cardShape = RoundedCornerShape(cardRadius)
    val cardBgBrush = if (colors.isDark) {
        Brush.linearGradient(listOf(Color(0xDC1E2638), Color(0xBD121826)))
    } else {
        Brush.linearGradient(listOf(Color(0xEBFFFFFF), Color(0xBDFFFFFF)))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .shadow(
                elevation = if (colors.isDark) 10.dp else 8.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
            )
            .clip(cardShape)
            .background(cardBgBrush)
            .border(1.dp, colors.cardBorder, cardShape)
            .clickable(
                enabled = !bloomed,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleBloom,
            ),
    ) {
        val stageW = maxWidth

        // 3-point soft ambient radial wash matching .stage-ambient (动态跟随 4 套品牌三原色预设)
        val jmCol = BrandColors.Jm
        val picaCol = BrandColors.Pica
        val ehCol = Source.EH.brandColor(isEx)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(jmCol.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.20f),
                    radius = size.width * 0.48f,
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.84f, size.height * 0.20f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(picaCol.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(size.width * 0.72f, size.height * 0.62f),
                    radius = size.width * 0.48f,
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.72f, size.height * 0.62f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ehCol.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.46f, size.height * 0.90f),
                    radius = size.width * 0.46f,
                ),
                radius = size.width * 0.46f,
                center = Offset(size.width * 0.46f, size.height * 0.90f),
            )
        }

        // Compact 72dp Collapsed Summary Strip (3 Live Mini Status Pills + Chevron)
        if (bloomProgress < 0.9f) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 82.dp, end = 12.dp)
                    .alpha((1f - bloomProgress * 1.4f).coerceIn(0f, 1f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Spacer(modifier = Modifier.weight(1f))
                MiniAccountChip("JM", BrandColors.Jm, enabled = jmEnabled, loggedIn = jmAcc.loggedIn)
                MiniAccountChip("哔咔", BrandColors.Pica, enabled = picaEnabled, loggedIn = picaAcc.loggedIn)
                MiniAccountChip(if (isEx) "Ex站" else "E站", Source.EH.brandColor(isEx), enabled = ehEnabled, loggedIn = ehAcc.loggedIn)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CHEVRON_DOWN, colors.textSecondary, size = 13.dp)
                }
            }
        }

        // 3 片无白边液态玻璃椭圆花瓣：已启用呈现琉璃光泽，已停用呈现柔雾去饱和态（不展示用户名，去掉写死的分流1）
        if (bloomProgress > 0.02f) {
            val scaleFactor = (stageW.value / 362f).coerceIn(0.86f, 1.15f)
            fun petalSub(acc: SourceAccount, enabled: Boolean, suffix: String? = null): String {
                val base = when {
                    acc.loggedIn && enabled -> "已登录"
                    acc.loggedIn && !enabled -> "未启用"
                    !acc.loggedIn && enabled -> "未登录"
                    else -> "未登录  ·  未启用"
                }
                return if (!suffix.isNullOrBlank() && (acc.loggedIn || enabled)) "$base  ·  $suffix" else base
            }
            val petals = listOf(
                GlassPetalSpec(
                    source = Source.JM,
                    title = "JM天堂",
                    sub = petalSub(jmAcc, jmEnabled),
                    online = jmAcc.loggedIn,
                    enabled = jmEnabled,
                    color = jmCol,
                    widthDp = 240f * scaleFactor,
                    heightDp = 56f,
                    offsetXDp = 62f * scaleFactor,
                    offsetYDp = 8f,
                    angleDeg = 1.5f,
                    rightInsetDp = 22f,
                ),
                GlassPetalSpec(
                    source = Source.PICA,
                    title = "哔咔漫画",
                    sub = petalSub(picaAcc, picaEnabled),
                    online = picaAcc.loggedIn,
                    enabled = picaEnabled,
                    color = picaCol,
                    widthDp = 226f * scaleFactor,
                    heightDp = 56f,
                    offsetXDp = 50f * scaleFactor,
                    offsetYDp = 34f,
                    angleDeg = 18.5f,
                    rightInsetDp = 24f,
                ),
                GlassPetalSpec(
                    source = Source.EH,
                    title = if (isEx) "ExHentai" else "E站",
                    sub = petalSub(ehAcc, ehEnabled, suffix = if (isEx) "里站" else "表站"),
                    online = ehAcc.loggedIn,
                    enabled = ehEnabled,
                    color = ehCol,
                    widthDp = 198f * scaleFactor,
                    heightDp = 54f,
                    offsetXDp = 38f * scaleFactor,
                    offsetYDp = 54f,
                    angleDeg = 33.5f,
                    rightInsetDp = 26f,
                ),
            )
            petals.forEach { spec ->
                GlassPetalBody(spec = spec, progress = bloomProgress) { onTapSource(spec.source) }
            }
            petals.forEachIndexed { idx, spec ->
                GlassPetalLabel(spec = spec, progress = bloomProgress, index = idx) { onTapSource(spec.source) }
            }
        }

        // Top-Left Quarter-Circle Frosted Arc Trigger + 3 Brand Status Arcs
        val arcShape = RoundedCornerShape(bottomEndPercent = 100)
        val arcBg = if (colors.isDark) {
            Brush.linearGradient(listOf(Color(0xEB2E3852), Color(0xB31A2132)))
        } else {
            Brush.linearGradient(listOf(Color(0xF0FFFFFF), Color(0x8FFFFFFF)))
        }
        Box(
            modifier = Modifier
                .size(arcSize)
                .shadow(
                    elevation = 8.dp,
                    shape = arcShape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                )
                .clip(arcShape)
                .background(arcBg)
                .clickable(onClick = onToggleBloom),
        ) {
            // 3 curved colored arc segments hugging the quarter-circle edge
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = with(density) { 2.5.dp.toPx() }
                val r = size.width - pad
                val ovalTopLeft = Offset(-r, -r)
                val ovalSize = Size(r * 2f, r * 2f)
                val sw = with(density) { 3.5.dp.toPx() }
                // Top-right arc: JM orange (2°..27°)
                drawArc(
                    color = BrandColors.Jm.copy(alpha = if (jmEnabled) 1f else 0.20f),
                    startAngle = 2f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Mid arc: Pica pink (32°..57°)
                drawArc(
                    color = BrandColors.Pica.copy(alpha = if (picaEnabled) 1f else 0.20f),
                    startAngle = 32f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Bottom-left arc: EH emerald (62°..88°)
                drawArc(
                    color = Source.EH.brandColor(isEx).copy(alpha = if (ehEnabled) 1f else 0.20f),
                    startAngle = 62f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }

            Column(
                modifier = Modifier.padding(start = 11.dp, top = if (bloomed) 11.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                if (bloomed) {
                    Text("×", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, lineHeight = 11.sp)
                    Text("收起", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 13.sp)
                } else {
                    Text("展开", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 13.sp)
                }
                Text(
                    text = "$enabledCount/3 启用",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    lineHeight = 11.sp,
                )
            }
        }
    }
}

private data class GlassPetalSpec(
    val source: Source,
    val title: String,
    val sub: String,
    val online: Boolean,
    val enabled: Boolean,
    val color: Color,
    val widthDp: Float,
    val heightDp: Float,
    val offsetXDp: Float,
    val offsetYDp: Float,
    val angleDeg: Float,
    val rightInsetDp: Float,
)

@Composable
private fun GlassPetalBody(
    spec: GlassPetalSpec,
    progress: Float,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val neutralMist = if (colors.isDark) Color(0xFF475066) else Color(0xFF9EA6B8)
    val color = if (spec.enabled) spec.color else lerp(neutralMist, spec.color, 0.16f)
    val pivotFracX = 10f / spec.widthDp
    Box(
        modifier = Modifier
            .offset(x = spec.offsetXDp.dp, y = spec.offsetYDp.dp)
            .size(width = spec.widthDp.dp, height = spec.heightDp.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(pivotFracX, 0.5f)
                rotationZ = spec.angleDeg
                translationX = (1f - progress) * -44f
                scaleX = 0.42f + 0.58f * progress
                scaleY = 0.42f + 0.58f * progress
                alpha = progress.coerceIn(0f, 1f) * (if (spec.enabled) 1f else 0.72f)
            }
            .shadow(
                elevation = if (spec.enabled) (if (colors.isDark) 10.dp else 7.dp) else 2.dp,
                shape = OvalPetalShape,
                ambientColor = color.copy(alpha = if (spec.enabled) 0.20f else 0.08f),
                spotColor = color.copy(alpha = if (spec.enabled) 0.24f else 0.08f),
            )
            .clip(OvalPetalShape)
            // 无白边液态玻璃质感：启用态琉璃流光，停用态柔雾去饱和
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.linearGradient(
                        colors = if (spec.enabled) {
                            listOf(
                                color.copy(alpha = if (colors.isDark) 0.20f else 0.12f),
                                color.copy(alpha = if (colors.isDark) 0.34f else 0.24f),
                                color.copy(alpha = if (colors.isDark) 0.48f else 0.38f),
                            )
                        } else {
                            listOf(
                                color.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                                color.copy(alpha = if (colors.isDark) 0.20f else 0.15f),
                                color.copy(alpha = if (colors.isDark) 0.26f else 0.20f),
                            )
                        },
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                val hc = Offset(w * 0.42f, h * 0.18f)
                scale(scaleX = 1f, scaleY = 0.32f, pivot = hc) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(
                                Color.White.copy(alpha = if (spec.enabled) (if (colors.isDark) 0.14f else 0.38f) else 0.12f),
                                Color.Transparent,
                            ),
                            center = hc,
                            radius = w * 0.46f,
                        ),
                        radius = w * 0.46f,
                        center = hc,
                    )
                }
                val dc = Offset(w * 0.80f, h * 1.0f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(
                            color.copy(alpha = if (spec.enabled) (if (colors.isDark) 0.30f else 0.20f) else 0.08f),
                            Color.Transparent,
                        ),
                        center = dc,
                        radius = w * 0.36f,
                    ),
                    radius = w * 0.36f,
                    center = dc,
                )
            }
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.30f),
                    0.5f to color.copy(alpha = 0.10f),
                    1f to color.copy(alpha = if (colors.isDark) 0.40f else 0.28f),
                ),
                shape = OvalPetalShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}

@Composable
private fun GlassPetalLabel(
    spec: GlassPetalSpec,
    progress: Float,
    index: Int,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val rad = Math.toRadians(spec.angleDeg.toDouble())
    val cosR = cos(rad).toFloat()
    val sinR = sin(rad).toFloat()
    val labelAlpha = ((progress - 0.35f - index * 0.08f) / 0.5f).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier
            .layout { measurable, _ ->
                val p = measurable.measure(androidx.compose.ui.unit.Constraints())
                layout(p.width, p.height) {
                    val pivotX = (spec.offsetXDp + 10f).dp.toPx()
                    val pivotY = (spec.offsetYDp + spec.heightDp / 2f).dp.toPx()
                    val rightDist = (spec.widthDp - 10f - spec.rightInsetDp).dp.toPx()
                    val centerDist = rightDist - p.width / 2f
                    val cx = pivotX + centerDist * cosR
                    val cy = pivotY + centerDist * sinR
                    p.place((cx - p.width / 2f).roundToInt(), (cy - p.height / 2f).roundToInt())
                }
            }
            .graphicsLayer {
                alpha = labelAlpha
                translationX = (1f - labelAlpha) * -14f
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 1.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (spec.enabled) spec.color else Color.Transparent)
                    .border(
                        width = if (spec.enabled) 0.dp else 1.5.dp,
                        color = if (spec.enabled) Color.Transparent else colors.textMuted.copy(alpha = 0.60f),
                        shape = CircleShape,
                    ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = spec.title,
                color = if (spec.enabled) colors.textPrimary else colors.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = spec.sub,
            color = if (spec.enabled) colors.textSecondary else colors.textMuted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 13.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniAccountChip(label: String, color: Color, enabled: Boolean, loggedIn: Boolean) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (enabled) color.copy(alpha = if (colors.isDark) 0.22f else 0.12f) else colors.inputBg)
            .border(1.dp, if (enabled) color.copy(alpha = 0.30f) else colors.divider, CircleShape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (enabled) color else Color.Transparent)
                .border(
                    1.5.dp,
                    if (enabled) Color.Transparent else if (loggedIn) color.copy(alpha = 0.45f) else colors.textMuted.copy(alpha = 0.50f),
                    CircleShape,
                ),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) colors.textPrimary else colors.textMuted,
            maxLines = 1,
        )
    }
}
