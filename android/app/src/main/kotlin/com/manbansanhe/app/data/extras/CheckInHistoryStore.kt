package com.manbansanhe.app.data.extras

import android.content.Context
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Serializable
data class CheckInDayRecord(
    val date: String, // yyyy-MM-dd (local timezone)
    val sources: Set<String> = emptySet(), // "JM", "PICA"
    val rewards: Map<String, String> = emptyMap(),
    val updatedAt: Long = 0L,
)

@Serializable
internal data class CheckInStorePayload(
    val days: Map<String, CheckInDayRecord> = emptyMap(),
)

data class HeatmapCell(
    val date: LocalDate,
    val jmDone: Boolean,
    val picaDone: Boolean,
    val isFuture: Boolean,
    val isToday: Boolean,
) {
    val level: Int
        get() = when {
            jmDone && picaDone -> 3
            jmDone -> 1
            picaDone -> 2
            else -> 0
        }
}

data class CheckInSummary(
    val todayDate: LocalDate,
    val jmCheckedToday: Boolean,
    val picaCheckedToday: Boolean,
    val totalDays: Int,
    val currentStreak: Int,
    val todayRewards: Map<Source, String>,
    val daysByKey: Map<String, CheckInDayRecord>,
)

/**
 * 每日签到历史记录仓（支持 JM + 哔咔 双源热力图日历）：
 * - 实时基于设备当前时区 LocalDate.now(ZoneId.systemDefault()) 判断今日与跨天；
 * - 严格守卫：仅当远端签到接口真实返回成功或明确确认今日已签时才允许落盘，失败绝不脏写！
 */
class CheckInHistoryStore(
    context: Context,
    private val clockDate: () -> LocalDate = { LocalDate.now(ZoneId.systemDefault()) },
) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, "checkin_history_v1.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()

    private var payload: CheckInStorePayload = loadPayload()
    private val _summary = MutableStateFlow(buildSummary(payload, clockDate()))
    val summary: StateFlow<CheckInSummary> = _summary.asStateFlow()

    /**
     * 跨天或打开签到面板时主动刷新一次，确保零点过天或切换时区后今日状态即时归零。
     */
    fun refreshForCurrentDate() = synchronized(lock) {
        _summary.value = buildSummary(payload, clockDate())
    }

    /**
     * 仅在远端接口确认签到成功或今日已签后调用！
     */
    fun recordConfirmedCheckIn(source: Source, rewardText: String?, date: LocalDate = clockDate()) = synchronized(lock) {
        val key = date.format(DATE_FMT)
        val existing = payload.days[key] ?: CheckInDayRecord(date = key)
        val nextSources = existing.sources + source.name
        val nextRewards = if (!rewardText.isNullOrBlank()) {
            existing.rewards + (source.name to rewardText.trim())
        } else {
            existing.rewards
        }
        val updated = existing.copy(
            sources = nextSources,
            rewards = nextRewards,
            updatedAt = System.currentTimeMillis(),
        )
        payload = payload.copy(days = payload.days + (key to updated))
        persistLocked(payload)
        _summary.value = buildSummary(payload, clockDate())
    }

    private fun loadPayload(): CheckInStorePayload {
        if (!file.isFile) return CheckInStorePayload()
        return runCatching { json.decodeFromString<CheckInStorePayload>(file.readText()) }
            .getOrDefault(CheckInStorePayload())
    }

    private fun persistLocked(data: CheckInStorePayload) {
        runCatching {
            val tmp = File(app.filesDir, "checkin_history_v1.json.tmp")
            tmp.writeText(json.encodeToString(data))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    companion object {
        private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        internal fun buildSummary(payload: CheckInStorePayload, today: LocalDate): CheckInSummary {
            val todayKey = today.format(DATE_FMT)
            val todayRec = payload.days[todayKey]
            val activeDates = payload.days.values
                .filter { it.sources.isNotEmpty() }
                .mapNotNull { runCatching { LocalDate.parse(it.date, DATE_FMT) }.getOrNull() }
                .toSet()
            val todayRewards = buildMap {
                todayRec?.rewards?.get(Source.JM.name)?.let { put(Source.JM, it) }
                todayRec?.rewards?.get(Source.PICA.name)?.let { put(Source.PICA, it) }
            }
            return CheckInSummary(
                todayDate = today,
                jmCheckedToday = todayRec?.sources?.contains(Source.JM.name) == true,
                picaCheckedToday = todayRec?.sources?.contains(Source.PICA.name) == true,
                totalDays = activeDates.size,
                currentStreak = computeStreak(activeDates, today),
                todayRewards = todayRewards,
                daysByKey = payload.days,
            )
        }

        /**
         * 计算当前连续签到天数：今日已签从今日往前数；今日尚未签但昨日已签则延续昨日连签数，否则为 0。
         */
        fun computeStreak(dates: Set<LocalDate>, today: LocalDate): Int {
            if (dates.isEmpty()) return 0
            var cursor = when {
                today in dates -> today
                today.minusDays(1) in dates -> today.minusDays(1)
                else -> return 0
            }
            var streak = 0
            while (cursor in dates) {
                streak++
                cursor = cursor.minusDays(1)
            }
            return streak
        }

        /**
         * 生成 GitHub 风格多周热力图列（每周 7 天：周一至周日），默认展示最近 16 周（约 4 个月）。
         */
        fun buildHeatmapWeeks(
            daysByKey: Map<String, CheckInDayRecord>,
            today: LocalDate,
            weeks: Int = 16,
        ): List<List<HeatmapCell>> {
            val clampedWeeks = weeks.coerceIn(4, 26)
            val endOfThisWeek = today.with(DayOfWeek.SUNDAY)
            val startDate = endOfThisWeek.minusWeeks((clampedWeeks - 1).toLong()).with(DayOfWeek.MONDAY)
            val result = ArrayList<List<HeatmapCell>>(clampedWeeks)
            for (w in 0 until clampedWeeks) {
                val col = ArrayList<HeatmapCell>(7)
                for (d in 0 until 7) {
                    val dt = startDate.plusDays((w * 7 + d).toLong())
                    val rec = daysByKey[dt.format(DATE_FMT)]
                    col.add(
                        HeatmapCell(
                            date = dt,
                            jmDone = rec?.sources?.contains(Source.JM.name) == true,
                            picaDone = rec?.sources?.contains(Source.PICA.name) == true,
                            isFuture = dt.isAfter(today),
                            isToday = dt == today,
                        ),
                    )
                }
                result.add(col)
            }
            return result
        }
    }
}
