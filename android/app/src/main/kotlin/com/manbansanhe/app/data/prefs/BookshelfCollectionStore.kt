package com.manbansanhe.app.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class ShelfCollection(
    val id: String,
    val name: String,
    val createdAt: Long = 0L,
)

@Serializable
data class BookshelfCollectionsSnapshot(
    val collections: List<ShelfCollection> = defaultShelfCollections(),
    val membership: Map<Long, List<String>> = emptyMap(),
)

fun defaultShelfCollections(): List<ShelfCollection> = listOf(
    ShelfCollection("col_following", "追更中", 1L),
    ShelfCollection("col_gems", "神作珍藏", 2L),
    ShelfCollection("col_later", "待看", 3L),
)

/**
 * 自定义书单 / 分类夹持久化存储（零 Room Schema 迁移，支持多书单归属、重命名、删除与批量归类）。
 */
object BookshelfCollectionStore {
    private const val PREF_NAME = "petalo_shelf_collections_v1"
    private const val KEY_JSON = "collections_snapshot_json"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _snapshot = MutableStateFlow(BookshelfCollectionsSnapshot())
    val snapshot: StateFlow<BookshelfCollectionsSnapshot> = _snapshot.asStateFlow()

    private val _activeCollectionId = MutableStateFlow<String?>(null)
    val activeCollectionId: StateFlow<String?> = _activeCollectionId.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val raw = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<BookshelfCollectionsSnapshot>(raw) }.getOrNull()
            if (decoded != null) {
                _snapshot.value = decoded
                return
            }
        }
        _snapshot.value = BookshelfCollectionsSnapshot()
    }

    private fun persist(next: BookshelfCollectionsSnapshot) {
        _snapshot.value = next
        val encoded = runCatching { json.encodeToString(next) }.getOrNull() ?: return
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_JSON, encoded)
            ?.apply()
    }

    fun selectCollection(collectionId: String?) {
        if (collectionId == null || _snapshot.value.collections.any { it.id == collectionId }) {
            _activeCollectionId.value = collectionId
        }
    }

    fun createCollection(name: String): ShelfCollection? {
        val clean = name.trim().take(16)
        if (clean.isEmpty()) return null
        val cur = _snapshot.value
        if (cur.collections.any { it.name.equals(clean, ignoreCase = true) }) {
            return cur.collections.first { it.name.equals(clean, ignoreCase = true) }
        }
        val created = ShelfCollection(
            id = "col_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            createdAt = System.currentTimeMillis(),
        )
        persist(cur.copy(collections = cur.collections + created))
        return created
    }

    fun renameCollection(id: String, newName: String): Boolean {
        val clean = newName.trim().take(16)
        if (clean.isEmpty()) return false
        val cur = _snapshot.value
        if (cur.collections.none { it.id == id }) return false
        val updated = cur.collections.map { if (it.id == id) it.copy(name = clean) else it }
        persist(cur.copy(collections = updated))
        return true
    }

    fun deleteCollection(id: String) {
        val cur = _snapshot.value
        val nextCols = cur.collections.filterNot { it.id == id }
        val nextMem = cur.membership.mapValues { (_, ids) -> ids.filterNot { it == id } }
            .filterValues { it.isNotEmpty() }
        persist(BookshelfCollectionsSnapshot(nextCols, nextMem))
        if (_activeCollectionId.value == id) {
            _activeCollectionId.value = null
        }
    }

    fun setEditionCollections(editionId: Long, collectionIds: Set<String>) {
        val cur = _snapshot.value
        val valid = cur.collections.map { it.id }.toSet()
        val cleaned = collectionIds.filter { it in valid }.distinct()
        val nextMem = cur.membership.toMutableMap()
        if (cleaned.isEmpty()) nextMem.remove(editionId) else nextMem[editionId] = cleaned
        persist(cur.copy(membership = nextMem))
    }

    fun addEditionsToCollections(editionIds: Collection<Long>, collectionIds: Set<String>) {
        if (editionIds.isEmpty() || collectionIds.isEmpty()) return
        val cur = _snapshot.value
        val valid = cur.collections.map { it.id }.toSet()
        val addSet = collectionIds.filter { it in valid }
        if (addSet.isEmpty()) return
        val nextMem = cur.membership.toMutableMap()
        editionIds.forEach { eid ->
            val merged = ((nextMem[eid] ?: emptyList()) + addSet).distinct()
            nextMem[eid] = merged
        }
        persist(cur.copy(membership = nextMem))
    }

    fun collectionsForEdition(editionId: Long): Set<String> =
        _snapshot.value.membership[editionId]?.toSet().orEmpty()

    fun editionIdsIn(collectionId: String): Set<Long> =
        _snapshot.value.membership.entries
            .filter { (_, cols) -> collectionId in cols }
            .map { it.key }
            .toSet()

    fun countIn(collectionId: String): Int =
        _snapshot.value.membership.values.count { collectionId in it }

    fun resetForTest() {
        appContext = null
        _snapshot.value = BookshelfCollectionsSnapshot()
        _activeCollectionId.value = null
    }
}
