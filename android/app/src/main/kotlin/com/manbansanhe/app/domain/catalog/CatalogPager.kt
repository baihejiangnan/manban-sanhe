package com.manbansanhe.app.domain.catalog

import com.manbansanhe.app.contract.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

fun Query.project(sources: Collection<MangaSource>): Map<Source, Query> {
    val f = filter
    val projected = sources.sortedBy { it.source }.mapNotNull { adapter ->
        val id = adapter.source
        val categories = f.categories.filterTo(mutableSetOf()) { it.source == id }
        val tags = f.tags.filterTo(mutableSetOf()) { it.source == id }
        if ((f.sources.isNotEmpty() && id !in f.sources) ||
            (f.categories.isNotEmpty() && categories.isEmpty()) ||
            (f.tags.isNotEmpty() && tags.isEmpty())) null
        else id to copy(filter = SearchFilter(setOf(id), categories, tags, f.sort))
    }.toMap()
    require(f.sort == null || sources.filter { it.source in projected }.all { f.sort in it.capabilities.sorts })
    return projected
}

data class CatalogPage(
    val slots: List<SourceItem?> = emptyList(),
    val pager: Pager? = null,
    val pending: Set<Source> = emptySet(),
    val failures: Map<Source, Exception> = emptyMap()
) {
    val items get() = slots.filterNotNull()
}

private data class Lane(
    val request: PageRequest?,
    val buffer: List<SourceItem> = emptyList(),
    val cursors: Set<String?> = emptySet()
) {
    val exhausted get() = request == null && buffer.isEmpty()
}

private data class Snapshot(val lanes: Map<Source, Lane>, val seen: Set<EditionKey> = emptySet(), val turn: Int = 0)
private data class Frame(val start: Snapshot, val end: Snapshot, val page: CatalogPage, val previous: String? = null)
private data class Answer(val source: Source, val result: PageResult<SourceItem>?, val error: Exception?)

