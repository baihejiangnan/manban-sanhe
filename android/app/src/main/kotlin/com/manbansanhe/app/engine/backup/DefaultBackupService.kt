package com.manbansanhe.app.engine.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.manbansanhe.app.contract.BackupService
import com.manbansanhe.app.contract.BackupV5
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.FavoriteV5
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.GridPrefs
import com.manbansanhe.app.contract.HistoryV5
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.ImportPreview
import com.manbansanhe.app.contract.MarkV5
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.PortablePrefs
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.ChapterMarkEntity
import com.manbansanhe.app.data.db.entity.FavoriteEntity
import com.manbansanhe.app.data.db.entity.ReadingProgressEntity
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import com.manbansanhe.app.data.source.mock.LegacyEdition
import com.manbansanhe.app.data.source.mock.legacyAliases
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024
private val ALLOWED_LIMITS = setOf(12, 24, 36, 40)

/**
 * Backup v5 + Prototype v4 compatibility service (ARCHITECTURE_CONTRACT §3.7).
 * - Strict whitelist DTO (NEVER exports lock, cookies, proxies, accounts, downloads, or exclude rules);
 * - Enforces 5 MiB ceiling on both export and import;
 * - preview() is 100% zero-write and freezes a one-time token with baseline fingerprint;
 * - merge() resolves EditionKeys transactionally, merges strictly newer updatedAt (ties keep local).
 */
