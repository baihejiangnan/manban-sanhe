package com.manbansanhe.app.data.prefs

import android.content.Context
import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SourcePartitionConfig(
    /** null 表示采用该源默认精选热门分区；非 null 表示用户自定义的有序 ID 列表 */
    val visibleIds: List<String>? = null,
    /** 用户自建的自定义快捷关键词（点击后在当前源按关键词直达检索） */
    val customKeywords: List<String> = emptyList(),
)

/**
 * 首页第 3 层「常用分区」自定义持久化配置（按源独立）：
 * - 默认精简为各站最常用热门分区，隐藏冷门杂项；
 * - 支持自由删减、恢复剩余原版分区、置顶排序、以及新增自定义关键词药丸。
 */
class ExplorePartitionStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _configs = MutableStateFlow(loadAll())
    val configs: StateFlow<Map<Source, SourcePartitionConfig>> = _configs.asStateFlow()

    fun configOf(source: Source): SourcePartitionConfig =
        _configs.value[source] ?: SourcePartitionConfig()

    fun updateVisibleIds(source: Source, ids: List<String>) {
        val cur = configOf(source)
        save(source, cur.copy(visibleIds = ids.distinct()))
    }

    fun togglePartition(source: Source, id: String, currentDisplayedIds: List<String>) {
        val cur = configOf(source)
        val base = (cur.visibleIds ?: currentDisplayedIds).toMutableList()
        if (id in base) {
            base.remove(id)
        } else {
            base.add(id)
        }
        save(source, cur.copy(visibleIds = base.distinct()))
    }

    fun moveToFront(source: Source, id: String, currentDisplayedIds: List<String>) {
        val cur = configOf(source)
        val base = (cur.visibleIds ?: currentDisplayedIds).toMutableList()
        base.remove(id)
        base.add(0, id)
        save(source, cur.copy(visibleIds = base.distinct()))
    }

    fun addCustomKeyword(source: Source, rawKeyword: String, currentDisplayedIds: List<String>): Boolean {
        val kw = rawKeyword.trim()
        if (kw.isEmpty() || kw.length > 24) return false
        val cur = configOf(source)
        val kwId = keywordId(kw)
        val nextKeywords = (cur.customKeywords + kw).distinct()
        val baseIds = (cur.visibleIds ?: currentDisplayedIds).toMutableList()
        if (kwId !in baseIds) baseIds.add(0, kwId)
        save(source, cur.copy(visibleIds = baseIds.distinct(), customKeywords = nextKeywords))
        return true
    }

    fun removeCustomKeyword(source: Source, keyword: String, currentDisplayedIds: List<String>) {
        val cur = configOf(source)
        val kwId = keywordId(keyword)
        val nextKeywords = cur.customKeywords.filterNot { it == keyword }
        val nextIds = (cur.visibleIds ?: currentDisplayedIds).filterNot { it == kwId }
        save(source, cur.copy(visibleIds = nextIds, customKeywords = nextKeywords))
    }

    fun reset(source: Source) {
        save(source, SourcePartitionConfig())
    }

    private fun save(source: Source, cfg: SourcePartitionConfig) {
        val next = _configs.value + (source to cfg)
        _configs.value = next
        prefs.edit().putString("cfg_${source.name.lowercase()}", json.encodeToString(cfg)).apply()
    }

    private fun loadAll(): Map<Source, SourcePartitionConfig> = Source.entries.associateWith { src ->
        val raw = prefs.getString("cfg_${src.name.lowercase()}", null)
        if (raw.isNullOrBlank()) SourcePartitionConfig()
        else runCatching { json.decodeFromString<SourcePartitionConfig>(raw) }.getOrDefault(SourcePartitionConfig())
    }

    companion object {
        private const val PREFS_NAME = "petalo_explore_partitions_v1"
        const val CUSTOM_KW_KIND = "custom_kw"
        const val CUSTOM_KW_PREFIX = "kw:"

        @Volatile
        private var instance: ExplorePartitionStore? = null

        fun get(context: Context): ExplorePartitionStore =
            instance ?: synchronized(this) {
                instance ?: ExplorePartitionStore(context).also { instance = it }
            }

        fun keywordId(keyword: String): String = "$CUSTOM_KW_PREFIX${keyword.trim()}"

        fun extractKeyword(cat: CategoryRef): String? =
            if (cat.kind == CUSTOM_KW_KIND || cat.id.startsWith(CUSTOM_KW_PREFIX)) {
                cat.id.removePrefix(CUSTOM_KW_PREFIX).ifBlank { cat.name }.trim().takeIf { it.isNotEmpty() }
            } else {
                null
            }

        /** 各源默认精选热门分区匹配表（按优先级排序，既精简又贴合常用高频需求） */
        private val defaultHotJm = listOf("doujin", "single", "short", "hanman", "meiman", "同人", "单本", "短篇", "韩漫", "美漫", "單本", "韓漫")
        private val defaultHotPica = listOf(
            "大家都在看", "全彩", "短篇", "同人", "純愛", "纯爱", "長篇", "长篇",
            "單行本", "单行本", "CG雜圖", "CG杂图", "韓漫", "韩漫", "校園", "校园", "Cosplay",
        )
        private val defaultHotEh = listOf("doujinshi", "manga", "artist cg", "game cg", "image set", "cosplay")

        /**
         * 纯函数：计算第 3 层实际展示的分区列表（支持独立 JVM 单测）。
         */
        fun resolveDisplayed(
            source: Source,
            allRawPartitions: List<CategoryRef>,
            config: SourcePartitionConfig,
        ): List<CategoryRef> {
            val kwCats = config.customKeywords.map { kw ->
                CategoryRef(source, keywordId(kw), kw, CUSTOM_KW_KIND)
            }
            val poolById = LinkedHashMap<String, CategoryRef>()
            kwCats.forEach { poolById[it.id] = it }
            allRawPartitions.forEach { cat -> poolById.putIfAbsent(cat.id, cat) }

            val customIds = config.visibleIds
            if (customIds != null) {
                return customIds.mapNotNull { id -> poolById[id] }
            }

            // 默认模式：精选热门分区 + 用户自定义关键词（置顶）
            val picked = when (source) {
                Source.JM -> {
                    val hot = allRawPartitions.filter { cat ->
                        defaultHotJm.any { key ->
                            cat.id.equals(key, ignoreCase = true) || cat.name.equals(key, ignoreCase = true)
                        }
                    }
                    hot.ifEmpty { allRawPartitions.take(6) }
                }
                Source.PICA -> {
                    val hot = defaultHotPica.mapNotNull { hotName ->
                        allRawPartitions.firstOrNull { cat ->
                            cat.name.equals(hotName, ignoreCase = true) || cat.id.equals(hotName, ignoreCase = true)
                        }
                    }.distinctBy { it.id }
                    hot.ifEmpty { allRawPartitions.take(8) }
                }
                Source.EH -> {
                    val hot = defaultHotEh.mapNotNull { hotId ->
                        allRawPartitions.firstOrNull { cat -> cat.id.equals(hotId, ignoreCase = true) }
                    }
                    hot.ifEmpty { allRawPartitions.take(6) }
                }
            }
            return (kwCats + picked).distinctBy { it.id }
        }
    }
}
