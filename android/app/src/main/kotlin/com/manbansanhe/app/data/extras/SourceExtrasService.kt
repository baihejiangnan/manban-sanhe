package com.manbansanhe.app.data.extras

import android.content.Context
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.data.auth.SourceAuthVault
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.CommentEntity
import com.manbansanhe.app.data.db.entity.FavoriteEntity
import com.manbansanhe.app.data.network.SourceNetworks
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import com.manbansanhe.app.data.source.eh.EhHtmlParser
import com.manbansanhe.app.data.source.eh.RealEhSource
import com.manbansanhe.app.data.source.jm.JmCheckInStatus
import com.manbansanhe.app.data.source.jm.RealJmSource
import com.manbansanhe.app.data.source.pica.RealPicaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import okhttp3.Request
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class EhImageLimits(
    val used: Int,
    val limit: Int,
    val resetCost: Int?,
    val fetchedAt: Long = System.currentTimeMillis(),
)

data class RemoteComment(
    val id: String,
    val author: String,
    val content: String,
    val timeText: String,
    val likes: Int = 0,
    val isTop: Boolean = false,
)

data class CloudFavoriteSyncResult(
    val source: Source,
    val fetchedCount: Int,
    val addedToLocalCount: Int,
    val cloudReportedTotal: Int = fetchedCount,
    val folderCount: Int = 1,
    val localTotalAfterSync: Int = 0,
)

internal data class FavoriteOrderPlanItem(
    val editionId: Long,
    val targetAddedAt: Long,
    val isNew: Boolean,
)

/**
 * 纯 JVM 可测：按云端返回的权威倒序（index=0 最新收藏）计算本地 `addedAt`。
 * - 可信云端真实收藏毫秒时间（> 1e12）优先；
 * - 否则以 max(nowMs, existingMaxForSource) 为锚点，按 1 秒步长严格递减，杜绝老收藏倒挂插队。
 */
internal fun computeFavoriteOrderPlan(
    orderedEditionIds: List<Long>,
    existingAddedAtById: Map<Long, Long>,
    existingMaxForSource: Long,
    nowMs: Long,
    remoteAddedAtMs: List<Long?> = emptyList(),
): List<FavoriteOrderPlanItem> {
    val anchorMs = maxOf(nowMs, existingMaxForSource)
    return orderedEditionIds.mapIndexed { index, editionId ->
        val remote = remoteAddedAtMs.getOrNull(index)?.takeIf { it > 1_000_000_000_000L }
        FavoriteOrderPlanItem(
            editionId = editionId,
            targetAddedAt = remote ?: (anchorMs - index * 1_000L),
            isNew = !existingAddedAtById.containsKey(editionId),
        )
    }
}

/**
 * 三源站内增强能力服务（独立于冻结的 contract 契约文件）：
 * - M3.2：E站 Image Limits 配额查询、哔咔每日打卡；
 * - M3.3：三站只读评论区拉取、三站云端收藏夹拉取合并（无损保护本地阅读进度）及可选双向同步开关。
 */
