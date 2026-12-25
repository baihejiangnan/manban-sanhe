package com.manbansanhe.app.domain

import com.manbansanhe.app.contract.*
import com.manbansanhe.app.domain.mapping.PageOrder
import com.manbansanhe.app.domain.reading.ReadingSession
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class MappingTest {
    private fun order(id: Long, vararg lengths: Int): PageOrder {
        val chapters = lengths.mapIndexed { i, _ -> Chapter(id, "0$i", i, "test", null) }
        val pages = chapters.flatMap { c -> List(lengths[c.ordinal]) { PageRef(id, c.chapterId, it, "test", 1, 1, "1") } }
        return PageOrder(id, chapters, pages)
    }

    @Test fun unequalLengthsNeedRealPrefixesAndExplicitCorrespondence() {
        val a = order(1, 2, 8)
        val b = order(2, 6, 4)
        val from = ReadingAnchor(1, "01", 1, 0.5)
        assertEquals(from, a.locate(3, 0.5))
        val mapped = a.map(from, b, null)
        assertEquals(0.6, mapped.confidence, 0.0)
        assertEquals(ReadingAnchor(2, "00", 3, 0.5), mapped.candidate)
        assertEquals(MappingBasis.KNOWN_PAGE_ORDER, mapped.basis)
        val same = a.map(from, b, null, "01")
        assertEquals(1.0, same.confidence, 0.0)
        assertEquals(MappingBasis.SAME_CHAPTER, same.basis)
        val missing = a.map(from, order(3, 0, 2), null)
        assertNull(missing.candidate)
        assertEquals(0.0, missing.confidence, 0.0)
        assertEquals(MappingBasis.UNRESOLVED, missing.basis)
        assertThrows(IllegalArgumentException::class.java) { ReadingAnchor(1, "00", -1, 0.0) }
    }

    @Test fun previewNeverOverwritesActualUntilExplicitMovement() = runTest {
        val from = ReadingAnchor(1, "01", 1, 0.5)
        val actual = Progress(ReadingAnchor(2, "01", 2, 0.0), ReadingMode.WEBTOON, 1, false)
        val writes = mutableListOf<Progress>()
        val library = object : Library {
            override suspend fun rename(workId: Long, title: String) = error("unexpected")
            override suspend fun move(editionId: Long, toWorkId: Long?) = error("unexpected")
            override fun progress(editionId: Long) = flowOf(actual)
            override suspend fun map(from: ReadingAnchor, targetId: Long) =
                order(1, 2, 8).map(from, order(targetId, 6, 4), actual)
            override suspend fun commit(progress: Progress) { writes.add(progress) }
        }
        val session = ReadingSession(library)
        session.open(from)
        val result = session.map(2)
        assertSame(actual, result.targetProgress)
        val preview = actual.copy(anchor = result.candidate!!)
        val id = session.open(preview.anchor, from)
        assertFalse(session.settled(id, preview, true))
        assertFalse(session.settled(id, actual, false))
        assertEquals(from, session.map(3).from)
        session.close()
        assertFalse(session.settled(id, actual, true))
        assertTrue(writes.isEmpty())
        val next = session.open(preview.anchor, from)
        assertTrue(session.settled(next, actual, true))
        assertEquals(listOf(actual), writes)
    }
}
