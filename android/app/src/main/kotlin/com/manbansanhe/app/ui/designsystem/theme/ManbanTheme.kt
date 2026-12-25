package com.manbansanhe.app.ui.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Theme

object BrandColors {
    val Jm = Color(0xFFF97316)
    val Pica = Color(0xFFEC4899)
    val Eh = Color(0xFF10B981)
    val Ex = Color(0xFF047857)

    val Ink = Color(0xFF475ACF)
    val Rose = Color(0xFFD33A75)
    val Pine = Color(0xFF087D69)
    val Amber = Color(0xFFB95617)
    val Wisteria = Color(0xFF8050BD)

    val Danger = Color(0xFFEF4444)
    val DangerDark = Color(0xFFDC2626)
    val Warning = Color(0xFFD97706)
    val Success = Color(0xFF10B981)
    val SwitchGreen = Color(0xFF10B981)

    val WoodfishBg = Color(0xFF30231D)
    val WoodfishBody = Color(0xFFE6B781)
    val WoodfishGroove = Color(0xFF4A3227)
    val WoodfishMallet = Color(0xFFF4D7A9)
}

@Immutable
data class ManbanColors(
    val isDark: Boolean,
    val lightFrost: Boolean,
    val screenBg: Color,
    val cardBg: Color,
    val cardSolid: Color,
    val cardBorder: Color,
    val glassBg: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val headerStuckBg: Color,
    val headerHairline: Color,
    val dockBg: Color,
    val dockBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val divider: Color,
    val inputBg: Color,
    val pillActiveBg: Color,
    val pillActiveText: Color,
    val accent: Color,
    val accentSoft: Color,
)

val LocalManbanColors = staticCompositionLocalOf {
    buildManbanColors(dark = false, palette = Palette.INK, lightFrost = false)
}

fun Palette.accentColor(dark: Boolean): Color = when (this) {
    Palette.INK -> if (dark) Color(0xFF7B8DF6) else BrandColors.Ink
    Palette.ROSE -> if (dark) Color(0xFFF472A8) else BrandColors.Rose
    Palette.PINE -> if (dark) Color(0xFF34D399) else BrandColors.Pine
    Palette.AMBER -> if (dark) Color(0xFFFB923C) else BrandColors.Amber
    Palette.WISTERIA -> if (dark) Color(0xFFA78BFA) else BrandColors.Wisteria
}

fun Source.brandColor(isEx: Boolean = false): Color = when (this) {
    Source.JM -> BrandColors.Jm
    Source.PICA -> BrandColors.Pica
    Source.EH -> if (isEx) BrandColors.Ex else BrandColors.Eh
}

fun Source.shortNameZh(): String = when (this) {
    Source.JM -> "JM"
    Source.PICA -> "哔咔"
    Source.EH -> "E站"
}

fun Source.fullNameZh(isEx: Boolean = false): String = when (this) {
    Source.JM -> "JM天堂"
    Source.PICA -> "哔咔"
    Source.EH -> if (isEx) "Ex站" else "E站"
}

fun Source.stageNameZh(isEx: Boolean = false): String = when (this) {
    Source.JM -> "JM天堂"
    Source.PICA -> "哔咔漫画"
    Source.EH -> if (isEx) "ExHentai" else "E站"
}

fun buildManbanColors(dark: Boolean, palette: Palette, lightFrost: Boolean): ManbanColors {
    val accent = palette.accentColor(dark)
    return if (dark) {
        ManbanColors(
            isDark = true,
            lightFrost = lightFrost,
            screenBg = Color(0xFF0B0F19),
            cardBg = if (lightFrost) Color(0xFF161C2A) else Color(0xE0181E2C),
            cardSolid = Color(0xFF161C2A),
            cardBorder = Color(0x1CFFFFFF),
            glassBg = if (lightFrost) Color(0xF5161C2A) else Color(0xB81A2030),
            glassStrong = if (lightFrost) Color(0xFF121824) else Color(0xF7161C2A),
            glassBorder = Color(0x24FFFFFF),
            headerStuckBg = if (lightFrost) Color(0xFA0B0F19) else Color(0xF20B0F19),
            headerHairline = Color(0x14FFFFFF),
            dockBg = if (lightFrost) Color(0xFF141A28) else Color(0xF5141A28),
            dockBorder = Color(0x21FFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF78889D),
            divider = Color(0x17FFFFFF),
            inputBg = Color(0x14FFFFFF),
            pillActiveBg = Color(0xFFFFFFFF),
            pillActiveText = Color(0xFF0F172A),
            accent = accent,
            accentSoft = accent.copy(alpha = 0.20f),
        )
    } else {
        ManbanColors(
            isDark = false,
            lightFrost = lightFrost,
            screenBg = Color(0xFFF3F5F9),
            cardBg = if (lightFrost) Color(0xFFFFFFFF) else Color(0xF2FFFFFF),
            cardSolid = Color(0xFFFFFFFF),
            cardBorder = Color(0xEBFFFFFF),
            glassBg = if (lightFrost) Color(0xF0FFFFFF) else Color(0xB8FFFFFF),
            glassStrong = if (lightFrost) Color(0xFFFFFFFF) else Color(0xFCFFFFFF),
            glassBorder = Color(0xF5FFFFFF),
            headerStuckBg = if (lightFrost) Color(0xFCF3F5F9) else Color(0xF5F3F5F9),
            headerHairline = Color(0x120F172A),
            dockBg = if (lightFrost) Color(0xFFFFFFFF) else Color(0xFAFFFFFF),
            dockBorder = Color(0xF5FFFFFF),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            textMuted = Color(0xFF64748B),
            divider = Color(0x140F172A),
            inputBg = Color(0x0E0F172A),
            pillActiveBg = Color(0xFF0F172A),
            pillActiveText = Color(0xFFFFFFFF),
            accent = accent,
            accentSoft = accent.copy(alpha = 0.12f),
        )
    }
}

@Composable
fun ManbanTheme(
    theme: Theme,
    palette: Palette,
    lightFrost: Boolean,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (theme) {
        Theme.LIGHT -> false
        Theme.DARK -> true
        Theme.SYSTEM -> systemDark
    }
    val colors = buildManbanColors(dark = dark, palette = palette, lightFrost = lightFrost)
    val materialScheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            background = colors.screenBg,
            onBackground = colors.textPrimary,
            surface = colors.cardSolid,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.inputBg,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.divider,
            error = BrandColors.Danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            background = colors.screenBg,
            onBackground = colors.textPrimary,
            surface = colors.cardSolid,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.inputBg,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.divider,
            error = BrandColors.Danger,
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalManbanColors provides colors) {
        MaterialTheme(colorScheme = materialScheme, content = content)
    }
}