class DefaultBackupService(
    private val context: Context,
    private val db: AppDatabase,
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val settingsStore: SettingsStore,
    private val aliasesLoader: suspend () -> Map<String, LegacyEdition> = { legacyAliases(context) },
    private val openInput: (Uri) -> InputStream? = { context.applicationContext.contentResolver.openInputStream(it) },
    private val openOutput: (Uri) -> OutputStream? = { context.applicationContext.contentResolver.openOutputStream(it, "w") },
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis,
) : BackupService {

    private val json = Json {
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = false
    }

    private data class DeferredV4History(
        val key: EditionKey,
        val page1Based: Int,
        val offset: Double,
        val mode: ReadingMode,
        val updatedAt: Long,
        val finished: Boolean,
    )

    private data class FrozenPlan(
        val version: Int,
        val favorites: List<FavoriteV5>,
        val history: List<HistoryV5>,
        val deferredV4History: List<DeferredV4History> = emptyList(),
        val marks: List<MarkV5>,
        val preferences: PortablePrefs?,
        val baselineFingerprint: String,
    )

    private val plans = ConcurrentHashMap<String, FrozenPlan>()

    override suspend fun export(target: Uri) = withContext(io) {
        val encoded = exportJsonString().toByteArray(Charsets.UTF_8)
        val stream = checkNotNull(openOutput(target)) { "无法打开导出目标文件" }
        stream.use { it.write(encoded) }
    }

    internal suspend fun exportJsonString(): String = withContext(io) {
        val backup = buildBackupV5()
        val encoded = json.encodeToString(backup)
        require(encoded.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) { "备份体积超出 5 MiB 上限" }
        encoded
    }

    internal suspend fun buildBackupV5(): BackupV5 {
        val dao = db.library()
        val settings = settingsStore.settings.first()
        return db.withTransaction {
            val favs = dao.favorites().map { row ->
                val ed = dao.edition(row.editionId)
                FavoriteV5(EditionKey(ed.source, ed.remoteId), ed.title, row.addedAt)
            }
            val hist = dao.history().map { row ->
                val ed = dao.edition(row.editionId)
                HistoryV5(
                    key = EditionKey(ed.source, ed.remoteId),
                    chapterId = row.chapterId,
                    pageIndex = row.pageIndex,
                    normalizedOffset = row.normalizedOffset,
                    mode = row.mode,
                    updatedAt = row.updatedAt,
                    finished = row.finished,
                )
            }
            val marks = dao.allMarks().map { row ->
                val ed = dao.edition(row.editionId)
                MarkV5(EditionKey(ed.source, ed.remoteId), row.chapterId, row.read, row.updatedAt)
            }
            BackupV5(
                schemaVersion = 5,
                exportedAt = now(),
                favorites = favs,
                readingHistory = hist,
                readChapters = marks,
                preferences = settings.portable,
            )
        }
    }

    override suspend fun preview(input: Uri): ImportPreview = withContext(io) {
        val raw = readCappedUtf8(input)
        previewJson(raw)
    }

    internal suspend fun previewJson(rawJson: String): ImportPreview {
        val root = try {
            json.parseToJsonElement(rawJson)
        } catch (e: Throwable) {
            throw IllegalArgumentException("备份文件不是合法的 JSON 格式", e)
        }
        require(root is JsonObject) { "备份根节点必须为 JSON 对象" }
        val version = (root["schemaVersion"] as? JsonPrimitive)?.intOrNull
            ?: throw IllegalArgumentException("缺少合法的 schemaVersion 字段")

        val skipped = mutableListOf<String>()
        val normalized = when (version) {
            5 -> parseV5(rawJson)
            4 -> parseV4(root, skipped)
            else -> throw IllegalArgumentException("不支持的备份版本：v$version（仅支持 v4 / v5）")
        }

        // Compute ZERO-WRITE preview against current Room records
        val dao = db.library()
        var addFavorites = 0
        var updateHistory = 0
        var updateMarks = 0
        var kept = 0

        val fingerprint = db.withTransaction {
            val favKeys = mutableSetOf<EditionKey>()
            for (row in dao.favorites()) {
                val ed = dao.edition(row.editionId)
                favKeys.add(EditionKey(ed.source, ed.remoteId))
            }
            for (fav in normalized.favorites) {
                if (fav.key !in favKeys) addFavorites++ else kept++
            }

            val existingHist = dao.history().associate { row ->
                val ed = dao.edition(row.editionId)
                EditionKey(ed.source, ed.remoteId) to row.updatedAt
            }
            for (h in normalized.history) {
                val cur = existingHist[h.key]
                if (cur == null || h.updatedAt > cur) updateHistory++ else kept++
            }
            for (d in normalized.deferredV4History) {
                val cur = existingHist[d.key]
                if (cur == null || d.updatedAt > cur) updateHistory++ else kept++
            }

            val existingMarks = dao.allMarks().associate { row ->
                val ed = dao.edition(row.editionId)
                (EditionKey(ed.source, ed.remoteId) to row.chapterId) to row.updatedAt
            }
            for (m in normalized.marks) {
                val cur = existingMarks[m.key to m.chapterId]
                if (cur == null || m.updatedAt > cur) updateMarks++ else kept++
            }
            computeFingerprint(dao)
        }

        val token = UUID.randomUUID().toString()
        plans[token] = FrozenPlan(
            version = version,
            favorites = normalized.favorites,
            history = normalized.history,
            deferredV4History = normalized.deferredV4History,
            marks = normalized.marks,
            preferences = normalized.preferences,
            baselineFingerprint = fingerprint,
        )
        return ImportPreview(
            token = token,
            version = version,
            addFavorites = addFavorites,
            updateHistory = updateHistory,
            updateMarks = updateMarks,
            kept = kept,
            skipped = skipped,
            preferences = normalized.preferences,
        )
    }

    override suspend fun merge(token: String, applyPreferences: Boolean) = withContext(io) {
        val plan = plans.remove(token) ?: throw IllegalStateException("导入预览已失效或不存在，请重新选择文件")
        val dao = db.library()

        val currentFp = db.withTransaction { computeFingerprint(dao) }
        check(currentFp == plan.baselineFingerprint) { "本地数据已变更，请重新预览备份后再合并" }

        // Ensure referenced editions exist locally (best-effort via CatalogRepository) before Room transaction
        val allKeys = buildSet {
            plan.favorites.forEach { add(it.key) }
            plan.history.forEach { add(it.key) }
            plan.deferredV4History.forEach { add(it.key) }
            plan.marks.forEach { add(it.key) }
        }
        val resolvedIds = mutableMapOf<EditionKey, Long>()
        for (key in allKeys) {
            val existing = dao.find(key.source, key.remoteId)
            if (existing != null) {
                resolvedIds[key] = existing.id
            } else {
                val fetched = runCatching { catalog.detail(key) }.getOrNull()
                if (fetched != null) resolvedIds[key] = fetched.id
            }
        }

        // Resolve deferred v4 whole-book page indices now that editions exist locally (zero writes occurred during preview)
        val resolvedDeferred = mutableListOf<HistoryV5>()
        for (d in plan.deferredV4History) {
            val id = resolvedIds[d.key] ?: continue
            val order = library.order(id)
            val anchor = order.locate(d.page1Based - 1, if (d.mode == ReadingMode.WEBTOON) d.offset else 0.0)
                ?: continue
            resolvedDeferred.add(
                HistoryV5(
                    key = d.key,
                    chapterId = anchor.chapterId,
                    pageIndex = anchor.pageIndex,
                    normalizedOffset = anchor.normalizedOffset,
                    mode = d.mode,
                    updatedAt = d.updatedAt,
                    finished = d.finished,
                ),
            )
        }
        val mergedHistory = plan.history + resolvedDeferred

        db.withTransaction {
            check(computeFingerprint(dao) == plan.baselineFingerprint) { "合并前检测到并发修改，请重新预览" }
            for (fav in plan.favorites) {
                val id = resolvedIds[fav.key] ?: continue
                if (dao.favorite(id) == null) {
                    dao.favorite(FavoriteEntity(id, fav.addedAt))
                }
            }
            for (h in mergedHistory) {
                val id = resolvedIds[h.key] ?: continue
                val existing = dao.progress(id)
                if (existing == null || h.updatedAt > existing.updatedAt) {
                    dao.save(
                        ReadingProgressEntity(
                            editionId = id,
                            chapterId = h.chapterId,
                            pageIndex = h.pageIndex,
                            normalizedOffset = if (h.mode == ReadingMode.WEBTOON) h.normalizedOffset else 0.0,
                            mode = h.mode,
                            updatedAt = h.updatedAt,
                            finished = h.finished,
                        ),
                    )
                }
            }
            for (m in plan.marks) {
                val id = resolvedIds[m.key] ?: continue
                val existing = dao.marks(id).firstOrNull { it.chapterId == m.chapterId }
                if (existing == null || m.updatedAt > existing.updatedAt) {
                    dao.mark(ChapterMarkEntity(id, m.chapterId, m.read, m.updatedAt))
                }
            }
        }

        if (applyPreferences && plan.preferences != null) {
            val targetPrefs = plan.preferences
            try {
                settingsStore.update { cur ->
                    cur.copy(
                        portable = targetPrefs,
                        reader = cur.reader.copy(style = targetPrefs.style),
                    )
                }
            } catch (e: Throwable) {
                throw IllegalStateException("书架与进度已合并成功，但应用外观偏好失败，可重试导入", e)
            }
        }
    }

    override fun discard(token: String) {
        plans.remove(token)
    }

    private data class ParsedBackup(
        val favorites: List<FavoriteV5>,
        val history: List<HistoryV5>,
        val deferredV4History: List<DeferredV4History> = emptyList(),
        val marks: List<MarkV5>,
        val preferences: PortablePrefs?,
    )

    private fun parseV5(rawJson: String): ParsedBackup {
        val dto = try {
            json.decodeFromString<BackupV5>(rawJson)
        } catch (e: Throwable) {
            throw IllegalArgumentException("备份 v5 字段或类型不合法：${e.message}", e)
        }
        require(dto.schemaVersion == 5 && dto.exportedAt >= 0L) { "备份 v5 头部非法" }
        val favKeys = mutableSetOf<EditionKey>()
        for (f in dto.favorites) {
            require(f.key.remoteId.isNotEmpty() && f.addedAt >= 0L) { "收藏记录字段非法" }
            require(favKeys.add(f.key)) { "备份中存在重复收藏键：${f.key}" }
        }
        val histKeys = mutableSetOf<EditionKey>()
        for (h in dto.readingHistory) {
            require(h.key.remoteId.isNotEmpty() && h.updatedAt >= 0L) { "阅读历史字段非法" }
            require(h.chapterId == null || h.chapterId.isNotEmpty()) { "chapterId 不能为空字符串" }
            require(h.pageIndex >= 0 && h.normalizedOffset.isFinite() && h.normalizedOffset >= 0.0 && h.normalizedOffset < 1.0) {
                "阅读历史页码或偏移越界"
            }
            require(histKeys.add(h.key)) { "备份中存在重复历史键：${h.key}" }
        }
        val markKeys = mutableSetOf<Pair<EditionKey, String>>()
        for (m in dto.readChapters) {
            require(m.key.remoteId.isNotEmpty() && m.chapterId.isNotEmpty() && m.updatedAt >= 0L) { "章节标记字段非法" }
            require(markKeys.add(m.key to m.chapterId)) { "备份中存在重复章节标记：${m.key}/${m.chapterId}" }
        }
        validatePortablePrefs(dto.preferences)
        return ParsedBackup(dto.favorites, dto.readingHistory, emptyList(), dto.readChapters, dto.preferences)
    }

    private suspend fun parseV4(root: JsonObject, skipped: MutableList<String>): ParsedBackup {
        val exportedAtRaw = (root["exportedAt"] as? JsonPrimitive)?.content
            ?: throw IllegalArgumentException("v4 缺少 exportedAt")
        val exportedAt = runCatching { Instant.parse(exportedAtRaw).toEpochMilli() }.getOrElse {
            exportedAtRaw.toLongOrNull() ?: throw IllegalArgumentException("v4 exportedAt 格式非法")
        }
        val aliases = runCatching { aliasesLoader() }.getOrDefault(emptyMap())
        val byLegacyPair = aliases.values.associateBy { it.source to it.remoteId }

        fun normalizeKey(source: Source, rawRemoteId: String): EditionKey {
            val alias = byLegacyPair[source to rawRemoteId]
            return alias?.key ?: EditionKey(source, rawRemoteId.removePrefix("${source.name.lowercase()}_"))
        }

        // 1. favorites
        val favOut = mutableListOf<FavoriteV5>()
        val favSeen = mutableSetOf<EditionKey>()
        val favArr = root["favorites"] as? JsonArray ?: throw IllegalArgumentException("v4 favorites 必须为数组")
        for (el in favArr) {
            val obj = el as? JsonObject ?: throw IllegalArgumentException("v4 favorites 条目必须为对象")
            val src = parseSource(obj["source"])
            val remoteId = (obj["remoteId"] as? JsonPrimitive)?.content?.takeIf { it.isNotEmpty() }
                ?: throw IllegalArgumentException("v4 收藏缺少 remoteId")
            val title = (obj["title"] as? JsonPrimitive)?.content.orEmpty()
            val delEl = obj["isDeleted"]
            val deleted = when (delEl) {
                null, JsonNull -> false
                is JsonPrimitive -> delEl.booleanOrNull ?: throw IllegalArgumentException("v4 isDeleted 必须为布尔值")
                else -> throw IllegalArgumentException("v4 isDeleted 类型错误")
            }
            if (deleted) {
                skipped.add("已删除收藏 $remoteId（不删除本机收藏）")
                continue
            }
            val key = normalizeKey(src, remoteId)
            if (favSeen.add(key)) {
                favOut.add(FavoriteV5(key, title, exportedAt))
            }
        }

        // 2. readingHistory
        val histOut = mutableListOf<HistoryV5>()
        val deferredOut = mutableListOf<DeferredV4History>()
        val vidToLegacy = mutableMapOf<String, LegacyEdition>()
        val histObj = root["readingHistory"] as? JsonObject ?: throw IllegalArgumentException("v4 readingHistory 必须为对象")
        for ((vid, el) in histObj) {
            val obj = el as? JsonObject ?: throw IllegalArgumentException("v4 readingHistory[$vid] 必须为对象")
            val innerVid = (obj["vid"] as? JsonPrimitive)?.content
            require(innerVid == null || innerVid == vid) { "v4 readingHistory 键与 vid 不一致" }
            val alias = aliases[vid]
            val explicitSrc = obj["source"]?.takeIf { it !is JsonNull }?.let { parseSource(it) }
            val explicitRemote = (obj["remoteId"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() }
            val resolvedKey = when {
                explicitSrc != null && explicitRemote != null -> {
                    val norm = normalizeKey(explicitSrc, explicitRemote)
                    if (alias != null && alias.key != norm) throw IllegalArgumentException("v4 vid=$vid 源键冲突")
                    norm
                }
                alias != null -> alias.key
                else -> {
                    skipped.add("无法定位旧版历史 $vid")
                    continue
                }
            }
            if (alias != null) vidToLegacy[vid] = alias

            val page1Based = (obj["page"] as? JsonPrimitive)?.intOrNull
                ?: throw IllegalArgumentException("v4 history[$vid] 缺少合法页码")
            require(page1Based >= 1) { "v4 history[$vid] 页码必须 >= 1" }
            val offset = (obj["offset"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            require(offset.isFinite() && offset >= 0.0 && offset < 1.0) { "v4 history[$vid] offset 越界" }
            val mode = when ((obj["mode"] as? JsonPrimitive)?.content) {
                "webtoon" -> ReadingMode.WEBTOON
                "mangaRtl" -> ReadingMode.MANGA_RTL
                "mangaLtr" -> ReadingMode.MANGA_LTR
                else -> throw IllegalArgumentException("v4 history[$vid] 非法 mode")
            }
            val updatedAt = obj["updatedAt"]?.takeIf { it !is JsonNull }?.let {
                (it as? JsonPrimitive)?.longOrNull ?: throw IllegalArgumentException("v4 updatedAt 必须为整数")
            } ?: 0L
            val finished = obj["finished"]?.takeIf { it !is JsonNull }?.let {
                (it as? JsonPrimitive)?.booleanOrNull ?: throw IllegalArgumentException("v4 finished 必须为布尔值")
            } ?: false

            // STRICT ZERO-WRITE PREVIEW: never call catalog.detail() here; inspect local Room read-only only.
            val ed = db.library().find(resolvedKey.source, resolvedKey.remoteId)
            if (ed != null) {
                val order = library.order(ed.id)
                val anchor = order.locate(page1Based - 1, if (mode == ReadingMode.WEBTOON) offset else 0.0)
                if (anchor == null) {
                    skipped.add("旧版历史 $vid 章节边界未知，已跳过")
                    continue
                }
                histOut.add(
                    HistoryV5(
                        key = resolvedKey,
                        chapterId = anchor.chapterId,
                        pageIndex = anchor.pageIndex,
                        normalizedOffset = anchor.normalizedOffset,
                        mode = mode,
                        updatedAt = updatedAt,
                        finished = finished,
                    ),
                )
            } else if (alias != null && alias.chapterIds.isEmpty()) {
                histOut.add(
                    HistoryV5(
                        key = resolvedKey,
                        chapterId = null,
                        pageIndex = page1Based - 1,
                        normalizedOffset = if (mode == ReadingMode.WEBTOON) offset else 0.0,
                        mode = mode,
                        updatedAt = updatedAt,
                        finished = finished,
                    ),
                )
            } else {
                deferredOut.add(
                    DeferredV4History(
                        key = resolvedKey,
                        page1Based = page1Based,
                        offset = offset,
                        mode = mode,
                        updatedAt = updatedAt,
                        finished = finished,
                    ),
                )
            }
        }

        // 3. readChapters
        val marksOut = mutableListOf<MarkV5>()
        val rcEl = root["readChapters"]
        if (rcEl != null && rcEl !is JsonNull) {
            val rcObj = rcEl as? JsonObject ?: throw IllegalArgumentException("v4 readChapters 必须为对象")
            for ((vid, chEl) in rcObj) {
                val chMap = chEl as? JsonObject ?: throw IllegalArgumentException("v4 readChapters[$vid] 必须为对象")
                val alias = vidToLegacy[vid] ?: aliases[vid]
                if (alias == null) {
                    skipped.add("旧版章节标记 $vid 无法映射来源")
                    continue
                }
                for ((idxKey, stateEl) in chMap) {
                    require(Regex("^(0|[1-9]\\d*)$").matches(idxKey)) { "v4 readChapters 非规范序号键：$idxKey" }
                    val idx = idxKey.toInt()
                    val statusStr = (stateEl as? JsonPrimitive)?.content
                    require(statusStr == "read" || statusStr == "unread") { "v4 readChapters 值非法：$statusStr" }
                    val chapterId = alias.chapterIds.getOrNull(idx)
                    if (chapterId == null) {
                        skipped.add("旧版章节 $vid#$idx 无法匹配稳定章节 ID")
                        continue
                    }
                    marksOut.add(MarkV5(alias.key, chapterId, statusStr == "read", 0L))
                }
            }
        }

        // 4. preferences (ignore blocks/filterSearch per spec)
        val prefsObj = root["preferences"]?.takeIf { it !is JsonNull }?.jsonObject
        val portable = prefsObj?.let { p ->
            if (p.containsKey("blocks") || p.containsKey("filterSearch")) {
                skipped.add("旧版标签排除规则（blocks/filterSearch）首期已忽略")
            }
            val theme = when ((p["theme"] as? JsonPrimitive)?.content) {
                "浅色", "LIGHT" -> Theme.LIGHT
                "深色", "DARK" -> Theme.DARK
                "跟随系统", "SYSTEM" -> Theme.SYSTEM
                else -> Theme.LIGHT
            }
            val palette = when ((p["palette"] as? JsonPrimitive)?.content) {
                "蔷薇", "ROSE" -> Palette.ROSE
                "松绿", "PINE" -> Palette.PINE
                "琥珀", "AMBER" -> Palette.AMBER
                "紫藤", "WISTERIA" -> Palette.WISTERIA
                else -> Palette.INK
            }
            val icons = when ((p["iconStyle"] as? JsonPrimitive)?.content) {
                "三原色", "TRI_COLOR" -> Icons.TRI_COLOR
                "深岩灰极简", "BASALT" -> Icons.BASALT
                else -> Icons.FROST
            }
            val splash = (p["splash"] as? JsonPrimitive)?.booleanOrNull ?: false
            val style = when ((p["motion"] as? JsonPrimitive)?.content) {
                "电平律动", "LEVEL_BARS" -> ReaderLoadStyle.LEVEL_BARS
                "漫瓣三叶旋", "TREFOIL" -> ReaderLoadStyle.TREFOIL
                "精装翻页册", "漫瓣翻书", "BOOK" -> ReaderLoadStyle.BOOK
                "三源引力环", "ORBIT" -> ReaderLoadStyle.ORBIT
                "漫画分镜波", "PANELS" -> ReaderLoadStyle.PANELS
                "液态融合水滴", "DROPS" -> ReaderLoadStyle.DROPS
                "随机切换", "三色跃点", "RANDOM" -> ReaderLoadStyle.RANDOM
                else -> ReaderLoadStyle.LEVEL_BARS
            }
            val colsObj = p["columns"] as? JsonObject
            val limsObj = p["limits"] as? JsonObject
            val gridMap = mapOf(
                Grid.EXPLORE to "explore",
                Grid.FAVORITES to "all",
                Grid.DOWNLOADED to "downloaded",
                Grid.HISTORY to "recent",
                Grid.SEARCH to "search",
            ).mapValues { (grid, k) ->
                val col = ((colsObj?.get(k) as? JsonPrimitive)?.intOrNull ?: 0).coerceIn(0, 6)
                val defaultLim = if (grid == Grid.EXPLORE || grid == Grid.SEARCH) 40 else 24
                val rawLim = (limsObj?.get(k) as? JsonPrimitive)?.intOrNull ?: defaultLim
                val lim = if (rawLim in ALLOWED_LIMITS) rawLim else defaultLim
                GridPrefs(col, lim)
            }
            PortablePrefs(theme, palette, icons, splash, style, gridMap)
        }
        if (favOut.isNotEmpty()) {
            skipped.add("v4 模拟账号信息不迁移，已合入本地书架")
        }
        return ParsedBackup(favOut, histOut, deferredOut, marksOut, portable)
    }

    private fun parseSource(el: JsonElement?): Source = when ((el as? JsonPrimitive)?.content) {
        "jm" -> Source.JM
        "pica" -> Source.PICA
        "eh" -> Source.EH
        else -> throw IllegalArgumentException("非法来源标识：$el")
    }

    private fun validatePortablePrefs(p: PortablePrefs) {
        require(p.grids.keys == Grid.entries.toSet()) { "preferences.grids 必须包含全部五组网格" }
        for ((g, gp) in p.grids) {
            require(gp.columns in 0..6) { "网格 $g 列数越界" }
            require(gp.limit in ALLOWED_LIMITS) { "网格 $g 每页数量非法：${gp.limit}" }
        }
    }

    private suspend fun computeFingerprint(dao: com.manbansanhe.app.data.db.dao.LibraryDao): String {
        val f = dao.favorites().joinToString(",") { "${it.editionId}:${it.addedAt}" }
        val h = dao.history().joinToString(",") { "${it.editionId}:${it.updatedAt}:${it.pageIndex}" }
        val m = dao.allMarks().joinToString(",") { "${it.editionId}:${it.chapterId}:${it.updatedAt}:${it.read}" }
        return "$f|$h|$m"
    }

    private fun readCappedUtf8(uri: Uri): String {
        val stream = checkNotNull(openInput(uri)) { "无法读取所选备份文件" }
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                require(total <= MAX_BACKUP_BYTES) { "备份文件超过 5 MiB 上限，已拒绝读取" }
                out.write(buf, 0, n)
            }
            return out.toByteArray().decodeToString(throwOnInvalidSequence = true)
        }
    }
}
