package com.manbansanhe.app.data.prefs

import android.content.Context
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.di.AppGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SeriesUpdateRecord(
    val editionId: Long,
    val lastKnownChapters: Int,
    val latestChapters: Int,
    val newCount: Int,
    val checkedAt: Long,
)

data class UpdateCheckResultSummary(
    val checkedCount: Int,
    val updatedCount: Int,
    val failedCount: Int,
    val skippedSingleCount: Int,
)

/**
 * 连载追更检查存储与调度器：
 * - 记录每部连载作品上次已知章节数与远端最新章节数；
 * - 发现新话时在封面右上角展示「+N话」绯红角标，进详情页阅读后自动消红点；
 * - 批量检查时自动跳过单话短篇、按来源分批轻限流，防触发站点风控。
 */
object UpdateTrackerStore {
    private const val PREF_NAME = "petalo_update_tracker_v1"
    private const val KEY_JSON = "update_records_json"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _records = MutableStateFlow<Map<Long, SeriesUpdateRecord>>(emptyMap())
    val records: StateFlow<Map<Long, SeriesUpdateRecord>> = _records.asStateFlow()

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    private val _progressLabel = MutableStateFlow<String?>(null)
    val progressLabel: StateFlow<String?> = _progressLabel.asStateFlow()

    private val _onlyUpdatedFilter = MutableStateFlow(false)
    val onlyUpdatedFilter: StateFlow<Boolean> = _onlyUpdatedFilter.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val raw = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<Map<Long, SeriesUpdateRecord>>(raw) }.getOrNull()
            if (decoded != null) {
                _records.value = decoded
                return
            }
        }
        _records.value = emptyMap()
    }

    private fun persist(next: Map<Long, SeriesUpdateRecord>) {
        _records.value = next
        val encoded = runCatching { json.encodeToString(next) }.getOrNull() ?: return
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_JSON, encoded)
            ?.apply()
    }

    fun toggleOnlyUpdatedFilter() {
        _onlyUpdatedFilter.value = !_onlyUpdatedFilter.value
    }

    fun setOnlyUpdatedFilter(enabled: Boolean) {
        _onlyUpdatedFilter.value = enabled
    }

    fun updatedEditionIds(): Set<Long> =
        _records.value.values.filter { it.newCount > 0 }.map { it.editionId }.toSet()

    fun newCountFor(editionId: Long): Int =
        _records.value[editionId]?.newCount ?: 0

    /**
     * 记录一次远端检查结果（纯状态转移，供批检查与单元测试复用）：
     * - 首次记录且 baselineChapters > 0 时，对比 remoteChapters 与 baselineChapters；
     * - 已有历史记录时，对比 remoteChapters 与 prev.lastKnownChapters，并累加/保留未读红点。
     */
    fun recordCheckResult(
        editionId: Long,
        baselineChapters: Int,
        remoteChapters: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): SeriesUpdateRecord {
        val cur = _records.value.toMutableMap()
        val prev = cur[editionId]
        val base = prev?.lastKnownChapters ?: baselineChapters.coerceAtLeast(0)
        val safeRemote = remoteChapters.coerceAtLeast(base)
        val delta = if (base > 0 && safeRemote > base) safeRemote - base else 0
        val record = SeriesUpdateRecord(
            editionId = editionId,
            lastKnownChapters = if (delta > 0) base else safeRemote,
            latestChapters = safeRemote,
            newCount = delta,
            checkedAt = nowMs,
        )
        cur[editionId] = record
        persist(cur)
        return record
    }

    /**
     * 用户进入详情页查看目录后，清除红点并将基线同步到当前章节数。
     */
    fun markSeen(editionId: Long, currentChapters: Int, nowMs: Long = System.currentTimeMillis()) {
        if (currentChapters <= 0) return
        val cur = _records.value
        val prev = cur[editionId]
        if (prev != null && prev.newCount == 0 && prev.lastKnownChapters >= currentChapters) return
        val next = cur.toMutableMap()
        val synced = maxOf(currentChapters, prev?.latestChapters ?: 0)
        next[editionId] = SeriesUpdateRecord(
            editionId = editionId,
            lastKnownChapters = synced,
            latestChapters = synced,
            newCount = 0,
            checkedAt = nowMs,
        )
        persist(next)
    }

    /**
     * 对收藏中的长篇连载作品执行批量追更检查（单次最多检查 25 部，自动跳过单话短篇）。
     */
    suspend fun checkFavoriteUpdates(
        graph: AppGraph,
        sourceFilter: Source? = null,
    ): UpdateCheckResultSummary = withContext(Dispatchers.IO) {
        if (_checking.value) {
            return@withContext UpdateCheckResultSummary(0, 0, 0, 0)
        }
        _checking.value = true
        _progressLabel.value = "准备检查…"
        try {
            val rows = graph.db.shelf().sortRows(Shelf.FAVORITES, sourceFilter)
            var skippedSingle = 0
            val candidates = ArrayList<Pair<Long, Int>>()
            for (row in rows) {
                val localChapters = graph.db.library().chapters(row.editionId).size
                val isSerial = localChapters > 1 || row.source == Source.JM || row.source == Source.PICA
                if (!isSerial) {
                    skippedSingle++
                    continue
                }
                candidates.add(row.editionId to localChapters)
                if (candidates.size >= 25) break
            }

            var checked = 0
            var updated = 0
            var failed = 0
            candidates.forEachIndexed { idx, (editionId, localCount) ->
                _progressLabel.value = "追更 ${idx + 1}/${candidates.size}"
                val card = runCatching { graph.library.card(editionId) }.getOrNull()
                if (card == null) {
                    failed++
                    return@forEachIndexed
                }
                val baseline = maxOf(localCount, card.chapterCount)
                val remoteRes = runCatching {
                    val refreshed = graph.catalog.detail(card.edition.key)
                    val chapters = graph.db.library().chapters(refreshed.id)
                    val refreshedCard = runCatching { graph.library.card(refreshed.id) }.getOrNull()
                    maxOf(chapters.size, refreshedCard?.chapterCount ?: 0)
                }
                remoteRes.onSuccess { remoteCount ->
                    checked++
                    val rec = recordCheckResult(editionId, baseline, remoteCount)
                    if (rec.newCount > 0) updated++
                }.onFailure {
                    failed++
                }
                delay(180L)
            }
            UpdateCheckResultSummary(
                checkedCount = checked,
                updatedCount = updated,
                failedCount = failed,
                skippedSingleCount = skippedSingle,
            )
        } finally {
            _checking.value = false
            _progressLabel.value = null
        }
    }

    fun resetForTest() {
        appContext = null
        _records.value = emptyMap()
        _checking.value = false
        _progressLabel.value = null
        _onlyUpdatedFilter.value = false
    }
}
