package com.manbansanhe.app

import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.network.detectBorderCropBounds
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.UpdateTrackerStore
import com.manbansanhe.app.data.prefs.autoScrollPxPerSecond
import com.manbansanhe.app.data.prefs.buildReaderSpreadSlots
import com.manbansanhe.app.data.prefs.buildReadingInsightsSummary
import com.manbansanhe.app.data.prefs.findSpreadSlotIndexForPage
import com.manbansanhe.app.data.prefs.formatDurationZh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class Phase15TierOneFeaturesTest {

    @Before
    fun setUp() {
        BookshelfCollectionStore.resetForTest()
        UpdateTrackerStore.resetForTest()
        ReadingStatsStore.resetForTest()
    }

    private fun page(idx: Int, w: Int? = 800, h: Int? = 1200) =
        PageRef(editionId = 1L, chapterId = "c1", pageIndex = idx, locator = "p$idx", width = w, height = h, revision = "1")

    // --- 1. Reader Enhancements ---

    @Test
    fun autoScrollSpeed_isStrictlyMonotonicAndScaledByDensity() {
        val speeds = (1..5).map { autoScrollPxPerSecond(it, density = 3f) }
        for (i in 0 until speeds.lastIndex) {
            assertTrue("Expected level ${i + 2} > ${i + 1}", speeds[i + 1] > speeds[i])
        }
        assertTrue(autoScrollPxPerSecond(3, 3f) > autoScrollPxPerSecond(3, 2f))
    }

    @Test
    fun spreadSlots_pairsPortraitPages_keepsCoverAndWideSpreadSolo() {
        val pages = listOf(
            page(0, 800, 1200), // cover
            page(1, 800, 1200),
            page(2, 800, 1200),
            page(3, 1800, 1200), // wide double-spread
            page(4, 800, 1200),
            page(5, 800, 1200),
        )
        val slots = buildReaderSpreadSlots(pages, doublePage = true, coverSingle = true)
        assertEquals(4, slots.size)
        assertEquals(listOf(0), slots[0].map { it.pageIndex })
        assertEquals(listOf(1, 2), slots[1].map { it.pageIndex })
        assertEquals(listOf(3), slots[2].map { it.pageIndex })
        assertEquals(listOf(4, 5), slots[3].map { it.pageIndex })
        assertEquals(1, findSpreadSlotIndexForPage(slots, 2))
        assertEquals(2, findSpreadSlotIndexForPage(slots, 3))
    }

    @Test
    fun spreadSlots_singlePageMode_keepsOnePagePerSlot() {
        val pages = (0..3).map { page(it) }
        val slots = buildReaderSpreadSlots(pages, doublePage = false)
        assertEquals(4, slots.size)
        assertTrue(slots.all { it.size == 1 })
    }

    @Test
    fun borderCrop_cropsWhiteMarginsSafely() {
        val w = 200
        val h = 300
        // 20px white margin around a dark-gray manga drawing
        val rect = detectBorderCropBounds(w, h) { x, y ->
            if (x < 20 || x >= 180 || y < 25 || y >= 275) 255 else 80
        }
        assertNotNull(rect)
        assertTrue(rect!!.left in 16..20)
        assertTrue(rect.top in 21..25)
        assertTrue(rect.right in 180..184)
        assertTrue(rect.bottom in 275..279)
    }

    @Test
    fun borderCrop_returnsNullForFullBleedPage() {
        val rect = detectBorderCropBounds(200, 300) { _, _ -> 120 }
        assertNull(rect)
    }

    // --- 2. Custom Shelf Collections ---

    @Test
    fun collections_crudAndBatchMembership() {
        val initialCount = BookshelfCollectionStore.snapshot.value.collections.size
        assertTrue(initialCount >= 3)

        val custom = BookshelfCollectionStore.createCollection("年度最爱")
        assertNotNull(custom)
        assertEquals(initialCount + 1, BookshelfCollectionStore.snapshot.value.collections.size)

        BookshelfCollectionStore.addEditionsToCollections(listOf(101L, 102L), setOf(custom!!.id))
        assertEquals(setOf(101L, 102L), BookshelfCollectionStore.editionIdsIn(custom.id))
        assertEquals(2, BookshelfCollectionStore.countIn(custom.id))

        assertTrue(BookshelfCollectionStore.renameCollection(custom.id, "殿堂级"))
        assertTrue(BookshelfCollectionStore.snapshot.value.collections.any { it.name == "殿堂级" })

        BookshelfCollectionStore.selectCollection(custom.id)
        assertEquals(custom.id, BookshelfCollectionStore.activeCollectionId.value)

        BookshelfCollectionStore.deleteCollection(custom.id)
        assertNull(BookshelfCollectionStore.activeCollectionId.value)
        assertTrue(BookshelfCollectionStore.editionIdsIn(custom.id).isEmpty())
    }

    // --- 3. Series Update Tracker ---

    @Test
    fun updateTracker_detectsNewChaptersAndClearsOnMarkSeen() {
        val first = UpdateTrackerStore.recordCheckResult(editionId = 77L, baselineChapters = 10, remoteChapters = 10, nowMs = 1000L)
        assertEquals(0, first.newCount)

        val updated = UpdateTrackerStore.recordCheckResult(editionId = 77L, baselineChapters = 10, remoteChapters = 13, nowMs = 2000L)
        assertEquals(3, updated.newCount)
        assertEquals(3, UpdateTrackerStore.newCountFor(77L))
        assertEquals(setOf(77L), UpdateTrackerStore.updatedEditionIds())

        UpdateTrackerStore.markSeen(editionId = 77L, currentChapters = 13, nowMs = 3000L)
        assertEquals(0, UpdateTrackerStore.newCountFor(77L))
        assertTrue(UpdateTrackerStore.updatedEditionIds().isEmpty())
    }

    // --- 4. Reading Statistics & Insights ---

    @Test
    fun readingStats_aggregatesDurationStreakHeatmapAndTopTags() {
        val today = LocalDate.of(2026, 12, 27)
        ReadingStatsStore.recordReadingTime(600L, Source.JM, date = today.minusDays(2))
        ReadingStatsStore.recordReadingTime(900L, Source.PICA, date = today.minusDays(1))
        ReadingStatsStore.recordReadingTime(1200L, Source.EH, date = today)
        ReadingStatsStore.recordPageTurn(42, date = today)
        ReadingStatsStore.recordWorkOpened(10L, listOf("纯爱", "校园", "中文"), finished = true)
        ReadingStatsStore.recordWorkOpened(11L, listOf("纯爱", "长篇"), finished = false)
        // Re-opening same work should NOT double-count tags
        ReadingStatsStore.recordWorkOpened(10L, listOf("纯爱", "校园"), finished = true)

        val summary = buildReadingInsightsSummary(ReadingStatsStore.snapshot.value, today = today)
        assertEquals(2700L, summary.totalSeconds)
        assertEquals(42, summary.totalPages)
        assertEquals(1, summary.completedCount)
        assertEquals(2, summary.openedCount)
        assertEquals(3, summary.currentStreakDays)
        assertEquals(20, summary.todayMinutes)
        assertEquals(84, summary.heatmapCells.size)
        assertEquals(600L, summary.sourceShare[Source.JM])
        assertEquals(900L, summary.sourceShare[Source.PICA])
        assertEquals(1200L, summary.sourceShare[Source.EH])
        assertEquals("纯爱", summary.topTags.first().first)
        assertEquals(2, summary.topTags.first().second)
        assertEquals("45分钟", formatDurationZh(2700L))
        assertEquals("1h 30m", formatDurationZh(5400L))

        ReadingStatsStore.clearAll()
        val cleared = buildReadingInsightsSummary(ReadingStatsStore.snapshot.value, today = today)
        assertEquals(0L, cleared.totalSeconds)
        assertFalse(cleared.topTags.isNotEmpty())
    }
}
