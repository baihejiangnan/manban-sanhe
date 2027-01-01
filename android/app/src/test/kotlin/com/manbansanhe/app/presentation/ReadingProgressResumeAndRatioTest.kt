package com.manbansanhe.app.presentation

import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.Edition
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Progress
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingProgressResumeAndRatioTest {

    private fun sampleCard(
        chapterCount: Int,
        currentChapterIndex: Int?,
        currentChapterPages: Int?,
        totalPages: Int?,
        progress: Progress?,
    ) = Card(
        work = Work(1L, "迷宫干", "Author", false),
        edition = Edition(10L, EditionKey(Source.JM, "10001"), "迷宫干", null, null),
        progress = progress,
        favorite = true,
        offline = false,
        totalPages = totalPages,
        chapterCount = chapterCount,
        currentChapterIndex = currentChapterIndex,
        currentChapterPages = currentChapterPages,
    )

    @Test
    fun multiChapterProgressUsesChapterIndexInsteadOfSinglePageOverCachedTotal() {
        // 152 话读到第 65 话（0-based index = 64）第 1 页（共 24 页），即便累计缓存了 1500 页，也绝不能算成 1%
        val atFirstPageOfCh65 = sampleCard(
            chapterCount = 152,
            currentChapterIndex = 64,
            currentChapterPages = 24,
            totalPages = 1500,
            progress = Progress(
                anchor = ReadingAnchor(10L, "ch_65", pageIndex = 0, normalizedOffset = 0.0),
                mode = ReadingMode.WEBTOON,
                updatedAt = 100L,
                finished = false,
            ),
        )
        assertEquals(42, resolveCardProgressPercent(atFirstPageOfCh65))
        assertEquals("第65/152话", resolveCoverProgressBadge(atFirstPageOfCh65))

        // 第 65 话读到一半（第 12/24 页）
        val atMidCh65 = atFirstPageOfCh65.copy(
            progress = atFirstPageOfCh65.progress!!.copy(
                anchor = ReadingAnchor(10L, "ch_65", pageIndex = 11, normalizedOffset = 0.4),
            ),
        )
        assertEquals(42, resolveCardProgressPercent(atMidCh65))

        // 未缓存当前话总页数时按 65/152 话约 43%
        val withoutChPages = atFirstPageOfCh65.copy(currentChapterPages = null, totalPages = null)
        assertEquals(43, resolveCardProgressPercent(withoutChPages))
    }

    @Test
    fun singleChapterProgressStillUsesPageRatio() {
        val single = sampleCard(
            chapterCount = 1,
            currentChapterIndex = null,
            currentChapterPages = null,
            totalPages = 40,
            progress = Progress(
                anchor = ReadingAnchor(10L, null, pageIndex = 19, normalizedOffset = 0.0),
                mode = ReadingMode.WEBTOON,
                updatedAt = 100L,
                finished = false,
            ),
        )
        assertEquals(50, resolveCardProgressPercent(single))
        assertEquals("P.20", resolveCoverProgressBadge(single))
    }

    @Test
    fun resolveDetailReadAnchorPreservesExactPageAndOffsetForSameChapter() {
        val savedAnchor = ReadingAnchor(editionId = 10L, chapterId = "ch_65", pageIndex = 14, normalizedOffset = 0.62)
        val ownProgress = Progress(savedAnchor, ReadingMode.WEBTOON, updatedAt = 100L, finished = false)

        // 点击目录里当前在读话：必须保留 pageIndex=14 和 normalizedOffset=0.62
        assertEquals(
            savedAnchor,
            resolveDetailReadAnchor(
                editionId = 10L,
                requestedChapterId = "ch_65",
                preview = false,
                ownProgress = ownProgress,
                originAnchor = savedAnchor,
            ),
        )

        // 点击底部「继续阅读」（requestedChapterId = null）：返回 null 交由 ReaderViewModel 自动恢复 ownProgress
        assertNull(
            resolveDetailReadAnchor(
                editionId = 10L,
                requestedChapterId = null,
                preview = false,
                ownProgress = ownProgress,
                originAnchor = savedAnchor,
            ),
        )

        // 点击其他新话（如第 66 话）：应从第 1 页开始
        assertEquals(
            ReadingAnchor(10L, "ch_66", 0, 0.0),
            resolveDetailReadAnchor(
                editionId = 10L,
                requestedChapterId = "ch_66",
                preview = false,
                ownProgress = ownProgress,
                originAnchor = savedAnchor,
            ),
        )

        // 已读完重看当前话：应从第 1 页开始
        val finishedProgress = ownProgress.copy(finished = true)
        assertEquals(
            ReadingAnchor(10L, "ch_65", 0, 0.0),
            resolveDetailReadAnchor(
                editionId = 10L,
                requestedChapterId = "ch_65",
                preview = false,
                ownProgress = finishedProgress,
                originAnchor = savedAnchor,
            ),
        )
    }
}
