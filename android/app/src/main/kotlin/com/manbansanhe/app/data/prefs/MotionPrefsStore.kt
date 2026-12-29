package com.manbansanhe.app.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SplashMotionStyle(
    val id: String,
    val label: String,
    val enName: String,
    val desc: String,
) {
    FAN_SPIN("fan_spin", "扇形三叶旋", "Three-Petal Spin", "经典宽花瓣三叶标弹入并匀速旋转"),
    PETAL_BLOOM("petal_bloom", "三瓣轻绽", "Petal Bloom", "居中粉瓣先弹起，左右两瓣绕花蒂优雅扇形绽开"),
    ORBITAL_CONVERGE("orbital_converge", "旋汇成瓣", "Orbital Converge", "三片花瓣带淡残影沿柔弧归位，收尾微光涟漪"),
    GLAZE_SKETCH("glaze_sketch", "浮光勾瓣", "Glaze Sketch", "三色细光沿轮廓一笔勾形，釉彩自花蒂漫染填满"),
    SPIN_SETTLE("spin_settle", "轻旋定瓣", "Spin & Settle", "轻快起旋 360° 丝滑缓刹停正，同步微绽光弧"),
    RANDOM("random", "随机切换", "Random Shuffle", "每次冷启动在 5 款开屏动效中随机轮换播放"),
}

val ConcreteSplashStyles: List<SplashMotionStyle> = listOf(
    SplashMotionStyle.FAN_SPIN,
    SplashMotionStyle.PETAL_BLOOM,
    SplashMotionStyle.ORBITAL_CONVERGE,
    SplashMotionStyle.GLAZE_SKETCH,
    SplashMotionStyle.SPIN_SETTLE,
)

fun resolveConcreteSplashStyle(style: SplashMotionStyle, seed: Long): SplashMotionStyle {
    if (style != SplashMotionStyle.RANDOM) return style
    val idx = Math.floorMod(seed, ConcreteSplashStyles.size.toLong()).toInt()
    return ConcreteSplashStyles[idx]
}

fun parseSplashMotionStyle(id: String?): SplashMotionStyle = when (id) {
    "ink_fan" -> SplashMotionStyle.PETAL_BLOOM
    else -> SplashMotionStyle.entries.firstOrNull { it.id == id } ?: SplashMotionStyle.FAN_SPIN
}

enum class RefreshMotionStyle(
    val id: String,
    val label: String,
    val enName: String,
    val desc: String,
) {
    ROSE_MORPH("rose_morph", "三叶玫瑰形变", "Trefoil Rose Morph", "流光线在圆环与三瓣玫瑰线间呼吸形变"),
    ORBIT_DOTS("orbit_dots", "星尘追逐点阵", "Minimal Orbit Dots", "四颗星尘圆点变速追逐聚散"),
}

enum class SearchMotionStyle(
    val id: String,
    val label: String,
    val enName: String,
    val desc: String,
) {
    AURA_RING("aura_ring", "棱镜呼吸光环", "Harmonic Aura Ring", "三道有机谐波流体光环叠光呼吸"),
    LIQUID_ARC("liquid_arc", "液态呼吸光弧", "Liquid Arc Ring", "极细变速伸缩圆环配首端微光珠"),
}

data class MotionPrefs(
    val splashStyle: SplashMotionStyle = SplashMotionStyle.FAN_SPIN,
    val refreshStyle: RefreshMotionStyle = RefreshMotionStyle.ROSE_MORPH,
    val searchStyle: SearchMotionStyle = SearchMotionStyle.AURA_RING,
)

/**
 * 四场景 2 选 1 动效配置持久化（开屏 / 下拉刷新与列表 / 聚合搜索；阅读器继续沿用冻结契约 ReaderLoadStyle）。
 */
object MotionPrefsStore {
    private const val PREF_NAME = "petalo_motion_prefs_v1"
    private const val KEY_SPLASH = "splash_style"
    private const val KEY_REFRESH = "refresh_style"
    private const val KEY_SEARCH = "search_style"

    private val _prefs = MutableStateFlow(MotionPrefs())
    val prefs: StateFlow<MotionPrefs> = _prefs.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val sp = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val splash = parseSplashMotionStyle(sp.getString(KEY_SPLASH, null))
        val refresh = RefreshMotionStyle.entries.firstOrNull { it.id == sp.getString(KEY_REFRESH, null) }
            ?: RefreshMotionStyle.ROSE_MORPH
        val search = SearchMotionStyle.entries.firstOrNull { it.id == sp.getString(KEY_SEARCH, null) }
            ?: SearchMotionStyle.AURA_RING
        _prefs.value = MotionPrefs(
            splashStyle = splash,
            refreshStyle = refresh,
            searchStyle = search,
        )
    }

    private fun update(transform: (MotionPrefs) -> MotionPrefs) {
        val next = transform(_prefs.value)
        _prefs.value = next
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString(KEY_SPLASH, next.splashStyle.id)
            ?.putString(KEY_REFRESH, next.refreshStyle.id)
            ?.putString(KEY_SEARCH, next.searchStyle.id)
            ?.apply()
    }

    fun setSplashStyle(style: SplashMotionStyle) = update { it.copy(splashStyle = style) }
    fun setRefreshStyle(style: RefreshMotionStyle) = update { it.copy(refreshStyle = style) }
    fun setSearchStyle(style: SearchMotionStyle) = update { it.copy(searchStyle = style) }
}
