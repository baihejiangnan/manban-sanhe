package com.manbansanhe.app.data.prefs

import android.content.Context
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.data.db.dao.ShelfSortRow
import com.manbansanhe.app.data.repository.CatalogFilters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BookshelfLayoutGrouping(val label: String) {
    FLAT("全局平铺"),
    SAME_WORK("同作相邻"),
    BY_SOURCE("按源分组"),
}

enum class BookshelfSortField(val label: String) {
    ADDED_AT("收藏日期"),
    LAST_READ("最近阅读"),
    TITLE("作品名称"),
    UNREAD_FIRST("未读优先"),
}

data class BookshelfSortSpec(
    val field: BookshelfSortField = BookshelfSortField.ADDED_AT,
    val ascending: Boolean = false,
)

object BookshelfSortStore {
    private const val PREFS_NAME = "petalo_bookshelf_sort_v1"
    private const val KEY_FIELD = "field"
    private const val KEY_ASCENDING = "ascending"
    private const val KEY_LAYOUT_GROUPING = "layout_grouping"

    private val _spec = MutableStateFlow(BookshelfSortSpec())
    val spec: StateFlow<BookshelfSortSpec> = _spec.asStateFlow()

    private val _layoutGrouping = MutableStateFlow(BookshelfLayoutGrouping.FLAT)
    val layoutGrouping: StateFlow<BookshelfLayoutGrouping> = _layoutGrouping.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun clearSearchQuery() {
        _searchQuery.value = ""
    }

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawField = sp.getString(KEY_FIELD, BookshelfSortField.ADDED_AT.name)
        val field = BookshelfSortField.entries.firstOrNull { it.name == rawField }
            ?: BookshelfSortField.ADDED_AT
        val ascending = sp.getBoolean(KEY_ASCENDING, field == BookshelfSortField.TITLE)
        _spec.value = BookshelfSortSpec(field = field, ascending = ascending)
        val rawGrouping = sp.getString(KEY_LAYOUT_GROUPING, BookshelfLayoutGrouping.FLAT.name)
        _layoutGrouping.value = BookshelfLayoutGrouping.entries.firstOrNull { it.name == rawGrouping }
            ?: BookshelfLayoutGrouping.FLAT
    }

    fun setGrouping(context: Context, mode: BookshelfLayoutGrouping) {
        _layoutGrouping.value = mode
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT_GROUPING, mode.name)
            .apply()
    }

    fun cycleGrouping(context: Context): BookshelfLayoutGrouping {
        val next = when (_layoutGrouping.value) {
            BookshelfLayoutGrouping.FLAT -> BookshelfLayoutGrouping.SAME_WORK
            BookshelfLayoutGrouping.SAME_WORK -> BookshelfLayoutGrouping.BY_SOURCE
            BookshelfLayoutGrouping.BY_SOURCE -> BookshelfLayoutGrouping.FLAT
        }
        setGrouping(context, next)
        return next
    }

    internal fun setGroupingForSync(mode: BookshelfLayoutGrouping) {
        _layoutGrouping.value = mode
    }

    fun select(context: Context, field: BookshelfSortField) {
        val cur = _spec.value
        val next = if (cur.field == field) {
            cur.copy(ascending = !cur.ascending)
        } else {
            BookshelfSortSpec(field = field, ascending = field == BookshelfSortField.TITLE)
        }
        _spec.value = next
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FIELD, next.field.name)
            .putBoolean(KEY_ASCENDING, next.ascending)
            .apply()
    }

    private fun primaryTime(row: ShelfSortRow, shelf: Shelf): Long = when (shelf) {
        Shelf.FAVORITES -> row.addedAt ?: 0L
        Shelf.HISTORY -> row.readAt ?: 0L
        Shelf.DOWNLOADED -> row.completedAt ?: 0L
    }

    fun sortRows(rows: List<ShelfSortRow>, shelf: Shelf, spec: BookshelfSortSpec): List<Long> {
        val dir = if (spec.ascending) 1 else -1
        val comparator: Comparator<ShelfSortRow> = when (spec.field) {
            BookshelfSortField.ADDED_AT -> Comparator { a, b ->
                val c = primaryTime(a, shelf).compareTo(primaryTime(b, shelf)) * dir
                if (c != 0) c else a.editionId.compareTo(b.editionId)
            }
            BookshelfSortField.LAST_READ -> Comparator { a, b ->
                val ar = (a.readAt ?: 0L) > 0L
                val br = (b.readAt ?: 0L) > 0L
                when {
                    ar != br -> if (ar) -1 else 1
                    ar -> {
                        val c = (a.readAt ?: 0L).compareTo(b.readAt ?: 0L) * dir
                        if (c != 0) c else a.editionId.compareTo(b.editionId)
                    }
                    else -> {
                        val c = primaryTime(b, shelf).compareTo(primaryTime(a, shelf))
                        if (c != 0) c else a.editionId.compareTo(b.editionId)
                    }
                }
            }
            BookshelfSortField.TITLE -> Comparator { a, b ->
                val c = a.title.lowercase().compareTo(b.title.lowercase()) * dir
                if (c != 0) c else a.editionId.compareTo(b.editionId)
            }
            BookshelfSortField.UNREAD_FIRST -> Comparator { a, b ->
                val au = a.finished != true
                val bu = b.finished != true
                when {
                    au != bu -> if (spec.ascending) {
                        if (au) 1 else -1
                    } else {
                        if (au) -1 else 1
                    }
                    else -> {
                        val c = primaryTime(b, shelf).compareTo(primaryTime(a, shelf))
                        if (c != 0) c else a.editionId.compareTo(b.editionId)
                    }
                }
            }
        }
        return rows.sortedWith(comparator).map { it.editionId }
    }

    fun sortRowsClusteredByWork(
        rows: List<ShelfSortRow>,
        shelf: Shelf,
        spec: BookshelfSortSpec,
    ): List<Long> {
        if (rows.isEmpty()) return emptyList()
        val globalOrder = sortRows(rows, shelf, spec)
        val rankById = HashMap<Long, Int>(globalOrder.size)
        globalOrder.forEachIndexed { index, id -> rankById[id] = index }

        val n = rows.size
        val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val workOwner = HashMap<Long, Int>()
        val titleOwner = HashMap<String, Int>()
        rows.forEachIndexed { index, row ->
            if (row.workId > 0L) {
                val owner = workOwner.putIfAbsent(row.workId, index)
                if (owner != null) union(owner, index)
            }
            val normTitle = CatalogFilters.normalizeTitle(row.title)
            if (normTitle.length >= 2) {
                val owner = titleOwner.putIfAbsent(normTitle, index)
                if (owner != null) union(owner, index)
            }
        }

        data class Cluster(val minRank: Int, val rows: MutableList<ShelfSortRow>)
        val clusters = LinkedHashMap<Int, Cluster>()
        rows.forEachIndexed { index, row ->
            val root = find(index)
            val rank = rankById[row.editionId] ?: Int.MAX_VALUE
            val existing = clusters[root]
            if (existing == null) {
                clusters[root] = Cluster(rank, mutableListOf(row))
            } else {
                if (rank < existing.minRank) {
                    clusters[root] = Cluster(rank, existing.rows).also { it.rows.add(row) }
                } else {
                    existing.rows.add(row)
                }
            }
        }
        val orderedRows = clusters.values
            .sortedBy { it.minRank }
            .flatMap { cluster ->
                cluster.rows.sortedWith(
                    compareBy<ShelfSortRow>({ it.source.ordinal }, { it.editionId }),
                )
            }
        return orderedRows.map { it.editionId }
    }

    fun computeDragSelectionRange(
        baseSelected: Set<Long>,
        visibleIds: List<Long>,
        startIndex: Int,
        currentIndex: Int,
        selectMode: Boolean,
    ): Set<Long> {
        if (visibleIds.isEmpty()) return baseSelected
        val lo = minOf(startIndex, currentIndex).coerceIn(0, visibleIds.lastIndex)
        val hi = maxOf(startIndex, currentIndex).coerceIn(0, visibleIds.lastIndex)
        val rangeIds = visibleIds.subList(lo, hi + 1).toSet()
        return if (selectMode) baseSelected + rangeIds else baseSelected - rangeIds
    }
}
