package com.manbansanhe.app.domain.work

import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.source.eh.RealEhSource
import com.manbansanhe.app.data.source.jm.RealJmSource
import com.manbansanhe.app.data.source.pica.RealPicaSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

data class CrossSourceCandidate(
    val item: SourceItem,
    val score: Float,
)

/**
 * 跨源一键找同本核心算法与并发检索器：
 * - 自动剥离汉化组、展会、翻译标注等括号噪声提取核心作品标题；
 * - 并发向其余两源检索并按字符 Bigram Dice 相似度排序返回候选。
 */
object CrossSourceMatcher {
    private val bracketRegex = Regex("""\[[^\]]*\]|\([^)]*\)|【[^】]*】|（[^）]*）|\{[^}]*\}""")
    private val suffixNoiseRegex = Regex("""(?i)\b(?:ch\.?\s*\d+|vol\.?\s*\d+|part\s*\d+|第\s*\d+\s*[话話卷集部回]|完结|連載中|无修正|無修正|中文|汉化|漢化)\b""")
    private val punctRegex = Regex("""[\s\-_·・:：,，.。!！?？~～/\\|'"`]+""")

    fun extractCoreTitle(rawTitle: String): String {
        val noBrackets = bracketRegex.replace(rawTitle, " ")
        val cleaned = suffixNoiseRegex.replace(noBrackets, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.ifBlank { rawTitle.trim() }.take(36)
    }

    fun normalizeForMatch(raw: String): String =
        punctRegex.replace(extractCoreTitle(raw), "").lowercase(Locale.ROOT).trim()

    fun similarityScore(a: String, b: String): Float {
        val na = normalizeForMatch(a)
        val nb = normalizeForMatch(b)
        if (na.isEmpty() || nb.isEmpty()) return 0f
        if (na == nb) return 1f
        if (na.contains(nb) || nb.contains(na)) {
            val ratio = minOf(na.length, nb.length).toFloat() / maxOf(na.length, nb.length).toFloat()
            return (0.72f + 0.25f * ratio).coerceAtMost(0.98f)
        }
        val biA = bigrams(na)
        val biB = bigrams(nb)
        if (biA.isEmpty() || biB.isEmpty()) return 0f
        var hit = 0
        val countB = biB.groupingBy { it }.eachCount().toMutableMap()
        for (g in biA) {
            val c = countB[g] ?: 0
            if (c > 0) {
                hit++
                countB[g] = c - 1
            }
        }
        return (2f * hit) / (biA.size + biB.size)
    }

    private fun bigrams(s: String): List<String> {
        if (s.length < 2) return listOf(s)
        return List(s.length - 1) { i -> s.substring(i, i + 2) }
    }

    suspend fun searchOtherSources(
        currentSource: Source,
        rawTitle: String,
        configStore: SourceConfigStore,
        realJm: RealJmSource,
        realPica: RealPicaSource,
        realEh: RealEhSource,
    ): List<CrossSourceCandidate> = coroutineScope {
        val core = extractCoreTitle(rawTitle)
        if (core.length < 2) return@coroutineScope emptyList()
        val targets = Source.entries.filter { it != currentSource && configStore.isRealMode(it) }
        val deferred = targets.map { src ->
            async {
                val q = Query(
                    text = core,
                    filter = SearchFilter(setOf(src), emptySet(), emptySet(), null),
                )
                withTimeoutOrNull(12_000L) {
                    runCatching {
                        val items = when (src) {
                            Source.JM -> realJm.browse(q, PageRequest.Indexed(1, 12)).items
                            Source.PICA -> realPica.browse(q, PageRequest.Indexed(1, 12)).items
                            Source.EH -> realEh.browse(q, PageRequest.Cursor(null, 12)).items
                        }
                        items.take(8).map { item ->
                            CrossSourceCandidate(item = item, score = similarityScore(rawTitle, item.title))
                        }
                    }.getOrDefault(emptyList())
                }.orEmpty()
            }
        }
        deferred.awaitAll()
            .flatten()
            .sortedByDescending { it.score }
            .take(12)
    }
}
