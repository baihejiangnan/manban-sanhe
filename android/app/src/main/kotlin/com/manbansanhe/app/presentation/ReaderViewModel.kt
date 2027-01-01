package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.PageRef
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Progress
import com.manbansanhe.app.contract.ReaderEngine
import com.manbansanhe.app.contract.ReaderIntent
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.ReaderPrefs
import com.manbansanhe.app.contract.ReaderState
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Region
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceMappingResult
import com.manbansanhe.app.contract.TileSpec
import com.manbansanhe.app.contract.Turn
import com.manbansanhe.app.contract.VersionRow
import com.manbansanhe.app.contract.Viewport
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.network.SourceNetworks
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import com.manbansanhe.app.domain.reading.ReadingSession
import com.manbansanhe.app.engine.reader.DefaultReaderEngine
import com.manbansanhe.app.engine.reader.splitLongPageIntoTileSpecs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun shouldAutoMarkChapterRead(chapterId: String?, pageIndex: Int, pageCount: Int): Boolean =
    chapterId != null && pageCount > 0 && pageIndex >= (pageCount - 2).coerceAtLeast(0)

class ReaderViewModel(
    private val route: Route.Reader,
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val db: AppDatabase,
    private val networks: SourceNetworks,
    private val settingsStore: SettingsStore,
    engineOverride: ReaderEngine? = null,
) : ViewModel(), Screen<ReaderState, ReaderIntent> {

    private data class OpenRequest(
        val editionId: Long,
        val previewFrom: ReadingAnchor?,
        val explicitAnchor: ReadingAnchor?,
    )

    private val session = ReadingSession(library)
    private var sessionToken: Long = 0L
    private var openGen: Long = 0L
    private var tileGeneration: Long = 1L
    private var activeRealm: Realm = Realm.STANDARD
    private var lastOpenRequest: OpenRequest? = null
    private var loadJob: Job? = null
    private var lastCommitJob: Job? = null
    private var ehAppendJob: Job? = null
    private var ehHasMorePages: Boolean = false
    private var currentSource: Source? = null
    private var currentEditionId: Long = route.editionId

    private val engine: ReaderEngine = engineOverride ?: DefaultReaderEngine(
        resolvePages = { anchor -> catalog.ensureChapterPages(anchor.editionId, anchor.chapterId) },
        resolveFile = { page ->
            val ch = _state.value.channel ?: ChannelKey(Source.JM, Realm.STANDARD)
            networks.file(ch, page)
        },
    )

    private val _state = MutableStateFlow(
        ReaderState(
            anchor = null,
            channel = null,
            chapters = emptyList(),
            pages = emptyList(),
            tiles = emptyList(),
            versions = emptyList(),
            mapping = null,
            prefs = ReaderPrefs(ReadingMode.WEBTOON, ReaderLoadStyle.LEVEL_BARS, 0f, false, false, false),
            loading = true,
            loadId = 1L,
            error = null,
        ),
    )
    override val state: StateFlow<ReaderState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                activeRealm = settings.realm
                _state.update { cur ->
                    val nextChannel = cur.channel?.let { ch ->
                        if (ch.source == Source.EH) ChannelKey(Source.EH, settings.realm) else ch
                    }
                    cur.copy(prefs = settings.reader, channel = nextChannel)
                }
            }
        }
        viewModelScope.launch {
            engine.tiles.collect { tiles ->
                _state.update { it.copy(tiles = tiles) }
            }
        }
        openInitial()
    }

    private fun openInitial() {
        val from = route.from
        if (from != null && from.editionId != route.editionId) {
            openEdition(route.editionId, previewFrom = from, explicitAnchor = null)
        } else {
            openEdition(route.editionId, previewFrom = null, explicitAnchor = from)
        }
    }

    private fun openEdition(editionId: Long, previewFrom: ReadingAnchor?, explicitAnchor: ReadingAnchor?) {
        lastOpenRequest = OpenRequest(editionId, previewFrom, explicitAnchor)
        val myGen = ++openGen
        loadJob?.cancel()
        ehAppendJob?.cancel()
        ehAppendJob = null
        ehHasMorePages = false
        engine.cancel()
        tileGeneration++
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, loadId = it.loadId + 1L, error = null) }
            try {
                // Ensure persisted E-H realm is loaded before opening any channel (fixes cold-start Ex isolation)
                val latestSettings = settingsStore.settings.first()
                activeRealm = latestSettings.realm
                val card = library.card(editionId)
                val edition = card.edition
                val src = edition.key.source
                currentSource = src
                currentEditionId = editionId
                ehHasMorePages = src == Source.EH
                // 第一时间设置目标通道，防止首开/切源时 engine.resolve 误用 JM 兜底通道拉 E 站图
                val resolvedChannel = ChannelKey(src, if (src == Source.EH) latestSettings.realm else Realm.STANDARD)
                _state.update { it.copy(channel = resolvedChannel) }

                if (library.chapters(editionId).isEmpty() && library.pages(editionId, null).isEmpty()) {
                    catalog.loadManifest(edition)
                }
                if (myGen != openGen || !isActive) return@launch
                val chapters = library.chapters(editionId)
                val ownProgress = db.library().progress(editionId)?.let {
                    Progress(
                        ReadingAnchor(it.editionId, it.chapterId, it.pageIndex, it.normalizedOffset),
                        it.mode,
                        it.updatedAt,
                        it.finished,
                    )
                }

                var mappingResult: SourceMappingResult? = null
                val targetAnchor: ReadingAnchor = when {
                    previewFrom != null -> {
                        val mapRes = runCatching { library.map(previewFrom, editionId) }
                            .onFailure { if (it is CancellationException) throw it }
                            .getOrNull()
                        mappingResult = mapRes
                        mapRes?.candidate ?: defaultStartAnchor(editionId, chapters)
                    }
                    explicitAnchor != null -> explicitAnchor
                    ownProgress != null && !ownProgress.finished -> ownProgress.anchor
                    else -> defaultStartAnchor(editionId, chapters)
                }

                val pages = engine.resolve(targetAnchor)
                if (myGen != openGen || !isActive) return@launch
                val safeAnchor = if (pages.isNotEmpty()) {
                    targetAnchor.copy(pageIndex = targetAnchor.pageIndex.coerceIn(0, pages.lastIndex))
                } else {
                    targetAnchor
                }

                // Open ReadingSession (previewFrom != null prevents ANY write until user actually moves!)
                sessionToken = session.open(safeAnchor, previewFrom = previewFrom)

                val versions = buildVersionRows(editionId, safeAnchor)
                if (myGen != openGen || !isActive) return@launch
                _state.update { cur ->
                    cur.copy(
                        anchor = safeAnchor,
                        channel = resolvedChannel,
                        chapters = chapters,
                        pages = pages,
                        tiles = emptyList(),
                        versions = versions,
                        mapping = mappingResult,
                        loading = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (myGen == openGen) {
                    _state.update {
                        it.copy(loading = false, error = Problem(e.message ?: "阅读器载入失败", retryable = true))
                    }
                }
            }
        }
    }

    private fun defaultStartAnchor(editionId: Long, chapters: List<com.manbansanhe.app.contract.Chapter>): ReadingAnchor =
        ReadingAnchor(editionId, chapters.firstOrNull()?.chapterId, 0, 0.0)

    private suspend fun buildVersionRows(currentId: Long, anchor: ReadingAnchor): List<VersionRow> {
        val versions = library.versions(currentId)
        return versions.map { ver ->
            val actual = db.library().progress(ver.id)?.let {
                Progress(
                    ReadingAnchor(it.editionId, it.chapterId, it.pageIndex, it.normalizedOffset),
                    it.mode,
                    it.updatedAt,
                    it.finished,
                )
            }
            val mapped = if (ver.id != currentId) {
                try {
                    library.map(anchor, ver.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
            } else {
                null
            }
            VersionRow(ver, actual, mapped)
        }
    }

    override fun dispatch(intent: ReaderIntent) {
        when (intent) {
            is ReaderIntent.Visible -> scheduleTilesForRegions(intent.regions)
            is ReaderIntent.Settled -> {
                if (!intent.userMoved) return
                commitUserMove(intent.at)
            }
            is ReaderIntent.Step -> {
                val cur = _state.value
                val pages = cur.pages
                val anchor = cur.anchor ?: return
                if (pages.isEmpty()) return
                val nextIndex = when (intent.turn) {
                    Turn.NEXT -> (anchor.pageIndex + 1).coerceAtMost(pages.lastIndex)
                    Turn.PREVIOUS -> (anchor.pageIndex - 1).coerceAtLeast(0)
                }
                if (nextIndex == anchor.pageIndex) {
                    if (intent.turn == Turn.NEXT && currentSource == Source.EH && ehHasMorePages) {
                        maybeLoadMoreEhPages(anchor.editionId, pages, pages.lastIndex)
                    }
                    return
                }
                val page = pages[nextIndex]
                commitUserMove(ReadingAnchor(page.editionId, page.chapterId, page.pageIndex, 0.0))
            }
            is ReaderIntent.Jump -> {
                val cur = _state.value
                val curAnchor = cur.anchor
                if (curAnchor != null && intent.at.editionId != curAnchor.editionId) return
                if (curAnchor != null && intent.at.chapterId != curAnchor.chapterId) {
                    val curChapterIdx = cur.chapters.indexOfFirst { it.chapterId == curAnchor.chapterId }
                    val targetChapterIdx = cur.chapters.indexOfFirst { it.chapterId == intent.at.chapterId }
                    val previousChapterToMark = curAnchor.chapterId?.takeIf {
                        curChapterIdx >= 0 && targetChapterIdx > curChapterIdx
                    }
                    // Jump to another chapter: load chapter pages then commit
                    lastOpenRequest = OpenRequest(intent.at.editionId, previewFrom = null, explicitAnchor = intent.at)
                    val myGen = ++openGen
                    val capturedToken = sessionToken
                    loadJob?.cancel()
                    engine.cancel()
                    tileGeneration++
                    loadJob = viewModelScope.launch {
                        _state.update { it.copy(loading = true, loadId = it.loadId + 1L, error = null) }
                        try {
                            if (previousChapterToMark != null) {
                                try {
                                    library.mark(curAnchor.editionId, previousChapterToMark, true)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                    // A missing/stale chapter mark must never block chapter switching.
                                }
                            }
                            val pages = engine.resolve(intent.at)
                            if (myGen != openGen || !isActive) return@launch
                            val safe = if (pages.isNotEmpty()) {
                                intent.at.copy(pageIndex = intent.at.pageIndex.coerceIn(0, pages.lastIndex))
                            } else {
                                intent.at
                            }
                            val committed = commitAnchorInternal(safe, pages, capturedToken)
                            if (myGen != openGen || !isActive) return@launch
                            _state.update { s ->
                                s.copy(
                                    anchor = safe,
                                    pages = pages,
                                    tiles = emptyList(),
                                    mapping = if (committed) null else s.mapping,
                                    loading = false,
                                    error = null,
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            if (myGen == openGen) {
                                _state.update { s ->
                                    s.copy(
                                        loading = false,
                                        error = Problem(e.message ?: "章节切换失败", retryable = true),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    engine.cancel()
                    tileGeneration++
                    commitUserMove(intent.at)
                }
            }
            is ReaderIntent.Switch -> {
                val curAnchor = _state.value.anchor
                if (intent.preview && curAnchor != null) {
                    openEdition(intent.editionId, previewFrom = curAnchor, explicitAnchor = null)
                } else {
                    openEdition(intent.editionId, previewFrom = null, explicitAnchor = null)
                }
            }
            is ReaderIntent.Preferences -> {
                val next = intent.value
                _state.update { it.copy(prefs = next) }
                viewModelScope.launch {
                    try {
                        settingsStore.update { cur ->
                            cur.copy(
                                portable = cur.portable.copy(style = next.style),
                                reader = next,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    }
                }
            }
            ReaderIntent.Retry -> {
                val req = lastOpenRequest
                if (req != null) {
                    openEdition(req.editionId, req.previewFrom, req.explicitAnchor)
                } else {
                    openInitial()
                }
            }
            ReaderIntent.Exit -> {
                openGen++
                loadJob?.cancel()
                ehAppendJob?.cancel()
                ehAppendJob = null
                ehHasMorePages = false
                currentSource = null
                engine.cancel()
                val pendingCommit = lastCommitJob
                viewModelScope.launch {
                    withContext(NonCancellable) {
                        runCatching { pendingCommit?.join() }
                        session.close()
                    }
                }
            }
        }
    }

    private fun commitUserMove(target: ReadingAnchor) {
        val cur = _state.value
        val curAnchor = cur.anchor ?: return
        val pages = cur.pages
        if (target.editionId != curAnchor.editionId) return
        val targetIdx = pages.indexOfFirst {
            it.editionId == target.editionId && it.chapterId == target.chapterId && it.pageIndex == target.pageIndex
        }
        if (targetIdx < 0) return
        val capturedToken = sessionToken
        val capturedGen = openGen
        _state.update { it.copy(anchor = target) }
        maybeLoadMoreEhPages(target.editionId, pages, targetIdx)
        val prevCommit = lastCommitJob
        lastCommitJob = viewModelScope.launch {
            withContext(NonCancellable) {
                // 按顺序串行落盘，并确保退出阅读器时最后一次 Settled 不会被 openGen++ 或 session.close() 提前丢弃
                runCatching { prevCommit?.join() }
                val committed = commitAnchorInternal(target, pages, capturedToken)
                if (committed && capturedGen == openGen) {
                    _state.update { it.copy(mapping = null) }
                }
            }
        }
    }

    private fun maybeLoadMoreEhPages(editionId: Long, currentPages: List<PageRef>, currentMaxIdx: Int) {
        if (currentSource != Source.EH || !ehHasMorePages) return
        if (ehAppendJob?.isActive == true) return
        if (currentPages.size - 1 - currentMaxIdx > 12) return
        val capturedGen = openGen
        ehAppendJob = viewModelScope.launch {
            try {
                val res = catalog.loadMoreEhPages(editionId)
                if (capturedGen != openGen || !isActive) return@launch
                ehHasMorePages = res.hasMore
                // 仅无缝追加 pages：绝不改 anchor、不置 loading=true、不递增 loadId
                _state.update { cur -> cur.copy(pages = res.pages) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // 临时网络失败保留 ehHasMorePages，后续接近末尾时可重试
            }
        }
    }

    private suspend fun commitAnchorInternal(target: ReadingAnchor, pages: List<PageRef>, token: Long): Boolean {
        val mode = _state.value.prefs.mode
        val normalized = if (mode == ReadingMode.WEBTOON) target else target.copy(normalizedOffset = 0.0)
        val isEhPendingMore = currentSource == Source.EH && ehHasMorePages
        val finished = !isEhPendingMore && pages.isNotEmpty() && normalized.pageIndex == pages.lastIndex &&
            (_state.value.chapters.isEmpty() || _state.value.chapters.lastOrNull()?.chapterId == normalized.chapterId)
        val progress = Progress(
            anchor = normalized,
            mode = mode,
            updatedAt = System.currentTimeMillis(),
            finished = finished,
        )
        return try {
            val committed = session.settled(token, progress, userMoved = true)
            if (committed && shouldAutoMarkChapterRead(normalized.chapterId, normalized.pageIndex, pages.size)) {
                try {
                    library.mark(normalized.editionId, normalized.chapterId!!, true)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Auto-mark is best-effort; committed reading progress remains authoritative.
                }
            }
            committed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    private fun scheduleTilesForRegions(regions: List<Region>) {
        val cur = _state.value
        val pages = cur.pages
        if (pages.isEmpty()) {
            engine.viewport(Viewport(emptyList(), emptyList(), tileGeneration))
            return
        }
        val pageSet = pages.toHashSet()
        val validRegions = regions.filter { it.page in pageSet }
        if (regions.isNotEmpty() && validRegions.isEmpty()) return // Ignore stale Visible callbacks from prior edition/chapter

        val visibleSpecs = mutableListOf<TileSpec>()
        val aheadSpecs = mutableListOf<TileSpec>()

        for (region in validRegions) {
            val w = region.page.width ?: region.bounds.width()
            val h = region.page.height ?: region.bounds.height()
            // Only tile tall/large pages (height > 2048px per §3.4.2)
            if (h > 2048 || w > 2048) {
                visibleSpecs.addAll(splitLongPageIntoTileSpecs(region.page, w, h))
            }
        }
        val maxIdx = validRegions.maxOfOrNull { it.page.pageIndex } ?: -1
        val aheadTileCount = com.manbansanhe.app.data.prefs.ReaderEnhanceStore.prefs.value.preloadAheadPages.coerceIn(0, 5)
        for (offset in 1..aheadTileCount) {
            pages.getOrNull(maxIdx + offset)?.let { next ->
                val w = next.width ?: 0
                val h = next.height ?: 0
                if (h > 2048 || w > 2048) {
                    aheadSpecs.addAll(splitLongPageIntoTileSpecs(next, w, h))
                }
            }
        }
        // Always notify engine (even with empty lists) so prior tile decodes cancel when scrolling onto normal pages
        engine.viewport(Viewport(visibleSpecs, aheadSpecs, tileGeneration))
        maybeLoadMoreEhPages(cur.anchor?.editionId ?: currentEditionId, pages, maxIdx)
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
        ehAppendJob?.cancel()
        engine.close()
    }
}
