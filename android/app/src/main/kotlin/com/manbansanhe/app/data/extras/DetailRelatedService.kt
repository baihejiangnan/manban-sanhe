package com.manbansanhe.app.data.extras

import com.manbansanhe.app.contract.Edition
import com.manbansanhe.app.contract.MangaSource
import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.PaginationMode
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.di.AppGraph
import com.manbansanhe.app.presentation.formatTagSearchQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class RelatedRecommendationsResult(
    val heading: String,
    val items: List<SourceItem>,
)

private val GENERIC_RELATED_TAGS = setOf(
    "chinese",
    "中文",
    "translated",
    "汉化",
    "漢化",
    "full color",
    "全彩",
    "uncensored",
    "无修正",
    "無修正",
    "single",
    "短篇",
    "长篇",
    "長篇",
    "完结",
    "完結",
    "连载",
    "連載",
    "japanese",
    "english",
    "rewrite",
    "mosaic censorship",
)

/**
 * 从作品标签列表中挑选最具代表性的内容标签（自动跳过「中文/汉化/全彩/无修正」等泛化元标签）。
 */
fun pickPrimaryRelatedTag(tags: List<TagRef>): TagRef? {
    if (tags.isEmpty()) return null
    val prioritized = tags.filter { tag ->
        val raw = tag.rawName.trim().lowercase(Locale.ROOT)
        val disp = tag.displayName.trim().lowercase(Locale.ROOT)
        val ns = tag.namespace?.trim()?.lowercase(Locale.ROOT)
        ns != "language" && raw !in GENERIC_RELATED_TAGS && disp !in GENERIC_RELATED_TAGS
    }
    if (prioritized.isEmpty()) return tags.first()
    // 优先 parody / character / artist / group / female / male
    val preferredNs = setOf("parody", "character", "artist", "group", "female", "male")
    return prioritized.firstOrNull { it.namespace?.lowercase(Locale.ROOT) in preferredNs }
        ?: prioritized.first()
}

/**
 * 详情页底部懒加载「同作者 / 相关推荐」服务：
 * - 优先拉取同作者作品；不足 4 本时用代表内容标签补充；
 * - 带轻量内存缓存（上限 40 条），不拖慢详情首屏加载，失败静默返回空列表。
 */
object DetailRelatedService {
    private val cache = ConcurrentHashMap<Long, RelatedRecommendationsResult>()

    fun getCached(editionId: Long): RelatedRecommendationsResult? = cache[editionId]

    suspend fun loadRelated(
        graph: AppGraph,
        edition: Edition,
        authorNames: List<String>,
        tags: List<TagRef>,
        maxItems: Int = 10,
    ): RelatedRecommendationsResult = withContext(Dispatchers.IO) {
        cache[edition.id]?.let { return@withContext it }

        val src = edition.key.source
        val adapter: MangaSource = when (src) {
            Source.JM -> graph.realJmSource
            Source.PICA -> graph.realPicaSource
            Source.EH -> graph.realEhSource
        }
        val request: PageRequest = if (adapter.capabilities.pagination == PaginationMode.CURSOR) {
            PageRequest.Cursor(null, 16)
        } else {
            PageRequest.Indexed(1, 16)
        }
        val filter = SearchFilter(sources = setOf(src), categories = emptySet(), tags = emptySet(), sort = null)

        val collected = LinkedHashMap<String, SourceItem>()
        var authorYielded = 0

        // 1. 优先查同作者作品
        val firstAuthor = authorNames.firstOrNull()?.trim().orEmpty()
        if (firstAuthor.isNotEmpty()) {
            val res = runCatching {
                withTimeout(9_000L) {
                    adapter.browse(Query(text = firstAuthor, filter = filter), request)
                }
            }.getOrNull()
            res?.items.orEmpty()
                .filter { it.key.remoteId != edition.key.remoteId }
                .forEach { item ->
                    if (collected.size < maxItems && collected.putIfAbsent(item.key.remoteId, item) == null) {
                        authorYielded++
                    }
                }
        }

        // 2. 不足 4 部时按主内容标签补充相关推荐
        if (collected.size < 4) {
            val primaryTag = pickPrimaryRelatedTag(tags)
            if (primaryTag != null) {
                val queryText = formatTagSearchQuery(primaryTag)
                val res = runCatching {
                    withTimeout(9_000L) {
                        adapter.browse(Query(text = queryText, filter = filter), request)
                    }
                }.getOrNull()
                res?.items.orEmpty()
                    .filter { it.key.remoteId != edition.key.remoteId }
                    .forEach { item ->
                        if (collected.size < maxItems) {
                            collected.putIfAbsent(item.key.remoteId, item)
                        }
                    }
            }
        }

        val heading = if (authorYielded >= 2) "同作者作品" else "相关推荐"
        val result = RelatedRecommendationsResult(heading = heading, items = collected.values.toList())
        if (result.items.isNotEmpty()) {
            if (cache.size >= 40) {
                cache.keys.firstOrNull()?.let { cache.remove(it) }
            }
            cache[edition.id] = result
        }
        result
    }
}
