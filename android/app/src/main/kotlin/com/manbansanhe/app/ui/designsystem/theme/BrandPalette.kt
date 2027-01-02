package com.manbansanhe.app.ui.designsystem.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class InterfaceColorMode(val label: String) {
    MONO("极简墨白"),
    SINGLE("单色主题"),
    FLOW("三源流光"),
}

data class PaletteModeState(
    val mode: InterfaceColorMode,
    val activePalette: Palette,
    val lastSinglePalette: Palette,
    val followPlatformAccent: Boolean,
)

/**
 * Pure-JVM orthogonal state & shallow-history reducer for interface color mode vs single-color accent.
 * Ensures switching to MONO (Palette.ROSE sentinel) or FLOW never clobbers the user's chosen single accent,
 * and supports lazy-backfill for v0.3.2 upgrades.
 */
object PaletteModeReducer {
    fun resolveRememberedSingle(currentPalette: Palette, storedLastSingle: Palette): Palette =
        when {
            currentPalette != Palette.ROSE -> currentPalette
            storedLastSingle != Palette.ROSE -> storedLastSingle
            else -> Palette.INK
        }

    fun switchMode(
        targetMode: InterfaceColorMode,
        currentPalette: Palette,
        storedLastSingle: Palette,
    ): PaletteModeState {
        val remembered = resolveRememberedSingle(currentPalette, storedLastSingle)
        return when (targetMode) {
            InterfaceColorMode.MONO -> PaletteModeState(
                mode = InterfaceColorMode.MONO,
                activePalette = Palette.ROSE,
                lastSinglePalette = remembered,
                followPlatformAccent = false,
            )
            InterfaceColorMode.SINGLE -> PaletteModeState(
                mode = InterfaceColorMode.SINGLE,
                activePalette = remembered,
                lastSinglePalette = remembered,
                followPlatformAccent = false,
            )
            InterfaceColorMode.FLOW -> PaletteModeState(
                mode = InterfaceColorMode.FLOW,
                activePalette = currentPalette,
                lastSinglePalette = remembered,
                followPlatformAccent = true,
            )
        }
    }

    fun selectSinglePalette(palette: Palette): PaletteModeState {
        val safe = if (palette == Palette.ROSE) Palette.INK else palette
        return PaletteModeState(
            mode = InterfaceColorMode.SINGLE,
            activePalette = safe,
            lastSinglePalette = safe,
            followPlatformAccent = false,
        )
    }
}

enum class BrandPaletteId(
    val id: String,
    val label: String,
    val desc: String,
    val darkOnly: Boolean = false,
) {
    APPLE("apple", "京都釉彩", "陶釉暖橙 · 樱莓翡翠"),
    APRICOT("apricot", "干枯玫瑰", "和纸柔陶 · 低饱杂志"),
    NIGHT("night", "夜璃", "深色专属 · 暗夜琉璃", darkOnly = true),
    DEFAULT("default", "晴朗系统", "Coolors 清爽高辨识"),
}

enum class GlassTier(
    val id: String,
    val label: String,
    val desc: String,
) {
    LIQUID_BLUR("liquid_blur", "极透液态玻璃", "极低白雾 + 实时背板模糊 + 双层镜面折射边（推荐）"),
    TRANSLUCENT("translucent", "润雾毛玻璃", "柔润冰霜深模糊，通透度与文字清晰度最平衡"),
    SOLID("solid", "缎面微透瓷", "86% 细腻缎面微透陶瓷，零模糊开销 120Hz 省电"),
}

enum class BookshelfViewMode(val id: String, val label: String) {
    CAROUSEL_3D("carousel_3d", "展册"),
    GRID("grid", "网格"),
}

enum class SearchEntryPlacement(
    val id: String,
    val label: String,
    val desc: String,
) {
    TOP_BAR("top_bar", "顶部搜索栏（默认）", "底部收回为居中 3 键 Dock，探索页顶部展示玻璃搜索条（下滑自动收起）"),
    BOTTOM_DOCK("bottom_dock", "底部 3+1 悬浮球", "底部 3+1 液态玻璃 Dock 右侧独立搜索球，可随时切回"),
}

enum class IconVisualStyle(
    val id: String,
    val label: String,
    val desc: String,
) {
    BARE_DUOTONE("bare_duotone", "双色微点", "无框主线搭配强调色点缀"),
    BARE_LINE("bare_line", "极细纯线", "无框克制单色细线"),
    BARE_HALO("bare_halo", "柔光晕点", "无框强调色轻盈柔晕"),
    FROST("frost", "磨砂浮雕", "保留经典柔和琉璃底块"),
}

@Immutable
data class BrandColorSet(
    val jm: Color,
    val pica: Color,
    val eh: Color,
    val ex: Color,
    val exInk: Color,
)

