package com.manbansanhe.app.ui.designsystem.theme

import com.manbansanhe.app.contract.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Table-driven state machine tests verifying orthogonal color mode vs single-color accent
 * shallow-history retention (MONO / SINGLE / FLOW) and v0.3.2 upgrade lazy-backfill.
 */
class PaletteModeReducerTest {

    private val singleAccents = listOf(Palette.INK, Palette.PINE, Palette.WISTERIA, Palette.AMBER)

    @Test
    fun `switching single to mono and back restores every single accent`() {
        for (accent in singleAccents) {
            // 1. User selects a single accent
            val s1 = PaletteModeReducer.selectSinglePalette(accent)
            assertEquals(InterfaceColorMode.SINGLE, s1.mode)
            assertEquals(accent, s1.activePalette)
            assertEquals(accent, s1.lastSinglePalette)
            assertFalse(s1.followPlatformAccent)

            // 2. Switch to MONO: activePalette becomes ROSE sentinel, lastSinglePalette stays preserved
            val s2 = PaletteModeReducer.switchMode(InterfaceColorMode.MONO, s1.activePalette, s1.lastSinglePalette)
            assertEquals(InterfaceColorMode.MONO, s2.mode)
            assertEquals(Palette.ROSE, s2.activePalette)
            assertEquals(accent, s2.lastSinglePalette)
            assertFalse(s2.followPlatformAccent)

            // 3. Switch back to SINGLE: must restore the exact prior accent, never reset to INK
            val s3 = PaletteModeReducer.switchMode(InterfaceColorMode.SINGLE, s2.activePalette, s2.lastSinglePalette)
            assertEquals(InterfaceColorMode.SINGLE, s3.mode)
            assertEquals(accent, s3.activePalette)
            assertEquals(accent, s3.lastSinglePalette)
            assertFalse(s3.followPlatformAccent)
        }
    }

    @Test
    fun `switching single to mono to flow and back to single preserves accent`() {
        for (accent in singleAccents) {
            val s1 = PaletteModeReducer.selectSinglePalette(accent)
            val s2 = PaletteModeReducer.switchMode(InterfaceColorMode.MONO, s1.activePalette, s1.lastSinglePalette)
            val s3 = PaletteModeReducer.switchMode(InterfaceColorMode.FLOW, s2.activePalette, s2.lastSinglePalette)
            assertTrue(s3.followPlatformAccent)
            assertEquals(accent, s3.lastSinglePalette)

            val s4 = PaletteModeReducer.switchMode(InterfaceColorMode.SINGLE, s3.activePalette, s3.lastSinglePalette)
            assertEquals(InterfaceColorMode.SINGLE, s4.mode)
            assertEquals(accent, s4.activePalette)
            assertFalse(s4.followPlatformAccent)
        }
    }

    @Test
    fun `upgraded v032 user without stored lastSinglePalette backfills current accent before switching to mono`() {
        // Legacy user was on WISTERIA before last_single_palette_v1 existed (stored default = INK)
        val afterMono = PaletteModeReducer.switchMode(
            targetMode = InterfaceColorMode.MONO,
            currentPalette = Palette.WISTERIA,
            storedLastSingle = Palette.INK,
        )
        assertEquals(Palette.ROSE, afterMono.activePalette)
        assertEquals(Palette.WISTERIA, afterMono.lastSinglePalette)

        val backToSingle = PaletteModeReducer.switchMode(
            targetMode = InterfaceColorMode.SINGLE,
            currentPalette = afterMono.activePalette,
            storedLastSingle = afterMono.lastSinglePalette,
        )
        assertEquals(Palette.WISTERIA, backToSingle.activePalette)
    }

    @Test
    fun `fresh mono user with no prior single accent falls back safely to INK`() {
        val next = PaletteModeReducer.switchMode(
            targetMode = InterfaceColorMode.SINGLE,
            currentPalette = Palette.ROSE,
            storedLastSingle = Palette.ROSE,
        )
        assertEquals(Palette.INK, next.activePalette)
        assertEquals(Palette.INK, next.lastSinglePalette)
    }
}
