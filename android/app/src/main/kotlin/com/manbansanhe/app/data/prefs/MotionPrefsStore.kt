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
    SWEEP("manga_sweep", "卷轴横扫", "Scroll Sweep", "漫画分镜墙自左向右斜向铺开，PETALO 字距收拢凝光"),
    ASSEMBLE("manga_assemble", "分镜拼装", "Panel Assemble", "核心人物格先落位、四周分镜跟进，PETALO 描边注墨"),
    BLOOM("manga_bloom", "气场绽开", "Center Bloom", "PETALO 先于纸面定睛亮相，漫画剪影自字后向四周漫开"),
    RANDOM("random", "随机切换", "Random Shuffle", "每次冷启动在 3 款漫画剪影编排中随机轮换播放"),
}

val ConcreteSplashStyles: List<SplashMotionStyle> = listOf(
    SplashMotionStyle.SWEEP,
    SplashMotionStyle.ASSEMBLE,
    SplashMotionStyle.BLOOM,
)

fun resolveConcreteSplashStyle(style: SplashMotionStyle, seed: Long): SplashMotionStyle {
    if (style != SplashMotionStyle.RANDOM) return style
    val idx = Math.floorMod(seed, ConcreteSplashStyles.size.toLong()).toInt()
    return ConcreteSplashStyles[idx]
}

fun parseSplashMotionStyle(id: String?): SplashMotionStyle = when (id) {
    "random" -> SplashMotionStyle.RANDOM
    else -> SplashMotionStyle.entries.firstOrNull { it.id == id } ?: SplashMotionStyle.ASSEMBLE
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
    val splashStyle: SplashMotionStyle = SplashMotionStyle.ASSEMBLE,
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