data class BrandPalettePrefs(
    val paletteId: BrandPaletteId = BrandPaletteId.APPLE,
    val autoNightPalette: Boolean = true,
    val followPlatformAccent: Boolean = false,
    val monochromeDefaultActive: Boolean = true,
    val lastSinglePalette: Palette = Palette.INK,
    val glassTier: GlassTier = GlassTier.LIQUID_BLUR,
    val bookshelfMode: BookshelfViewMode = BookshelfViewMode.GRID,
    val searchPlacement: SearchEntryPlacement = SearchEntryPlacement.TOP_BAR,
    val iconVisualStyle: IconVisualStyle = IconVisualStyle.BARE_DUOTONE,
    val onboardingDone: Boolean = false,
    val activeSource: Source? = null,
    val isExRealm: Boolean = false,
)

object BrandPaletteStore {
    private const val PREF_NAME = "manban_brand_palette_v1"
    private const val KEY_ID = "brand_palette_id"
    private const val KEY_AUTO_NIGHT = "auto_night_palette"
    private const val KEY_FOLLOW_PLATFORM = "follow_platform_accent_v2"
    private const val KEY_MONOCHROME_DEFAULT = "monochrome_default_active_v3"
    private const val KEY_LAST_SINGLE_PALETTE = "last_single_palette_v1"
    private const val KEY_GLASS_TIER = "glass_tier"
    private const val KEY_BOOKSHELF_MODE = "bookshelf_view_mode_v2"
    private const val KEY_SEARCH_PLACEMENT = "search_entry_placement_v2"
    private const val KEY_ICON_VISUAL_STYLE = "icon_visual_style_v1"
    private const val KEY_ONBOARDING_DONE = "onboarding_done_v1"