class SourceExtrasService(
    context: Context,
    private val configStore: SourceConfigStore,
    private val authVault: SourceAuthVault,
    private val networks: SourceNetworks,
    private val realJm: RealJmSource,
    private val realPica: RealPicaSource,
    private val realEh: RealEhSource,
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val realmProvider: () -> Realm,
    private val database: AppDatabase? = null,
    private val checkInStore: CheckInHistoryStore? = null,
) {
    private val prefs = context.applicationContext.getSharedPreferences("petalo_extras_v1", Context.MODE_PRIVATE)
    private val syncMutexes = ConcurrentHashMap<Source, Mutex>()
    private val sharedDb: AppDatabase by lazy {
        database ?: run {
            val field = LibraryRepository::class.java.getDeclaredField("db")
            field.isAccessible = true
            field.get(library) as AppDatabase
        }
    }

    private val _ehLimits = MutableStateFlow<EhImageLimits?>(null)
    val ehLimits: StateFlow<EhImageLimits?> = _ehLimits.asStateFlow()

    private val _cloudBidirectionalSync = MutableStateFlow(prefs.getBoolean(KEY_BIDIRECTIONAL_FAV, false))
    val cloudBidirectionalSync: StateFlow<Boolean> = _cloudBidirectionalSync.asStateFlow()

    private val _picaPunchedToday = MutableStateFlow(prefs.getString(KEY_PICA_PUNCH_DATE, null) == todayKey())
    val picaPunchedToday: StateFlow<Boolean> = _picaPunchedToday.asStateFlow()

    fun setCloudBidirectionalSync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIDIRECTIONAL_FAV, enabled).apply()
        _cloudBidirectionalSync.value = enabled
    }

    suspend fun fetchEhImageLimits(): Result<EhImageLimits> = withContext(Dispatchers.IO) {
        runCatching {
            val key = ChannelKey(Source.EH, Realm.STANDARD)
            val req = Request.Builder().url("https://${configStore.current().eh.standardHost}/home.php").get().build()
            val html = networks.client(key).newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("查询 E 站配额失败 HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val parsed = parseEhImageLimitsHtml(html)
                ?: throw IOException("未识别到配额信息（请先登录 E 站账号）")
            _ehLimits.value = parsed
            parsed
        }
    }

    suspend fun punchInPica(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val msg = realPica.punchIn().getOrThrow()
            // 仅在接口真实返回成功/已打卡时才写入本地历史，失败抛出后绝不脏写
            prefs.edit().putString(KEY_PICA_PUNCH_DATE, todayKey()).apply()
            _picaPunchedToday.value = true
            checkInStore?.recordConfirmedCheckIn(Source.PICA, msg)
            msg
        }
    }

    suspend fun checkInJm(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val res = realJm.dailyCheckIn().getOrThrow()
            // 仅在服务端明确返回 SUCCESS 或 ALREADY_CHECKED_IN 时才更新本地签到历史
            when (res.status) {
                JmCheckInStatus.SUCCESS -> {
                    checkInStore?.recordConfirmedCheckIn(Source.JM, res.message)
                    "JM 签到成功：${res.message}"
                }
                JmCheckInStatus.ALREADY_CHECKED_IN -> {
                    checkInStore?.recordConfirmedCheckIn(Source.JM, res.message)
                    "JM 今日已签到（${res.message}）"
                }
            }
        }
    }

    suspend fun postComment(
        editionId: Long,
        key: EditionKey,
        content: String,
    ): Result<RemoteComment> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = validateCommentInput(key.source, content)
            when (key.source) {
                Source.JM -> realJm.postComment(key.remoteId, trimmed)
                Source.PICA -> realPica.postComment(key.remoteId, trimmed)
                Source.EH -> realEh.postComment(key.remoteId, trimmed)
            }
            val now = System.currentTimeMillis()
            sharedDb.shelf().add(
                CommentEntity(
                    editionId = editionId,
                    body = trimmed,
                    createdAt = now,
                ),
            )
            RemoteComment(
                id = "local_$now",
                author = "我",
                content = trimmed,
                timeText = "刚刚",
                likes = 0,
                isTop = false,
            )
        }
    }

    suspend fun likeComment(source: Source, commentId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (source != Source.PICA) throw IOException("当前站点暂不支持点赞评论")
                realPica.likeComment(commentId)
            }
        }

    suspend fun fetchComments(key: EditionKey, page: Int = 1): Result<List<RemoteComment>> = withContext(Dispatchers.IO) {
        runCatching {
            when (key.source) {
                Source.JM -> realJm.fetchComments(key.remoteId, page)
                Source.PICA -> realPica.fetchComments(key.remoteId, page)
                Source.EH -> realEh.fetchComments(key.remoteId)
            }
        }
    }

    suspend fun syncCloudFavorites(
        source: Source,
        maxPages: Int = 50,
        onProgress: (page: Int, count: Int) -> Unit = { _, _ -> },
    ): Result<CloudFavoriteSyncResult> =
        withContext(Dispatchers.IO) {
            val mutex = syncMutexes.getOrPut(source) { Mutex() }
            mutex.withLock {
                runCatching {
                    runCatching { library.purgeLegacyMockEditions() }
                    var cloudReportedTotal = 0
                    var folderCount = 1
                    var remoteAddedAtByRemoteId: Map<String, Long> = emptyMap()
                    val items: List<SourceItem> = when (source) {
                        Source.JM -> {
                            val r = realJm.fetchFavoritesDetailed(maxPages = maxPages, onProgress = onProgress)
                            cloudReportedTotal = r.reportedTotal
                            folderCount = r.folderCount
                            remoteAddedAtByRemoteId = r.remoteAddedAtMs
                            r.items
                        }
                        Source.PICA -> realPica.fetchFavorites(maxPages = maxPages, onProgress = onProgress)
                        Source.EH -> realEh.fetchFavorites(maxPages = maxPages.coerceAtMost(30), onProgress = onProgress)
                    }
                    val dao = sharedDb.library()
                    if (items.isEmpty()) {
                        return@runCatching CloudFavoriteSyncResult(
                            source = source,
                            fetchedCount = 0,
                            addedToLocalCount = 0,
                            cloudReportedTotal = if (cloudReportedTotal > 0) cloudReportedTotal else 0,
                            folderCount = folderCount,
                            localTotalAfterSync = dao.favorites().size,
                        )
                    }
                    val editions = catalog.cache(items)
                    var newlyAdded = 0
                    val existingFavorites = editions.mapNotNull { dao.favorite(it.id) }
                    val existingMap = existingFavorites.associate { it.editionId to it.addedAt }
                    val anchorMax = dao.maxFavoriteAddedAt(source) ?: 0L
                    val plans = computeFavoriteOrderPlan(
                        orderedEditionIds = editions.map { it.id },
                        existingAddedAtById = existingMap,
                        existingMaxForSource = anchorMax,
                        nowMs = System.currentTimeMillis(),
                        remoteAddedAtMs = editions.map { remoteAddedAtByRemoteId[it.key.remoteId] },
                    )
                    for (plan in plans) {
                        // 新收藏插入；已存在收藏按本次云端权威倒序校准 addedAt，绝不触碰 reading_progress
                        if (dao.favorite(plan.editionId) == null) {
                            dao.favorite(FavoriteEntity(editionId = plan.editionId, addedAt = plan.targetAddedAt))
                            newlyAdded++
                        } else {
                            dao.updateFavoriteAddedAt(plan.editionId, plan.targetAddedAt)
                        }
                    }
                    CloudFavoriteSyncResult(
                        source = source,
                        fetchedCount = items.size,
                        addedToLocalCount = newlyAdded,
                        cloudReportedTotal = if (cloudReportedTotal > 0) cloudReportedTotal else items.size,
                        folderCount = folderCount,
                        localTotalAfterSync = dao.favorites().size,
                    )
                }
            }
        }

    suspend fun pushCloudFavoriteIfEnabled(key: EditionKey, favorite: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!_cloudBidirectionalSync.value) return@withContext Result.success(Unit)
            runCatching {
                val ch = ChannelKey(key.source, if (key.source == Source.EH) realmProvider() else Realm.STANDARD)
                if (!authVault.isLoggedIn(ch)) return@runCatching
                when (key.source) {
                    Source.JM -> realJm.toggleFavorite(key.remoteId)
                    Source.PICA -> realPica.toggleFavorite(key.remoteId)
                    Source.EH -> realEh.setFavorite(key.remoteId, favorite)
                }
            }
        }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        private const val KEY_BIDIRECTIONAL_FAV = "cloud_bidirectional_fav"
        private const val KEY_PICA_PUNCH_DATE = "pica_punch_date"

        private val limitsRegex = Regex(
            """You are currently at\s*<strong>\s*([\d,]+)\s*</strong>\s*towards a limit of\s*<strong>\s*([\d,]+)\s*</strong>""",
            RegexOption.IGNORE_CASE,
        )
        private val resetCostRegex = Regex(
            """Reset Cost:\s*<strong>\s*([\d,]+)\s*</strong>""",
            RegexOption.IGNORE_CASE,
        )

        /**
         * 纯 JVM 可测：校验并规范化三源评论输入（去首尾空白、禁空、长度上限 1000、E 站下限 10）。
         */
        fun validateCommentInput(source: Source, raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) throw IllegalArgumentException("评论内容不能为空")
            if (trimmed.length > 1000) throw IllegalArgumentException("评论内容不能超过 1000 个字符")
            if (source == Source.EH && trimmed.length < 10) {
                throw IllegalArgumentException("E站要求评论长度至少 10 个字符")
            }
            return trimmed
        }

        /**
         * 纯 JVM 可测：为长画廊（总页数 > 40）生成稀疏页码锚点，便于快速跳段。
         * 步长按总页数自适应（20 起步，向上取整到 5 的倍数），锚点数控制在 4..10 且严格升序去重。
         */
        fun buildShortGalleryPageAnchors(totalPages: Int): List<Int> {
            if (totalPages <= 40) return emptyList()
            val rawStep = (totalPages - 1 + 7) / 8
            val roundedStep = ((rawStep + 4) / 5) * 5
            val step = maxOf(20, roundedStep)
            val anchors = sortedSetOf<Int>()
            var page = 1
            while (page <= totalPages) {
                anchors.add(page)
                page += step
            }
            val tailAnchor = totalPages - step + 1
            if (tailAnchor in 1..totalPages) anchors.add(tailAnchor)
            return anchors.toList()
        }

        /**
         * 纯 JVM 可测：从 E 站 home.php HTML 解析 Image Limits。
         */
        fun parseEhImageLimitsHtml(html: String): EhImageLimits? {
            val m = limitsRegex.find(html) ?: return null
            val used = m.groupValues[1].replace(",", "").toIntOrNull() ?: return null
            val limit = m.groupValues[2].replace(",", "").toIntOrNull() ?: return null
            val cost = resetCostRegex.find(html)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()
            return EhImageLimits(used = used, limit = limit, resetCost = cost)
        }
    }
}
