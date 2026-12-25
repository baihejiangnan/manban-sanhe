package com.manbansanhe.app.domain

import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.source.mock.*
import com.manbansanhe.app.domain.catalog.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException

class CatalogTest {
    private fun asset(source: String) = File("src/main/assets/mock/$source/catalog.json").readText()
    private val jm = MockJmSource { asset("jm") }
    private val pica = MockPicaSource { asset("pica") }
    private val eh = MockEhSource { asset("eh") }
    private val sources = listOf(eh, pica, jm)
    private val query = Query("", SearchFilter(Source.entries.toSet(), emptySet(), emptySet(), null))

    @Test fun realAssetsAndBothDirections() = runTest {
        val first = jm.browse(query, PageRequest.Indexed(1, 40)) as PageResult.Indexed
        assertTrue(first.totalPages > 12)
        assertEquals(40, first.items.size)
        assertEquals(0, (pica.browse(query.copy(text = "未收录"), PageRequest.Indexed(1, 2)) as PageResult.Indexed).totalPages)
        assertEquals("0012", jm.parse("JM0012")!!.remoteId)
        assertEquals("2981041", eh.parse("https://e-hentai.org/g/2981041/abcdef/")!!.remoteId)
        val chapters = jm.chapters("tide")
        assertNull(chapters.last().pageCount)
        assertEquals(listOf(2, 4), chapters.map { jm.pages("tide", it.id).size })
        assertTrue(eh.chapters("tide").isEmpty())
        assertEquals(7, eh.pages("tide", null).size)
        assertTrue(eh.pages("tide", null).first().height!! >= 4200)
        val tag = eh.tags("language:").single()
        assertEquals("chinese", tag.rawName)
        val filter = query.filter.copy(tags = setOf(tag.copy(displayName = "中文")))
        val projected = query.copy(filter = filter).project(sources)
        assertEquals(setOf(Source.EH), projected.keys)
        val q = projected.getValue(Source.EH)
        suspend fun fetch(token: String?) = eh.browse(q, PageRequest.Cursor(token, 300)) as PageResult.Cursor
        val one = fetch(null)
        val two = fetch(one.next!!)
        assertNull(one.prev)
        assertNull(two.next)
        assertEquals(one.items, fetch(two.prev!!).items)
        assertTrue(runCatching { eh.browse(q, PageRequest.Indexed(1, 2)) }.isFailure)
    }

    @Test fun indexedJumpCursorAndAggregateSnapshots() = runTest {
        val pager = CatalogPager(sources)
        pager.search(query.copy(filter = query.filter.copy(sources = setOf(Source.JM))), 40)
        pager.page(PageAction.Jump(13))
        assertEquals(13, (pager.state.value.pager as Pager.Indexed).page)
        pager.search(query, 4)
        val first = pager.state.value
        assertEquals(listOf(Source.JM, Source.PICA, Source.EH, Source.JM), first.items.map { it.key.source })
        pager.page(PageAction.Next)
        val second = pager.state.value
        assertEquals(Source.PICA, second.items.first().key.source)
        assertEquals(8, (first.items + second.items).map { it.key }.distinct().size)
        pager.refresh()
        assertEquals(second, pager.state.value)
        pager.page(PageAction.Prev)
        assertEquals(first, pager.state.value)
        pager.search(query.copy(text = "潮汐来信"), 5)
        assertEquals(3, pager.state.value.items.size)
        assertEquals(Pager.Cursor(false, false), pager.state.value.pager)
    }

    @Test fun streamAndRetryOnlyFailedSource() = runTest {
        var calls = 0
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val pager = CatalogPager(sources) { source, q, req ->
            if (source == jm) {
                started.complete(Unit)
                release.await()
                if (calls++ == 0) throw IOException("JM")
            }
            source.browse(q, req)
        }
        val loading = launch { pager.search(query, 6) }
        started.await()
        pager.state.first { it.items.isNotEmpty() }
        assertNull(pager.state.value.slots[0])
        release.complete(Unit)
        loading.join()
        assertEquals(setOf(Source.JM), pager.state.value.failures.keys)
        assertEquals(4, pager.state.value.items.size)
        pager.retry(Source.JM)
        assertEquals(6, pager.state.value.items.size)
        assertTrue(pager.state.value.failures.isEmpty())
    }

    @Test fun staleSourceCannotPublishAndCursorCannotLoop() = runTest {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val pager = CatalogPager(listOf(eh)) { source, q, request ->
            if (q.text == "old") {
                entered.complete(Unit)
                withContext(NonCancellable) { release.await() }
            }
            val row = source.detail("tide")
            PageResult.Cursor(listOf(row), "stuck", null)
        }
        val old = launch { pager.search(query.copy(text = "old"), 1) }
        entered.await()
        pager.search(query, 1)
        val fresh = pager.state.value
        release.complete(Unit)
        old.join()
        assertTrue(old.isCancelled)
        assertEquals(fresh, pager.state.value)
        pager.page(PageAction.Next)
        assertTrue(Source.EH in pager.state.value.failures)
    }
}
