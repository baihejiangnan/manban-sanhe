package com.manbansanhe.app

import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.Edition
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.Progress
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Work
import com.manbansanhe.app.data.prefs.MAX_CHAPTER_NOTE_LEN
import com.manbansanhe.app.data.prefs.sanitizeChapterNote
import com.manbansanhe.app.data.prefs.updateChapterNoteMap
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.FolioSlot
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.computeFolioSlots
import com.manbansanhe.app.presentation.folioBookIndexToSlotIndex
import com.manbansanhe.app.presentation.folioSlotToBookIndex
import com.manbansanhe.app.presentation.resolveCoverProgressBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase12PolishAndNotesTest {

    @Before
    fun setUp() {
        GlobalFeedbackBus.resetForTest()
    }

    private fun card(
        progress: Progress? = null,
        offline: Boolean = false,
        id: Long = 1L,
    ): Card = Card(
        work = Work(id, "作品$id", "作者", edited = false),
        edition = Edition(id, EditionKey(Source.JM, "r$id"), "作品$id", null, null),
        progress = progress,
        favorite = false,
        offline = offline,
    )

    private fun progress(
        mode: ReadingMode = ReadingMode.WEBTOON,
        pageIndex: Int = 0,
        finished: Boolean = false,
    ): Progress = Progress(
        anchor = ReadingAnchor(
            editionId = 1L,
            chapterId = "c1",
            pageIndex = pageIndex,
            normalizedOffset = 0.0,
        ),
        mode = mode,
        updatedAt = 100L,
        finished = finished,
    )

    // ---------- sanitizeChapterNote ----------

    @Test
    fun sanitizeChapterNote_trimsNormalTextAndKeepsContent() {
        assertEquals("好看，期待后续", sanitizeChapterNote("  好看，期待后续  "))
        assertEquals("单行", sanitizeChapterNote("单行"))
    }

    @Test
    fun sanitizeChapterNote_collapsesWhitespaceAndNewlines() {
        assertEquals("第一段 第二段 第三段", sanitizeChapterNote("第一段\n\n  第二段\t\t第三段"))
        assertEquals("a b c", sanitizeChapterNote(" a \r\n b \n c "))
    }

    @Test
    fun sanitizeChapterNote_blankReturnsNull() {
        assertNull(sanitizeChapterNote(""))
        assertNull(sanitizeChapterNote("   \n\t  "))
    }

    @Test
    fun sanitizeChapterNote_truncatesToMaxLength() {
        val longText = "字".repeat(MAX_CHAPTER_NOTE_LEN + 15)
        val cleaned = sanitizeChapterNote(longText)
        assertNotNull(cleaned)
        assertEquals(MAX_CHAPTER_NOTE_LEN, cleaned!!.length)
        assertEquals("字".repeat(MAX_CHAPTER_NOTE_LEN), cleaned)
    }

    // ---------- updateChapterNoteMap ----------

    @Test
    fun updateChapterNoteMap_addsUpdatesAndDeletesWithoutTouchingOthers() {
        val base = mapOf("ch1" to "旧备注", "ch2" to "保留")

        val added = updateChapterNoteMap(base, "ch3", "  新   备注\n第二行  ")
        assertEquals(mapOf("ch1" to "旧备注", "ch2" to "保留", "ch3" to "新 备注 第二行"), added)

        val updated = updateChapterNoteMap(added, "ch1", "更新后")
        assertEquals(mapOf("ch1" to "更新后", "ch2" to "保留", "ch3" to "新 备注 第二行"), updated)

        val removed = updateChapterNoteMap(updated, "ch3", "   \n ")
        assertEquals(mapOf("ch1" to "更新后", "ch2" to "保留"), removed)
        assertFalse("ch3" in removed)
        assertEquals(base, mapOf("ch1" to "旧备注", "ch2" to "保留"))
    }

    // ---------- GlobalFeedbackBus ----------

    @Test
    fun globalFeedbackBus_toastTriggerAndDismissByIdOnlyMatching() {
        GlobalFeedbackBus.toast("已保存", FeedbackTone.SUCCESS, 1500L)
        val first = GlobalFeedbackBus.state.value.toast
        assertNotNull(first)
        assertEquals("已保存", first!!.message)
        assertEquals(FeedbackTone.SUCCESS, first.tone)
        assertEquals(1500L, first.durationMs)

        GlobalFeedbackBus.dismissToast(first.id + 999)
        assertNotNull(GlobalFeedbackBus.state.value.toast)

        GlobalFeedbackBus.dismissToast(first.id)
        assertNull(GlobalFeedbackBus.state.value.toast)

        GlobalFeedbackBus.toast("   ")
        assertNull(GlobalFeedbackBus.state.value.toast)

        GlobalFeedbackBus.toast("任意关闭")
        GlobalFeedbackBus.dismissToast(null)
        assertNull(GlobalFeedbackBus.state.value.toast)
    }

    @Test
    fun globalFeedbackBus_alertDismissCallbackInvokedExactlyOnce() {
        var dismissCount = 0
        GlobalFeedbackBus.alert(
            title = "提示",
            message = "操作完成",
            tone = FeedbackTone.INFO,
            onDismiss = { dismissCount++ },
        )
        val alert = GlobalFeedbackBus.state.value.alert
        assertNotNull(alert)
        assertEquals("提示", alert!!.title)
        assertEquals(FeedbackTone.INFO, alert.tone)
        assertEquals("知道了", alert.confirmLabel)

        GlobalFeedbackBus.dismissAlert(alert.id + 1)
        assertEquals(0, dismissCount)
        assertNotNull(GlobalFeedbackBus.state.value.alert)

        GlobalFeedbackBus.dismissAlert(alert.id)
        assertNull(GlobalFeedbackBus.state.value.alert)
        assertEquals(1, dismissCount)

        // 重复 dismiss 不会再次触发回调
        GlobalFeedbackBus.dismissAlert(alert.id)
        GlobalFeedbackBus.dismissAlert(null)
        assertEquals(1, dismissCount)
    }

    @Test
    fun globalFeedbackBus_confirmResolveTriggersCorrectCallbackOnlyOnce() {
        var confirmCount = 0
        var cancelCount = 0

        GlobalFeedbackBus.confirm(
            title = "删除",
            message = "确认删除吗？",
            confirmLabel = "删除",
            cancelLabel = "取消",
            dangerous = true,
            onConfirm = { confirmCount++ },
            onCancel = { cancelCount++ },
        )
        val confirmPayload = GlobalFeedbackBus.state.value.confirm
        assertNotNull(confirmPayload)
        assertTrue(confirmPayload!!.dangerous)
        assertEquals("删除", confirmPayload.confirmLabel)

        GlobalFeedbackBus.resolveConfirm(confirmed = true)
        assertNull(GlobalFeedbackBus.state.value.confirm)
        assertEquals(1, confirmCount)
        assertEquals(0, cancelCount)

        // 已清空后再次 resolve 不应重复触发
        GlobalFeedbackBus.resolveConfirm(confirmed = true)
        GlobalFeedbackBus.resolveConfirm(confirmed = false)
        assertEquals(1, confirmCount)
        assertEquals(0, cancelCount)

        GlobalFeedbackBus.confirm(
            title = "放弃",
            message = "放弃编辑？",
            onConfirm = { confirmCount++ },
            onCancel = { cancelCount++ },
        )
        GlobalFeedbackBus.resolveConfirm(confirmed = false)
        assertNull(GlobalFeedbackBus.state.value.confirm)
        assertEquals(1, confirmCount)
        assertEquals(1, cancelCount)

        GlobalFeedbackBus.resolveConfirm(confirmed = false)
        assertEquals(1, cancelCount)
    }

    // ---------- computeFolioSlots ----------

    @Test
    fun computeFolioSlots_firstMiddleLastSinglePageAndEmpty() {
        val cards = listOf(card(id = 1L), card(id = 2L), card(id = 3L))

        // 第 1 页：仅尾部 NextPage
        val firstPage = computeFolioSlots(cards, Pager.Indexed(page = 1, total = 3))
        assertEquals(4, firstPage.size)
        assertTrue(firstPage[0] is FolioSlot.Book)
        assertEquals(
            FolioSlot.NextPage(targetPage = 2, totalPages = 3),
            firstPage.last(),
        )
        assertTrue(firstPage.none { it is FolioSlot.PrevPage })

        // 中间页：头尾都有 PrevPage/NextPage
        val middlePage = computeFolioSlots(cards, Pager.Indexed(page = 2, total = 3))
        assertEquals(5, middlePage.size)
        assertEquals(FolioSlot.PrevPage(targetPage = 1, totalPages = 3), middlePage.first())
        assertEquals(FolioSlot.NextPage(targetPage = 3, totalPages = 3), middlePage.last())
        assertEquals(
            listOf(1L, 2L, 3L),
            middlePage.filterIsInstance<FolioSlot.Book>().map { it.card.work.id },
        )
        assertEquals(
            listOf(0, 1, 2),
            middlePage.filterIsInstance<FolioSlot.Book>().map { it.bookIndex },
        )

        // 末页：仅头部 PrevPage
        val lastPage = computeFolioSlots(cards, Pager.Indexed(page = 3, total = 3))
        assertEquals(4, lastPage.size)
        assertEquals(FolioSlot.PrevPage(targetPage = 2, totalPages = 3), lastPage.first())
        assertTrue(lastPage.none { it is FolioSlot.NextPage })

        // 单页：无翻页卡
        val singlePage = computeFolioSlots(cards, Pager.Indexed(page = 1, total = 1))
        assertEquals(3, singlePage.size)
        assertTrue(singlePage.all { it is FolioSlot.Book })

        // pager 为 null：仅书本卡
        val noPager = computeFolioSlots(cards, null)
        assertEquals(3, noPager.size)
        assertTrue(noPager.all { it is FolioSlot.Book })

        // 空列表安全
        assertTrue(computeFolioSlots(emptyList(), Pager.Indexed(page = 2, total = 5)).isEmpty())
        assertTrue(computeFolioSlots(emptyList(), null).isEmpty())
    }

    // ---------- folio 映射 ----------

    @Test
    fun folioIndexMappings_handleBoundariesAndNoBooks() {
        val cards = listOf(card(id = 1L), card(id = 2L), card(id = 3L))
        val slots = computeFolioSlots(cards, Pager.Indexed(page = 2, total = 3))
        // [PrevPage, Book0, Book1, Book2, NextPage]
        assertEquals(1, folioBookIndexToSlotIndex(0, slots))
        assertEquals(2, folioBookIndexToSlotIndex(1, slots))
        assertEquals(3, folioBookIndexToSlotIndex(2, slots))
        assertEquals(1, folioBookIndexToSlotIndex(-5, slots))
        assertEquals(3, folioBookIndexToSlotIndex(99, slots))
        assertEquals(0, folioBookIndexToSlotIndex(0, emptyList()))
        assertEquals(
            0,
            folioBookIndexToSlotIndex(0, listOf(FolioSlot.Book(card(id = 9L), 0))),
        )

        assertEquals(0, folioSlotToBookIndex(0, slots, bookCount = 3))
        assertEquals(0, folioSlotToBookIndex(1, slots, bookCount = 3))
        assertEquals(2, folioSlotToBookIndex(3, slots, bookCount = 3))
        assertEquals(2, folioSlotToBookIndex(4, slots, bookCount = 3))
        assertEquals(0, folioSlotToBookIndex(4, slots, bookCount = 0))
        assertEquals(0, folioSlotToBookIndex(-1, slots, bookCount = 3))

        val booksOnly = computeFolioSlots(cards, null)
        assertEquals(0, folioSlotToBookIndex(0, booksOnly, 3))
        assertEquals(2, folioSlotToBookIndex(2, booksOnly, 3))
        assertEquals(0, folioSlotToBookIndex(0, emptyList(), 0))
    }

    // ---------- resolveCoverProgressBadge ----------

    @Test
    fun resolveCoverProgressBadge_finishedAndOfflineAndNone() {
        assertEquals("✓ 已读", resolveCoverProgressBadge(card(progress(finished = true), offline = false)))
        assertEquals("✓ 已读", resolveCoverProgressBadge(card(progress(finished = true), offline = true)))
        assertNull(resolveCoverProgressBadge(card(progress = null, offline = false)))
        assertEquals("离线", resolveCoverProgressBadge(card(progress = null, offline = true)))
    }

    @Test
    fun resolveCoverProgressBadge_readingModesNeverShowLegacyLabels() {
        val legacyLabels = listOf("条漫", "右翻", "左翻")
        ReadingMode.entries.forEach { mode ->
            val badge = resolveCoverProgressBadge(
                card(progress(mode = mode, pageIndex = 6, finished = false), offline = false),
            )
            assertEquals("P.7", badge)
            legacyLabels.forEach { label ->
                assertFalse("badge should not contain $label", badge!!.contains(label))
            }
        }
        // 离线但有进度时仍优先展示进度
        assertEquals(
            "P.1",
            resolveCoverProgressBadge(card(progress(pageIndex = 0), offline = true)),
        )
    }
}
