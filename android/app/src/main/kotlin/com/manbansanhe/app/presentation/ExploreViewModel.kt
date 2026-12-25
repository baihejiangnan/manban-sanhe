package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.CategoryRef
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExploreViewModel(
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val db: AppDatabase,
    private val settingsStore: SettingsStore,
) : ViewModel(), Screen<ExploreState, ExploreIntent> {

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
                    Problem(err.message ?: "${src.name} 加载失败", retryable = true, source = src)
                }
                _state.update { cur ->
                    cur.copy(
                        feed = cur.feed.copy(
                            cards = cards,
                            pager = cp.pager,
                            loading = (cp.pending.isNotEmpty() || loadJob?.isActive == true) && cards.isEmpty(),
                            failures = problems,
                        ),
                    )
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
            reloadCategoriesAndQuery(_state.value.source, _state.value.selected)
        }
    }

    private fun alignedPageSize(): Int {
        val cols = effectiveCols.coerceIn(1, 6)
        return maxOf(1, pageLimit / cols) * cols
    }

    private fun activeSourcesFor(source: Source?): Set<Source> =
        source?.let { setOf(it) } ?: includedSources

    private fun reloadCategoriesAndQuery(source: Source?, category: CategoryRef?) {
        val myGen = ++refreshGen
        loadJob?.cancel()
        _state.update { cur ->
            cur.copy(
                source = source,
                selected = category?.takeIf { source == null || it.source == source },
                feed = cur.feed.copy(loading = true, isRefreshing = false, failures = emptyList()),
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val targetSources = activeSourcesFor(source)
                val dynamicCats = targetSources.flatMap { src ->
                    try {
                        catalog.categories(src)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        emptyList()
                    }
                }
                if (myGen != refreshGen || !isActive) return@launch
                val validSelected = category?.takeIf { sel ->
                    dynamicCats.any { it.source == sel.source && it.kind == sel.kind && it.id == sel.id }
                }
                _state.update { it.copy(categories = dynamicCats, selected = validSelected) }
                val filter = SearchFilter(
                    sources = targetSources,
                    categories = validSelected?.let(::setOf).orEmpty(),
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
                reloadCategoriesAndQuery(intent.source, category = null)
            }
            is ExploreIntent.Category -> {
                if (intent.value == _state.value.selected && !_state.value.feed.isRefreshing) return
                reloadCategoriesAndQuery(_state.value.source, category = intent.value)
            }
            is ExploreIntent.Browse -> handleFeedAction(intent.action)
        }
    }

    private fun handleFeedAction(action: FeedAction) {
        when (action) {
            is FeedAction.Columns -> {
                val clamped = action.effective.coerceIn(1, 6)
                if (clamped != effectiveCols) {
                    val prevSize = alignedPageSize()
                    effectiveCols = clamped
                    if (loadedOnce && alignedPageSize() != prevSize) {
                        reloadCategoriesAndQuery(_state.value.source, _state.value.selected)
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
}
