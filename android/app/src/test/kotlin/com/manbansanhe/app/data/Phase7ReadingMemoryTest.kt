package com.manbansanhe.app.data

import com.manbansanhe.app.contract.Chapter
import com.manbansanhe.app.data.prefs.nextGridColumns
import com.manbansanhe.app.presentation.chapterIdsThroughInOrder
import com.manbansanhe.app.presentation.shouldAutoMarkChapterRead
import com.manbansanhe.app.ui.designsystem.theme.BrandPalettePrefs
import com.manbansanhe.app.ui.designsystem.theme.SearchEntryPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase7ReadingMemoryTest {

    @Test
    fun searchPlacementDefaultsToTopBarInRequiredOrder() {
        assertEquals(SearchEntryPlacement.TOP_BAR, BrandPalettePrefs().searchPlacement)
        assertEquals(
            listOf(SearchEntryPlacement.TOP_BAR, SearchEntryPlacement.BOTTOM_DOCK),
            SearchEntryPlacement.entries,
        )
        assertEquals("顶部搜索栏（默认）", SearchEntryPlacement.TOP_BAR.label)
        assertEquals("底部 3+1 悬浮球", SearchEntryPlacement.BOTTOM_DOCK.label)
    }

    @Test
    fun autoMarkChapterReadBoundaries() {
        // Missing chapter identity or invalid page count never auto-marks.
        assertFalse(shouldAutoMarkChapterRead(null, 0, 1))
        assertFalse(shouldAutoMarkChapterRead(null, 99, 100))
        assertFalse(shouldAutoMarkChapterRead("c1", 0, 0))
        assertFalse(shouldAutoMarkChapterRead("c1", 1, -1))

        // A single-page chapter is marked immediately on its only page.
        assertTrue(shouldAutoMarkChapterRead("c1", 0, 1))

        // Ten-page chapter: penultimate (index 8) and final (index 9) pages auto-mark, earlier ones do not.
        assertFalse(shouldAutoMarkChapterRead("c1", 0, 10))
        assertFalse(shouldAutoMarkChapterRead("c1", 7, 10))
        assertTrue(shouldAutoMarkChapterRead("c1", 8, 10))
        assertTrue(shouldAutoMarkChapterRead("c1", 9, 10))

        // Threshold clamps safely for very short chapters.
        assertFalse(shouldAutoMarkChapterRead("c1", 0, 3))
        assertTrue(shouldAutoMarkChapterRead("c1", 1, 3))
        assertTrue(shouldAutoMarkChapterRead("c1", 0, 2))
    }

    @Test
    fun chapterIdsThroughUsesCanonicalOrdinalOrderRegardlessOfDisplayOrder() {
        val chapters = (1L..6L).map { id ->
            Chapter(
                editionId = 7L,
                chapterId = "c$id",
                ordinal = (id - 1).toInt(),
                title = "第${id}话",
                pageCount = 20,
            )
        }

        assertEquals(listOf("c1", "c2", "c3", "c4"), chapterIdsThroughInOrder(chapters, "c4"))
        assertEquals(listOf("c1", "c2", "c3", "c4"), chapterIdsThroughInOrder(chapters.reversed(), "c4"))
        assertEquals(listOf("c1"), chapterIdsThroughInOrder(chapters.reversed(), "c1"))
        assertEquals(chapters.map { it.chapterId }, chapterIdsThroughInOrder(chapters.reversed(), "c6"))
        assertTrue(chapterIdsThroughInOrder(chapters, "missing").isEmpty())
    }

    @Test
    fun gridColumnsQuickCycleVisitsOnlySupportedPresets() {
        assertEquals(2, nextGridColumns(0))
        assertEquals(3, nextGridColumns(2))
        assertEquals(4, nextGridColumns(3))
        assertEquals(0, nextGridColumns(4))
        assertEquals(0, nextGridColumns(5))
    }
}
