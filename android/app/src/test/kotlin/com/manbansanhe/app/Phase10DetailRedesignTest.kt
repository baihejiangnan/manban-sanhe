package com.manbansanhe.app

import com.manbansanhe.app.data.prefs.toggleChapterStarSet
import com.manbansanhe.app.presentation.PendingSearchHandoff
import com.manbansanhe.app.presentation.parseAuthorNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10DetailRedesignTest {

    @Test
    fun toggleChapterStarSetAddsAndRemovesAndKeepsOthers() {
        val base = setOf("c1", "c2")
        val added = toggleChapterStarSet(base, "c3")
        assertEquals(setOf("c1", "c2", "c3"), added)
        assertEquals(setOf("c1", "c2"), base)

        val removed = toggleChapterStarSet(added, "c2")
        assertEquals(setOf("c1", "c3"), removed)
        assertTrue("c1" in removed && "c3" in removed)
    }

    @Test
    fun parseAuthorNamesRejectsBlankAndUnknown() {
        assertTrue(parseAuthorNames(null).isEmpty())
        assertTrue(parseAuthorNames("").isEmpty())
        assertTrue(parseAuthorNames("   ").isEmpty())
        assertTrue(parseAuthorNames("未知作者").isEmpty())
        assertTrue(parseAuthorNames("UNKNOWN").isEmpty())
        assertTrue(parseAuthorNames("unknown").isEmpty())
    }

    @Test
    fun parseAuthorNamesSplitsMultipleSeparators() {
        assertEquals(
            listOf("A", "B", "C", "D"),
            parseAuthorNames("A/B, C，D"),
        )
        assertEquals(
            listOf("甲", "乙", "丙"),
            parseAuthorNames("甲、乙; 丙"),
        )
        assertEquals(
            listOf("X", "Y", "Z"),
            parseAuthorNames("X | Y & Z"),
        )
    }

    @Test
    fun parseAuthorNamesStripsBracketNoise() {
        assertEquals(listOf("朝凪"), parseAuthorNames("[汉化组] 朝凪"))
        assertEquals(listOf("作者甲"), parseAuthorNames("【汉化组】作者甲（嵌字）"))
    }

    @Test
    fun parseAuthorNamesFallsBackForBracketOnlySegment() {
        assertEquals(listOf("汉化组"), parseAuthorNames("[汉化组]"))
        assertEquals(listOf("汉化组"), parseAuthorNames("(汉化组)"))
        assertEquals(listOf("汉化组"), parseAuthorNames("【汉化组】"))
        assertEquals(listOf("汉化组"), parseAuthorNames("（汉化组）"))
    }

    @Test
    fun parseAuthorNamesDeduplicatesIgnoringCaseAndTruncatesToFour() {
        assertEquals(
            listOf("Alpha", "BETA"),
            parseAuthorNames("Alpha, alpha, BETA, beta"),
        )
        assertEquals(
            listOf("a1", "a2", "a3", "a4"),
            parseAuthorNames("a1,a2,a3,a4,a5,a6"),
        )
    }

    @Test
    fun pendingSearchHandoffConsumesOnlyOnce() {
        PendingSearchHandoff.post("  搜索词  ")
        assertEquals("搜索词", PendingSearchHandoff.consume())
        assertNull(PendingSearchHandoff.consume())

        PendingSearchHandoff.post("")
        PendingSearchHandoff.post("   ")
        assertNull(PendingSearchHandoff.consume())
    }
}
