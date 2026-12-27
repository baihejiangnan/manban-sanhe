package com.manbansanhe.app.data.source

import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.dao.ShelfSortRow
import com.manbansanhe.app.data.extras.EhTagTranslator
import com.manbansanhe.app.data.extras.SourceExtrasService
import com.manbansanhe.app.data.prefs.BookshelfSortField
import com.manbansanhe.app.data.prefs.BookshelfSortSpec
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.data.source.eh.EhHtmlParser
import com.manbansanhe.app.domain.work.CrossSourceMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3ExtrasTest {

    @Test
    fun ehTagTranslatorParsesDbTextJsonAndNamespaces() {
        val sample = """
            {
              "version": 6,
              "data": [
                {
                  "namespace": "female",
                  "data": {
                    "glasses": { "name": "眼镜", "intro": "..." },
                    "ponytail": { "name": "马尾" }
                  }
                },
                {
                  "namespace": "language",
                  "data": {
                    "chinese": { "name": "中文" }
                  }
                }
              ]
            }
        """.trimIndent()

        val map = EhTagTranslator.parseDbTextJson(sample)
        assertEquals("眼镜", map["female:glasses"])
        assertEquals("马尾", map["female:ponytail"])
        assertEquals("中文", map["language:chinese"])
        assertEquals("女性", EhTagTranslator.translateNamespace("female"))
        assertEquals("画师", EhTagTranslator.translateNamespace("artist"))
    }

    @Test
    fun ehImageLimitsHtmlParsesUsedLimitAndResetCost() {
        val html = """
            <div class="homebox">
                <p>You are currently at <strong>1,245</strong> towards a limit of <strong>5,000</strong>.</p>
                <p>Reset Cost: <strong>2,490</strong> GP</p>
            </div>
        """.trimIndent()
        val parsed = SourceExtrasService.parseEhImageLimitsHtml(html)
        assertNotNull(parsed)
        assertEquals(1245, parsed!!.used)
        assertEquals(5000, parsed.limit)
        assertEquals(2490, parsed.resetCost)
    }

    @Test
    fun ehHtmlParserExtractsGalleryComments() {
        val html = """
            <div id="cdiv">
                <div class="c1">
                    <a name="c1001"></a>
                    <div class="c2">
                        <div class="c3">Posted on 25 December 2026, 12:00 by <a href="#">UploaderA</a></div>
                        <div class="c4">Uploader Comment</div>
                    </div>
                    <div class="c6">感谢汉化组分享！</div>
                </div>
                <div class="c1">
                    <a name="c1002"></a>
                    <div class="c2">
                        <div class="c3">Posted on 25 December 2026, 13:15 by <a href="#">ReaderB</a></div>
                        <div class="c5">Score <span>+18</span></div>
                    </div>
                    <div class="c6">画风很棒</div>
                </div>
            </div>
        """.trimIndent()
        val comments = EhHtmlParser.parseGalleryComments(html)
        assertEquals(2, comments.size)
        assertTrue(comments[0].isTop)
        assertTrue(comments[0].author.contains("UploaderA"))
        assertEquals("感谢汉化组分享！", comments[0].content)
        assertEquals(18, comments[1].likes)
        assertEquals("画风很棒", comments[1].content)
    }

    @Test
    fun crossSourceMatcherStripsBracketsAndRanksMatches() {
        val raw = "[汉化组] (C104) 某部精选同人作品 [中国翻訳] [無修正]"
        assertEquals("某部精选同人作品", CrossSourceMatcher.extractCoreTitle(raw))

        val high = CrossSourceMatcher.similarityScore(raw, "(C104) 某部精选同人作品 [个人汉化]")
        val low = CrossSourceMatcher.similarityScore(raw, "完全无关的另一部漫画")
        assertTrue("Expected high similarity ($high) > 0.9", high > 0.9f)
        assertTrue("Expected low similarity ($low) < 0.2", low < 0.2f)
    }

    @Test
    fun bookshelfSortRowsSupportsAllModesAndDirections() {
        val rows = listOf(
            ShelfSortRow(1, Source.JM, "banana", addedAt = 200L, readAt = 30L, finished = false, completedAt = 900L),
            ShelfSortRow(2, Source.PICA, "Apple", addedAt = 100L, readAt = null, finished = true, completedAt = 800L),
            ShelfSortRow(3, Source.EH, "cherry", addedAt = 300L, readAt = 20L, finished = false, completedAt = 700L),
            ShelfSortRow(4, Source.JM, "apple", addedAt = 150L, readAt = 0L, finished = true, completedAt = 600L),
        )

        // 收藏日期（默认 ADDED_AT 按 shelf 对应时间字段 + editionId 次级键）
        assertEquals(
            listOf(2L, 4L, 1L, 3L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.ADDED_AT, ascending = true)),
        )
        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.ADDED_AT, ascending = false)),
        )
        assertEquals(
            listOf(2L, 4L, 1L, 3L),
            BookshelfSortStore.sortRows(
                rows.map { it.copy(readAt = it.addedAt) },
                Shelf.HISTORY,
                BookshelfSortSpec(BookshelfSortField.ADDED_AT, ascending = true),
            ),
        )
        assertEquals(
            listOf(4L, 3L, 2L, 1L),
            BookshelfSortStore.sortRows(rows, Shelf.DOWNLOADED, BookshelfSortSpec(BookshelfSortField.ADDED_AT, ascending = true)),
        )

        // 最近阅读：已读永远在前，未读组内按 primaryTime 降序
        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.LAST_READ, ascending = true)),
        )
        assertEquals(
            listOf(1L, 3L, 4L, 2L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.LAST_READ, ascending = false)),
        )

        // 作品名称（忽略大小写）
        assertEquals(
            listOf(2L, 4L, 1L, 3L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.TITLE, ascending = true)),
        )
        assertEquals(
            listOf(3L, 1L, 2L, 4L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.TITLE, ascending = false)),
        )

        // 未读优先：ascending=false 未读完在前，ascending=true 已读完在前
        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.UNREAD_FIRST, ascending = false)),
        )
        assertEquals(
            listOf(4L, 2L, 3L, 1L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.UNREAD_FIRST, ascending = true)),
        )
    }
}
