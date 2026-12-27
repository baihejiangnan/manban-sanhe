package com.manbansanhe.app.data.source

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.ChapterInfo
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.MangaSource
import com.manbansanhe.app.contract.PageInfo
import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.PageResult
import com.manbansanhe.app.contract.PaginationMode
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceCapabilities
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.db.dao.ShelfSortRow
import com.manbansanhe.app.data.extras.CheckInDayRecord
import com.manbansanhe.app.data.extras.CheckInHistoryStore
import com.manbansanhe.app.data.prefs.BookshelfSortField
import com.manbansanhe.app.data.prefs.BookshelfSortSpec
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.domain.catalog.CatalogPager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Phase4AuditFixesTest {

    @Test
    fun checkInStreakAndHeatmapHandleCrossDayAndDualSources() {
        val today = LocalDate.of(2026, 12, 26)
        val dates = setOf(
            today,
            today.minusDays(1),
            today.minusDays(2),
            today.minusDays(5),
        )
        assertEquals(3, CheckInHistoryStore.computeStreak(dates, today))
        // 跨到第二天但当天尚未签：连签仍保留昨日的 3 天
        assertEquals(3, CheckInHistoryStore.computeStreak(dates, today.plusDays(1)))
        // 断签一天后归零
        assertEquals(0, CheckInHistoryStore.computeStreak(dates, today.plusDays(2)))

        val map = mapOf(
            "2026-12-26" to CheckInDayRecord("2026-12-26", setOf("JM", "PICA")),
            "2026-12-25" to CheckInDayRecord("2026-12-25", setOf("JM")),
        )
        val weeks = CheckInHistoryStore.buildHeatmapWeeks(map, today, weeks = 16)
        assertEquals(16, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        val todayCell = weeks.flatten().first { it.date == today }
        assertTrue(todayCell.isToday)
        assertEquals(3, todayCell.level)
        val yesterdayCell = weeks.flatten().first { it.date == today.minusDays(1) }
        assertEquals(1, yesterdayCell.level)
    }

    @Test
    fun bookshelfSortHasNoDuplicatesOrMissingItemsAcrossAllModes() {
        val rows = listOf(
            ShelfSortRow(1L, Source.JM, "Beta", addedAt = 100L, readAt = 500L, finished = false, completedAt = null, author = "AuthB", remoteId = "101"),
            ShelfSortRow(2L, Source.PICA, "Alpha", addedAt = 300L, readAt = null, finished = null, completedAt = null, author = "AuthA", remoteId = "202"),
            ShelfSortRow(3L, Source.EH, "Gamma", addedAt = 200L, readAt = 400L, finished = true, completedAt = null, author = "AuthC", remoteId = "303"),
        )
        for (field in BookshelfSortField.entries) {
            for (asc in listOf(false, true)) {
                val sorted = BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(field, asc))
                assertEquals(3, sorted.size)
                assertEquals(setOf(1L, 2L, 3L), sorted.toSet())
            }
        }
        val byAddedDesc = BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.ADDED_AT, false))
        assertEquals(listOf(2L, 3L, 1L), byAddedDesc)
        val byAddedAsc = BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.ADDED_AT, true))
        assertEquals(listOf(1L, 3L, 2L), byAddedAsc)
        val byTitleAsc = BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.TITLE, true))
        assertEquals(listOf(2L, 1L, 3L), byTitleAsc)
    }

    @Test
    fun catalogPagerEndsPendingOnPerSourceTimeoutAndRapidReSearch() = runTest {
        val slowSource = object : MangaSource {
            override val source = Source.JM
            override val capabilities = SourceCapabilities(PaginationMode.INDEXED, false, emptyList(), 2, emptySet())
            override fun parse(input: String): EditionKey? = null
            override suspend fun categories(): List<CategoryRef> = emptyList()
            override suspend fun tags(prefix: String): List<TagRef> = emptyList()
            override suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem> {
                if (query.text == "hang") {
                    delay(5_000L)
                }
                val item = SourceItem(EditionKey(Source.JM, query.text), "Result ${query.text}", null, null, null, emptyList(), emptyList(), 10, 1)
                return PageResult.Indexed(listOf(item), 1, 1)
            }
            override suspend fun detail(remoteId: String): SourceItem = error("unused")
            override suspend fun chapters(remoteId: String): List<ChapterInfo> = emptyList()
            override suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo> = emptyList()
        }

        // 1. 单源超时必须结束 pending 并上报失败，不得永久 loading
        val pager = CatalogPager(listOf(slowSource), perSourceTimeoutMs = 100L)
        pager.search(Query("hang", SearchFilter(setOf(Source.JM), emptySet(), emptySet(), null)), 12)
        assertTrue(pager.state.value.pending.isEmpty())
        assertTrue(Source.JM in pager.state.value.failures)

        // 2. 快速连续搜索：新搜索覆盖旧请求，不乱序且不留 pending
        val firstJob = launch {
            runCatching { pager.search(Query("hang", SearchFilter(setOf(Source.JM), emptySet(), emptySet(), null)), 12) }
        }
        delay(20L)
        pager.search(Query("fast", SearchFilter(setOf(Source.JM), emptySet(), emptySet(), null)), 12)
        firstJob.join()
        assertTrue(pager.state.value.pending.isEmpty())
        assertFalse(Source.JM in pager.state.value.failures)
        assertEquals("fast", pager.state.value.items.single().key.remoteId)
    }
}
