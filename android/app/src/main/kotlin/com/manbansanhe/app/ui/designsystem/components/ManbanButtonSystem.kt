package com.manbansanhe.app.ui.designsystem.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors

enum class ManbanSecondaryStyle {
    /** Neutral hairline pill with zero shadow — sits calmly beside ManbanBeamButton. */
    BORDERED,
    /** Soft neutral tonal fill with zero border/shadow — ideal for compact inline actions. */
    TONAL,
}

enum class ManbanDangerLevel {
    /** Primary screen entry — low-emphasis red text with >=40dp touch target. */
    QUIET,
    /** Confirmation dialog final action ONLY — solid soft red with white text. */
    CONFIRM,
}

/**
 * Tier 2 · Medium emphasis button (Bordered or Tonal), sharing ManbanBeamButton's
 * CircleShape & 0.975f spring press physics while staying visually lighter than Tier 1.
 */
@Composable
fun ManbanSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ManbanSecondaryStyle = ManbanSecondaryStyle.BORDERED,
    enabled: Boolean = true,
    height: Dp = if (style == ManbanSecondaryStyle.TONAL) 38.dp else 42.dp,
) {
    val colors = LocalManbanColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "secBtnScale",
    )
    val bg = when (style) {
        ManbanSecondaryStyle.BORDERED -> Color.Transparent
        ManbanSecondaryStyle.TONAL -> colors.inputBg
    }
    val borderMod = if (style == ManbanSecondaryStyle.BORDERED) {
        Modifier.border(0.85.dp, colors.cardBorder, CircleShape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.44f
            }
            .clip(CircleShape)
            .background(bg)
            .then(borderMod)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = if (height <= 38.dp) 14.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = if (height <= 38.dp) 12.5.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Tier 3 · Low emphasis plain text button with guaranteed >=40dp touch target.
 */
@Composable
fun ManbanTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color? = null,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = (color ?: colors.textSecondary).copy(alpha = if (enabled) 1f else 0.44f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Role · Destructive button with strict friction hierarchy:
 * - QUIET: low-emphasis red text for first-level screens;
 * - CONFIRM: solid soft red for final confirmation dialogs ONLY.
 */
@Composable
fun ManbanDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    level: ManbanDangerLevel = ManbanDangerLevel.CONFIRM,
    enabled: Boolean = true,
    height: Dp = 44.dp,
) {
    if (level == ManbanDangerLevel.QUIET) {
        ManbanTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            color = BrandColors.Danger,
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "dangerBtnScale",
    )

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .shadow(
                elevation = if (enabled) 4.dp else 0.dp,
                shape = CircleShape,
                ambientColor = BrandColors.Danger.copy(alpha = 0.24f),
                spotColor = BrandColors.Danger.copy(alpha = 0.28f),
            )
            .clip(CircleShape)
            .background(BrandColors.Danger)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
