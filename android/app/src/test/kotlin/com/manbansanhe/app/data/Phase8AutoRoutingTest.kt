package com.manbansanhe.app.data

import com.manbansanhe.app.data.config.EhRouteConfig
import com.manbansanhe.app.data.config.JmRouteConfig
import com.manbansanhe.app.data.config.PicaRouteConfig
import com.manbansanhe.app.data.config.RouteConfigAlgorithms
import com.manbansanhe.app.data.config.SourceConfigBundle
import com.manbansanhe.app.data.config.mergeRemoteWithBuiltIn
import com.manbansanhe.app.data.config.normalizeHost
import com.manbansanhe.app.data.config.promoteDomain
import com.manbansanhe.app.data.config.reorderDomainsByLatency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8AutoRoutingTest {

    @Test
    fun normalizeHostHandlesProtocolPathCaseAndRejectsInvalid() {
        assertEquals("www.example.com", normalizeHost("  HTTPS://Www.Example.COM/Path/To?x=1#h  "))
        assertEquals("cdn.example.com", normalizeHost("http://cdn.example.com/"))
        assertEquals("www.cdnutc.cc", normalizeHost("www.cdnutc.cc"))
        assertEquals("www.cdnutc.cc", normalizeHost("  www.cdnutc.cc/  "))
        assertEquals("www.cdnutc.cc", RouteConfigAlgorithms.normalizeHost("https://WWW.CDNUTC.CC/a/b"))

        assertNull(normalizeHost(""))
        assertNull(normalizeHost("   "))
        assertNull(normalizeHost("localhost"))
        assertNull(normalizeHost("https://"))
        assertNull(normalizeHost("bad host.com"))
        assertNull(normalizeHost("bad_host.com"))
        assertNull(normalizeHost("a..com"))
        assertNull(normalizeHost("-leading.com"))
        assertNull(normalizeHost("trailing-.com"))
        assertNull(normalizeHost(".com"))
    }

    @Test
    fun promoteDomainPutsNormalizedPreferredFirstAndDedupesCaseInsensitively() {
        assertEquals(
            listOf("b.com", "a.com"),
            promoteDomain(listOf("a.com", "B.com", "b.com"), "https://B.com/path"),
        )
        assertEquals(
            listOf("c.com", "a.com", "b.com"),
            promoteDomain(listOf("a.com", "b.com"), "c.com"),
        )
        // 非法 preferred 不置顶，但仍保持原有顺序并做大小写不敏感去重
        assertEquals(
            listOf("A.com", "b.com"),
            promoteDomain(listOf("A.com", "a.com", "b.com"), "not a host"),
        )
        assertEquals(
            listOf("x.com", "A.com", "b.com"),
            RouteConfigAlgorithms.promoteDomain(listOf("A.com", "a.com", "b.com"), "x.com"),
        )
    }

    @Test
    fun reorderDomainsByLatencySortsReachableAscendingAndKeepsUnreachableOrder() {
        val domains = listOf("a.com", "b.com", "c.com", "d.com", "e.com")
        val latency = mapOf("C.COM" to 50L, "a.com" to 120L, "d.com" to 200L)
        assertEquals(
            listOf("c.com", "a.com", "d.com", "b.com", "e.com"),
            reorderDomainsByLatency(domains, latency),
        )
        // 全部不可达时保持原顺序
        assertEquals(domains, reorderDomainsByLatency(domains, emptyMap()))
        // 全部可达时按延迟升序
        assertEquals(
            listOf("b.com", "a.com"),
            RouteConfigAlgorithms.reorderDomainsByLatency(
                listOf("a.com", "b.com"),
                mapOf("a.com" to 300L, "b.com" to 10L),
            ),
        )
    }

    @Test
    fun mergeRemoteWithBuiltInPrioritizesRemoteAndFallsBackToBuiltIn() {
        val builtIn = SourceConfigBundle()
        val remote = SourceConfigBundle(
            schemaVersion = 1,
            updatedAt = 123456L,
            eh = EhRouteConfig(allowedHostSuffixes = listOf("remote-eh.com", "e-hentai.org")),
            jm = JmRouteConfig(
                apiDomains = listOf("remote-api.com", "www.cdnutc.cc"),
                imageDomains = listOf("remote-img.com"),
                allowedHostSuffixes = listOf("remote-jm.com", "18comic.vip"),
            ),
            pica = PicaRouteConfig(
                allowedHostSuffixes = listOf("remote-pica.com", "picacomic.com"),
                channels = listOf("9", "1"),
            ),
        )

        val merged = mergeRemoteWithBuiltIn(remote)

        assertEquals(SourceConfigBundle.CURRENT_SCHEMA_VERSION, merged.schemaVersion)
        assertTrue(merged.schemaVersion >= SourceConfigBundle.CURRENT_SCHEMA_VERSION)
        assertEquals(123456L, merged.updatedAt)

        // 远端排在前面，随后补入内置默认并去重
        assertEquals("remote-api.com", merged.jm.apiDomains.first())
        assertTrue(merged.jm.apiDomains.contains("www.cdnutc.cc"))
        assertTrue(merged.jm.apiDomains.containsAll(builtIn.jm.apiDomains))
        assertEquals(builtIn.jm.apiDomains.size + 1, merged.jm.apiDomains.size)

        assertEquals("remote-img.com", merged.jm.imageDomains.first())
        assertTrue(merged.jm.imageDomains.containsAll(builtIn.jm.imageDomains))
        assertEquals(builtIn.jm.imageDomains.size + 1, merged.jm.imageDomains.size)

        assertEquals("remote-jm.com", merged.jm.allowedHostSuffixes.first())
        assertEquals(
            merged.jm.allowedHostSuffixes.size,
            merged.jm.allowedHostSuffixes.map { it.lowercase() }.distinct().size,
        )

        assertEquals("remote-eh.com", merged.eh.allowedHostSuffixes.first())
        assertEquals(
            merged.eh.allowedHostSuffixes.size,
            merged.eh.allowedHostSuffixes.map { it.lowercase() }.distinct().size,
        )

        assertEquals("remote-pica.com", merged.pica.allowedHostSuffixes.first())
        assertEquals("9", merged.pica.channels.first())
        assertTrue(merged.pica.channels.containsAll(builtIn.pica.channels))
        assertEquals(
            merged.pica.allowedHostSuffixes.size,
            merged.pica.allowedHostSuffixes.map { it.lowercase() }.distinct().size,
        )

        // 显式传入自定义内置兜底时也能正确合并
        val customBuiltIn = SourceConfigBundle(
            jm = JmRouteConfig(apiDomains = listOf("custom-builtin.com")),
        )
        val customMerged = mergeRemoteWithBuiltIn(remote, customBuiltIn)
        assertEquals("remote-api.com", customMerged.jm.apiDomains.first())
        assertTrue(customMerged.jm.apiDomains.contains("custom-builtin.com"))
        assertEquals(SourceConfigBundle.CURRENT_SCHEMA_VERSION, customMerged.schemaVersion)
    }

    @Test
    fun mergeRemoteWithBuiltInUsesBuiltInListsWhenRemoteListsAreEmpty() {
        val builtIn = SourceConfigBundle()
        val remote = SourceConfigBundle(
            eh = EhRouteConfig(allowedHostSuffixes = emptyList()),
            jm = JmRouteConfig(
                apiDomains = emptyList(),
                imageDomains = emptyList(),
                allowedHostSuffixes = emptyList(),
            ),
            pica = PicaRouteConfig(
                allowedHostSuffixes = emptyList(),
                channels = emptyList(),
            ),
        )

        val merged = mergeRemoteWithBuiltIn(remote, builtIn)

        assertEquals(builtIn.jm.apiDomains, merged.jm.apiDomains)
        assertEquals(builtIn.jm.imageDomains, merged.jm.imageDomains)
        assertEquals(builtIn.jm.allowedHostSuffixes, merged.jm.allowedHostSuffixes)
        assertEquals(builtIn.eh.allowedHostSuffixes, merged.eh.allowedHostSuffixes)
        assertEquals(builtIn.pica.allowedHostSuffixes, merged.pica.allowedHostSuffixes)
        assertEquals(builtIn.pica.channels, merged.pica.channels)
        assertNotNull(merged.jm.apiDomains.firstOrNull())
        assertNotNull(merged.jm.imageDomains.firstOrNull())
        assertEquals(SourceConfigBundle.CURRENT_SCHEMA_VERSION, merged.schemaVersion)
    }
}
