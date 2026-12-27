package com.manbansanhe.app.data

import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.Edition
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Work
import com.manbansanhe.app.data.db.dao.ShelfSortRow
import com.manbansanhe.app.data.extras.computeFavoriteOrderPlan
import com.manbansanhe.app.data.prefs.BookshelfSortField
import com.manbansanhe.app.data.prefs.BookshelfSortSpec
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.data.repository.loadPrimaryDetailIsolated
import com.manbansanhe.app.data.source.jm.parseJmFavoriteAddedAtMs
import com.manbansanhe.app.presentation.ExploreRecommendationCache
import com.manbansanhe.app.presentation.loadExploreFallbackCards
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class Phase5FixesTest {

    private class FakeFavoriteStore {
        val favorites = mutableMapOf<Long, Long>()
        val progress = mutableMapOf<Long, String>()

        fun applyCloudBatch(
            orderedEditionIds: List<Long>,
            existingMaxForSource: Long,
            nowMs: Long,
            remoteMs: List<Long?> = emptyList(),
        ) {
            val plans = computeFavoriteOrderPlan(
                orderedEditionIds = orderedEditionIds,
                existingAddedAtById = favorites.toMap(),
                existingMaxForSource = existingMaxForSource,
                nowMs = nowMs,
                remoteAddedAtMs = remoteMs,
            )
            for (p in plans) {
                if (p.editionId !in favorites) {
                    favorites[p.editionId] = p.targetAddedAt
                } else {
                    // 对应 LibraryDao.updateFavoriteAddedAt：只改 addedAt，不动 reading_progress
                    favorites[p.editionId] = p.targetAddedAt
                }
            }
        }

        fun sortedIdsDesc(): List<Long> =
            favorites.entries.sortedWith(compareByDescending<Map.Entry<Long, Long>> { it.value }.thenBy { it.key })
                .map { it.key }
    }

    @Test
    fun cloudSyncRecalibratesExistingFavoritesAndNeverInvertsOldFavorites() {
        val store = FakeFavoriteStore()
        // 历史增量同步把当时补拉的老收藏写成了很新的时间戳（倒挂）
        store.favorites[10L] = 5_000_000L // 老收藏 A
        store.favorites[20L] = 4_000_000L // 老收藏 B
        store.favorites[30L] = 3_000_000L // 老收藏 C
        store.favorites[99L] = 6_000_000L // 本地刚手动收藏的 D（非本次云端列表内或位置不同）
        store.progress[10L] = "progress-A"
        store.progress[20L] = "progress-B"

        // 云端真实倒序（最新在前）：30 最新，10 次之，20 最老
        store.applyCloudBatch(
            orderedEditionIds = listOf(30L, 10L, 20L),
            existingMaxForSource = 6_000_000L,
            nowMs = 5_500_000L,
        )

        val syncedSorted = listOf(30L, 10L, 20L).sortedByDescending { store.favorites[it] }
        assertEquals(listOf(30L, 10L, 20L), syncedSorted)
        // 严格 1 秒间隔递减，且锚点不低于 existingMaxForSource
        assertEquals(6_000_000L, store.favorites[30L])
        assertEquals(5_999_000L, store.favorites[10L])
        assertEquals(5_998_000L, store.favorites[20L])
        // 阅读进度零触碰
        assertEquals(mapOf(10L to "progress-A", 20L to "progress-B"), store.progress)

        // 再次完整重排同步：顺序变化后 addedAt 100% 跟随云端权威顺序
        store.applyCloudBatch(
            orderedEditionIds = listOf(20L, 30L, 10L),
            existingMaxForSource = store.favorites.values.max(),
            nowMs = 5_600_000L,
        )
        val resorted = listOf(20L, 30L, 10L).sortedByDescending { store.favorites[it] }
        assertEquals(listOf(20L, 30L, 10L), resorted)
        assertEquals(mapOf(10L to "progress-A", 20L to "progress-B"), store.progress)
    }

    @Test
    fun cloudSyncUsesTrustedRemoteTimestampAndFallsBackForInvalidValues() {
        val store = FakeFavoriteStore()
        store.applyCloudBatch(
            orderedEditionIds = listOf(1L, 2L),
            existingMaxForSource = 0L,
            nowMs = 1_700_000_000_000L,
            remoteMs = listOf(1_700_000_000_123_000L, 1_700L), // 第二条是无效小值 -> 回退锚点
        )
        assertEquals(1_700_000_000_123_000L, store.favorites[1L])
        assertEquals(1_700_000_000_000L - 1_000L, store.favorites[2L])
    }

    @Test
    fun jmFavoriteAddedTimeParsesSecondsMillisAndRejectsGarbage() {
        val json = Json { ignoreUnknownKeys = true }
        assertEquals(
            1_712_345_678_000L,
            parseJmFavoriteAddedAtMs(json.parseToJsonElement("""{"addtime":"1712345678"}""").jsonObject),
        )
        assertEquals(
            1_712_345_678_000L,
            parseJmFavoriteAddedAtMs(json.parseToJsonElement("""{"favorite_time":1712345678}""").jsonObject),
        )
        assertEquals(
            1_712_345_678_123L,
            parseJmFavoriteAddedAtMs(json.parseToJsonElement("""{"fav_time":1712345678123}""").jsonObject),
        )
        assertNull(parseJmFavoriteAddedAtMs(json.parseToJsonElement("""{"addtime":"12"}""").jsonObject))
        assertNull(parseJmFavoriteAddedAtMs(json.parseToJsonElement("""{"name":"no time"}""").jsonObject))
    }

    @Test
    fun bookshelfSortTieBreakIsDeterministic() {
        val rows = listOf(
            ShelfSortRow(5L, Source.JM, "x", addedAt = 100L, readAt = null, finished = false, completedAt = null),
            ShelfSortRow(2L, Source.JM, "x", addedAt = 100L, readAt = null, finished = false, completedAt = null),
            ShelfSortRow(9L, Source.JM, "x", addedAt = 100L, readAt = null, finished = false, completedAt = null),
        )
        assertEquals(
            listOf(2L, 5L, 9L),
            BookshelfSortStore.sortRows(rows, Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.ADDED_AT, ascending = false)),
        )
        assertEquals(
            listOf(2L, 5L, 9L),
            BookshelfSortStore.sortRows(rows.reversed(), Shelf.FAVORITES, BookshelfSortSpec(BookshelfSortField.ADDED_AT, ascending = true)),
        )
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun primaryDetailReturnsEvenWhenManifestWarmupHangsOrFails() = runTest {
        var warmupCalled = false
        val start = testScheduler.currentTime
        val primary = loadPrimaryDetailIsolated(
            fetchAndCachePrimary = { "primary-edition" },
            warmManifest = {
                warmupCalled = true
                delay(60_000L)
            },
            warmupTimeoutMs = 16_000L,
        )
        assertEquals("primary-edition", primary)
        assertTrue(warmupCalled)
        assertEquals(16_000L, testScheduler.currentTime - start)

        // manifest 预热抛错也不影响主详情
        val second = loadPrimaryDetailIsolated(
            fetchAndCachePrimary = { 42L },
            warmManifest = { throw IOException("thumb page boom") },
        )
        assertEquals(42L, second)

        // 主作品自身失败则向上抛错，且不进入预热
        var calledOnFailure = false
        val failed = runCatching {
            loadPrimaryDetailIsolated(
                fetchAndCachePrimary = { throw IOException("primary failed") },
                warmManifest = { calledOnFailure = true },
            )
        }
        assertTrue(failed.isFailure)
        assertFalse(calledOnFailure)
    }

    private fun fakeCard(id: Long): Card {
        val source = Source.JM
        return Card(
            work = Work(id, "t$id", null, false),
            edition = Edition(id, EditionKey(source, id.toString()), "t$id", null, null),
            progress = null,
            favorite = true,
            offline = false,
        )
    }

    @Test
    fun exploreCacheIsScopedCappedAndNeverReadsShelfFavorites() = runTest {
        val backing = mutableMapOf<String, String>()
        val cache = ExploreRecommendationCache(
            readRaw = { backing[it] },
            writeRaw = { k, v -> backing[k] = v },
        )

        // 书架云同步往库里塞了 98 本更高 id 的收藏（200..297），首页专属缓存只有远端推荐 id
        val exploreIds = (1L..45L).toList()
        cache.record(null, exploreIds)
        assertEquals((1L..40L).toList(), cache.read(null))

        // 持久化后可跨实例恢复，且 scopeKey 隔离
        val reloaded = ExploreRecommendationCache(readRaw = { backing[it] }, writeRaw = { k, v -> backing[k] = v })
        assertEquals((1L..40L).toList(), reloaded.read(null))
        assertTrue(reloaded.read(Source.JM).isEmpty())

        reloaded.record(Source.JM, listOf(7L, 7L, 8L))
        assertEquals(listOf(7L, 8L), reloaded.read(Source.JM))
        assertEquals((1L..40L).toList(), reloaded.read(null))

        // 模拟书架作品表包含大量新插入的书架收藏，但查询只允许走缓存的 editionIds
        val shelfPollutedDbCards = (1L..40L).associate { it to fakeCard(it) } +
            (200L..297L).associate { it to fakeCard(it) }
        val queriedIds = mutableListOf<Long>()
        val cards = loadExploreFallbackCards(reloaded, null, 40) { id ->
            queriedIds.add(id)
            shelfPollutedDbCards[id]
        }
        assertEquals((1L..40L).toList(), cards.map { it.edition.id })
        assertFalse(queriedIds.any { it >= 200L })

        // 专属缓存为空的源：即使本地书库里全是刚同步的收藏，也返回空列表等待远端而不是充数
        val ehFallback = loadExploreFallbackCards(reloaded, Source.EH, 40) { id -> shelfPollutedDbCards[id] }
        assertTrue(ehFallback.isEmpty())
    }
}
