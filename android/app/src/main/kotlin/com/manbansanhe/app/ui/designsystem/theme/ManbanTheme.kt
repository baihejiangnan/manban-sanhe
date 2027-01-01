package com.manbansanhe.app.ui.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.manbansanhe.app.R
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Theme

val HarmonyOsSansFontFamily = FontFamily(
    Font(R.font.harmonyos_sans_sc_regular, FontWeight.Normal),
    Font(R.font.harmonyos_sans_sc_medium, FontWeight.Medium),
    Font(R.font.harmonyos_sans_sc_medium, FontWeight.SemiBold),
    Font(R.font.harmonyos_sans_sc_bold, FontWeight.Bold),
    Font(R.font.harmonyos_sans_sc_bold, FontWeight.ExtraBold),
)

private val BaseTypography = Typography()
val ManbanTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = HarmonyOsSansFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = HarmonyOsSansFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = HarmonyOsSansFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = HarmonyOsSansFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = HarmonyOsSansFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = HarmonyOsSansFontFamily),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = HarmonyOsSansFontFamily),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = HarmonyOsSansFontFamily),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = HarmonyOsSansFontFamily),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = HarmonyOsSansFontFamily),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = HarmonyOsSansFontFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = HarmonyOsSansFontFamily),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = HarmonyOsSansFontFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = HarmonyOsSansFontFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = HarmonyOsSansFontFamily),
)

object BrandColors {
    private var activeSet by mutableStateOf(
        BrandPaletteStore.resolve(BrandPaletteId.APPLE, dark = false, autoNight = true),
    )

    val Jm: Color get() = activeSet.jm
    val Pica: Color get() = activeSet.pica
    val Eh: Color get() = activeSet.eh
    val Ex: Color get() = activeSet.ex
    val ExInk: Color get() = activeSet.exInk

    internal fun apply(set: BrandColorSet) {
        if (activeSet != set) activeSet = set
    }

    val Ink = Color(0xFF2F66D6)
    val Rose = Color(0xFF18181B)
    val Pine = Color(0xFF0F829E)
    val Amber = Color(0xFFA87E2D)
    val Wisteria = Color(0xFF6D54C8)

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
    val glassTier: GlassTier,
    val screenBg: Color,
    val cardBg: Color,
    val cardSolid: Color,
    val cardBorder: Color,
    val glassBg: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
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
    val onAccent: Color,
    val accentSoft: Color,
    val isMonochrome: Boolean,
    val isTriFlow: Boolean = false,
    val isTriFlowNeutral: Boolean = false,
)

val LocalManbanColors = staticCompositionLocalOf {
    buildManbanColors(dark = false, palette = Palette.ROSE, lightFrost = false)
}

fun Palette.accentColor(dark: Boolean): Color = when (this) {
    Palette.INK -> if (dark) Color(0xFF78A6FF) else BrandColors.Ink
    Palette.ROSE -> if (dark) Color(0xFFF4F4F5) else BrandColors.Rose
    Palette.PINE -> if (dark) Color(0xFF5CCEE8) else BrandColors.Pine
    Palette.AMBER -> if (dark) Color(0xFFE0BA68) else BrandColors.Amber
    Palette.WISTERIA -> if (dark) Color(0xFFB19CFF) else BrandColors.Wisteria
}

fun Source.brandColor(isEx: Boolean = false): Color = when (this) {
    Source.JM -> BrandColors.Jm
    Source.PICA -> BrandColors.Pica
    Source.EH -> if (isEx) BrandColors.Ex else BrandColors.Eh
}

/**
 * 60-30-10 调色板控件强调色：
 * - 单色调色板（极简墨白/钴蓝/青瓷/琥珀/紫藤）统一跟随 `colors.accent`，避免满屏撞色；
 * - 三源流光模式返回对应源品牌色。
 */
fun Source.controlAccent(colors: ManbanColors, isEx: Boolean = false): Color =
    if (colors.isMonochrome) colors.accent else brandColor(isEx)

/** 自动根据底色亮度计算高对比度前景色（杜绝深色极简墨白下白底白字） */
fun Color.contrastOnColor(): Color = if (luminance() > 0.62f) Color(0xFF18181B) else Color.White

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

