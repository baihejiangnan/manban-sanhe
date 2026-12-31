package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.Feed
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.SearchIntent
import com.manbansanhe.app.contract.SearchState
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale

internal fun isHttpUrlQuery(text: String): Boolean {
    val lower = text.trim().lowercase(Locale.ROOT)
    return lower.startsWith("http://") || lower.startsWith("https://")
}

/**
 * 判定提交内容是否为明确无歧义的车牌 / 画廊直达输入（非普通关键词）：
 * 仅当解析结果恰好 1 个且文本符合 URL / 车牌 / 画廊 ID 特征时返回目标 EditionKey。
 */
internal fun resolveDirectSubmitKey(trimmedInput: String, parsed: List<EditionKey>): EditionKey? {
    if (parsed.size != 1) return null
    val t = trimmedInput.trim()
    if (isHttpUrlQuery(t)) return parsed.first()
    val jmPlate = Regex("""(?i)^jm[#:\s-]*\d{4,10}$""").matches(t)
    val picaPlate = Regex("""(?i)^pica[_#:\s-]*[0-9a-fA-F]{24}$""").matches(t)
    val ehDirect = Regex("""(?i)^(?:eh#?)?\d{4,10}/[0-9a-fA-F]{4,16}$""").matches(t)
    val pureDigits = Regex("""^\d{5,9}$""").matches(t)
    val pureHex24 = Regex("""^[0-9a-fA-F]{24}$""").matches(t)
    return if (jmPlate || picaPlate || ehDirect || pureDigits || pureHex24) parsed.first() else null
}

class SearchViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val db: AppDatabase,
    private val settingsStore: SettingsStore,
    private val navigateTo: (Route) -> Unit,
) : ViewModel(), Screen<SearchState, SearchIntent> {

    private val pager = catalog.pager()
    private var effectiveCols = 3
    private var pageLimit = 40
    private var enabledSources: Set<Source> = Source.entries.toSet()
    private var userCustomizedSources = false
    private var committedQuery = ""
    private var hasSearched = false
    private var searchJob: Job? = null
    private var suggestJob: Job? = null
    private var directJob: Job? = null
    private var searchGen = 0L
    private var suggestGen = 0L
    private var directGen = 0L

    private val _state = MutableStateFlow(
        SearchState(
            feed = Feed(emptyList(), null, loading = false, isRefreshing = false, failures = emptyList(), scrollTopId = 0L),
            draft = "",
            filter = SearchFilter(Source.entries.toSet(), emptySet(), emptySet(), null),
            tags = emptyList(),
            categories = emptyList(),
            sorts = catalog.sorts(Source.entries.toSet()),
            recent = emptyList(),
            direct = emptyList(),
            pending = emptySet(),
        ),
    )
    override val state: StateFlow<SearchState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            catalog.recent.collect { rec -> _state.update { it.copy(recent = rec) } }
        }
        viewModelScope.launch {
            // 规则变更时即时过滤当前已展示的搜索卡片，并对缺少标签缓存的 JM 卡片后台补查后二次剔除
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
            settingsStore.settings.collect { settings ->
                val gridPrefs = settings.portable.grids[Grid.SEARCH]
                val prevSize = alignedPageSize()
                pageLimit = gridPrefs?.limit ?: 40
                val configuredCols = gridPrefs?.columns ?: 0
                if (configuredCols in 1..6) {
                    effectiveCols = configuredCols
                }

                val nextEnabled = settings.sources.filterValues { it.included }.keys.ifEmpty { Source.entries.toSet() }
                val prevEnabled = enabledSources
                enabledSources = nextEnabled
                if (nextEnabled != prevEnabled || (!userCustomizedSources && _state.value.filter.sources != nextEnabled)) {
                    val targetSources = if (!userCustomizedSources) {
                        nextEnabled
                    } else {
                        resolveSearchActiveSources(_state.value.filter.sources, nextEnabled)
                    }
                    val curFilter = _state.value.filter
                    if (curFilter.sources != targetSources) {
                        val allowedSorts = catalog.sorts(targetSources)
                        val cleaned = curFilter.copy(
                            sources = targetSources,
                            categories = curFilter.categories.filterTo(mutableSetOf()) { it.source in targetSources },
                            tags = curFilter.tags.filterTo(mutableSetOf()) { it.source in targetSources },
                            sort = curFilter.sort?.takeIf { it in allowedSorts },
                        )
                        _state.update { it.copy(filter = cleaned, sorts = allowedSorts) }
                        if (hasSearched) {
                            executeSearch(committedQuery, cleaned, recordRecent = false)
                        }
                        loadDynamicSuggestions(_state.value.draft, targetSources)
                    }
                } else if (hasSearched && alignedPageSize() != prevSize) {
                    executeSearch(committedQuery, _state.value.filter, recordRecent = false)
                }
            }
        }
        viewModelScope.launch {
            // 使用 collectLatest 彻底杜绝慢速查库期间旧响应反向覆盖新搜索结果或把 loading 重置回 true
            pager.state.collectLatest { cp ->
                val observedGen = searchGen
                val cards = cp.items.mapNotNull { item ->
                    val ed = db.library().find(item.key.source, item.key.remoteId) ?: return@mapNotNull null
                    runCatching { library.card(ed.id) }.getOrNull()
                }
                if (observedGen != searchGen) return@collectLatest
                val problems = cp.failures.map { (src, err) ->
                    Problem(err.message ?: "${src.name} 检索失败", retryable = true, source = src)
                }
                val stillActive = searchJob?.isActive == true
                _state.update { cur ->
                    cur.copy(
                        pending = if (stillActive) cp.pending else emptySet(),
                        feed = cur.feed.copy(
                            cards = cards,
                            pager = cp.pager,
                            loading = stillActive && cp.pending.isNotEmpty() && cards.isEmpty(),
                            isRefreshing = if (stillActive) cur.feed.isRefreshing else false,
                            failures = problems,
                        ),
                    )
                }
            }
        }
        loadDynamicSuggestions("")
    }

    private fun alignedPageSize(): Int {
        val cols = effectiveCols.coerceIn(1, 6)
        return maxOf(1, pageLimit / cols) * cols
    }

    private fun loadDynamicSuggestions(prefix: String, targetSources: Set<Source>? = null) {
        val myGen = ++suggestGen
        suggestJob?.cancel()
        val activeSources = (targetSources ?: _state.value.filter.sources).ifEmpty { Source.entries.toSet() }
        suggestJob = viewModelScope.launch {
            val cats = activeSources.flatMap { src ->
                try {
                    catalog.categories(src)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            val tags = activeSources.flatMap { src ->
                try {
                    catalog.tags(src, prefix.trim())
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            if (myGen != suggestGen || !isActive) return@launch
            val sorts = catalog.sorts(activeSources)
            _state.update { it.copy(categories = cats, tags = tags, sorts = sorts) }
        }
    }

    private fun executeSearch(text: String, filter: SearchFilter, recordRecent: Boolean) {
        committedQuery = text.trim()
        hasSearched = true
        val myGen = ++searchGen
        searchJob?.cancel()
        _state.update { cur ->
            cur.copy(
                draft = text,
                filter = filter,
                direct = catalog.parse(committedQuery),
                feed = cur.feed.copy(loading = true, isRefreshing = false, failures = emptyList()),
            )
        }
        searchJob = viewModelScope.launch {
            try {
                if (recordRecent && committedQuery.isNotEmpty() && !isHttpUrlQuery(committedQuery)) {
                    catalog.rememberSubmitted(committedQuery)
                }
                if (myGen != searchGen || !isActive) return@launch
                withTimeout(SEARCH_OP_TIMEOUT_MS) {
                    pager.search(Query(committedQuery, filter), alignedPageSize())
                }
            } catch (e: TimeoutCancellationException) {
                if (myGen == searchGen) {
                    _state.update { cur ->
                        cur.copy(
                            pending = emptySet(),
                            feed = cur.feed.copy(
                                loading = false,
                                isRefreshing = false,
                                failures = listOf(Problem("搜索超时，请检查代理或稍后重试", retryable = true)),
                            ),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (myGen == searchGen) {
                    _state.update { cur ->
                        cur.copy(
                            pending = emptySet(),
                            feed = cur.feed.copy(
                                loading = false,
                                isRefreshing = false,
                                failures = listOf(Problem(e.message ?: "搜索失败", retryable = true)),
                            ),
                        )
                    }
                }
            } finally {
                if (myGen == searchGen) {
                    _state.update { cur ->
                        cur.copy(
                            pending = emptySet(),
                            feed = cur.feed.copy(loading = false, isRefreshing = false),
                        )
                    }
                }
            }
        }
    }

    override fun dispatch(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.Edit -> {
                val cur = _state.value
                val shouldResetToIdle = intent.text.isBlank() &&
                    hasSearched &&
                    cur.filter.categories.isEmpty() &&
                    cur.filter.tags.isEmpty()
                if (shouldResetToIdle) {
                    searchJob?.cancel()
                    ++searchGen
                    hasSearched = false
                    committedQuery = ""
                    _state.update {
                        it.copy(
                            draft = intent.text,
                            direct = emptyList(),
                            pending = emptySet(),
                            feed = it.feed.copy(
                                cards = emptyList(),
                                pager = null,
                                loading = false,
                                isRefreshing = false,
                                failures = emptyList(),
                            ),
                        )
                    }
                } else {
                    _state.update { it.copy(draft = intent.text, direct = catalog.parse(intent.text)) }
                }
            }
            is SearchIntent.Clipboard -> {
                // Clipboard raw text / URLs are NEVER saved to search history (§5.2)
                val parsed = catalog.parse(intent.text)
                _state.update { it.copy(direct = parsed) }
                if (parsed.size == 1) {
                    dispatch(SearchIntent.Direct(parsed.first()))
                }
            }
            is SearchIntent.Submit -> {
                val trimmed = intent.text.trim()
                val directKey = resolveDirectSubmitKey(trimmed, catalog.parse(trimmed))
                if (directKey != null) {
                    _state.update { it.copy(draft = intent.text, direct = listOf(directKey)) }
                    dispatch(SearchIntent.Direct(directKey))
                } else {
                    // URL 提交绝不写入搜索历史（§5.2）
                    executeSearch(intent.text, _state.value.filter, recordRecent = !isHttpUrlQuery(trimmed))
                }
            }
            is SearchIntent.Apply -> {
                val active = resolveSearchActiveSources(intent.filter.sources, enabledSources)
                userCustomizedSources = active != enabledSources
                val allowedSorts = catalog.sorts(active)
                val normalizedFilter = intent.filter.copy(
                    sources = active,
                    categories = intent.filter.categories.filterTo(mutableSetOf()) { it.source in active },
                    tags = intent.filter.tags.filterTo(mutableSetOf()) { it.source in active },
                    sort = intent.filter.sort?.takeIf { it in allowedSorts },
                )
                if (shouldExecuteSearchOnFilterApply(_state.value.draft, normalizedFilter, hasSearched)) {
                    executeSearch(_state.value.draft, normalizedFilter, recordRecent = false)
                } else {
                    _state.update { it.copy(filter = normalizedFilter, sorts = allowedSorts) }
                }
                loadDynamicSuggestions(_state.value.draft, active)
            }
            is SearchIntent.Suggest -> loadDynamicSuggestions(intent.prefix)
            is SearchIntent.Direct -> {
                val myGen = ++directGen
                directJob?.cancel()
                _state.update { cur ->
                    cur.copy(feed = cur.feed.copy(loading = true, failures = emptyList()))
                }
                directJob = viewModelScope.launch {
                    try {
                        val edition = withTimeout(20_000L) { catalog.detail(intent.key) }
                        if (myGen == directGen && isActive) {
                            val matchedTags = withContext(Dispatchers.IO) {
                                val rules = catalog.observe().first()
                                catalog.matchedExcludeLabels(edition.id, rules)
                            }
                            if (matchedTags.isNotEmpty()) {
                                GlobalFeedbackBus.confirm(
                                    title = "包含已排除标签",
                                    message = "搜索的番号「${edition.title}」带有已排除的标签（${matchedTags.joinToString("、")}），是否继续前往？",
                                    confirmLabel = "继续前往",
                                    cancelLabel = "取消",
                                    dangerous = true,
                                    onConfirm = { navigateTo(Route.Detail(edition.id)) },
                                )
                            } else {
                                navigateTo(Route.Detail(edition.id))
                            }
                        }
                    } catch (e: TimeoutCancellationException) {
                        if (myGen == directGen) {
                            _state.update { cur ->
                                cur.copy(
                                    feed = cur.feed.copy(
                                        failures = listOf(
                                            Problem(
                                                "直达加载超时（20 秒），请检查代理或稍后重试",
                                                retryable = true,
                                                source = intent.key.source,
                                            ),
                                        ),
                                    ),
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myGen == directGen) {
                            _state.update { cur ->
                                cur.copy(
                                    feed = cur.feed.copy(
                                        failures = listOf(
                                            Problem(
                                                e.message ?: "未找到该车牌/链接对应的作品，请确认号码或画廊链接有效",
                                                retryable = false,
                                                source = intent.key.source,
                                            ),
                                        ),
                                    ),
                                )
                            }
                        }
                    } finally {
                        if (myGen == directGen) {
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false)) }
                        }
                    }
                }
            }
            SearchIntent.ClearRecent -> {
                viewModelScope.launch { catalog.clearRecent() }
            }
            is SearchIntent.Browse -> handleFeedAction(intent.action)
        }
    }

    private fun handleFeedAction(action: FeedAction) {
        when (action) {
            is FeedAction.Columns -> {
                val clamped = action.effective.coerceIn(1, 6)
                if (clamped != effectiveCols) {
                    val prevSize = alignedPageSize()
                    effectiveCols = clamped
                    if (hasSearched && alignedPageSize() != prevSize) {
                        executeSearch(committedQuery, _state.value.filter, recordRecent = false)
                    }
                }
            }
            FeedAction.Refresh -> {
                if (_state.value.feed.isRefreshing || !hasSearched) return
                val myGen = ++searchGen
                searchJob?.cancel()
                _state.update { cur -> cur.copy(feed = cur.feed.copy(isRefreshing = true)) }
                searchJob = viewModelScope.launch {
                    try {
                        withTimeout(SEARCH_OP_TIMEOUT_MS) { pager.refresh() }
                    } catch (e: TimeoutCancellationException) {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(
                                    pending = emptySet(),
                                    feed = cur.feed.copy(failures = listOf(Problem("刷新超时，请稍后重试", retryable = true))),
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(feed = cur.feed.copy(failures = listOf(Problem(e.message ?: "刷新失败", retryable = true))))
                            }
                        }
                    } finally {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(
                                    pending = emptySet(),
                                    feed = cur.feed.copy(loading = false, isRefreshing = false),
                                )
                            }
                        }
                    }
                }
            }
            is FeedAction.Retry -> {
                if (!hasSearched) return
                val myGen = ++searchGen
                searchJob?.cancel()
                _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = true, isRefreshing = false)) }
                searchJob = viewModelScope.launch {
                    try {
                        val src = action.source
                        withTimeout(SEARCH_OP_TIMEOUT_MS) {
                            if (src != null && src in pager.state.value.failures) pager.retry(src) else pager.refresh()
                        }
                    } catch (e: TimeoutCancellationException) {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(
                                    pending = emptySet(),
                                    feed = cur.feed.copy(failures = listOf(Problem("重试超时，请检查代理或稍后重试", retryable = true))),
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(feed = cur.feed.copy(failures = listOf(Problem(e.message ?: "重试失败", retryable = true))))
                            }
                        }
                    } finally {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(
                                    pending = emptySet(),
                                    feed = cur.feed.copy(loading = false, isRefreshing = false),
                                )
                            }
                        }
                    }
                }
            }
            is FeedAction.Page -> {
                val curPager = _state.value.feed.pager ?: return
                if (curPager is Pager.Cursor && action.action is PageAction.Jump) return
                val myGen = ++searchGen
                searchJob?.cancel()
                _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = true, isRefreshing = false)) }
                searchJob = viewModelScope.launch {
                    try {
                        withTimeout(SEARCH_OP_TIMEOUT_MS) { pager.page(action.action) }
                        if (myGen == searchGen) {
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(scrollTopId = cur.feed.scrollTopId + 1L)) }
                        }
                    } catch (e: TimeoutCancellationException) {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(
                                    pending = emptySet(),
                                    feed = cur.feed.copy(failures = listOf(Problem("翻页超时，请重试", retryable = true))),
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(feed = cur.feed.copy(failures = listOf(Problem(e.message ?: "翻页失败", retryable = true))))
                            }
                        }
                    } finally {
                        if (myGen == searchGen) {
                            _state.update { cur ->
                                cur.copy(
                                    pending = emptySet(),
                                    feed = cur.feed.copy(loading = false, isRefreshing = false),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val SEARCH_OP_TIMEOUT_MS = 26_000L
    }
}

/**
 * 将请求搜索的来源集合约束到当前已启用（included）的源集合内：
 * - 若请求集合为空，直接回退为已启用集合；
 * - 若请求集合与已启用集合有交集，保留交集（防止未启用源被误触发）；
 * - 若交集为空（例如用户显式点选单个已停用源或极端配置），回退为已启用集合（至少保底全源）。
 */
internal fun resolveSearchActiveSources(
    requested: Set<Source>,
    enabled: Set<Source>,
): Set<Source> {
    val safeEnabled = enabled.ifEmpty { Source.entries.toSet() }
    if (requested.isEmpty()) return safeEnabled
    val intersected = requested.intersect(safeEnabled)
    return intersected.ifEmpty { safeEnabled }
}

/**
 * 判断 `SearchIntent.Apply` 是否应立即触发网络搜索：
 * - 已有关键词、已选分类/标签，或当前页面已处于搜索结果态时，切源/改筛选应立即重搜；
 * - 若输入框为空、未选任何分类/标签且当前处于空词发现页（热门标签/分类），仅切换来源并刷新标签推荐，不发空词全量搜索。
 */
internal fun shouldExecuteSearchOnFilterApply(
    draft: String,
    filter: SearchFilter,
    hasActiveResult: Boolean,
): Boolean {
    return draft.isNotBlank() ||
        filter.categories.isNotEmpty() ||
        filter.tags.isNotEmpty() ||
        hasActiveResult
}
