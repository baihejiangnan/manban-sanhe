package com.manbansanhe.app.data.repository

import androidx.room.withTransaction
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.*
import com.manbansanhe.app.data.source.SwitchableMangaSource
import com.manbansanhe.app.data.source.eh.RealEhSource
import com.manbansanhe.app.data.source.mock.MockSource
import com.manbansanhe.app.domain.catalog.CatalogPager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 纯函数动态标签排除匹配器与标题弱聚合归一化器（支持独立 JVM 单元测试）：
 */
object CatalogFilters {
    private val bracketRegex = Regex("""\[[^\]]*\]|\([^)]*\)|【[^】]*】|（[^）]*）""")
    private val nonWordRegex = Regex("""[\s\-_·・:：,，.。!！?？~～/\\]+""")

    fun isExcluded(item: SourceItem, rules: List<ExcludeRule>): Boolean {
        val active = rules.filter { it.enabled }
        if (active.isEmpty() || item.tags.isEmpty()) return false
        return active.any { rule ->
            if (rule.source != null && rule.source != item.key.source) return@any false
            item.tags.any { tag ->
                val nsMatch = rule.namespace == null || rule.namespace.equals(tag.namespace, ignoreCase = true)
                val nameMatch = rule.rawName.equals(tag.rawName, ignoreCase = true) ||
                    rule.rawName.equals(tag.displayName, ignoreCase = true)
                nsMatch && nameMatch
            }
        }
    }

    fun normalizeTitle(raw: String): String {
        val stripped = bracketRegex.replace(raw, " ")
        return nonWordRegex.replace(stripped, "").lowercase(Locale.ROOT).trim()
    }
}

/**
 * 主作品详情与异源 peers / 章节页表预拉彻底解耦（纯 JVM 可测）：
 * 主作品拉取并落库后立刻返回；manifest 预热在独立超时与 runCatching 内执行，绝不拖垮主详情。
 */
internal suspend fun <T> loadPrimaryDetailIsolated(
    fetchAndCachePrimary: suspend () -> T,
    warmManifest: suspend (T) -> Unit,
    warmupTimeoutMs: Long = 16_000L,
): T {
    val primary = fetchAndCachePrimary()
    runCatching {
        withTimeout(warmupTimeoutMs) { warmManifest(primary) }
    }.onFailure {
        currentCoroutineContext().ensureActive()
    }
    return primary
}

data class EhLoadMoreResult(val pages: List<PageRef>, val addedCount: Int, val hasMore: Boolean)

data class EhThumbBatchRange(val startPage: Int, val endPageExclusive: Int)

/** E 站缩略图分页区间推算与页表合并的纯函数逻辑（支持独立 JVM 单测）。 */
internal object EhThumbPaging {
    fun nextBatchRange(
        existingCount: Int,
        pagesPerThumbPage: Int,
        totalThumbPages: Int,
        batchThumbPages: Int,
        nextThumbPageHint: Int? = null,
    ): EhThumbBatchRange {
        val total = totalThumbPages.coerceAtLeast(0)
        val per = pagesPerThumbPage.coerceAtLeast(1)
        val estimatedNext = if (existingCount <= 0) 0 else (existingCount + per - 1) / per
        val rawStart = nextThumbPageHint ?: estimatedNext
        val start = rawStart.coerceIn(0, total)
        val end = minOf(start + batchThumbPages.coerceAtLeast(1), total)
        return EhThumbBatchRange(start, end)
    }

    fun mergePageInfos(existing: List<PageInfo>, incoming: List<PageInfo>): List<PageInfo> {
        val seen = HashSet<String>(existing.size + incoming.size)
        val merged = ArrayList<PageInfo>(existing.size + incoming.size)
        for (p in existing) {
            if (seen.add(p.locator)) merged.add(p)
        }
        for (p in incoming) {
            if (seen.add(p.locator)) merged.add(p)
        }
        return merged
    }

    fun hasMoreThumbPages(endThumbPageExclusive: Int, totalThumbPages: Int): Boolean =
        endThumbPageExclusive < totalThumbPages.coerceAtLeast(0)
}

