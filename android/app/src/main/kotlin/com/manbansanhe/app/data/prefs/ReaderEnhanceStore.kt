package com.manbansanhe.app.data.prefs

import android.content.Context
import com.manbansanhe.app.contract.PageRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ReaderColorFilterMode(val id: String, val label: String) {
    ORIGINAL("original", "原色"),
    WARM_PAPER("warm_paper", "暖纸护眼"),
    HIGH_CONTRAST("high_contrast", "高对比"),
    NIGHT_INVERT("night_invert", "夜间反色"),
}

enum class ReaderPageTurnEffect(val id: String, val label: String, val desc: String) {
    COVER_DEPTH("cover_depth", "覆盖抽拉", "上页带软影抽离，下页微缩景深浮现"),
    PAPER_CURL("paper_curl", "仿真折页", "拟物纸书沿书脊 3D 翻折与折痕流光"),
    BOOK_3D("book_3d", "3D 翻书", "立体书脊透视翻面与动态光影"),
    SOFT_FADE("soft_fade", "柔焦渐变", "原地无位移呼吸淡入淡出"),
    SLIDE("slide", "经典平移", "原生跟手滑动，零特效极简省电"),
}

data class ReaderEnhancePrefs(
    val keepScreenOn: Boolean = true,
    val showMiniStatusBar: Boolean = true,
    val colorFilter: ReaderColorFilterMode = ReaderColorFilterMode.ORIGINAL,
    val pageTurnEffect: ReaderPageTurnEffect = ReaderPageTurnEffect.COVER_DEPTH,
    val autoScrollSpeedLevel: Int = 2,
    val cropBorders: Boolean = false,
    val doublePageLandscape: Boolean = true,
    val doublePageCoverSingle: Boolean = true,
    val preloadAheadPages: Int = 5,
)

val PreloadAheadOptions = listOf(0, 3, 5, 8, 12)

fun preloadAheadLabel(count: Int): String = if (count <= 0) "关闭" else "${count}页"

/**
 * 5 档条漫自动滚屏速度（dp/s -> px/s）。
 */
fun autoScrollPxPerSecond(speedLevel: Int, density: Float): Float {
    val dpPerSec = when (speedLevel.coerceIn(1, 5)) {
        1 -> 44f
        2 -> 82f
        3 -> 128f
        4 -> 186f
        else -> 260f
    }
    return dpPerSec * density.coerceAtLeast(1f)
}

fun autoScrollSpeedLabel(speedLevel: Int): String = when (speedLevel.coerceIn(1, 5)) {
    1 -> "慢速"
    2 -> "舒适"
    3 -> "适中"
    4 -> "快速"
    else -> "极速"
}

/**
 * 将页列表编排为横屏双页（或单页）展示槽位：
 * - 非双页模式：每页独立一槽；
 * - 双页模式：
 *   - `coverSingle == true` 时，第 1 页（封面）单独成槽；
 *   - 宽图跨页（width > height * 1.15）单独成槽，避免把双跨页硬挤成半屏；
 *   - 普通竖图两两配对成双页槽。
 */
fun buildReaderSpreadSlots(
    pages: List<PageRef>,
    doublePage: Boolean,
    coverSingle: Boolean = true,
): List<List<PageRef>> {
    if (pages.isEmpty()) return emptyList()
    if (!doublePage) return pages.map { listOf(it) }

    fun isWideSpread(p: PageRef): Boolean {
        val w = p.width ?: return false
        val h = p.height ?: return false
        return w > 0 && h > 0 && w.toFloat() > h.toFloat() * 1.15f
    }

    val slots = ArrayList<List<PageRef>>((pages.size + 1) / 2)
    var i = 0
    if (coverSingle && pages.isNotEmpty()) {
        slots.add(listOf(pages[0]))
        i = 1
    }
    while (i < pages.size) {
        val first = pages[i]
        if (isWideSpread(first) || i + 1 >= pages.size) {
            slots.add(listOf(first))
            i += 1
        } else {
            val second = pages[i + 1]
            if (isWideSpread(second)) {
                slots.add(listOf(first))
                i += 1
            } else {
                slots.add(listOf(first, second))
                i += 2
            }
        }
    }
    return slots
}

/**
 * 在双页槽位列表中定位包含指定 pageIndex 的槽位下标。
 */
fun findSpreadSlotIndexForPage(slots: List<List<PageRef>>, pageIndex: Int): Int {
    if (slots.isEmpty()) return 0
    val idx = slots.indexOfFirst { slot -> slot.any { it.pageIndex == pageIndex } }
    return if (idx >= 0) idx else 0
}

