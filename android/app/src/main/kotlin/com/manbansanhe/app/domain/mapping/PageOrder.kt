package com.manbansanhe.app.domain.mapping

import com.manbansanhe.app.contract.*

/** Each entry represents a complete chapter response, including formerly unknown lengths. */
class PageOrder(val editionId: Long, chapters: List<Chapter>, pages: List<PageRef>) {
    private val order = if (chapters.isEmpty()) listOf(null) else chapters.map { it.chapterId }
    private val lengths = pages.groupBy { it.chapterId }.mapValues { (_, group) ->
        group.size.takeIf { group.indices.all { i -> group[i].editionId == editionId && group[i].pageIndex == i } }
    }
    private val complete = order.toSet() == lengths.keys && lengths.values.none { it == null } &&
        chapters.withIndex().all { (i, c) ->
            c.ordinal == i && c.editionId == editionId && (c.pageCount == null || c.pageCount == lengths[c.chapterId])
        }
    private val total = pages.size

    fun contains(at: ReadingAnchor) = at.editionId == editionId && at.chapterId in order &&
        at.pageIndex in 0 until (lengths[at.chapterId] ?: 0)

    fun locate(index: Int, offset: Double): ReadingAnchor? {
        if (!complete || index !in 0 until total) return null
        var remaining = index
        for (chapter in order) {
            val count = lengths[chapter]!!
            if (remaining < count) return ReadingAnchor(editionId, chapter, remaining, offset)
            remaining -= count
        }
        return null
    }

    fun map(from: ReadingAnchor, target: PageOrder, actual: Progress?, verifiedChapter: String? = null): SourceMappingResult {
        fun result(at: ReadingAnchor?, confidence: Double, basis: MappingBasis) =
            SourceMappingResult(from, target.editionId, at, confidence, basis, actual)

        if (contains(from)) {
            if (verifiedChapter != null && from.chapterId != null) {
                val same = from.copy(editionId = target.editionId, chapterId = verifiedChapter)
                if (target.contains(same)) return result(same, 1.0, MappingBasis.SAME_CHAPTER)
            }
            if (complete && target.complete) {
                val preceding = order.takeWhile { it != from.chapterId }.sumOf { lengths[it]!! }
                val position = (preceding + from.pageIndex + from.normalizedOffset) / total * target.total
                val index = position.toInt().coerceAtMost(target.total - 1)
                val mapped = target.locate(index, (position - index).coerceAtMost(Math.nextDown(1.0)))
                if (mapped != null) return result(mapped, 0.6, MappingBasis.KNOWN_PAGE_ORDER)
            }
        }
        return result(null, 0.0, MappingBasis.UNRESOLVED)
    }
}
