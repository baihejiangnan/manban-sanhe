package com.manbansanhe.app.ui.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageJumpParserTest {
    @Test
    fun normalizesFullWidthDigitsAndStripsCommasAndSpaces() {
        assertEquals(2, parseJumpInput("２"))
        assertEquals(1234, parseJumpInput(" １，２３４ "))
        assertEquals(1024, parseJumpInput("1,024"))
        assertEquals(5, parseJumpInput("0000000000005"))
        assertEquals(0, parseJumpInput("0000000000000"))
        assertEquals(Int.MAX_VALUE, parseJumpInput("99999999999999"))
    }

    @Test
    fun rejectsBlankAndNonNumericInputs() {
        assertNull(parseJumpInput(""))
        assertNull(parseJumpInput("   "))
        assertNull(parseJumpInput("12a"))
        assertNull(parseJumpInput("-5"))
        assertNull(parseJumpInput("1.5"))
    }
}
