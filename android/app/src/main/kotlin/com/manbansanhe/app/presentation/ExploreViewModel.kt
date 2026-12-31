package com.manbansanhe.app.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.ExploreIntent
import com.manbansanhe.app.contract.ExploreState
import com.manbansanhe.app.contract.Feed
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * 首页专属推荐缓存（与书架收藏完全隔离）：
 * - 仅记录 ExploreViewModel 自己远端成功拉取的 editionIds（每 scopeKey 上限 40 条）；
 * - 绝不查询全表 edition.id DESC（避免云同步写入书架的收藏污染首页）。
 */
internal class ExploreRecommendationCache(
    private val readRaw: (String) -> String?,
    private val writeRaw: (String, String) -> Unit,
    private val maxEntries: Int = 40,
) {
    private val memory = ConcurrentHashMap<String, List<Long>>()

    fun scopeKey(source: Source?): String = source?.name ?: "ALL"

    @Synchronized
    fun record(source: Source?, editionIds: List<Long>) {
        val cleaned = editionIds.distinct().take(maxEntries)
        if (cleaned.isEmpty()) return
        val key = scopeKey(source)
        memory[key] = cleaned
        writeRaw(key, cleaned.joinToString(","))
    }

    @Synchronized
    fun read(source: Source?): List<Long> {
        val key = scopeKey(source)
        memory[key]?.let { return it }
        val raw = readRaw(key) ?: return emptyList()
        val parsed = raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0L }
            .distinct()
            .take(maxEntries)
        if (parsed.isNotEmpty()) memory[key] = parsed
        return parsed
    }
}

internal suspend fun loadExploreFallbackCards(
    cache: ExploreRecommendationCache,
    source: Source?,
    limit: Int,
    cardById: suspend (Long) -> Card?,
): List<Card> {
    val ids = cache.read(source)
    if (ids.isEmpty()) return emptyList()
    return ids.take(limit.coerceAtLeast(1)).mapNotNull { id -> runCatching { cardById(id) }.getOrNull() }
}

class ExploreViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val db: AppDatabase,
    private val settingsStore: SettingsStore,
    context: Context? = null,
) : ViewModel(), Screen<ExploreState, ExploreIntent> {

    private val explorePrefs = context?.applicationContext
        ?.getSharedPreferences("petalo_explore_cache_v1", Context.MODE_PRIVATE)
    private val recommendationCache = ExploreRecommendationCache(
        readRaw = { key -> explorePrefs?.getString(key, null) },
        writeRaw = { key, value -> explorePrefs?.edit()?.putString(key, value)?.apply() },
    )
    private val pager = catalog.pager()
    private var effectiveCols = 3
    private var pageLimit = 40
    private var includedSources: Set<Source> = Source.entries.toSet()
    private var loadJob: Job? = null
    private var refreshGen = 0L
    private var loadedOnce = false

    private val _state = MutableStateFlow(
        ExploreState(
            feed = Feed(emptyList(), null, loading = true, isRefreshing = false, failures = emptyList(), scrollTopId = 0L),
            source = null,
            categories = emptyList(),
            selected = null,
        ),
    )
    override val state: StateFlow<ExploreState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // 规则变更时即时过滤当前已展示的探索卡片（不影响书架），并对缺少标签缓存的 JM 卡片后台补查后二次剔除
            catalog.observe().collectLatest { rules ->
                val activeRules = rules.filter { it.enabled }
                if (activeRules.isEmpty()) return@collectLatest
                val currentCards = _state.value.feed.cards
                if (currentCards.isEmpty()) return@collectLatest
                val kept = withContext(Dispatchers.IO) {
                    currentCards.filterNot { card -> catalog.isEditionExcluded(card.edition.id, activeRules) }
                }
                if (kept.size != currentCards.size) {
                    _state.update { cur -> cur.copy(feed = cur.feed.copy(cards = kept)) }
                }
                val hasJmRules = activeRules.any { it.source == null || it.source == Source.JM }
                val jmIds = kept.filter { it.edition.key.source == Source.JM }.map { it.edition.id }
                if (hasJmRules && jmIds.isNotEmpty()) {
                    withContext(Dispatchers.IO) { catalog.enrichJmTagsForEditions(jmIds) }
                    val latestCards = _state.value.feed.cards
                    val finalKept = withContext(Dispatchers.IO) {
                        latestCards.filterNot { card -> catalog.isEditionExcluded(card.edition.id, activeRules) }
                    }
                    if (finalKept.size != latestCards.size) {
                        _state.update { cur -> cur.copy(feed = cur.feed.copy(cards = finalKept)) }
                    }
                }
            }
        }
        viewModelScope.launch {
            pager.state.collect { cp ->
                if (cp.items.isEmpty() && cp.pending.isEmpty() && cp.failures.isEmpty() && cp.pager == null) {
                    return@collect
                }
                val cards = withContext(Dispatchers.IO) {
                    cp.items.mapNotNull { item ->
                        val ed = db.library().find(item.key.source, item.key.remoteId) ?: return@mapNotNull null
                        runCatching { library.card(ed.id) }.getOrNull()
                    }
                }
                val problems = cp.failures.map { (src, err) ->
                    val raw = err.message ?: "${src.name} 加载失败"
                    val friendly = if (raw.contains("connection closed", ignoreCase = true) || raw.contains("timeout", ignoreCase = true)) {
                        "${src.name} 线路波动（${if (raw.contains("timeout", true)) "超时" else "连接被代理断开"}）· 请检查节点或关闭系统私人 DNS"
                    } else {
                        raw
                    }
                    Problem(friendly, retryable = true, source = src)
                }
                _state.update { cur ->
                    // 任何时候只要远端还在加载中或加载失败导致新卡片为空，但已有展示卡片（如 SWR 缓存），绝不抹白页面
                    val keepOldCards = cards.isEmpty() && cur.feed.cards.isNotEmpty() && (cp.pending.isNotEmpty() || problems.isNotEmpty())
                    val updated = cur.copy(
                        feed = cur.feed.copy(
                            cards = if (keepOldCards) cur.feed.cards else cards,
                            pager = if (keepOldCards) cur.feed.pager else cp.pager,
                            loading = (cp.pending.isNotEmpty() || loadJob?.isActive == true) && cards.isEmpty() && !keepOldCards,
                            failures = problems,
                        ),
                    )
                    updated
                }
                // 仅默认浏览（无榜单/分区筛选）且首页远端成功返回非空结果时，写入首页专属缓存
                if (cards.isNotEmpty() && cp.failures.isEmpty() && cp.pending.isEmpty() &&
                    selectedRank == null && selectedPartition == null
                ) {
                    val scopeSource = _state.value.source
                    if (scopeSource == null || cp.items.all { it.key.source == scopeSource }) {
                        recommendationCache.record(scopeSource, cards.map { it.edition.id })
                    }
                }
            }
        }
        viewModelScope.launch {
            settingsStore.settings.collect { settings -> applySettings(settings) }
        }
    }

    private fun applySettings(settings: Settings) {
        val gridPrefs = settings.portable.grids[Grid.EXPLORE]
        val nextLimit = gridPrefs?.limit ?: 40
        val prevSize = alignedPageSize()
        val configuredCols = gridPrefs?.columns ?: 0
        if (configuredCols in 1..6) {
            effectiveCols = configuredCols
        }
        val nextIncluded = settings.sources.filterValues { it.included }.keys.ifEmpty { Source.entries.toSet() }
        pageLimit = nextLimit
        val nextSize = alignedPageSize()
        val changed = !loadedOnce || nextSize != prevSize || (nextIncluded != includedSources && _state.value.source == null)
        includedSources = nextIncluded
        if (changed) {
            loadedOnce = true
            reloadCategoriesAndQuery(_state.value.source, selectedRank, selectedPartition)
        }
    }

    private fun alignedPageSize(): Int {
        val cols = effectiveCols.coerceIn(1, 6)
        return maxOf(1, pageLimit / cols) * cols
    }

    private fun activeSourcesFor(source: Source?): Set<Source> =
        source?.let { setOf(it) } ?: includedSources

    private var categoryJob: Job? = null
    private var selectedRank: CategoryRef? = null
    private var selectedPartition: CategoryRef? = null

    private fun encodeSelection(source: Source?, rank: CategoryRef?, partition: CategoryRef?): CategoryRef? {
        if (rank == null && partition == null) return null
        if (rank != null && partition == null) return rank
        if (rank == null && partition != null) return partition
        val src = source ?: rank!!.source
        return CategoryRef(
            source = src,
            id = "${rank!!.id}|${partition!!.id}",
            name = "${rank.name} · ${partition.name}",
            kind = EXPLORE_COMBO_KIND,
        )
    }

    private fun isStandaloneGlobalRank(source: Source?, rankId: String?): Boolean {
        if (source == null || rankId == null) return false
        return when (source) {
            Source.PICA -> rankId in setOf("rank_day", "rank_week", "rank_month", "rank_random")
            Source.EH -> rankId in setOf("rank_day", "rank_week", "rank_month", "rank_all")
            Source.JM -> false
        }
    }

    private fun reloadCategoriesAndQuery(
        source: Source?,
        rank: CategoryRef?,
        partition: CategoryRef?,
        refreshCategories: Boolean = true,
    ) {
        val myGen = ++refreshGen
        loadJob?.cancel()
        if (refreshCategories) categoryJob?.cancel()

        val validRank = rank?.takeIf { source == null || it.source == source }
        val validPart = if (source == null || isStandaloneGlobalRank(source, validRank?.id)) {
            null
        } else {
            partition?.takeIf { it.source == source }
        }
        selectedRank = validRank
        selectedPartition = validPart

        val encodedSel = encodeSelection(source, validRank, validPart)
        val sourceChanged = source != _state.value.source
        _state.update { cur ->
            cur.copy(
                source = source,
                selected = encodedSel,
                categories = if (refreshCategories && sourceChanged) emptyList() else cur.categories,
                feed = cur.feed.copy(
                    cards = if (sourceChanged) emptyList() else cur.feed.cards,
                    loading = true,
                    isRefreshing = false,
                    failures = emptyList(),
                ),
            )
        }
        val targetSources = activeSourcesFor(source)

        // 0. SWR 垫底仅从首页专属缓存恢复（绝不拿书架收藏充数），并严格过滤当前已排除标签；缓存为空则保持加载态等待远端
        if (validPart == null && validRank == null) {
            viewModelScope.launch {
                val cached = withContext(Dispatchers.IO) {
                    val rawCards = loadExploreFallbackCards(recommendationCache, source, alignedPageSize()) { id ->
                        library.card(id)
                    }
                    if (rawCards.isEmpty()) return@withContext emptyList()
                    val activeRules = catalog.observe().first().filter { it.enabled }
                    if (activeRules.isEmpty()) {
                        rawCards
                    } else {
                        rawCards.filterNot { card -> catalog.isEditionExcluded(card.edition.id, activeRules) }
                    }
                }
                if (myGen == refreshGen && cached.isNotEmpty() && _state.value.feed.cards.isEmpty()) {
                    _state.update { cur ->
                        if (cur.feed.cards.isEmpty()) {
                            cur.copy(feed = cur.feed.copy(cards = cached))
                        } else {
                            cur
                        }
                    }
                }
            }
        }

        // 1. 并发异步拉取各源原版榜单与分区（单源限 6s），绝不阻塞首屏作品列表加载
        if (refreshCategories) {
            categoryJob = viewModelScope.launch {
                val dynamicCats = coroutineScope {
                    targetSources.map { src ->
                        async {
                            withTimeoutOrNull(6_000L) {
                                try {
                                    catalog.categories(src)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                    emptyList()
                                }
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                }
                if (myGen != refreshGen || !isActive) return@launch
                _state.update { cur ->
                    cur.copy(categories = dynamicCats)
                }
            }
        }

        // 2. 立即启动三源并发流式检索：
        //    - 「全部」模式选跨站榜单时，给所有活跃源投递对应 rank CategoryRef，实现三源同步联动；
        //    - 单源模式支持「榜单 + 分区」双维度同时组合。
        loadJob = viewModelScope.launch {
            try {
                val filterCategories: Set<CategoryRef> = if (source == null) {
                    if (validRank != null) {
                        targetSources.map { src ->
                            CategoryRef(src, validRank.id, validRank.name, "${src.name.lowercase()}_rank")
                        }.toSet()
                    } else {
                        emptySet()
                    }
                } else {
                    setOfNotNull(validRank, validPart)
                }
                val filter = SearchFilter(
                    sources = targetSources,
                    categories = filterCategories,
                    tags = emptySet(),
                    sort = null,
                )
                if (myGen != refreshGen || !isActive) return@launch
                pager.search(Query(text = "", filter = filter), alignedPageSize())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (myGen == refreshGen) {
                    _state.update { cur ->
                        cur.copy(
                            feed = cur.feed.copy(
                                loading = false,
                                failures = listOf(Problem(e.message ?: "推荐加载失败", retryable = true, source = source)),
                            ),
                        )
                    }
                }
            } finally {
                if (myGen == refreshGen) {
                    _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
                }
            }
        }
    }

    override fun dispatch(intent: ExploreIntent) {
        when (intent) {
            is ExploreIntent.Switch -> {
                if (intent.source == _state.value.source && !_state.value.feed.isRefreshing) return
                reloadCategoriesAndQuery(intent.source, rank = null, partition = null, refreshCategories = true)
            }
            is ExploreIntent.Category -> {
                val curSource = _state.value.source
                val incoming = intent.value
                var nextRank = selectedRank
                var nextPart = selectedPartition
                when {
                    incoming == null -> {
                        nextRank = null
                        nextPart = null
                    }
                    incoming.id == CLEAR_RANK_ID -> {
                        nextRank = null
                    }
                    incoming.id == CLEAR_PARTITION_ID -> {
                        nextPart = null
                    }
                    incoming.kind.endsWith("rank") -> {
                        nextRank = incoming
                        if (isStandaloneGlobalRank(curSource, incoming.id)) {
                            nextPart = null
                        }
                    }
                    else -> {
                        nextPart = incoming
                        if (isStandaloneGlobalRank(curSource, nextRank?.id)) {
                            nextRank = null
                        }
                    }
                }
                if (nextRank == selectedRank && nextPart == selectedPartition && !_state.value.feed.isRefreshing) {
                    return
                }
                reloadCategoriesAndQuery(curSource, rank = nextRank, partition = nextPart, refreshCategories = false)
            }
            is ExploreIntent.Browse -> handleFeedAction(intent.action)
        }
    }

    companion object {
        const val CLEAR_RANK_ID = "__clear_rank__"
        const val CLEAR_PARTITION_ID = "__clear_partition__"
        const val EXPLORE_COMBO_KIND = "explore_combo"
    }

    private fun handleFeedAction(action: FeedAction) {
        when (action) {
            is FeedAction.Columns -> {
                val clamped = action.effective.coerceIn(1, 6)
                if (clamped != effectiveCols) {
                    val prevSize = alignedPageSize()
                    effectiveCols = clamped
                    if (loadedOnce && alignedPageSize() != prevSize) {
                        reloadCategoriesAndQuery(_state.value.source, selectedRank, selectedPartition, refreshCategories = false)
                    }
                }
            }
            FeedAction.Refresh -> {
                if (_state.value.feed.isRefreshing) return
                val myGen = ++refreshGen
                loadJob?.cancel()
                _state.update { cur -> cur.copy(feed = cur.feed.copy(isRefreshing = true)) }
                loadJob = viewModelScope.launch {
                    try {
                        pager.refresh()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        _state.update { cur ->
                            cur.copy(
                                feed = cur.feed.copy(
                                    failures = listOf(Problem(e.message ?: "刷新失败", retryable = true)),
                                ),
                            )
                        }
                    } finally {
                        if (myGen == refreshGen) {
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(isRefreshing = false)) }
                        }
                    }
                }
            }
            is FeedAction.Retry -> {
                val myGen = ++refreshGen
                loadJob?.cancel()
                loadJob = viewModelScope.launch {
                    try {
                        val src = action.source
                        if (src != null && src in pager.state.value.failures) {
                            pager.retry(src)
                        } else {
                            pager.refresh()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    } finally {
                        if (myGen == refreshGen) {
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
                        }
                    }
                }
            }
            is FeedAction.Page -> {
                val curPager = _state.value.feed.pager ?: return
                if (curPager is Pager.Cursor && action.action is PageAction.Jump) {
                    return // Cursor pagination explicitly rejects numeric Jump (§5.1)
                }
                val myGen = ++refreshGen
                loadJob?.cancel()
                _state.update { cur -> cur.copy(feed = cur.feed.copy(isRefreshing = false)) }
                loadJob = viewModelScope.launch {
                    try {
                        pager.page(action.action)
                        _state.update { cur ->
                            cur.copy(feed = cur.feed.copy(scrollTopId = cur.feed.scrollTopId + 1L))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        _state.update { cur ->
                            cur.copy(
                                feed = cur.feed.copy(
                                    failures = listOf(Problem(e.message ?: "翻页失败，请重试", retryable = true)),
                                ),
                            )
                        }
                    } finally {
                        if (myGen == refreshGen) {
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
                        }
                    }
                }
            }
        }
    }

    /**
     * 长时间切后台（>= 5 分钟）返回前台时调用：
     * 仅在当前空闲且已有数据时后台静默刷新，绝不清空当前卡片或触发全屏加载动画。
     */
    fun silentRefreshIfStale() {
        val cur = _state.value
        if (!loadedOnce || cur.feed.loading || cur.feed.isRefreshing || loadJob?.isActive == true) return
        val myGen = ++refreshGen
        loadJob = viewModelScope.launch {
            try {
                pager.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // 静默刷新失败不打扰用户当前正在浏览的内容
            } finally {
                if (myGen == refreshGen) {
                    _state.update { s -> s.copy(feed = s.feed.copy(loading = false, isRefreshing = false)) }
                }
            }
        }
    }
}
