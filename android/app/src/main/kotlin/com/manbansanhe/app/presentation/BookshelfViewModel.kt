package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.BookshelfIntent
import com.manbansanhe.app.contract.BookshelfState
import com.manbansanhe.app.contract.Feed
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.BookshelfLayoutGrouping
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.prefs.UpdateTrackerStore
import com.manbansanhe.app.data.repository.ShelfRepository
import com.manbansanhe.app.engine.download.DefaultDownloadEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BookshelfViewModel(
    private val shelfRepo: ShelfRepository,
    private val downloads: DefaultDownloadEngine,
    private val settingsStore: SettingsStore,
) : ViewModel(), Screen<BookshelfState, BookshelfIntent> {

    private var effectiveCols = 3
    private var currentPage = 1
    private var limits: Map<Grid, Int> = emptyMap()
    private var configuredColsByGrid: Map<Grid, Int> = emptyMap()
    private var loadedOnce = false
    private var activeSelectionForPlan: Set<Long>? = null
    private var activePlanToken: String? = null
    private var loadJob: Job? = null
    private var planJob: Job? = null
    private var refreshGen = 0L
    private var planGen = 0L

    private val _state = MutableStateFlow(
        BookshelfState(
            feed = Feed(emptyList(), null, loading = true, isRefreshing = false, failures = emptyList(), scrollTopId = 0L),
            shelf = Shelf.FAVORITES,
            source = null,
            grouped = false,
            selected = emptySet(),
            confirm = null,
            queue = emptyList(),
            managing = false,
        ),
    )
    override val state: StateFlow<BookshelfState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            downloads.queue.collect { q ->
                _state.update { it.copy(queue = q) }
                if (_state.value.shelf == Shelf.DOWNLOADED) {
                    reload(page = currentPage, isRefresh = false, bumpScroll = false)
                }
            }
        }
        viewModelScope.launch {
            settingsStore.settings.collect { settings -> applySettings(settings) }
        }
        viewModelScope.launch {
            BookshelfSortStore.spec.drop(1).collect {
                currentPage = 1
                reload(page = 1, isRefresh = false, bumpScroll = true)
            }
        }
        viewModelScope.launch {
            BookshelfSortStore.searchQuery.drop(1).collect {
                currentPage = 1
                reload(page = 1, isRefresh = false, bumpScroll = true)
            }
        }
        viewModelScope.launch {
            BookshelfSortStore.layoutGrouping.drop(1).collect { mode ->
                _state.update { it.copy(grouped = mode == BookshelfLayoutGrouping.BY_SOURCE) }
                currentPage = 1
                reload(page = 1, isRefresh = false, bumpScroll = true)
            }
        }
        viewModelScope.launch {
            BookshelfCollectionStore.activeCollectionId.drop(1).collect {
                if (_state.value.shelf == Shelf.FAVORITES) {
                    currentPage = 1
                    reload(page = 1, isRefresh = false, bumpScroll = true)
                }
            }
        }
        viewModelScope.launch {
            BookshelfCollectionStore.snapshot.drop(1).collect {
                if (_state.value.shelf == Shelf.FAVORITES && BookshelfCollectionStore.activeCollectionId.value != null) {
                    reload(page = currentPage, isRefresh = false, bumpScroll = false)
                }
            }
        }
        viewModelScope.launch {
            UpdateTrackerStore.onlyUpdatedFilter.drop(1).collect {
                if (_state.value.shelf == Shelf.FAVORITES) {
                    currentPage = 1
                    reload(page = 1, isRefresh = false, bumpScroll = true)
                }
            }
        }
        viewModelScope.launch {
            UpdateTrackerStore.records.drop(1).collect {
                if (_state.value.shelf == Shelf.FAVORITES && UpdateTrackerStore.onlyUpdatedFilter.value) {
                    reload(page = currentPage, isRefresh = false, bumpScroll = false)
                }
            }
        }
    }

    private fun gridFor(shelf: Shelf): Grid = when (shelf) {
        Shelf.FAVORITES -> Grid.FAVORITES
        Shelf.HISTORY -> Grid.HISTORY
        Shelf.DOWNLOADED -> Grid.DOWNLOADED
    }

    private fun applySettings(settings: Settings) {
        val curShelf = _state.value.shelf
        val prevSize = alignedPageSize(curShelf)
        val prevGrouped = _state.value.grouped
        limits = settings.portable.grids.mapValues { it.value.limit }
        configuredColsByGrid = settings.portable.grids.mapValues { it.value.columns }
        val configuredCols = configuredColsByGrid[gridFor(curShelf)] ?: 0
        if (configuredCols in 1..6) {
            effectiveCols = configuredCols
        }
        val grouped = if (BookshelfSortStore.layoutGrouping.value == BookshelfLayoutGrouping.SAME_WORK) {
            prevGrouped
        } else {
            settings.grouped
        }
        if (grouped != prevGrouped) {
            _state.update { it.copy(grouped = grouped) }
        }
        val nextSize = alignedPageSize(curShelf)
        if (!loadedOnce || nextSize != prevSize || grouped != prevGrouped) {
            loadedOnce = true
            reload(page = currentPage, isRefresh = false, bumpScroll = false)
        }
    }

    private fun invalidatePlan() {
        planGen++
        planJob?.cancel()
        planJob = null
        activeSelectionForPlan = null
        activePlanToken = null
        shelfRepo.cancel()
    }

    private fun limitFor(shelf: Shelf): Int = when (shelf) {
        Shelf.FAVORITES -> limits[Grid.FAVORITES] ?: 24
        Shelf.HISTORY -> limits[Grid.HISTORY] ?: 24
        Shelf.DOWNLOADED -> limits[Grid.DOWNLOADED] ?: 24
    }

    private fun alignedPageSize(shelf: Shelf): Int {
        val cols = effectiveCols.coerceIn(1, 6)
        return maxOf(1, limitFor(shelf) / cols) * cols
    }

    private fun reload(page: Int, isRefresh: Boolean, bumpScroll: Boolean) {
        val myGen = ++refreshGen
        loadJob?.cancel()
        val cur = _state.value
        if (isRefresh) {
            _state.update { it.copy(feed = it.feed.copy(isRefreshing = true)) }
        }
        loadJob = viewModelScope.launch {
            try {
                val activeCol = if (cur.shelf == Shelf.FAVORITES) BookshelfCollectionStore.activeCollectionId.value else null
                val collectionIds = activeCol?.let { BookshelfCollectionStore.editionIdsIn(it) }
                val updatedIds = if (cur.shelf == Shelf.FAVORITES && UpdateTrackerStore.onlyUpdatedFilter.value) {
                    UpdateTrackerStore.updatedEditionIds()
                } else {
                    null
                }
                val res = shelfRepo.page(
                    shelf = cur.shelf,
                    source = cur.source,
                    request = PageRequest.Indexed(page.coerceAtLeast(1), alignedPageSize(cur.shelf)),
                    grouped = cur.grouped,
                    sort = BookshelfSortStore.spec.value,
                    query = BookshelfSortStore.searchQuery.value,
                    layoutGrouping = BookshelfSortStore.layoutGrouping.value,
                    collectionFilterIds = collectionIds,
                    updatedFilterIds = updatedIds,
                )
                currentPage = res.page
                val pager = if (res.totalPages > 0) Pager.Indexed(res.page, res.totalPages) else null
                _state.update { s ->
                    s.copy(
                        feed = s.feed.copy(
                            cards = res.items,
                            pager = pager,
                            loading = false,
                            isRefreshing = false,
                            failures = emptyList(),
                            scrollTopId = if (bumpScroll) s.feed.scrollTopId + 1L else s.feed.scrollTopId,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { s ->
                    s.copy(
                        feed = s.feed.copy(
                            loading = false,
                            isRefreshing = false,
                            failures = listOf(Problem(e.message ?: "书架加载失败", retryable = true)),
                        ),
                    )
                }
            } finally {
                if (myGen == refreshGen) {
                    _state.update { s -> s.copy(feed = s.feed.copy(loading = false, isRefreshing = false)) }
                }
            }
        }
    }

    override fun dispatch(intent: BookshelfIntent) {
        when (intent) {
            is BookshelfIntent.Scope -> {
                invalidatePlan()
                currentPage = 1
                val configuredCols = configuredColsByGrid[gridFor(intent.shelf)] ?: 0
                if (configuredCols in 1..6) effectiveCols = configuredCols
                _state.update {
                    it.copy(
                        shelf = intent.shelf,
                        source = intent.source,
                        selected = emptySet(),
                        confirm = null,
                        managing = false,
                    )
                }
                reload(page = 1, isRefresh = false, bumpScroll = true)
            }
            is BookshelfIntent.Group -> {
                BookshelfSortStore.setGroupingForSync(
                    if (intent.enabled) BookshelfLayoutGrouping.BY_SOURCE else BookshelfLayoutGrouping.FLAT,
                )
                currentPage = 1
                _state.update { it.copy(grouped = intent.enabled) }
                viewModelScope.launch {
                    try {
                        settingsStore.update { it.copy(grouped = intent.enabled) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    }
                }
                reload(page = 1, isRefresh = false, bumpScroll = true)
            }
            is BookshelfIntent.Manage -> {
                if (!intent.open) invalidatePlan()
                _state.update {
                    it.copy(
                        managing = intent.open,
                        selected = if (intent.open) it.selected else emptySet(),
                        confirm = null,
                    )
                }
            }
            is BookshelfIntent.Select -> {
                if (_state.value.confirm != null || planJob?.isActive == true) {
                    invalidatePlan()
                }
                _state.update { it.copy(selected = intent.ids, confirm = null) }
            }
            is BookshelfIntent.RequestClear -> {
                val cur = _state.value
                val sel: Set<Long>? = if (intent.selectionOnly) cur.selected.toSet() else null
                if (intent.selectionOnly && sel.isNullOrEmpty()) return
                invalidatePlan()
                val myPlanGen = planGen
                val expectedShelf = cur.shelf
                val expectedSource = cur.source
                val expectedSelected = cur.selected
                planJob = viewModelScope.launch {
                    try {
                        val plan = shelfRepo.plan(expectedShelf, expectedSource, sel)
                        val latest = _state.value
                        val stillMatches = myPlanGen == planGen &&
                            isActive &&
                            latest.shelf == expectedShelf &&
                            latest.source == expectedSource &&
                            (!intent.selectionOnly || latest.selected == expectedSelected)
                        if (stillMatches) {
                            activeSelectionForPlan = sel
                            activePlanToken = plan.token
                            _state.update { it.copy(confirm = plan) }
                        } else {
                            shelfRepo.cancel()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myPlanGen == planGen) {
                            _state.update { s ->
                                s.copy(feed = s.feed.copy(failures = listOf(Problem(e.message ?: "当前无可清理条目", retryable = false))))
                            }
                        }
                    }
                }
            }
            is BookshelfIntent.Confirm -> {
                val cur = _state.value
                val expectedToken = activePlanToken
                if (expectedToken == null || expectedToken != intent.token) return
                val sel = activeSelectionForPlan
                val myPlanGen = planGen
                viewModelScope.launch {
                    try {
                        val removingKeys = shelfRepo.confirm(intent.token, cur.shelf, cur.source, sel)
                        if (removingKeys.isNotEmpty()) {
                            downloads.cleanupRemoved(removingKeys)
                        }
                        if (myPlanGen == planGen) {
                            activeSelectionForPlan = null
                            activePlanToken = null
                            _state.update { it.copy(confirm = null, selected = emptySet(), managing = false) }
                        }
                        reload(page = 1, isRefresh = false, bumpScroll = false)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (myPlanGen == planGen) {
                            activeSelectionForPlan = null
                            activePlanToken = null
                            _state.update { s ->
                                s.copy(
                                    confirm = null,
                                    feed = s.feed.copy(failures = listOf(Problem(e.message ?: "书架已变化，请重新确认", retryable = false))),
                                )
                            }
                        }
                    }
                }
            }
            BookshelfIntent.CancelClear -> {
                invalidatePlan()
                _state.update { it.copy(confirm = null) }
            }
            is BookshelfIntent.Pause -> viewModelScope.launch { downloads.pause(intent.taskId) }
            is BookshelfIntent.Resume -> viewModelScope.launch { downloads.resume(intent.taskId) }
            BookshelfIntent.PauseAll -> viewModelScope.launch { downloads.pauseAll() }
            BookshelfIntent.ResumeAll -> viewModelScope.launch { downloads.resumeAll() }
            BookshelfIntent.ClearCompleted -> viewModelScope.launch { downloads.clearCompleted() }
            is BookshelfIntent.Browse -> handleFeedAction(intent.action)
        }
    }

    private fun handleFeedAction(action: FeedAction) {
        when (action) {
            is FeedAction.Columns -> {
                val next = action.effective.coerceIn(1, 6)
                if (next != effectiveCols) {
                    effectiveCols = next
                    reload(page = currentPage, isRefresh = false, bumpScroll = false)
                }
            }
            FeedAction.Refresh -> {
                if (!_state.value.feed.isRefreshing) reload(page = currentPage, isRefresh = true, bumpScroll = false)
            }
            is FeedAction.Retry -> reload(page = currentPage, isRefresh = false, bumpScroll = false)
            is FeedAction.Page -> {
                val p = _state.value.feed.pager as? Pager.Indexed ?: return
                val next = when (val a = action.action) {
                    PageAction.Prev -> (p.page - 1).coerceAtLeast(1)
                    PageAction.Next -> (p.page + 1).coerceAtMost(p.total)
                    is PageAction.Jump -> a.page.coerceIn(1, p.total)
                }
                if (next != p.page) reload(page = next, isRefresh = false, bumpScroll = true)
            }
        }
    }
}