/** 多话作品全章节页表按章节顺序拼接：已缓存章节不重复请求，缺失章节逐话补齐（纯函数式编排，可 JVM 单测）。 */
internal suspend fun <T> collectAllChapterPages(
    chapterIds: List<String>,
    loadCached: suspend (String) -> List<T>,
    fetchMissing: suspend (String) -> List<T>,
): List<T> {
    val all = ArrayList<T>()
    for (chapterId in chapterIds) {
        currentCoroutineContext().ensureActive()
        val cached = loadCached(chapterId)
        all.addAll(if (cached.isNotEmpty()) cached else fetchMissing(chapterId))
    }
    return all
}

/** 搜索历史写入规则：URL（含 http/https 及带 ? 链接）与可直达解析的番号/画廊串绝不进入关键词历史（§5.2）。 */
internal fun shouldSaveSearchQueryHistory(query: String, directMatches: List<EditionKey>): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return false
    val lower = trimmed.lowercase(Locale.ROOT)
    if (lower.startsWith("http://") || lower.startsWith("https://")) return false
    if (trimmed.contains("://") || trimmed.contains('?')) return false
    return directMatches.isEmpty()
}

class CatalogRepository(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    adapters: Collection<MangaSource>,
    private val network: SourceNetworkRegistry,
    private val realm: () -> Realm,
) : ExcludeRules {
    private val sources = adapters.associateBy { it.source }
    private val dao = db.catalog()
    private val manifestInFlight = ConcurrentHashMap<Long, CompletableDeferred<Unit>>()
    private val chapterPagesInFlight = ConcurrentHashMap<String, CompletableDeferred<List<PageRef>>>()
    private val ehLoadMoreInFlight = ConcurrentHashMap<Long, CompletableDeferred<EhLoadMoreResult>>()
    private val ehNextThumbPage = ConcurrentHashMap<Long, Int>()

    private fun resolveRealEhSource(): RealEhSource? {
        val adapter = sources[Source.EH] ?: return null
        return when (adapter) {
            is RealEhSource -> adapter
            is SwitchableMangaSource ->
                if (adapter.isRealModeActive()) adapter.realDelegate() as? RealEhSource else null
            else -> null
        }
    }

    /**
     * 离线整本/全话下载专用页表拉齐：
     * - 多话作品：确保每一话页表均非空后按章节顺序拼接完整 PageRef 列表（绝不只下第 1 话）；
     * - EH 无章节：解包 RealEhSource 调用 pagesAll 拉齐整本缩略图页表（上限 60 个缩略图页）并落库；
     * - 其他无章节源：兜底 ensureChapterPages(editionId, null)。
     */
    suspend fun ensureAllPagesForDownload(edition: Edition): List<PageRef> {
        var chapters = library.chapters(edition.id)
        val rootPages = library.pages(edition.id, null)
        if (chapters.isEmpty() && rootPages.isEmpty()) {
            loadManifest(edition)
            chapters = library.chapters(edition.id)
        }

        if (chapters.isNotEmpty()) {
            return collectAllChapterPages(
                chapterIds = chapters.map { it.chapterId },
                loadCached = { cid -> library.pages(edition.id, cid) },
                fetchMissing = { cid -> ensureChapterPages(edition.id, cid) },
            )
        }

        if (edition.key.source == Source.EH) {
            val realEh = resolveRealEhSource()
            if (realEh != null) {
                val fetched = realEh.pagesAll(edition.key.remoteId)
                if (fetched.isNotEmpty()) {
                    library.saveChapterPages(edition.id, null, fetched)
                }
                realEh.cachedThumbMeta(edition.key.remoteId)?.let { meta ->
                    ehNextThumbPage[edition.id] = minOf(RealEhSource.MAX_DOWNLOAD_THUMB_PAGES, meta.thumbPageCount)
                }
                val stored = library.pages(edition.id, null)
                return if (stored.isNotEmpty()) stored else fetched.mapIndexed { index, p ->
                    PageRef(edition.id, null, index, p.locator, p.width, p.height, p.revision)
                }
            }
        }
        return ensureChapterPages(edition.id, null)
    }

    /**
     * E 站超长画集阅读器按需续拉下一批缩略图页：in-flight 防重入，按 locator 去重并保留原有顺序追加落库。
     * 非 EH 源直接返回当前本地页表且 hasMore=false。
     */
    suspend fun loadMoreEhPages(editionId: Long, batchThumbPages: Int = 3): EhLoadMoreResult {
        val edition = library.edition(editionId)
        if (edition.key.source != Source.EH) {
            return EhLoadMoreResult(library.pages(editionId, null), 0, false)
        }
        return runDeduplicated(ehLoadMoreInFlight, editionId) {
            val existing = library.pages(editionId, null)
            val realEh = resolveRealEhSource()
            if (realEh == null) {
                return@runDeduplicated EhLoadMoreResult(existing, 0, false)
            }
            val meta = runCatching { realEh.ensureThumbMeta(edition.key.remoteId) }.getOrElse { err ->
                if (err is CancellationException) throw err
                return@runDeduplicated EhLoadMoreResult(existing, 0, false)
            }
            val range = EhThumbPaging.nextBatchRange(
                existingCount = existing.size,
                pagesPerThumbPage = meta.pagesPerThumbPage,
                totalThumbPages = meta.thumbPageCount,
                batchThumbPages = batchThumbPages,
                nextThumbPageHint = ehNextThumbPage[editionId],
            )
            if (range.startPage >= range.endPageExclusive) {
                return@runDeduplicated EhLoadMoreResult(existing, 0, false)
            }
            val fetched = realEh.fetchThumbPagesRange(
                remoteId = edition.key.remoteId,
                startPage = range.startPage,
                endPageExclusive = range.endPageExclusive,
            )
            ehNextThumbPage[editionId] = fetched.loadedEndPageExclusive
            val merged = EhThumbPaging.mergePageInfos(
                existing = existing.map { PageInfo(it.locator, it.width, it.height, it.revision) },
                incoming = fetched.pages,
            )
            if (merged.isNotEmpty()) {
                library.saveChapterPages(editionId, null, merged)
            }
            val latest = library.pages(editionId, null).ifEmpty {
                merged.mapIndexed { index, p ->
                    PageRef(editionId, null, index, p.locator, p.width, p.height, p.revision)
                }
            }
            EhLoadMoreResult(
                pages = latest,
                addedCount = (latest.size - existing.size).coerceAtLeast(0),
                hasMore = EhThumbPaging.hasMoreThumbPages(fetched.loadedEndPageExclusive, fetched.totalThumbPages),
            )
        }
    }

    private suspend fun <T> MangaSource.read(block: suspend () -> T) =
        network.limited(ChannelKey(source, if (source == Source.EH) realm() else Realm.STANDARD), block)

    fun parse(input: String) = sources.values.mapNotNull { it.parse(input) }

    fun sorts(ids: Set<Source>) = sources.values.filter { ids.isEmpty() || it.source in ids }
        .map { it.capabilities.sorts.toSet() }.reduceOrNull { a, b -> a intersect b }.orEmpty().toList()

    fun pager() = CatalogPager(sources.values, perSourceTimeoutMs = 18_000L) { adapter, query, request ->
        val result = adapter.read { adapter.browse(query, request) }
        require(result.items.all { it.key.source == adapter.source })
        cache(result.items)
        // 按 Room 启用中的动态排除规则过滤探索/搜索流（严格不影响本地书架收藏与历史），
        // 并按 request.size 截断，避免单源上游单页条数（如 JM 80 条/页）超过列对齐页容量触发 CatalogPager 断言失败
        val rules = observe().first()
        val filteredItems = result.items
            .filterNot { CatalogFilters.isExcluded(it, rules) }
            .take(request.size)
        when (result) {
            is PageResult.Indexed -> {
                if (filteredItems.isEmpty()) PageResult.Indexed(emptyList(), 1, 0)
                else PageResult.Indexed(filteredItems, result.page, result.totalPages)
            }
            is PageResult.Cursor -> PageResult.Cursor(filteredItems, result.next, result.prev)
        }
    }

    private suspend fun peers(key: EditionKey, titleHint: String? = null): List<EditionKey> {
        val mock = sources[key.source] as? MockSource
        if (mock != null) {
            val group = mock.read { mock.group(key.remoteId) } ?: return emptyList()
            return sources.values.filterIsInstance<MockSource>().flatMap { it.read { it.members(group) } }
                .filter { it != key }
        }
        // 真实源跨源弱聚合：基于标准化主标题匹配本地已缓存的异源同作品版本
        val norm = titleHint?.let(CatalogFilters::normalizeTitle).orEmpty()
        if (norm.length < 3) return emptyList()
        return dao.otherSourceEditions(key.source)
            .filter { CatalogFilters.normalizeTitle(it.title) == norm }
            .map { EditionKey(it.source, it.remoteId) }
            .distinct()
    }

    private suspend fun tag(t: TagRef): Long {
        require(t.namespace != "" && t.rawName.isNotEmpty())
        val ns = t.namespace.orEmpty()
        val id = dao.tagId(t.source, ns, t.rawName)
        val added = dao.save(TagEntity(id ?: 0, t.source, ns, t.rawName, t.displayName, System.currentTimeMillis()))
        return id ?: added
    }

    private suspend fun category(c: CategoryRef): Long {
        val id = dao.categoryId(c.source, c.kind, c.id)
        val added = dao.save(CategoryEntity(id ?: 0, c.source, c.kind, c.id, c.name, System.currentTimeMillis()))
        return id ?: added
    }

    suspend fun cache(items: List<SourceItem>): List<Edition> {
        val groups = items.associate { it.key to peers(it.key, it.title) }
        return db.withTransaction {
            items.map { item ->
                val edition = library.upsert(item, groups.getValue(item.key))
                dao.clearTags(edition.id)
                dao.clearCategories(edition.id)
                for (t in item.tags) {
                    require(t.source == item.key.source)
                    dao.attach(EditionTagEntity(edition.id, tag(t)))
                }
                for (c in item.categories) {
                    require(c.source == item.key.source)
                    dao.attach(EditionCategoryEntity(edition.id, category(c)))
                }
                edition
            }
        }
    }

    /**
     * 将跨源搜到的同本候选落盘，并与 currentKey 显式关联进同一 Work，立即解锁详情页/阅读器换源。
     */
    suspend fun linkCrossSourceCandidate(currentKey: EditionKey, candidate: SourceItem): Edition {
        return db.withTransaction {
            val edition = library.upsert(candidate, listOf(currentKey))
            dao.clearTags(edition.id)
            dao.clearCategories(edition.id)
            for (t in candidate.tags) {
                require(t.source == candidate.key.source)
                dao.attach(EditionTagEntity(edition.id, tag(t)))
            }
            for (c in candidate.categories) {
                require(c.source == candidate.key.source)
                dao.attach(EditionCategoryEntity(edition.id, category(c)))
            }
            edition
        }
    }

    suspend fun detail(key: EditionKey): Edition =
        loadPrimaryDetailIsolated(
            fetchAndCachePrimary = {
                val primaryAdapter = sources.getValue(key.source)
                val primaryItem = primaryAdapter.read { primaryAdapter.detail(key.remoteId) }
                    .also { require(it.key == key) }
                // 仅落库主作品；本地 peers(key, title) 链接在 cache() 内完成，绝不串行请求异源 peer 远端详情
                cache(listOf(primaryItem)).first()
            },
            warmManifest = { primary ->
                runCatching { loadManifest(primary) }
            },
            warmupTimeoutMs = 28_000L,
        )

    suspend fun loadManifest(edition: Edition) {
        runDeduplicated(manifestInFlight, edition.id) {
            val adapter = sources.getValue(edition.key.source)
            val id = edition.key.remoteId
            val chaptersResult = runCatching { adapter.read { adapter.chapters(id) } }
            if (chaptersResult.isFailure) return@runDeduplicated Unit
            val chapters = chaptersResult.getOrDefault(emptyList())
            val existingChapters = library.chapters(edition.id)
            // 章节目录必须先独立落库；若远端偶发返回空列表且本地已有有效多话缓存，则绝不误清空已有目录
            if (chapters.isNotEmpty() || existingChapters.isEmpty()) {
                library.replaceChaptersOnly(edition.id, chapters)
            }
            val effectiveChapters = if (chapters.isNotEmpty()) chapters else existingChapters.map {
                ChapterInfo(it.chapterId, it.title, it.pageCount)
            }
            // 仅预拉首话（或无分话作品的唯一页表），其余话按需懒加载；独立短超时 + runCatching 保护
            val firstChapterId = effectiveChapters.firstOrNull()?.id
            val firstPages = runCatching {
                withTimeout(10_000L) { adapter.read { adapter.pages(id, firstChapterId) } }
            }.onFailure {
                currentCoroutineContext().ensureActive()
            }.getOrNull()
            if (!firstPages.isNullOrEmpty()) {
                library.saveChapterPages(edition.id, firstChapterId, firstPages)
            }
        }
    }

    suspend fun ensureChapterPages(editionId: Long, chapterId: String?): List<PageRef> {
        val cached = library.pages(editionId, chapterId)
        if (cached.isNotEmpty()) return cached
        return runDeduplicated(chapterPagesInFlight, "$editionId:${chapterId.orEmpty()}") {
            val recheck = library.pages(editionId, chapterId)
            if (recheck.isNotEmpty()) {
                recheck
            } else {
                val edition = library.edition(editionId)
                val adapter = sources.getValue(edition.key.source)
                val fetched = adapter.read { adapter.pages(edition.key.remoteId, chapterId) }
                if (fetched.isNotEmpty()) {
                    library.saveChapterPages(editionId, chapterId, fetched)
                }
                val stored = library.pages(editionId, chapterId)
                if (stored.isNotEmpty()) {
                    stored
                } else {
                    fetched.mapIndexed { index, p ->
                        PageRef(editionId, chapterId, index, p.locator, p.width, p.height, p.revision)
                    }
                }
            }
        }
    }

    private suspend fun <K, T> runDeduplicated(
        map: ConcurrentHashMap<K, CompletableDeferred<T>>,
        key: K,
        block: suspend () -> T,
    ): T {
        while (true) {
            val existing = map[key]
            if (existing != null) {
                try {
                    return existing.await()
                } catch (c: CancellationException) {
                    // 仅当调用方自身也被取消才向外抛，否则（发起方被取消）重试接管
                    currentCoroutineContext().ensureActive()
                    continue
                }
            }
            val created = CompletableDeferred<T>()
            if (map.putIfAbsent(key, created) == null) {
                try {
                    val result = block()
                    created.complete(result)
                    return result
                } catch (t: Throwable) {
                    created.completeExceptionally(t)
                    throw t
                } finally {
                    map.remove(key, created)
                }
            }
        }
    }

    suspend fun tags(source: Source, prefix: String): List<TagRef> {
        val a = sources.getValue(source)
        val response = runCatching { a.read { a.tags(prefix) } }.getOrDefault(emptyList())
        return db.withTransaction {
            response.forEach { require(it.source == source); tag(it) }
            dao.tags(source).filter { it.rawName.startsWith(prefix, true) || it.displayName.startsWith(prefix, true) }
                .map { TagRef(source, it.nsKey.ifEmpty { null }, it.rawName, it.displayName) }
        }
    }

    /** 读取本地 Room 动态缓存的全部真实标签（供「标签排除」管理页展示，严禁写死静态标签） */
    suspend fun cachedTags(source: Source? = null): List<TagRef> {
        val rows = if (source == null) dao.allTags() else dao.tags(source)
        return rows.map { TagRef(it.source, it.nsKey.ifEmpty { null }, it.rawName, it.displayName) }
    }

    suspend fun categories(source: Source): List<CategoryRef> {
        val a = sources.getValue(source)
        val response = runCatching { a.read { a.categories() } }.getOrDefault(emptyList())
        return db.withTransaction {
            response.forEach { require(it.source == source); category(it) }
            dao.categories(source).map { CategoryRef(source, it.remoteId, it.name, it.kind) }
        }
    }

    override fun observe() = dao.rules().map { rules ->
        rules.map { r ->
            ExcludeRule(
                r.id,
                r.sourceKey.takeIf { it.isNotEmpty() }?.let(Source::valueOf),
                r.nsKey.ifEmpty { null },
                r.rawName,
                r.enabled,
            )
        }
    }

    override suspend fun put(rule: ExcludeRule) = db.withTransaction {
        require(rule.namespace != "" && rule.rawName.isNotEmpty())
        val source = rule.source?.name.orEmpty()
        val ns = rule.namespace.orEmpty()
        val id = if (rule.id == 0L) dao.ruleId(source, ns, rule.rawName) ?: 0L else rule.id
        dao.save(ExcludeRuleEntity(id, source, ns, rule.rawName, rule.enabled))
    }

    override suspend fun remove(id: Long) = dao.remove(id)
    val recent = dao.recent()
    suspend fun clearRecent() = dao.clearRecent()

    suspend fun rememberSubmitted(text: String) {
        val query = text.trim()
        if (shouldSaveSearchQueryHistory(query, if (query.isEmpty()) emptyList() else parse(query))) {
            dao.save(SearchRecentEntity(query, System.currentTimeMillis()))
        }
    }
}
