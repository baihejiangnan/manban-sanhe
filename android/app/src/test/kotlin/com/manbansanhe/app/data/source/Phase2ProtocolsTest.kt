package com.manbansanhe.app.data.source

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.ExcludeRule
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.config.JmRouteConfig
import com.manbansanhe.app.data.prefs.ExplorePartitionStore
import com.manbansanhe.app.data.prefs.SourcePartitionConfig
import com.manbansanhe.app.data.repository.CatalogFilters
import com.manbansanhe.app.data.source.eh.EhHtmlParser
import com.manbansanhe.app.data.source.jm.JmCrypto
import com.manbansanhe.app.data.source.pica.PicaSigner
import com.manbansanhe.app.data.source.pica.RealPicaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class Phase2ProtocolsTest {

    @Test
    fun ehParser_parsesExtendedListDetailAndImagePageWithNl() {
        val listHtml = """
            <html><body>
              <table class="itg glte">
                <tr>
                  <td class="gl1e"><a href="https://e-hentai.org/g/2981041/a1b2c3d4e5/"><img src="https://ehgt.org/t/ab/cd/cover.jpg"/></a></td>
                  <td class="gl2e">
                    <div class="glink">[C105] Midnight Petals</div>
                    <div class="cn">Doujinshi</div>
                    <div class="gt" title="artist:haruka">haruka</div>
                    <div class="gt" title="language:chinese">chinese</div>
                    <div>128 pages</div>
                  </td>
                </tr>
              </table>
              <a id="dnext" href="https://e-hentai.org/?next=2981041">Next</a>
              <a id="dprev" href="https://e-hentai.org/?prev=2981099">Prev</a>
            </body></html>
        """.trimIndent()

        val cursor = EhHtmlParser.parseGalleryList(listHtml)
        assertEquals(1, cursor.items.size)
        val item = cursor.items.first()
        assertEquals(EditionKey(Source.EH, "2981041/a1b2c3d4e5"), item.key)
        assertEquals("[C105] Midnight Petals", item.title)
        assertEquals("haruka", item.author)
        assertEquals(128, item.totalPages)
        assertEquals("https://ehgt.org/t/ab/cd/cover.jpg", item.cover)
        assertEquals(2, item.tags.size)
        assertEquals("next:2981041", cursor.next)
        assertEquals("prev:2981099", cursor.prev)

        // Verify toplists.php table.ptt numeric page pagination cursor (p:N)
        val toplistHtml = """
            <html><body>
              <table class="itg gltc">
                <tr>
                  <td class="gl1c"><div class="cn">Manga</div></td>
                  <td class="gl2c"><div class="glthumb"><img src="https://ehgt.org/t/11/22/top.jpg"/></div></td>
                  <td class="gl3c"><a href="https://e-hentai.org/g/3001001/abcdef1234/"><div class="glink">Top Hit</div></a></td>
                </tr>
              </table>
              <table class="ptt"><tr><td><a href="https://e-hentai.org/toplists.php?tl=15&p=0">&lt;</a></td><td><a href="https://e-hentai.org/toplists.php?tl=15&p=2">&gt;</a></td></tr></table>
            </body></html>
        """.trimIndent()
        val topRes = EhHtmlParser.parseGalleryList(toplistHtml)
        assertEquals(1, topRes.items.size)
        assertEquals("p:2", topRes.next)
        assertEquals("p:0", topRes.prev)

        val detailHtml = """
            <html><body>
              <h1 id="gn">Midnight Petals EN</h1>
              <h1 id="gj">真夜中の花びら</h1>
              <div id="gd1"><div style="background:transparent url(https://ehgt.org/t/cover2.jpg) 0 0 no-repeat"></div></div>
              <div id="gdc"><div class="cs">Manga</div></div>
              <div id="gdd"><table><tr><td>Length:</td><td>42 pages</td></tr></table></div>
              <div id="taglist"><table>
                <tr><td class="tc">language:</td><td><a>japanese</a><a>translated</a></td></tr>
                <tr><td class="tc">artist:</td><td><a>sora</a></td></tr>
              </table></div>
              <div id="gdt">
                <a href="https://e-hentai.org/s/111111/2981041-1">1</a>
                <a href="https://e-hentai.org/s/222222/2981041-2">2</a>
              </div>
              <table class="ptt"><tr><td><a>1</a></td><td><a>3</a></td></tr></table>
            </body></html>
        """.trimIndent()

        val detail = EhHtmlParser.parseGalleryDetail(detailHtml, "2981041/a1b2c3d4e5")
        assertEquals("真夜中の花びら", detail.item.title)
        assertEquals("sora", detail.item.author)
        assertEquals(42, detail.item.totalPages)
        assertEquals(2, detail.pageLinks.size)
        assertEquals(3, detail.thumbPageCount)

        val imgHtml = """
            <html><body>
              <img id="img" src="https://123.45.67.89/h/abc/page1.jpg"/>
              <div id="i7"><a href="https://e-hentai.org/fullimg/2981041/1/orig.png">Download original</a></div>
              <a id="loadfail" onclick="return nl('54321-98765')">Reload</a>
            </body></html>
        """.trimIndent()
        val imgParsed = EhHtmlParser.parseImagePage(imgHtml)
        assertEquals("https://123.45.67.89/h/abc/page1.jpg", imgParsed.imageUrl)
        assertEquals("https://e-hentai.org/fullimg/2981041/1/orig.png", imgParsed.originalUrl)
        assertEquals("54321-98765", imgParsed.reloadNl)
    }

    @Test
    fun jmCrypto_decryptsAesEcbAndComputesLosslessDescrambleBands() {
        val ts = 1735000000L
        val secret = "185Hcomic3PAPP7R"
        val plain = """{"id":"422866","name":"Test Comic"}"""
        val keyBytes = JmCrypto.md5Hex("$ts$secret").toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
        val encrypted = Base64.getEncoder().encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))

        assertEquals(plain, JmCrypto.decryptData(encrypted, ts, secret))

        // Three scramble_id eras
        assertEquals(0, JmCrypto.calculateSliceCount(200_000L, "00001"))
        assertEquals(10, JmCrypto.calculateSliceCount(250_000L, "00001"))
        val midSlices = JmCrypto.calculateSliceCount(350_000L, "00001")
        assertTrue(midSlices in 2..20 && midSlices % 2 == 0)
        val latestSlices = JmCrypto.calculateSliceCount(500_000L, "00001")
        assertTrue(latestSlices in 2..16 && latestSlices % 2 == 0)

        // Lossless vertical bands with odd remainder height
        val height = 1923
        val slices = 10
        val bands = JmCrypto.computeDescrambleBands(height, slices)
        assertEquals(slices, bands.size)
        assertEquals(height, bands.sumOf { it.height })
        var cursor = 0
        for (b in bands) {
            assertEquals(cursor, b.dstTop)
            assertTrue(b.srcTop >= 0 && b.srcTop + b.height <= height)
            cursor += b.height
        }
        assertEquals(height, cursor)
        val parsed = JmCrypto.extractPhotoIdAndImageName("https://cdn-msp.jmapiproxy3.cc/media/photos/422866/00005.webp")
        assertEquals(422866L to "00005", parsed)
    }

    @Test
    fun picaSigner_producesDeterministicLowercaseHmacSha256() {
        val sig1 = PicaSigner.sign(
            path = "/comics?page=1&s=dd",
            method = "GET",
            timestampSeconds = 1700000000L,
            nonce = "0123456789abcdef0123456789abcdef",
            apiKey = "C69BAF41DA5ABD1FFEDC6D2FEA56B",
            hmacSecret = "secret_key",
        )
        val sig2 = PicaSigner.sign(
            path = "COMICS?PAGE=1&S=DD",
            method = "get",
            timestampSeconds = 1700000000L,
            nonce = "0123456789abcdef0123456789abcdef",
            apiKey = "C69BAF41DA5ABD1FFEDC6D2FEA56B",
            hmacSecret = "secret_key",
        )
        assertEquals(64, sig1.length)
        assertEquals(sig1, sig2)
        assertTrue(sig1.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals("original", PicaSigner.mapImageQuality(Quality.ORIGINAL))
        assertEquals("medium", PicaSigner.mapImageQuality(Quality.STANDARD))

        // Verify tobeimg / tobs / static URL normalization & imgproxy origin decode
        val tobeUrl = RealPicaSource.normalizeMediaUrl(
            "https://storage-b.picacomic.com",
            "tobeimg/sig/rs:fill:300:400:0/g:sm/aHR0cHM6Ly9zdG9yYWdlLWIucGljYWNvbWljLmNvbS9zdGF0aWMvYS5qcGc.jpg",
        )
        assertEquals(
            "https://img.picacomic.com/sig/rs:fill:300:400:0/g:sm/aHR0cHM6Ly9zdG9yYWdlLWIucGljYWNvbWljLmNvbS9zdGF0aWMvYS5qcGc.jpg",
            tobeUrl,
        )
        assertEquals(
            "https://storage-b.picacomic.com/static/a.jpg",
            RealPicaSource.decodeImgProxyOriginUrl(tobeUrl!!),
        )
        assertEquals(
            "https://storage-b.picacomic.com/static/foo/bar.jpg",
            RealPicaSource.normalizeMediaUrl("https://storage1.picacomic.com", "tobs/foo/bar.jpg"),
        )
        assertEquals(
            "https://storage1.picacomic.com/static/m/v1/cover.webp",
            RealPicaSource.normalizeMediaUrl("https://storage1.picacomic.com", "m/v1/cover.webp"),
        )

        val jmCfg = JmRouteConfig()
        assertEquals("2.1.15", jmCfg.appVersion)
        assertEquals("185Hcomic3PAPP7R", jmCfg.appSecret)
        assertTrue(jmCfg.apiDomains.contains("www.cdnutc.club"))
    }

    @Test
    fun catalogFilters_appliesExcludeRulesAndNormalizesTitlesForAggregation() {
        val item = SourceItem(
            key = EditionKey(Source.EH, "123/abc"),
            title = "[汉化组] 夜行森林 (完整版)",
            author = "A",
            cover = null,
            synopsis = null,
            tags = listOf(
                TagRef(Source.EH, "female", "glasses", "glasses"),
                TagRef(Source.EH, "language", "chinese", "chinese"),
            ),
            categories = emptyList(),
        )
        val disabledRule = ExcludeRule(1, Source.EH, "female", "glasses", enabled = false)
        val otherSourceRule = ExcludeRule(2, Source.JM, null, "glasses", enabled = true)
        val globalRule = ExcludeRule(3, null, null, "glasses", enabled = true)

        assertFalse(CatalogFilters.isExcluded(item, listOf(disabledRule, otherSourceRule)))
        assertTrue(CatalogFilters.isExcluded(item, listOf(globalRule)))

        val norm1 = CatalogFilters.normalizeTitle("[汉化组] 夜行森林 (完整版)")
        val norm2 = CatalogFilters.normalizeTitle("【精校】夜行森林")
        assertNotNull(norm1)
        assertEquals(norm1, norm2)

        // Verify hot-partition default curation & custom keyword extraction
        val rawEh = listOf(
            CategoryRef(Source.EH, "doujinshi", "同人志", "eh_cat"),
            CategoryRef(Source.EH, "manga", "单行本", "eh_cat"),
            CategoryRef(Source.EH, "misc", "杂项", "eh_cat"),
        )
        val defaultEh = ExplorePartitionStore.resolveDisplayed(Source.EH, rawEh, SourcePartitionConfig())
        assertEquals(listOf("doujinshi", "manga"), defaultEh.map { it.id })

        val withKw = ExplorePartitionStore.resolveDisplayed(
            Source.EH,
            rawEh,
            SourcePartitionConfig(visibleIds = listOf("kw:纯爱", "manga"), customKeywords = listOf("纯爱")),
        )
        assertEquals(listOf("kw:纯爱", "manga"), withKw.map { it.id })
        assertEquals("纯爱", ExplorePartitionStore.extractKeyword(withKw.first()))
    }
}