object ReaderEnhanceStore {
    private const val PREF_NAME = "petalo_reader_enhance_v1"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_MINI_STATUS = "mini_status_bar"
    private const val KEY_COLOR_FILTER = "color_filter"
    private const val KEY_PAGE_TURN_EFFECT = "page_turn_effect"
    private const val KEY_AUTO_SPEED = "auto_scroll_speed"
    private const val KEY_CROP_BORDERS = "crop_borders"
    private const val KEY_DOUBLE_LANDSCAPE = "double_page_landscape"
    private const val KEY_DOUBLE_COVER_SINGLE = "double_page_cover_single"
    private const val KEY_PRELOAD_AHEAD = "preload_ahead_pages"

    private val _prefs = MutableStateFlow(ReaderEnhancePrefs())
    val prefs: StateFlow<ReaderEnhancePrefs> = _prefs.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val sp = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val filterId = sp.getString(KEY_COLOR_FILTER, ReaderColorFilterMode.ORIGINAL.id)
        val filter = ReaderColorFilterMode.entries.firstOrNull { it.id == filterId }
            ?: ReaderColorFilterMode.ORIGINAL
        val effectId = sp.getString(KEY_PAGE_TURN_EFFECT, ReaderPageTurnEffect.COVER_DEPTH.id)
        val effect = ReaderPageTurnEffect.entries.firstOrNull { it.id == effectId }
            ?: ReaderPageTurnEffect.COVER_DEPTH
        _prefs.value = ReaderEnhancePrefs(
            keepScreenOn = sp.getBoolean(KEY_KEEP_SCREEN_ON, true),
            showMiniStatusBar = sp.getBoolean(KEY_MINI_STATUS, true),
            colorFilter = filter,
            pageTurnEffect = effect,
            autoScrollSpeedLevel = sp.getInt(KEY_AUTO_SPEED, 2).coerceIn(1, 5),
            cropBorders = sp.getBoolean(KEY_CROP_BORDERS, false),
            doublePageLandscape = sp.getBoolean(KEY_DOUBLE_LANDSCAPE, true),
            doublePageCoverSingle = sp.getBoolean(KEY_DOUBLE_COVER_SINGLE, true),
            preloadAheadPages = sp.getInt(KEY_PRELOAD_AHEAD, 5).coerceIn(0, 20),
        )
    }

    private fun update(transform: (ReaderEnhancePrefs) -> ReaderEnhancePrefs) {
        val next = transform(_prefs.value)
        _prefs.value = next
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOn)
            ?.putBoolean(KEY_MINI_STATUS, next.showMiniStatusBar)
            ?.putString(KEY_COLOR_FILTER, next.colorFilter.id)
            ?.putString(KEY_PAGE_TURN_EFFECT, next.pageTurnEffect.id)
            ?.putInt(KEY_AUTO_SPEED, next.autoScrollSpeedLevel)
            ?.putBoolean(KEY_CROP_BORDERS, next.cropBorders)
            ?.putBoolean(KEY_DOUBLE_LANDSCAPE, next.doublePageLandscape)
            ?.putBoolean(KEY_DOUBLE_COVER_SINGLE, next.doublePageCoverSingle)
            ?.putInt(KEY_PRELOAD_AHEAD, next.preloadAheadPages)
            ?.apply()
    }

    fun setKeepScreenOn(enabled: Boolean) = update { it.copy(keepScreenOn = enabled) }
    fun setShowMiniStatusBar(enabled: Boolean) = update { it.copy(showMiniStatusBar = enabled) }
    fun setColorFilter(mode: ReaderColorFilterMode) = update { it.copy(colorFilter = mode) }
    fun setPageTurnEffect(effect: ReaderPageTurnEffect) = update { it.copy(pageTurnEffect = effect) }
    fun setAutoScrollSpeed(level: Int) = update { it.copy(autoScrollSpeedLevel = level.coerceIn(1, 5)) }
    fun setCropBorders(enabled: Boolean) = update { it.copy(cropBorders = enabled) }
    fun setDoublePageLandscape(enabled: Boolean) = update { it.copy(doublePageLandscape = enabled) }
    fun setDoublePageCoverSingle(enabled: Boolean) = update { it.copy(doublePageCoverSingle = enabled) }
    fun setPreloadAheadPages(count: Int) = update { it.copy(preloadAheadPages = count.coerceIn(0, 20)) }
}