fun buildManbanColors(
    dark: Boolean,
    palette: Palette,
    lightFrost: Boolean,
    accentOverride: Color? = null,
    glassTier: GlassTier = if (lightFrost) GlassTier.SOLID else GlassTier.LIQUID_BLUR,
    isTriFlow: Boolean = false,
    isTriFlowNeutral: Boolean = false,
): ManbanColors {
    val accent = accentOverride ?: palette.accentColor(dark)
    val onAccent = if (accent.luminance() > 0.62f) Color(0xFF18181B) else Color.White
    // 只要未显式开启「跟随平台变色」，全站骨架（Dock/书架Tab/三源滑块/列表图标/标签群）统一保持克制极简秩序，避免 6 色同屏打架
    val isMonochrome = !isTriFlow && accentOverride == null
    val effectiveTier = if (lightFrost) GlassTier.SOLID else glassTier
    return if (dark) {
        ManbanColors(
            isDark = true,
            lightFrost = lightFrost,
            glassTier = effectiveTier,
            screenBg = Color(0xFF0B0D12),
            cardBg = if (lightFrost) Color(0xFF151821) else Color(0xE0151821),
            cardSolid = Color(0xFF151821),
            cardBorder = Color(0x18FFFFFF),
            glassBg = if (lightFrost) Color(0xF5151821) else Color(0xB8181C27),
            glassStrong = if (lightFrost) Color(0xFF12151E) else Color(0xEB151821),
            glassBorder = Color(0x2AFFFFFF),
            glassHighlight = Color(0x36FFFFFF),
            headerStuckBg = if (lightFrost) Color(0xFA0B0D12) else Color(0xE00B0D12),
            headerHairline = Color(0x14FFFFFF),
            dockBg = when (effectiveTier) {
                GlassTier.LIQUID_BLUR -> Color(0x3D10141F)
                GlassTier.TRANSLUCENT -> Color(0x8A141925)
                GlassTier.SOLID -> Color(0xDB151923)
            },
            dockBorder = when (effectiveTier) {
                GlassTier.SOLID -> Color(0x28FFFFFF)
                else -> Color(0x42FFFFFF)
            },
            textPrimary = Color(0xFFF4F4F5),
            textSecondary = Color(0xFFA1A1AA),
            textMuted = Color(0xFF71717A),
            divider = Color(0x16FFFFFF),
            inputBg = Color(0x12FFFFFF),
            pillActiveBg = Color(0xFFF4F4F5),
            pillActiveText = Color(0xFF18181B),
            accent = accent,
            onAccent = onAccent,
            accentSoft = accent.copy(alpha = 0.18f),
            isMonochrome = isMonochrome,
            isTriFlow = isTriFlow,
            isTriFlowNeutral = isTriFlowNeutral,
        )
    } else {
        ManbanColors(
            isDark = false,
            lightFrost = lightFrost,
            glassTier = effectiveTier,
            screenBg = Color(0xFFF6F6F8),
            cardBg = if (lightFrost) Color(0xFFFFFFFF) else Color(0xF5FFFFFF),
            cardSolid = Color(0xFFFFFFFF),
            cardBorder = Color(0x0E18181B),
            glassBg = if (lightFrost) Color(0xF2FFFFFF) else Color(0xBAFFFFFF),
            glassStrong = if (lightFrost) Color(0xFFFFFFFF) else Color(0xF2FFFFFF),
            glassBorder = Color(0x1218181B),
            glassHighlight = Color(0x88FFFFFF),
            headerStuckBg = if (lightFrost) Color(0xFCF6F6F8) else Color(0xE8F6F6F8),
            headerHairline = Color(0x0F18181B),
            dockBg = when (effectiveTier) {
                GlassTier.LIQUID_BLUR -> Color(0x33FFFFFF)
                GlassTier.TRANSLUCENT -> Color(0x88FFFFFF)
                GlassTier.SOLID -> Color(0xDCFFFFFF)
            },
            dockBorder = Color(0x1218181B),
            textPrimary = Color(0xFF18181B),
            textSecondary = Color(0xFF52525B),
            textMuted = Color(0xFF71717A),
            divider = Color(0x1018181B),
            inputBg = Color(0x0A18181B),
            pillActiveBg = Color(0xFF18181B),
            pillActiveText = Color(0xFFFFFFFF),
            accent = accent,
            onAccent = onAccent,
            accentSoft = accent.copy(alpha = 0.11f),
            isMonochrome = isMonochrome,
            isTriFlow = isTriFlow,
            isTriFlowNeutral = isTriFlowNeutral,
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
    val context = LocalContext.current
    BrandPaletteStore.init(context)
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()

    val systemDark = isSystemInDarkTheme()
    val dark = when (theme) {
        Theme.LIGHT -> false
        Theme.DARK -> true
        Theme.SYSTEM -> systemDark
    }
    val resolvedBrand = BrandPaletteStore.resolve(
        id = brandPrefs.paletteId,
        dark = dark,
        autoNight = brandPrefs.autoNightPalette,
    )
    BrandColors.apply(resolvedBrand)

    val effectivePalette = if (brandPrefs.monochromeDefaultActive) Palette.ROSE else palette

    val isTriFlow = brandPrefs.followPlatformAccent
    val isTriFlowNeutral = isTriFlow && brandPrefs.activeSource == null
    // 方案 A（iOS 克制流光）：三源流光开启且处于无单源上下文的中立页时，小控件统一收敛为墨白单色，彻底杜绝旧单色强调色泄漏
    val triFlowNeutralInk = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)

    val followAccent = if (isTriFlow) {
        when (brandPrefs.activeSource) {
            Source.JM -> resolvedBrand.jm
            Source.PICA -> resolvedBrand.pica
            Source.EH -> if (brandPrefs.isExRealm) resolvedBrand.exInk else resolvedBrand.eh
            null -> triFlowNeutralInk
        }
    } else {
        null
    }

    val colors = buildManbanColors(
        dark = dark,
        palette = effectivePalette,
        lightFrost = lightFrost,
        accentOverride = followAccent,
        glassTier = brandPrefs.glassTier,
        isTriFlow = isTriFlow,
        isTriFlowNeutral = isTriFlowNeutral,
    )
    val materialScheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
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
            onPrimary = colors.onAccent,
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
        MaterialTheme(
            colorScheme = materialScheme,
            typography = ManbanTypography,
        ) {
            ProvideTextStyle(value = TextStyle(fontFamily = HarmonyOsSansFontFamily)) {
                content()
            }
        }
    }
}
