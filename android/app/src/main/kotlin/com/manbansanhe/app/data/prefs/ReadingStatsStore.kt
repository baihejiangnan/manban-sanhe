package com.manbansanhe.app.data.prefs

import android.content.Context
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Serializable
data class DailyReadingStat(
    val date: String,
    val seconds: Long = 0L,
    val pages: Int = 0,
)

@Serializable
data class ReadingStatsSnapshot(
    val daily: Map<String, DailyReadingStat> = emptyMap(),
    val sourceSeconds: Map<String, Long> = emptyMap(),
    val tagCounts: Map<String, Int> = emptyMap(),
    val completedEditionIds: Set<Long> = emptySet(),
    val openedEditionIds: Set<Long> = emptySet(),
)

data class ReadingHeatCell(
    val date: String,
    val minutes: Int,
    val pages: Int,
    val level: Int, // 0..4
)

data class ReadingInsightsSummary(
    val totalSeconds: Long,
    val totalPages: Int,
    val completedCount: Int,
    val openedCount: Int,
    val currentStreakDays: Int,
    val todayMinutes: Int,
    val heatmapCells: List<ReadingHeatCell>, // 84 天（12 周）
    val sourceShare: Map<Source, Long>,
    val topTags: List<Pair<String, Int>>,
)

/**
 * 纯函数聚合统计（便于 JVM 单测与 Compose 零阻塞展示）。
 */
fun buildReadingInsightsSummary(
    snapshot: ReadingStatsSnapshot,
    today: LocalDate = LocalDate.now(),
): ReadingInsightsSummary {
    val fmt = DateTimeFormatter.ISO_LOCAL_DATE
    val totalSeconds = snapshot.daily.values.sumOf { it.seconds }
    val totalPages = snapshot.daily.values.sumOf { it.pages }
    val todayStr = today.format(fmt)
    val todayMinutes = ((snapshot.daily[todayStr]?.seconds ?: 0L) / 60L).toInt()

    // 计算连续阅读天数（今天有读从今天算，否则从昨天算）
    var streak = 0
    var cursor = if ((snapshot.daily[todayStr]?.seconds ?: 0L) >= 15L || (snapshot.daily[todayStr]?.pages ?: 0) > 0) {
        today
    } else {
        today.minusDays(1)
    }
    while (true) {
        val d = snapshot.daily[cursor.format(fmt)]
        if (d != null && (d.seconds >= 15L || d.pages > 0)) {
            streak++
            cursor = cursor.minusDays(1)
        } else {
            break
        }
    }

    // 近 12 周（84 天）热力图网格
    val cells = ArrayList<ReadingHeatCell>(84)
    val startDate = today.minusDays(83)
    for (i in 0 until 84) {
        val d = startDate.plusDays(i.toLong())
        val key = d.format(fmt)
        val stat = snapshot.daily[key]
        val sec = stat?.seconds ?: 0L
        val mins = (sec / 60L).toInt()
        val pages = stat?.pages ?: 0
        val lvl = when {
            sec <= 0L && pages <= 0 -> 0
            mins < 5 -> 1
            mins < 15 -> 2
            mins < 35 -> 3
            else -> 4
        }
        cells.add(ReadingHeatCell(date = key, minutes = mins, pages = pages, level = lvl))
    }

    val sourceMap = Source.entries.associateWith { src ->
        snapshot.sourceSeconds[src.name] ?: 0L
    }

    val topTags = snapshot.tagCounts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(10)
        .map { it.key to it.value }

    return ReadingInsightsSummary(
        totalSeconds = totalSeconds,
        totalPages = totalPages,
        completedCount = snapshot.completedEditionIds.size,
        openedCount = snapshot.openedEditionIds.size,
        currentStreakDays = streak,
        todayMinutes = todayMinutes,
        heatmapCells = cells,
        sourceShare = sourceMap,
        topTags = topTags,
    )
}

fun formatDurationZh(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val totalMin = safe / 60L
    val hours = totalMin / 60L
    val mins = totalMin % 60L
    return when {
        hours > 0L && mins > 0L -> "${hours}h ${mins}m"
        hours > 0L -> "${hours}小时"
        totalMin > 0L -> "${totalMin}分钟"
        safe > 0L -> "${safe}秒"
        else -> "0分钟"
    }
}

/**
 * 纯本地阅读统计与偏好洞察存储（零云端上传，前台活跃计时）。
 */
object ReadingStatsStore {
    private const val PREF_NAME = "petalo_reading_stats_v1"
    private const val KEY_JSON = "reading_stats_json"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _snapshot = MutableStateFlow(ReadingStatsSnapshot())
    val snapshot: StateFlow<ReadingStatsSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val raw = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<ReadingStatsSnapshot>(raw) }.getOrNull()
            if (decoded != null) {
                _snapshot.value = decoded
                return
            }
        }
        _snapshot.value = ReadingStatsSnapshot()
    }

    private fun persist(next: ReadingStatsSnapshot) {
        _snapshot.value = next
        val encoded = runCatching { json.encodeToString(next) }.getOrNull() ?: return
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_JSON, encoded)
            ?.apply()
    }

    fun recordReadingTime(
        deltaSeconds: Long,
        source: Source?,
        date: LocalDate = LocalDate.now(),
    ) {
        if (deltaSeconds <= 0L) return
        val key = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cur = _snapshot.value
        val dailyMap = cur.daily.toMutableMap()
        val prev = dailyMap[key] ?: DailyReadingStat(key)
        dailyMap[key] = prev.copy(seconds = prev.seconds + deltaSeconds)

        val srcMap = cur.sourceSeconds.toMutableMap()
        if (source != null) {
            srcMap[source.name] = (srcMap[source.name] ?: 0L) + deltaSeconds
        }
        persist(cur.copy(daily = dailyMap, sourceSeconds = srcMap))
    }

    fun recordPageTurn(
        count: Int = 1,
        date: LocalDate = LocalDate.now(),
    ) {
        if (count <= 0) return
        val key = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cur = _snapshot.value
        val dailyMap = cur.daily.toMutableMap()
        val prev = dailyMap[key] ?: DailyReadingStat(key)
        dailyMap[key] = prev.copy(pages = prev.pages + count)
        persist(cur.copy(daily = dailyMap))
    }

    fun recordWorkOpened(
        editionId: Long,
        displayTags: List<String>,
        finished: Boolean = false,
    ) {
        val cur = _snapshot.value
        val alreadyOpened = editionId in cur.openedEditionIds
        val nextOpened = cur.openedEditionIds + editionId
        val nextCompleted = if (finished) cur.completedEditionIds + editionId else cur.completedEditionIds
        val nextTags = cur.tagCounts.toMutableMap()
        if (!alreadyOpened) {
            displayTags.asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.length <= 24 }
                .distinct()
                .take(12)
                .forEach { tag ->
                    nextTags[tag] = (nextTags[tag] ?: 0) + 1
                }
        }
        persist(
            cur.copy(
                openedEditionIds = nextOpened,
                completedEditionIds = nextCompleted,
                tagCounts = nextTags,
            ),
        )
    }

    fun clearAll() {
        persist(ReadingStatsSnapshot())
    }

    fun resetForTest() {
        appContext = null
        _snapshot.value = ReadingStatsSnapshot()
    }
}