/** One instance per independent feed. Only the current job can publish or advance its snapshots. */
class CatalogPager(
    sources: Collection<MangaSource>,
    private val perSourceTimeoutMs: Long = 0L,
    private val fetch: suspend (MangaSource, Query, PageRequest) -> PageResult<SourceItem> =
        { source, query, request -> source.browse(query, request) }
) {
    private val adapters = sources.associateBy { it.source }
    private val mutable = MutableStateFlow(CatalogPage())
    val state = mutable.asStateFlow()
    private val history = mutableListOf<Frame>()
    private var queries = emptyMap<Source, Query>()
    private var size = 0
    private var active: Job? = null
    private var starting = Snapshot(emptyMap())

    suspend fun search(query: Query, pageSize: Int) = coroutineScope {
        require(pageSize > 0)
        val projected = query.project(adapters.values)
        val start = Snapshot(projected.keys.associateWith { id ->
            Lane(when (adapters.getValue(id).capabilities.pagination) {
                PaginationMode.INDEXED -> PageRequest.Indexed(1, pageSize)
                PaginationMode.CURSOR -> PageRequest.Cursor(null, pageSize)
            })
        })
        synchronized(this@CatalogPager) {
            active?.cancel()
            active = coroutineContext.job
            history.clear()
            queries = projected
            size = pageSize
            starting = start
            mutable.value = CatalogPage(pending = projected.keys)
        }
        load(start, projected, pageSize)
    }

    suspend fun refresh() = navigate(null, null)
    suspend fun retry(source: Source) = navigate(null, source)
    suspend fun page(action: PageAction) = navigate(action, null)

    private suspend fun navigate(action: PageAction?, retry: Source?) = coroutineScope {
        val query: Map<Source, Query>
        val count: Int
        val start: Snapshot
        var partial: Frame? = null
        var replaceLast = false
        synchronized(this@CatalogPager) {
            if (action != null && mutable.value.pending.isNotEmpty()) return@coroutineScope
            query = queries
            count = size
            val last = history.lastOrNull()
            if (action == null) {
                if (retry != null) {
                    require(last != null && retry in last.page.failures)
                    partial = last
                }
                start = last?.start ?: starting
            } else {
                requireNotNull(last)
                val pager = last.page.pager ?: return@coroutineScope
                if (query.size == 1 && pager is Pager.Indexed) {
                    val page = when (action) {
                        PageAction.Next -> pager.page + 1
                        PageAction.Prev -> pager.page - 1
                        is PageAction.Jump -> action.page
                    }
                    require(page in 1..pager.total)
                    start = Snapshot(mapOf(query.keys.single() to Lane(PageRequest.Indexed(page, count))))
                } else {
                    require(pager is Pager.Cursor && action !is PageAction.Jump)
                    if (action == PageAction.Prev) {
                        require(pager.canPrev)
                        if (history.size > 1) {
                            history.removeAt(history.lastIndex)
                            mutable.value = history.last().page
                            starting = history.last().start
                            return@coroutineScope
                        }
                        start = Snapshot(mapOf(query.keys.single() to Lane(PageRequest.Cursor(last.previous, count))))
                    } else {
                        require(pager.canNext && last.page.failures.isEmpty())
                        start = last.end
                    }
                }
            }
            active?.cancel()
            active = coroutineContext.job
            starting = start
            replaceLast = last != null && (action == null || last.page.pager is Pager.Indexed)
            mutable.value = mutable.value.copy(pending = retry?.let { setOf(it) } ?: query.keys)
        }
        load(start, query, count, partial, retry, replaceLast)
    }

    private suspend fun CoroutineScope.load(
        start: Snapshot,
        query: Map<Source, Query>,
        count: Int,
        partial: Frame? = null,
        retry: Source? = null,
        replaceLast: Boolean = false,
    ) {
        val owner = coroutineContext.job
        val keys = query.keys.toList()
        val base = partial?.end ?: start
        val lanes = base.lanes.toMutableMap()
        val seen = base.seen.toMutableSet()
        val failures = partial?.page?.failures.orEmpty().toMutableMap()
        failures.remove(retry)
        val pending = mutableSetOf<Source>()
        val slots = MutableList<SourceItem?>(count) { partial?.page?.slots?.getOrNull(it) }
        var turn = base.turn
        val assigned = MutableList<Source?>(count) { null }
        val reserved = mutableSetOf<Int>()
        val responses = Channel<Answer>(Channel.UNLIMITED)
        var singlePager: Pager? = null
        var prev: String? = null

        fun publish(finished: Boolean) = synchronized(this@CatalogPager) {
            if (active !== owner || !owner.isActive) throw CancellationException()
            val prevCount = if (replaceLast) (history.size - 1).coerceAtLeast(0) else history.size
            val pager = when {
                !finished || keys.isEmpty() -> null
                keys.size == 1 -> singlePager
                else -> Pager.Cursor(prevCount > 0, failures.isEmpty() && lanes.values.any { !it.exhausted })
            }
            val page = CatalogPage(if (finished && failures.isEmpty()) slots.filterNotNull() else slots.toList(),
                pager, pending.toSet(), failures.toMap())
            if (finished) {
                val frame = Frame(start, Snapshot(lanes.toMap(), seen.toSet(), turn), page, prev)
                if (replaceLast && history.isNotEmpty()) {
                    history[history.lastIndex] = frame
                } else {
                    history.add(frame)
                }
                active = null
            }
            mutable.value = page
        }

        fun request(id: Source, req: PageRequest) {
            pending.add(id)
            launch {
                val answer = try {
                    val result = if (perSourceTimeoutMs > 0L) {
                        withTimeout(perSourceTimeoutMs) {
                            fetch(adapters.getValue(id), query.getValue(id), req)
                        }
                    } else {
                        fetch(adapters.getValue(id), query.getValue(id), req)
                    }
                    require(result.items.all { it.key.source == id })
                    require((result is PageResult.Cursor) == (req is PageRequest.Cursor))
                    Answer(id, result, null)
                } catch (e: TimeoutCancellationException) {
                    Answer(id, null, java.io.IOException("${id.name} 检索超时，请检查代理后重试", e))
                } catch (e: CancellationException) {
                    owner.cancel(e)
                    throw e
                } catch (e: Exception) {
                    Answer(id, null, e)
                } catch (t: Throwable) {
                    Answer(id, null, RuntimeException(t.message ?: "${id.name} 异常", t))
                }
                responses.send(answer)
            }
        }

        while (true) {
            ensureActive()
            for (i in slots.indices) {
                if (i in reserved || slots[i] != null || assigned[i] != null) continue
                if (retry != null && (retry in failures || lanes.getValue(retry).exhausted)) break
                val index = keys.indices.map { (turn + it) % keys.size }.firstOrNull {
                    keys[it] !in failures && !lanes.getValue(keys[it]).exhausted
                } ?: break
                assigned[i] = retry ?: keys[index]
                turn = (index + 1) % keys.size
            }
            var redistribute = false
            for (id in keys) {
                var lane = lanes.getValue(id)
                for (index in assigned.indices) {
                    if (assigned[index] != id) continue
                    if (id in failures) {
                        reserved.add(index)
                        assigned[index] = null
                        continue
                    }
                    if (lane.exhausted) {
                        assigned[index] = null
                        redistribute = true
                        continue
                    }
                    if (lane.buffer.isEmpty()) {
                        if (id !in pending) request(id, checkNotNull(lane.request))
                        break
                    }
                    val item = lane.buffer.first()
                    lane = lane.copy(buffer = lane.buffer.drop(1))
                    slots[index] = item
                    assigned[index] = null
                    seen.add(item.key)
                }
                lanes[id] = lane
            }
            if (redistribute) continue
            if (pending.isEmpty()) break
            publish(false)
            val (id, result, error) = responses.receive()
            pending.remove(id)
            if (error != null) {
                failures[id] = error
                continue
            }
            val lane = lanes.getValue(id)
            val req = lane.request!!
            val items = result!!.items
            val next = when (result) {
                is PageResult.Indexed -> {
                    singlePager = Pager.Indexed(result.page, result.totalPages)
                    if (result.page < result.totalPages) PageRequest.Indexed(result.page + 1, count) else null
                }
                is PageResult.Cursor -> {
                    prev = result.prev
                    singlePager = Pager.Cursor(prev != null, result.next != null)
                    result.next?.let { PageRequest.Cursor(it, count) }
                }
            }
            val visited = if (req is PageRequest.Cursor) lane.cursors + req.token else lane.cursors
            if (next is PageRequest.Cursor && next.token in visited ||
                req is PageRequest.Indexed && (result as PageResult.Indexed).page != req.page && result.totalPages != 0) {
                failures[id] = IllegalStateException("分页未前进，请重新查询")
                continue
            }
            if (keys.size == 1) {
                require(items.size <= count)
                items.forEachIndexed { i, item -> slots[i] = item }
                lanes[id] = Lane(next, cursors = visited)
                break
            }
            lanes[id] = Lane(next, items.distinctBy { it.key }.filter { it.key !in seen }, visited)
        }
        publish(true)
    }
}
