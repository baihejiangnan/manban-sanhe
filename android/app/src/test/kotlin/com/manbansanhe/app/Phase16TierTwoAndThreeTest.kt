package com.manbansanhe.app

import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.extras.pickPrimaryRelatedTag
import com.manbansanhe.app.data.local.LocalComicEntry
import com.manbansanhe.app.data.local.LocalComicStore
import com.manbansanhe.app.data.local.isSupportedComicImageName
import com.manbansanhe.app.data.local.naturalPageComparator
import com.manbansanhe.app.data.prefs.DownloadPolicyStore
import com.manbansanhe.app.data.prefs.ReaderEnhanceStore
import com.manbansanhe.app.data.prefs.preloadAheadLabel
import com.manbansanhe.app.security.lock.PendingShareHandoff
import com.manbansanhe.app.security.lock.ShareTarget
import com.manbansanhe.app.security.lock.parseSharedText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase16TierTwoAndThreeTest {

    @Before
    fun setUp() {
        DownloadPolicyStore.resetForTest()
        LocalComicStore.resetForTest()
        PendingShareHandoff.resetForTest()
    }

    @Test
    fun preloadAheadPages_clampsAndFormatsLabel() {
        ReaderEnhanceStore.setPreloadAheadPages(8)
        assertEquals(8, ReaderEnhanceStore.prefs.value.preloadAheadPages)
        assertEquals("8页", preloadAheadLabel(8))

        ReaderEnhanceStore.setPreloadAheadPages(0)
        assertEquals(0, ReaderEnhanceStore.prefs.value.preloadAheadPages)
        assertEquals("关闭", preloadAheadLabel(0))

        ReaderEnhanceStore.setPreloadAheadPages(99)
        assertEquals(20, ReaderEnhanceStore.prefs.value.preloadAheadPages)
        ReaderEnhanceStore.setPreloadAheadPages(5)
    }

    @Test
    fun downloadPolicy_clampsConcurrencyAndTogglesWifiOnly() {
        DownloadPolicyStore.setMaxConcurrentTasks(10)
        assertEquals(4, DownloadPolicyStore.prefs.value.maxConcurrentTasks)
        DownloadPolicyStore.setMaxConcurrentTasks(0)
        assertEquals(1, DownloadPolicyStore.prefs.value.maxConcurrentTasks)

        assertFalse(DownloadPolicyStore.prefs.value.wifiOnly)
        DownloadPolicyStore.setWifiOnly(true)
        assertTrue(DownloadPolicyStore.prefs.value.wifiOnly)
        // Without Android Context in JVM test, isCurrentNetworkWifi defaults to true
        assertTrue(DownloadPolicyStore.isCurrentNetworkWifi())
    }

    @Test
    fun naturalPageComparator_sortsHumanNumericOrder() {
        val raw = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg", "page_9.png", "page_20.webp")
        val sorted = raw.sortedWith(naturalPageComparator())
        assertEquals(
            listOf("page_1.jpg", "page_2.jpg", "page_9.png", "page_10.jpg", "page_20.webp"),
            sorted,
        )
    }

    @Test
    fun supportedComicImageName_filtersJunkAndAllowsValidImages() {
        assertTrue(isSupportedComicImageName("001.jpg"))
        assertTrue(isSupportedComicImageName("ch1/page_2.WEBP"))
        assertFalse(isSupportedComicImageName("__MACOSX/001.jpg"))
        assertFalse(isSupportedComicImageName("._001.jpg"))
        assertFalse(isSupportedComicImageName("readme.txt"))
        assertFalse(isSupportedComicImageName("folder/"))
    }

    @Test
    fun localComicStore_crudAndProgress() {
        val entry = LocalComicEntry(
            id = "loc_test1",
            title = "测试本地漫",
            coverPath = "/tmp/1.jpg",
            pagePaths = listOf("/tmp/1.jpg", "/tmp/2.jpg", "/tmp/3.jpg"),
            importedAt = 1000L,
        )
        LocalComicStore.addEntryForTest(entry)
        assertEquals(1, LocalComicStore.entries.value.size)
        assertEquals(3, LocalComicStore.getById("loc_test1")?.pageCount)

        LocalComicStore.updateProgress("loc_test1", 2, finished = true)
        assertEquals(2, LocalComicStore.getById("loc_test1")?.lastReadPage)
        assertTrue(LocalComicStore.getById("loc_test1")?.finished == true)

        assertTrue(LocalComicStore.rename("loc_test1", "改名后"))
        assertEquals("改名后", LocalComicStore.getById("loc_test1")?.title)

        LocalComicStore.delete("loc_test1")
        assertNull(LocalComicStore.getById("loc_test1"))
    }

    @Test
    fun pickPrimaryRelatedTag_skipsGenericLanguageTags() {
        val tags = listOf(
            TagRef(Source.EH, "language", "chinese", "中文"),
            TagRef(Source.EH, "language", "translated", "翻译"),
            TagRef(Source.JM, null, "全彩", "全彩"),
            TagRef(Source.EH, "parody", "genshin impact", "原神"),
        )
        val picked = pickPrimaryRelatedTag(tags)
        assertNotNull(picked)
        assertEquals("genshin impact", picked?.rawName)
    }

    @Test
    fun parseSharedText_recognizesEhJmPicaAndSearchFallback() {
        val eh = parseSharedText("分享给你 https://e-hentai.org/g/2987654/a1b2c3d4e5/ 看看")
        assertEquals(ShareTarget.DirectEdition(EditionKey(Source.EH, "2987654/a1b2c3d4e5")), eh)

        val ex = parseSharedText("https://exhentai.org/g/12345/deadbeef00/")
        assertEquals(ShareTarget.DirectEdition(EditionKey(Source.EH, "12345/deadbeef00")), ex)

        val jmUrl = parseSharedText("https://18comic.vip/album/422866/title")
        assertEquals(ShareTarget.DirectEdition(EditionKey(Source.JM, "422866")), jmUrl)

        val jmCode = parseSharedText("快去看 JM#1501943 超神")
        assertEquals(ShareTarget.DirectEdition(EditionKey(Source.JM, "1501943")), jmCode)

        val jmZh = parseSharedText("禁漫：512345")
        assertEquals(ShareTarget.DirectEdition(EditionKey(Source.JM, "512345")), jmZh)

        val pica = parseSharedText("pica:5c1234567890abcdef123456")
        assertEquals(ShareTarget.DirectEdition(EditionKey(Source.PICA, "5c1234567890abcdef123456")), pica)

        val search = parseSharedText("  鹤井 同人志  ")
        assertEquals(ShareTarget.SearchQuery("鹤井 同人志"), search)

        assertNull(parseSharedText("   "))
    }

    @Test
    fun pendingShareHandoff_isOneShot() {
        val target = ShareTarget.DirectEdition(EditionKey(Source.JM, "1501943"))
        PendingShareHandoff.post(target)
        assertEquals(target, PendingShareHandoff.consume())
        assertNull(PendingShareHandoff.consume())
    }
}