    private val _prefs = MutableStateFlow(BrandPalettePrefs())
    val prefs: StateFlow<BrandPalettePrefs> = _prefs.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        loadFromPrefs(context)
    }

    /** Hot-reload from SharedPreferences after WebDAV companion prefs restore (no restart needed). */
    fun reload(context: Context) {
        initialized = true
        loadFromPrefs(context)
    }

    private fun loadFromPrefs(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val rawId = sp.getString(KEY_ID, BrandPaletteId.APPLE.id)
        val id = BrandPaletteId.entries.firstOrNull { it.id == rawId } ?: BrandPaletteId.APPLE
        val autoNight = sp.getBoolean(KEY_AUTO_NIGHT, true)
        val followPlatform = sp.getBoolean(KEY_FOLLOW_PLATFORM, false)
        val monochromeDefault = sp.getBoolean(KEY_MONOCHROME_DEFAULT, true)
        val rawLastSingle = sp.getString(KEY_LAST_SINGLE_PALETTE, null)
        val lastSinglePalette = Palette.entries.firstOrNull { it.name == rawLastSingle && it != Palette.ROSE }
            ?: Palette.INK
        val rawTier = sp.getString(KEY_GLASS_TIER, GlassTier.LIQUID_BLUR.id)
        val tier = GlassTier.entries.firstOrNull { it.id == rawTier } ?: GlassTier.LIQUID_BLUR
        val rawShelfMode = sp.getString(KEY_BOOKSHELF_MODE, BookshelfViewMode.GRID.id)
        val shelfMode = BookshelfViewMode.entries.firstOrNull { it.id == rawShelfMode } ?: BookshelfViewMode.GRID
        val rawSearchPlacement = sp.getString(KEY_SEARCH_PLACEMENT, SearchEntryPlacement.TOP_BAR.id)
        val searchPlacement = SearchEntryPlacement.entries.firstOrNull { it.id == rawSearchPlacement }
            ?: SearchEntryPlacement.TOP_BAR
        val rawIconStyle = sp.getString(KEY_ICON_VISUAL_STYLE, IconVisualStyle.BARE_DUOTONE.id)
        val iconVisualStyle = IconVisualStyle.entries.firstOrNull { it.id == rawIconStyle }
            ?: IconVisualStyle.BARE_DUOTONE
        val onboardingDone = sp.getBoolean(KEY_ONBOARDING_DONE, false)
        _prefs.value = _prefs.value.copy(
            paletteId = id,
            autoNightPalette = autoNight,
            followPlatformAccent = followPlatform,
            monochromeDefaultActive = monochromeDefault,
            lastSinglePalette = lastSinglePalette,
            glassTier = tier,
            bookshelfMode = shelfMode,
            searchPlacement = searchPlacement,
            iconVisualStyle = iconVisualStyle,
            onboardingDone = onboardingDone,
        )
    }

    fun setIconVisualStyle(context: Context, style: IconVisualStyle) {
        _prefs.value = _prefs.value.copy(iconVisualStyle = style)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ICON_VISUAL_STYLE, style.id).apply()
    }

    fun setOnboardingDone(context: Context, done: Boolean) {
        _prefs.value = _prefs.value.copy(onboardingDone = done)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun setSearchPlacement(context: Context, placement: SearchEntryPlacement) {
        _prefs.value = _prefs.value.copy(searchPlacement = placement)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SEARCH_PLACEMENT, placement.id).apply()
    }

    fun setBookshelfMode(context: Context, mode: BookshelfViewMode) {
        _prefs.value = _prefs.value.copy(bookshelfMode = mode)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BOOKSHELF_MODE, mode.id).apply()
    }

    fun setGlassTier(context: Context, tier: GlassTier) {
        _prefs.value = _prefs.value.copy(glassTier = tier)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_GLASS_TIER, tier.id).apply()
    }

    fun setPalette(context: Context, id: BrandPaletteId) {
        _prefs.value = _prefs.value.copy(paletteId = id)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ID, id.id).apply()
    }

    fun setAutoNight(context: Context, enabled: Boolean) {
        _prefs.value = _prefs.value.copy(autoNightPalette = enabled)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_NIGHT, enabled).apply()
    }

    fun setFollowPlatformAccent(context: Context, enabled: Boolean) {
        _prefs.value = _prefs.value.copy(
            followPlatformAccent = enabled,
            monochromeDefaultActive = false,
        )
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_FOLLOW_PLATFORM, enabled)
            .putBoolean(KEY_MONOCHROME_DEFAULT, false)
            .apply()
    }

    fun setCustomAccentChosen(context: Context) {
        if (!_prefs.value.monochromeDefaultActive) return
        _prefs.value = _prefs.value.copy(monochromeDefaultActive = false)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MONOCHROME_DEFAULT, false)
            .apply()
    }

    fun setLastSinglePalette(context: Context, palette: Palette) {
        if (palette == Palette.ROSE) return
        if (_prefs.value.lastSinglePalette == palette) return
        _prefs.value = _prefs.value.copy(lastSinglePalette = palette)
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_SINGLE_PALETTE, palette.name)
            .apply()
    }

    fun updateActiveContext(source: Source?, isEx: Boolean) {
        val cur = _prefs.value
        if (cur.activeSource != source || cur.isExRealm != isEx) {
            _prefs.value = cur.copy(activeSource = source, isExRealm = isEx)
        }
    }

    fun resolve(id: BrandPaletteId, dark: Boolean, autoNight: Boolean): BrandColorSet {
        val effective = when {
            dark && autoNight -> BrandPaletteId.NIGHT
            !dark && id.darkOnly -> BrandPaletteId.APPLE
            else -> id
        }
        return when (effective) {
            // 京都釉彩 (Color Hunt 陶釉 + 樱莓 + 和色大辞典翡翠/鸭羽)
            BrandPaletteId.APPLE -> if (dark) {
                BrandColorSet(
                    jm = Color(0xFFFF8A54),
                    pica = Color(0xFFFF6496),
                    eh = Color(0xFF4FD1A5),
                    ex = Color(0xFF165947),
                    exInk = Color(0xFF6EE7B7),
                )
            } else {
                BrandColorSet(
                    jm = Color(0xFFD96B27),
                    pica = Color(0xFFD6336C),
                    eh = Color(0xFF2F9E78),
                    ex = Color(0xFF00695B),
                    exInk = Color(0xFF00695B),
                )
            }
            // 干枯玫瑰 · 和纸 (Color Hunt 柔陶 + 莓粉薄荷)
            BrandPaletteId.APRICOT -> if (dark) {
                BrandColorSet(
                    jm = Color(0xFFF0A37E),
                    pica = Color(0xFFE394AB),
                    eh = Color(0xFF7AC4AD),
                    ex = Color(0xFF183D36),
                    exInk = Color(0xFF96DBC6),
                )
            } else {
                BrandColorSet(
                    jm = Color(0xFFD47A53),
                    pica = Color(0xFFC86B85),
                    eh = Color(0xFF4E9A84),
                    ex = Color(0xFF1D4B43),
                    exInk = Color(0xFF1D4B43),
                )
            }
            // 夜璃 (深色专属 · 暗夜琉璃)
            BrandPaletteId.NIGHT -> BrandColorSet(
                jm = Color(0xFFFF9B6A),
                pica = Color(0xFFFF78A5),
                eh = Color(0xFF4DD6A8),
                ex = Color(0xFF145344),
                exInk = Color(0xFF6EE7B7),
            )
            // 晴朗系统 (Coolors 系统色盘 + Oceanic Cactus)
            BrandPaletteId.DEFAULT -> if (dark) {
                BrandColorSet(
                    jm = Color(0xFFFF9847),
                    pica = Color(0xFFF278BA),
                    eh = Color(0xFF4CD1A0),
                    ex = Color(0xFF184C54),
                    exInk = Color(0xFF72E0CE),
                )
            } else {
                BrandColorSet(
                    jm = Color(0xFFF57D26),
                    pica = Color(0xFFDF549E),
                    eh = Color(0xFF2BA87C),
                    ex = Color(0xFF1A535C),
                    exInk = Color(0xFF1A535C),
                )
            }
        }
    }
}
