package com.manbansanhe.app

import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.dao.ShelfSortRow
import com.manbansanhe.app.data.prefs.BookshelfSortSpec
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase11BookshelfAndDownloadTest {

    private fun favoriteRow(
        editionId: Long,
        source: Source,
        title: String,
        addedAt: Long,
        workId: Long = 0L,
    ) = ShelfSortRow(
        editionId = editionId,
        source = source,
        title = title,
        addedAt = addedAt,
        readAt = null,
        finished = null,
        completedAt = null,
        author = null,
        remoteId = "r$editionId",
        workId = workId,
    )

    @Test
    fun clusteredSameWorkGroupsSourcesTogetherInSourceOrder() {
        val rows = listOf(
            favoriteRow(1L, Source.JM, "作品甲", addedAt = 300L, workId = 42L),
            favoriteRow(2L, Source.PICA, "作品甲", addedAt = 100L, workId = 42L),
            favoriteRow(3L, Source.EH, "作品甲", addedAt = 200L, workId = 42L),
            favoriteRow(4L, Source.JM, "作品乙", addedAt = 400L, workId = 99L),
            favoriteRow(5L, Source.EH, "作品乙", addedAt = 50L, workId = 99L),
        )
        val result = BookshelfSortStore.sortRowsClusteredByWork(
            rows = rows,
            shelf = Shelf.FAVORITES,
            spec = BookshelfSortSpec(),
        )
        // 作品乙最早项（id=4）排名更靠前 -> 簇先出，簇内 JM -> EH；
        // 作品甲簇内 JM -> PICA -> EH。
        assertEquals(listOf(4L, 5L, 1L, 2L, 3L), result)
    }

    @Test
    fun clusteredMatchesNormalizedTitlesWithoutExplicitWorkId() {
        val rows = listOf(
            favoriteRow(1L, Source.PICA, "[汉化组] 星海物语", addedAt = 100L),
            favoriteRow(2L, Source.JM, "星海物语 (全彩)", addedAt = 300L),
            favoriteRow(3L, Source.EH, "完全不同的作品", addedAt = 200L),
        )
        val result = BookshelfSortStore.sortRowsClusteredByWork(
            rows = rows,
            shelf = Shelf.FAVORITES,
            spec = BookshelfSortSpec(),
        )
        // id=2 与 id=1 归一化标题相同，自动成簇并按 JM -> PICA 排列；
        // 不同作品 id=3 单独成簇，排在后面。
        assertEquals(listOf(2L, 1L, 3L), result)
    }

    @Test
    fun clusteredOrdersClustersByOuterSortField() {
        val rows = listOf(
            favoriteRow(1L, Source.JM, "簇一", addedAt = 500L, workId = 1L),
            favoriteRow(2L, Source.EH, "簇一", addedAt = 100L, workId = 1L),
            favoriteRow(3L, Source.PICA, "簇二", addedAt = 400L, workId = 2L),
            favoriteRow(4L, Source.JM, "簇二", addedAt = 200L, workId = 2L),
        )
        val result = BookshelfSortStore.sortRowsClusteredByWork(
            rows = rows,
            shelf = Shelf.FAVORITES,
            spec = BookshelfSortSpec(),
        )
        assertEquals(listOf(1L, 2L, 4L, 3L), result)
    }

    @Test
    fun computeDragSelectionRangeForwardSelectsRange() {
        val result = BookshelfSortStore.computeDragSelectionRange(
            baseSelected = emptySet(),
            visibleIds = listOf(10L, 11L, 12L, 13L),
            startIndex = 1,
            currentIndex = 2,
            selectMode = true,
        )
        assertEquals(setOf(11L, 12L), result)
    }

    @Test
    fun computeDragSelectionRangeReverseSelectsRange() {
        val result = BookshelfSortStore.computeDragSelectionRange(
            baseSelected = emptySet(),
            visibleIds = listOf(10L, 11L, 12L, 13L),
            startIndex = 3,
            currentIndex = 1,
            selectMode = true,
        )
        assertEquals(setOf(11L, 12L, 13L), result)
    }

    @Test
    fun computeDragSelectionRangeDeselectsRangeOnly() {
        val result = BookshelfSortStore.computeDragSelectionRange(
            baseSelected = setOf(1L, 11L, 12L, 99L),
            visibleIds = listOf(10L, 11L, 12L, 13L),
            startIndex = 1,
            currentIndex = 2,
            selectMode = false,
        )
        assertEquals(setOf(1L, 99L), result)
    }

    @Test
    fun computeDragSelectionRangeKeepsCrossPageSelection() {
        val result = BookshelfSortStore.computeDragSelectionRange(
            baseSelected = setOf(5L),
            visibleIds = listOf(11L, 12L, 13L),
            startIndex = 0,
            currentIndex = 1,
            selectMode = true,
        )
        assertEquals(setOf(5L, 11L, 12L), result)
    }

    @Test
    fun computeDragSelectionRangeHandlesEmptyAndOutOfBounds() {
        val base = setOf(7L)
        assertTrue(
            BookshelfSortStore.computeDragSelectionRange(
                baseSelected = base,
                visibleIds = emptyList(),
                startIndex = 0,
                currentIndex = 3,
                selectMode = true,
            ) == base,
        )
        val clamped = BookshelfSortStore.computeDragSelectionRange(
            baseSelected = emptySet(),
            visibleIds = listOf(10L, 11L),
            startIndex = -5,
            currentIndex = 99,
            selectMode = true,
        )
        assertEquals(setOf(10L, 11L), clamped)
    }
}
