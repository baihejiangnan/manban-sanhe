package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.Feed
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.Pager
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
            settingsStore.settings.collect { settings ->
                val gridPrefs = settings.portable.grids[Grid.SEARCH]
                val prevSize = alignedPageSize()
                pageLimit = gridPrefs?.limit ?: 40
                val configuredCols = gridPrefs?.columns ?: 0
                if (configuredCols in 1..6) {
                    effectiveCols = configuredCols
                }
                if (hasSearched && alignedPageSize() != prevSize) {
                    executeSearch(committedQuery, _state.value.filter, recordRecent = false)
                }
            }
        }
        viewModelScope.launch {
            pager.state.collect { cp ->
                val cards = cp.items.mapNotNull { item ->
                    val ed = db.library().find(item.key.source, item.key.remoteId) ?: return@mapNotNull null
                    runCatching { library.card(ed.id) }.getOrNull()
                }
                val problems = cp.failures.map { (src, err) ->
                    Problem(err.message ?: "${src.name} 检索失败", retryable = true, source = src)
                }
                _state.update { cur ->
                    cur.copy(
                        pending = cp.pending,
                        feed = cur.feed.copy(
                            cards = cards,
                            pager = cp.pager,
                            loading = cp.pending.isNotEmpty() && cards.isEmpty(),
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
                if (recordRecent && committedQuery.isNotEmpty()) {
                    catalog.rememberSubmitted(committedQuery)
                }
                if (myGen != searchGen || !isActive) return@launch
                pager.search(Query(committedQuery, filter), alignedPageSize())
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
                    _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
                }
            }
        }
    }

    override fun dispatch(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.Edit -> {
                _state.update { it.copy(draft = intent.text, direct = catalog.parse(intent.text)) }
            }
            is SearchIntent.Clipboard -> {
                // Clipboard raw text / URLs are NEVER saved to search history (§5.2)
                val parsed = catalog.parse(intent.text)
                _state.update { it.copy(direct = parsed) }
                if (parsed.size == 1) {
                    dispatch(SearchIntent.Direct(parsed.first()))
                }
            }
            is SearchIntent.Submit -> executeSearch(intent.text, _state.value.filter, recordRecent = true)
            is SearchIntent.Apply -> {
                val active = intent.filter.sources.ifEmpty { Source.entries.toSet() }
                val allowedSorts = catalog.sorts(active)
                val normalizedFilter = intent.filter.copy(
                    sources = active,
                    categories = intent.filter.categories.filterTo(mutableSetOf()) { it.source in active },
                    tags = intent.filter.tags.filterTo(mutableSetOf()) { it.source in active },
                    sort = intent.filter.sort?.takeIf { it in allowedSorts },
                )
                executeSearch(_state.value.draft, normalizedFilter, recordRecent = false)
                loadDynamicSuggestions(_state.value.draft, active)
            }
            is SearchIntent.Suggest -> loadDynamicSuggestions(intent.prefix)
            is SearchIntent.Direct -> {
                val myGen = ++directGen
                directJob?.cancel()
                directJob = viewModelScope.launch {
                    try {
                        val edition = catalog.detail(intent.key)
                        if (myGen == directGen && isActive) {
                            navigateTo(Route.Detail(edition.id))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myGen == directGen) {
                            _state.update { cur ->
                                cur.copy(
                                    feed = cur.feed.copy(
                                        failures = listOf(Problem(e.message ?: "未找到对应番号作品", retryable = false, source = intent.key.source)),
                                    ),
                                )
                            }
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
                        pager.refresh()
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
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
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
                        if (src != null && src in pager.state.value.failures) pager.retry(src) else pager.refresh()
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
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
                        }
                    }
                }
            }
            is FeedAction.Page -> {
                val curPager = _state.value.feed.pager ?: return
                if (curPager is Pager.Cursor && action.action is PageAction.Jump) return
                val myGen = ++searchGen
                searchJob?.cancel()
                searchJob = viewModelScope.launch {
                    try {
                        pager.page(action.action)
                        if (myGen == searchGen) {
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(scrollTopId = cur.feed.scrollTopId + 1L)) }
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
                            _state.update { cur -> cur.copy(feed = cur.feed.copy(loading = false, isRefreshing = false)) }
                        }
                    }
                }
            }
        }
    }
}
