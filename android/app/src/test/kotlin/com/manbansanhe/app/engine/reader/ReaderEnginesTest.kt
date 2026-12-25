package com.manbansanhe.app.engine.reader

import android.view.KeyEvent
import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.contract.Turn
import com.manbansanhe.app.contract.VolumeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderEnginesTest {
    @Test
    fun splitsUltraTallWebtoonIntoSafeContiguousTiles() {
        val page = PageRef(1L, "001", 0, "mock://images/long.png", 800, 4800, "1")
        val specs = splitLongPageIntoTileSpecs(page, width = 800, height = 4800)
        assertTrue("Tall page must split into multiple tiles", specs.size >= 4)
        assertEquals(0, specs.first().top)
        assertEquals(4800, specs.last().bottom)
        for (i in specs.indices) {
            val s = specs[i]
            assertEquals(0, s.left)
            assertEquals(800, s.right)
            val outW = (s.right - s.left + s.sample - 1) / s.sample
            val outH = (s.bottom - s.top + s.sample - 1) / s.sample
            assertTrue(outW <= 2048 && outH <= 2048)
            assertTrue(outW.toLong() * outH.toLong() * 4L <= 4L * 1024L * 1024L)
            if (i > 0) {
                assertEquals("Tiles must be contiguous without gaps", specs[i - 1].bottom, s.top)
            }
        }
    }

    @Test
    fun volumeInterceptorCapturesOnlyWhenUnlockedForegroundReaderWithoutDialog() {
        val interceptor = DefaultVolumeInterceptor()
        val turns = mutableListOf<Turn>()

        // Inactive initially
        assertFalse(interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_DOWN, 0, turns::add))
        assertTrue(turns.isEmpty())

        // Activate reader
        interceptor.update(VolumeState(resumed = true, unlocked = true, readerVisible = true, dialogOpen = false, enabled = true))
        assertTrue(interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_DOWN, 0, turns::add))
        assertTrue("Repeat down must be consumed without double turning", interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_DOWN, 1, turns::add))
        assertTrue("Paired up must be consumed", interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_UP, 0, turns::add))
        assertFalse("Unpaired up must pass through", interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_UP, 0, turns::add))
        assertEquals(listOf(Turn.NEXT), turns)

        // Volume up -> PREVIOUS
        assertTrue(interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0, turns::add))
        assertEquals(listOf(Turn.NEXT, Turn.PREVIOUS), turns)

        // Dialog open disables interception and clears pressed keys
        interceptor.update(VolumeState(resumed = true, unlocked = true, readerVisible = true, dialogOpen = true, enabled = true))
        assertFalse(interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP, 0, turns::add))
        assertFalse(interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_DOWN, 0, turns::add))

        // Locked disables interception
        interceptor.update(VolumeState(resumed = true, unlocked = false, readerVisible = true, dialogOpen = false, enabled = true))
        assertFalse(interceptor.dispatchKey(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.ACTION_DOWN, 0, turns::add))
    }
}
