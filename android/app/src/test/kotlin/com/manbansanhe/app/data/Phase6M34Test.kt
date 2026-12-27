package com.manbansanhe.app.data

import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.PageInfo
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.repository.EhThumbPaging
import com.manbansanhe.app.data.repository.collectAllChapterPages
import com.manbansanhe.app.data.repository.shouldSaveSearchQueryHistory
import com.manbansanhe.app.data.source.eh.EhHtmlParser
import com.manbansanhe.app.data.source.jm.parseJmEditionKey
import com.manbansanhe.app.data.source.pica.parsePicaEditionKey
import com.manbansanhe.app.engine.download.hasIncompleteChapters
import com.manbansanhe.app.presentation.isHttpUrlQuery
import com.manbansanhe.app.presentation.resolveDirectSubmitKey
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6M34Test {

    private val picaId = "90184abcdef0123456789abc" // 24 hex
    private val ehGid = "12345"
    private val ehToken = "abcdef1234"

    @Test
    fun jmParseSupportsPlateDigitsAndUrls() {
        val expected = EditionKey(Source.JM, "422866")
        assertEquals(expected, parseJmEditionKey("JM422866"))
        assertEquals(expected, parseJmEditionKey("jm 422866"))
        assertEquals(expected, parseJmEditionKey("Jm:422866"))
        assertEquals(expected, parseJmEditionKey("jm#422866"))
        assertEquals(expected, parseJmEditionKey("422866"))
        assertEquals(expected, parseJmEditionKey("  jm  422866  "))
        assertEquals(EditionKey(Source.JM, "123456"), parseJmEditionKey("jm 123456"))
        assertEquals(expected, parseJmEditionKey("https://18comic.vip/album/422866/"))
        assertEquals(expected, parseJmEditionKey("https://18comic.org/photo/422866"))
        assertEquals(expected, parseJmEditionKey("https://jm-comic.cc/album/422866/abc"))
        // 过短数字与普通中文关键词不识别为车牌
        assertNull(parseJmEditionKey("1234"))
        assertNull(parseJmEditionKey("纯爱 校园"))
        assertEquals("422866", parseJmEditionKey("JM422866")?.remoteId)
    }

    @Test
    fun picaParseSupportsPrefixAndPure24HexObjectId() {
        val expected = EditionKey(Source.PICA, picaId)
        assertEquals(expected, parsePicaEditionKey(picaId))
        assertEquals(expected, parsePicaEditionKey("pica_$picaId"))
        assertEquals(expected, parsePicaEditionKey("pica:$picaId"))
        assertEquals(expected, parsePicaEditionKey("PICA ${picaId.uppercase()}"))
        assertEquals(picaId, parsePicaEditionKey(picaId.uppercase())?.remoteId)
        assertNull(parsePicaEditionKey(picaId.dropLast(1)))
        assertNull(parsePicaEditionKey("pica_short"))
        assertNull(parsePicaEditionKey("普通搜索词"))
    }

    @Test
    fun ehParseRetainsFullGidAndTokenForUrlsAndBarePair() {
        val expectedId = "$ehGid/$ehToken"
        val expected = EditionKey(Source.EH, expectedId)
        assertEquals(expected, EhHtmlParser.parseGalleryKey("https://e-hentai.org/g/$ehGid/$ehToken/"))
        assertEquals(expected, EhHtmlParser.parseGalleryKey("https://exhentai.org/g/$ehGid/$ehToken/"))
        assertEquals(expected, EhHtmlParser.parseGalleryKey("https://e-hentai.org/g/$ehGid/$ehToken/?p=2"))
        assertEquals(expected, EhHtmlParser.parseGalleryKey("$ehGid/$ehToken"))
        assertEquals(expectedId, EhHtmlParser.parseGalleryKey("https://exhentai.org/g/$ehGid/$ehToken/")?.remoteId)
        assertNull(EhHtmlParser.parseGalleryKey("e-hentai 中文标签"))
    }

    @Test
    fun urlSubmitNeverEntersSearchHistoryAndDirectSubmitDetection() {
        val ehKey = EditionKey(Source.EH, "$ehGid/$ehToken")
        val ehUrl = "https://e-hentai.org/g/$ehGid/$ehToken/"
        val jmKey = EditionKey(Source.JM, "422866")

        assertFalse(shouldSaveSearchQueryHistory(ehUrl, listOf(ehKey)))
        assertFalse(shouldSaveSearchQueryHistory("HTTP://example.com/path", emptyList()))
        assertFalse(shouldSaveSearchQueryHistory("https://exhentai.org/g/$ehGid/$ehToken/", listOf(ehKey)))
        assertFalse(shouldSaveSearchQueryHistory("some://scheme/link", emptyList()))
        assertFalse(shouldSaveSearchQueryHistory("422866", listOf(jmKey)))
        assertFalse(shouldSaveSearchQueryHistory("   ", emptyList()))
        // 普通中文关键词与命名空间标签（非 URL）可正常入历史
        assertTrue(shouldSaveSearchQueryHistory("纯爱 画师名", emptyList()))
        assertTrue(shouldSaveSearchQueryHistory("artist:someone", emptyList()))

        assertTrue(isHttpUrlQuery(ehUrl))
        assertTrue(isHttpUrlQuery("HTTPS://18comic.vip/album/422866"))
        assertFalse(isHttpUrlQuery("422866"))

        // 无歧义车牌 / URL 回车直达；普通关键词或多源歧义结果不直达
        assertEquals(jmKey, resolveDirectSubmitKey("JM422866", listOf(jmKey)))
        assertEquals(jmKey, resolveDirectSubmitKey("422866", listOf(jmKey)))
        assertEquals(ehKey, resolveDirectSubmitKey(ehUrl, listOf(ehKey)))
        assertEquals(
            EditionKey(Source.PICA, picaId),
            resolveDirectSubmitKey(picaId, listOf(EditionKey(Source.PICA, picaId))),
        )
        assertNull(resolveDirectSubmitKey("纯爱", emptyList()))
        assertNull(resolveDirectSubmitKey("422866", listOf(jmKey, EditionKey(Source.EH, "422866"))))
    }

    @Test
    fun ehLoadMoreRangeComputationMergeDedupAndHasMore() {
        // 首屏已拉 p=0..2（约 3 个缩略图页，共 120 页），单缩略图页约 40 张图，总 25 个缩略图页
        val batch1 = EhThumbPaging.nextBatchRange(
            existingCount = 120,
            pagesPerThumbPage = 40,
            totalThumbPages = 25,
            batchThumbPages = 3,
        )
        assertEquals(3, batch1.startPage)
        assertEquals(6, batch1.endPageExclusive)
        assertTrue(EhThumbPaging.hasMoreThumbPages(batch1.endPageExclusive, 25))

        // 显式 hint 优先于 existingCount 估算，跨批无缝衔接
        val batch2 = EhThumbPaging.nextBatchRange(
            existingCount = 120,
            pagesPerThumbPage = 40,
            totalThumbPages = 25,
            batchThumbPages = 3,
            nextThumbPageHint = batch1.endPageExclusive,
        )
        assertEquals(6, batch2.startPage)
        assertEquals(9, batch2.endPageExclusive)

        // 末尾批次截断到 totalThumbPages，且 hasMore 变为 false
        val tail = EhThumbPaging.nextBatchRange(
            existingCount = 950,
            pagesPerThumbPage = 40,
            totalThumbPages = 25,
            batchThumbPages = 3,
            nextThumbPageHint = 24,
        )
        assertEquals(24, tail.startPage)
        assertEquals(25, tail.endPageExclusive)
        assertFalse(EhThumbPaging.hasMoreThumbPages(tail.endPageExclusive, 25))

        // 已到末尾时不产生可拉取区间
        val done = EhThumbPaging.nextBatchRange(
            existingCount = 1000,
            pagesPerThumbPage = 40,
            totalThumbPages = 25,
            batchThumbPages = 3,
            nextThumbPageHint = 25,
        )
        assertTrue(done.startPage >= done.endPageExclusive)
        assertFalse(EhThumbPaging.hasMoreThumbPages(done.endPageExclusive, 25))

        // 空 existing 从 0 开始；pageCount=0 容错为 0
        val emptyStart = EhThumbPaging.nextBatchRange(0, 40, 10, 3)
        assertEquals(0, emptyStart.startPage)
        assertEquals(3, emptyStart.endPageExclusive)

        // 合并按 locator 去重、保留原有页顺序并仅在尾部追加新页
        fun page(loc: String) = PageInfo(locator = loc, width = 800, height = 1200, revision = "1")
        val existing = listOf(page("ehpage://u1"), page("ehpage://u2"), page("ehpage://u3"))
        val incoming = listOf(
            page("ehpage://u2"),
            page("ehpage://u3"),
            page("ehpage://u4"),
            page("ehpage://u5"),
            page("ehpage://u4"),
        )
        val merged = EhThumbPaging.mergePageInfos(existing, incoming)
        assertEquals(
            listOf("ehpage://u1", "ehpage://u2", "ehpage://u3", "ehpage://u4", "ehpage://u5"),
            merged.map { it.locator },
        )
        assertEquals(5, merged.size)
    }

    @Test
    fun multiChapterDownloadCollectsAllChaptersNotJustFirst() = runTest {
        val chapterIds = listOf("ch1", "ch2", "ch3", "ch4")
        val cached = mapOf(
            "ch1" to listOf("p1-1", "p1-2"),
            "ch3" to listOf("p3-1", "p3-2"),
        )
        val fetchedIds = mutableListOf<String>()
        val all = collectAllChapterPages(
            chapterIds = chapterIds,
            loadCached = { cid -> cached[cid].orEmpty() },
            fetchMissing = { cid ->
                fetchedIds.add(cid)
                listOf("$cid-pageA", "$cid-pageB")
            },
        )

        // 已缓存的 ch1 / ch3 不重复远端拉取；未缓存的 ch2 / ch4 全部拉齐
        assertEquals(listOf("ch2", "ch4"), fetchedIds)
        assertEquals(
            listOf("p1-1", "p1-2", "ch2-pageA", "ch2-pageB", "p3-1", "p3-2", "ch4-pageA", "ch4-pageB"),
            all,
        )
        // 严格按章节顺序拼接，绝非仅第 1 话
        assertTrue(all.size > cached["ch1"]!!.size)
        assertTrue(all.first().startsWith("p1-"))
        assertTrue(all.last().startsWith("ch4-"))

        // enqueue 残缺完成态判定：旧版本只下载第 1 话时判定为未完成，允许重新入队；全话齐才跳过
        val expectedChapters = chapterIds.map { it to 2 }
        assertTrue(hasIncompleteChapters(expectedChapters, mapOf("ch1" to 2)))
        assertFalse(hasIncompleteChapters(expectedChapters, chapterIds.associateWith { 2 }))
        assertFalse(hasIncompleteChapters(emptyList(), emptyMap()))
    }
}
