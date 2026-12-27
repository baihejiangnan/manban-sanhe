package com.manbansanhe.app

import com.manbansanhe.app.data.network.SmartDnsPrefs
import com.manbansanhe.app.data.network.filterAndOrderAddresses
import com.manbansanhe.app.data.network.isPoisonedOrUnusableIpv6
import com.manbansanhe.app.data.network.parseDohJsonARecords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

class Phase13SmartDnsAndRibbonTest {

    @Before
    fun setUp() {
        SmartDnsPrefs.setInMemoryForTest(SmartDnsPrefs.SmartDnsSettings())
    }

    private fun v6(text: String): InetAddress {
        val addr = InetAddress.getByName(text)
        assertTrue("expected Inet6Address for $text", addr is Inet6Address)
        return addr
    }

    private fun v4(text: String): InetAddress {
        val addr = InetAddress.getByName(text)
        assertTrue("expected Inet4Address for $text", addr is Inet4Address)
        return addr
    }

    @Test
    fun poisonedIpv6_realErrorAddressesAreDetected() {
        assertTrue(isPoisonedOrUnusableIpv6(v6("2001:c73b:95ef::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("2001:c73b:95d0::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("2001:c73b::")))
    }

    @Test
    fun poisonedIpv6_reservedDiscardAndSpecialRangesAreDetected() {
        assertTrue(isPoisonedOrUnusableIpv6(v6("2001:2::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("100::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("2001:db8::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("::")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("fe80::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("ff02::1")))
        assertTrue(isPoisonedOrUnusableIpv6(v6("fec0::1")))
    }

    @Test
    fun normalPublicIpv6AndLoopbackAreNotPoisoned() {
        assertFalse(isPoisonedOrUnusableIpv6(v6("2606:4700:4700::1111")))
        assertFalse(isPoisonedOrUnusableIpv6(v6("2400:3200::1")))
        assertFalse(isPoisonedOrUnusableIpv6(v6("::1")))
        assertFalse(isPoisonedOrUnusableIpv6(v4("104.21.1.2")))
    }

    @Test
    fun filterAndOrder_preferIpv4OnlyKeepsOnlyIpv4WhenAvailable() {
        val raw = listOf(
            v6("2606:4700:4700::1111"),
            v6("2001:c73b:95ef::1"),
            v4("104.21.1.2"),
            v4("172.67.1.3"),
        )
        val result = filterAndOrderAddresses(raw, preferIpv4Only = true)
        assertEquals(2, result.size)
        assertTrue(result.all { it is Inet4Address })
        assertEquals(setOf("104.21.1.2", "172.67.1.3"), result.map { it.hostAddress }.toSet())
    }

    @Test
    fun filterAndOrder_preferAllPutsIpv4FirstAndDropsPoisonedIpv6() {
        val raw = listOf(
            v6("2606:4700:4700::1111"),
            v6("2001:c73b:95d0::1"),
            v4("104.21.1.2"),
            v6("2001:db8::1"),
        )
        val result = filterAndOrderAddresses(raw, preferIpv4Only = false)
        assertEquals(2, result.size)
        assertTrue(result[0] is Inet4Address)
        assertTrue(result[1] is Inet6Address)
        assertEquals(InetAddress.getByName("2606:4700:4700::1111"), result[1])
    }

    @Test
    fun filterAndOrder_allPoisonedIpv6ReturnsEmptyList() {
        val raw = listOf(
            v6("2001:c73b:95ef::1"),
            v6("2001:c73b:95d0::1"),
            v6("100::1"),
        )
        assertTrue(filterAndOrderAddresses(raw, preferIpv4Only = true).isEmpty())
        assertTrue(filterAndOrderAddresses(raw, preferIpv4Only = false).isEmpty())
    }

    @Test
    fun filterAndOrder_noIpv4FallsBackToValidIpv6() {
        val raw = listOf(
            v6("2001:c73b:95ef::1"),
            v6("2606:4700:4700::1111"),
        )
        val result = filterAndOrderAddresses(raw, preferIpv4Only = true)
        assertEquals(1, result.size)
        assertEquals(InetAddress.getByName("2606:4700:4700::1111"), result[0])
    }

    @Test
    fun parseDohJsonARecords_extractsOnlyValidPublicUniqueIpv4() {
        val body = """
            {
              "Status": 0,
              "TC": false,
              "Answer": [
                {"name": "picaapi.picacomic.com.", "type": 5, "TTL": 300, "data": "alias.example.com."},
                {"name": "alias.example.com.", "type": 1, "TTL": 60, "data": "104.21.1.2"},
                {"name": "alias.example.com.", "type": 1, "TTL": 60, "data": "104.21.1.2"},
                {"name": "alias.example.com.", "type": 1, "TTL": 60, "data": "172.67.1.3"},
                {"name": "bad.example.com.", "type": 1, "TTL": 60, "data": "999.1.1.1"},
                {"name": "short.example.com.", "type": 1, "TTL": 60, "data": "1.2.3"},
                {"name": "zero.example.com.", "type": 1, "TTL": 60, "data": "0.0.0.0"},
                {"name": "loop.example.com.", "type": 1, "TTL": 60, "data": "127.0.0.1"},
                {"name": "v6.example.com.", "type": 28, "TTL": 60, "data": "2606:4700::1111"}
              ]
            }
        """.trimIndent()
        val records = parseDohJsonARecords(body)
        assertEquals(listOf("104.21.1.2", "172.67.1.3"), records)
    }

    @Test
    fun parseDohJsonARecords_malformedJsonDoesNotThrow() {
        assertTrue(parseDohJsonARecords("").isEmpty())
        assertTrue(parseDohJsonARecords("not-json").isEmpty())
        assertTrue(parseDohJsonARecords("{}").isEmpty())
        assertTrue(parseDohJsonARecords("""{"Answer":"oops"}""").isEmpty())
    }

    @Test
    fun smartDnsPrefs_inMemoryDefaultsAndUpdate() {
        val defaults = SmartDnsPrefs.state.value
        assertTrue(defaults.preferIpv4Only)
        assertTrue(defaults.dohFallback)

        SmartDnsPrefs.setInMemoryForTest(
            SmartDnsPrefs.SmartDnsSettings(preferIpv4Only = false, dohFallback = false),
        )
        val updated = SmartDnsPrefs.state.value
        assertFalse(updated.preferIpv4Only)
        assertFalse(updated.dohFallback)
    }
}
