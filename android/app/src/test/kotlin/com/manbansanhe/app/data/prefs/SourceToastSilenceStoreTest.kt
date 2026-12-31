package com.manbansanhe.app.data.prefs

import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Source
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceToastSilenceStoreTest {

    @After
    fun tearDown() {
        SourceToastSilenceStore.setInMemoryForTest(emptySet())
    }

    @Test
    fun classifyAndFilter_silencesSpecificSourceAndKindWithoutAffectingOthers() {
        val picaAuth = Problem("哔咔漫画需登录后浏览，请先在「我的 → 哔咔漫画」登录账号", retryable = false, source = Source.PICA)
        val ehNet = Problem("connect timed out (e-hentai.org)", retryable = true, source = Source.EH)
        val jmNet = Problem("JM 连接超时", retryable = true, source = Source.JM)

        assertEquals("PICA:AUTH", SourceToastSilenceStore.silenceKey(picaAuth))
        assertEquals("EH:NETWORK", SourceToastSilenceStore.silenceKey(ehNet))
        assertEquals("JM:NETWORK", SourceToastSilenceStore.silenceKey(jmNet))

        SourceToastSilenceStore.silenceProblems(null, listOf(picaAuth, ehNet))
        val remaining = SourceToastSilenceStore.filterUnsilenced(listOf(picaAuth, ehNet, jmNet))
        assertEquals(listOf(jmNet), remaining)

        SourceToastSilenceStore.unsilenceSource(null, Source.PICA, SourceToastSilenceStore.KIND_AUTH)
        val afterLogin = SourceToastSilenceStore.filterUnsilenced(listOf(picaAuth, ehNet))
        assertEquals(listOf(picaAuth), afterLogin)

        SourceToastSilenceStore.clearAll(null)
        assertTrue(SourceToastSilenceStore.silenced.value.isEmpty())
    }
}
