package com.manbansanhe.app.data.repository

import androidx.room.withTransaction
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.*
import com.manbansanhe.app.data.prefs.BookshelfLayoutGrouping
import com.manbansanhe.app.data.prefs.BookshelfSortSpec
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ShelfRepository(private val db: AppDatabase, private val library: LibraryRepository) {
    private val dao = db.shelf()
    private val downloads = db.downloads()
    private val records = db.library()

    private val _totalCount = MutableStateFlow(0)
    val totalCount: StateFlow<Int> = _totalCount.asStateFlow()

    private val _unmatchedShelfTotalCount = MutableStateFlow(0)
    val unmatchedShelfTotalCount: StateFlow<Int> = _unmatchedShelfTotalCount.asStateFlow()

    private val _sourceCounts = MutableStateFlow<Map<Source, Int>>(emptyMap())
    val sourceCounts: StateFlow<Map<Source, Int>> = _sourceCounts.asStateFlow()

    val comments = dao.comments().map { rows -> rows.map { Comment(it.id, it.editionId, it.body, it.createdAt) } }

    suspend fun comment(editionId: Long, body: String): Long {
        require(body.isNotBlank())
        return dao.add(CommentEntity(editionId = editionId, body = body.trim(), createdAt = System.currentTimeMillis()))
    }

    suspend fun deleteComment(id: Long) = dao.deleteComment(id)

    suspend fun page(
        shelf: Shelf,
        source: Source?,
        request: PageRequest.Indexed,
        grouped: Boolean = false,
        sort: BookshelfSortSpec = BookshelfSortSpec(),
        query: String = "",
        layoutGrouping: BookshelfLayoutGrouping? = null,
        collectionFilterIds: Set<Long>? = null,
        updatedFilterIds: Set<Long>? = null,
    ) = db.withTransaction {
        val rows = dao.sortRows(shelf, source)
        _unmatchedShelfTotalCount.value = rows.size
        val q = query.trim()
        val filteredRows = rows.filter { row ->
            matchesQuery(row, q) &&
                (collectionFilterIds == null || row.editionId in collectionFilterIds) &&
                (updatedFilterIds == null || row.editionId in updatedFilterIds)
        }
        val effectiveGrouping = if (source != null) {
            BookshelfLayoutGrouping.FLAT
        } else {
            layoutGrouping ?: if (grouped) {
                BookshelfLayoutGrouping.BY_SOURCE
            } else {
                BookshelfLayoutGrouping.FLAT
            }
        }
        val ids = when (effectiveGrouping) {
            BookshelfLayoutGrouping.BY_SOURCE ->
                Source.entries.flatMap { src ->
                    BookshelfSortStore.sortRows(filteredRows.filter { it.source == src }, shelf, sort)
                }
            BookshelfLayoutGrouping.SAME_WORK ->
                BookshelfSortStore.sortRowsClusteredByWork(filteredRows, shelf, sort)
            BookshelfLayoutGrouping.FLAT ->
                BookshelfSortStore.sortRows(filteredRows, shelf, sort)
        }
        _totalCount.value = ids.size
        val counts = dao.sourceCounts(shelf).associate { it.source to it.cnt }
        _sourceCounts.value = Source.entries.associateWith { counts[it] ?: 0 }
        if (ids.isEmpty()) return@withTransaction PageResult.Indexed<Card>(emptyList(), 1, 0)
        val total = (ids.size - 1) / request.size + 1
        val page = request.page.coerceAtMost(total)
        val cards = ids.drop((page - 1) * request.size).take(request.size).map { library.card(it) }
        PageResult.Indexed(cards, page, total)
    }

    private fun matchesQuery(row: com.manbansanhe.app.data.db.dao.ShelfSortRow, q: String): Boolean {
        if (q.isEmpty()) return true
        return row.title.contains(q, ignoreCase = true) ||
            row.author.orEmpty().contains(q, ignoreCase = true) ||
            row.remoteId.contains(q, ignoreCase = true)
    }

    suspend fun matchingEditionIds(
        shelf: Shelf,
        source: Source?,
        query: String = "",
        collectionFilterIds: Set<Long>? = null,
        updatedFilterIds: Set<Long>? = null,
    ): Set<Long> {
        val q = query.trim()
        return dao.sortRows(shelf, source)
            .filter { row ->
                matchesQuery(row, q) &&
                    (collectionFilterIds == null || row.editionId in collectionFilterIds) &&
                    (updatedFilterIds == null || row.editionId in updatedFilterIds)
            }
            .map { it.editionId }
            .toSet()
    }

    private data class Frozen(val plan: ClearPlan, val selection: Set<Long>?, val rows: Map<Long, Any>)
    private val pending = java.util.concurrent.atomic.AtomicReference<Frozen?>()

    private suspend fun snapshot(shelf: Shelf, source: Source?, selection: Set<Long>?): Map<Long, Any> {
        val ids = dao.ids(shelf, source).filter { selection == null || it in selection }
        require(selection == null || ids.toSet() == selection)
        return ids.associateWith { id ->
            when (shelf) {
                Shelf.FAVORITES -> checkNotNull(records.favorite(id))
                Shelf.HISTORY -> checkNotNull(records.progress(id)) to records.marks(id)
                Shelf.DOWNLOADED -> {
                    val off = checkNotNull(downloads.offline(id))
                    val task = downloads.forEdition(id)
                    Triple(off.taskId, off.pageCount, task?.let { it.id to it.generation })
                }
            }
        }
    }

    // null denotes the entire filtered shelf, never the current page.
    suspend fun plan(shelf: Shelf, source: Source?, selection: Set<Long>?): ClearPlan = db.withTransaction {
        val selected = selection?.toSet()
        val rows = snapshot(shelf, source, selected)
        require(rows.isNotEmpty())
        val plan = ClearPlan(UUID.randomUUID().toString(), shelf, source, rows.keys.toSet())
        pending.set(Frozen(plan, selected, rows))
        plan
    }

    fun cancel() = pending.set(null)

    /** Queue rows returned here are already REMOVING. The engine continues file cleanup by RunKey. */
    suspend fun confirm(token: String, shelf: Shelf, source: Source?, selection: Set<Long>?): List<RunKey> =
        db.withTransaction {
            val frozen = checkNotNull(pending.getAndSet(null))
            val plan = frozen.plan
            check(plan.token == token && plan.shelf == shelf && plan.source == source &&
                frozen.selection == selection && frozen.rows == snapshot(shelf, source, selection)) {
                "书架已变化，请重新确认"
            }
            frozen.rows.keys.mapNotNull { id ->
                when (shelf) {
                    Shelf.FAVORITES -> { dao.unfavorite(id); null }
                    Shelf.HISTORY -> { dao.deleteProgress(id); dao.deleteMarks(id); null }
                    Shelf.DOWNLOADED -> markRemoving(id)
                }
            }
        }

    private suspend fun markRemoving(id: Long): RunKey {
        val offline = checkNotNull(downloads.offline(id))
        val old = downloads.forEdition(id)
        val now = System.currentTimeMillis()
        val next = (old?.generation ?: 0L) + 1
        if (old == null) {
            downloads.insert(DownloadTaskEntity(offline.taskId, id, next, DownloadStatus.REMOVING,
                offline.pageCount, offline.pageCount, null, now))
        } else {
            check(offline.taskId == old.id)
            check(downloads.transition(old.id, old.generation, old.status, DownloadStatus.REMOVING, now) == 1)
        }
        downloads.deleteOffline(id)
        return RunKey(offline.taskId, next)
    }
}
