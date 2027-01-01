package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.DetailIntent
import com.manbansanhe.app.contract.DetailState
import com.manbansanhe.app.contract.DownloadEngine
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Progress
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.contract.VersionRow
import com.manbansanhe.app.data.db.AppDatabase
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

fun chapterIdsThroughInOrder(chapters: List<com.manbansanhe.app.contract.Chapter>, targetChapterId: String): List<String> {
    val ordered = chapters.sortedBy { it.ordinal }
    val targetIdx = ordered.indexOfFirst { it.chapterId == targetChapterId }
    return if (targetIdx < 0) emptyList() else ordered.take(targetIdx + 1).map { it.chapterId }
}

/**
 * 解析详情页发起阅读时的目标锚点（纯函数可单测）：
 * - 跨源预览模式沿用来源版本锚点；
 * - 续读当前正在读的同一话（或点击顶部/底部「继续阅读」不指定 chapterId）时，严格保留上次真实页码与滚动偏移，
 *   绝不重置回该话第 1 张图片；
 * - 点击其他新章节或已读完重看时，才从目标章节第 1 页（pageIndex = 0）开始。
 */
internal fun resolveDetailReadAnchor(
    editionId: Long,
    requestedChapterId: String?,
    preview: Boolean,
    ownProgress: Progress?,
    originAnchor: ReadingAnchor?,
): ReadingAnchor? = when {
    preview -> originAnchor?.takeIf { it.editionId != editionId }
    requestedChapterId == null -> null
    ownProgress != null && !ownProgress.finished && ownProgress.anchor.chapterId == requestedChapterId ->
        ownProgress.anchor
    else -> ReadingAnchor(editionId, requestedChapterId, 0, 0.0)
}

class DetailViewModel(
    initialEditionId: Long,
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val downloads: DownloadEngine,
    private val db: AppDatabase,
    private val navigateTo: (Route) -> Unit,
) : ViewModel(), Screen<DetailState, DetailIntent> {

    private var currentEditionId = initialEditionId
    private var editionGen = 0L
    private var originAnchor: ReadingAnchor? = null
    private var loadJob: Job? = null
    private var taskWatchJob: Job? = null
    private var progressWatchJob: Job? = null
    private var marksWatchJob: Job? = null

    private val _state = MutableStateFlow(
        DetailState(
            card = null,
            versions = emptyList(),
            tags = emptyList(),
            chapters = emptyList(),
            marks = emptyMap(),
            task = null,
            loading = true,
            exporting = false,
            error = null,
        ),
    )
    override val state: StateFlow<DetailState> = _state.asStateFlow()

    init {
        loadEdition(initialEditionId, refreshRemote = true)
    }

    private fun loadEdition(editionId: Long, refreshRemote: Boolean) {
        currentEditionId = editionId
        val myGen = ++editionGen
        loadJob?.cancel()
        watchEditionStreams(editionId, myGen)
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            // 1. 第一时间先出本地快照（已缓存封面/标题/目录秒开），随后后台执行远端刷新
            runCatching { refreshSnapshot(editionId, myGen) }
            try {
                val baseCard = library.card(editionId)
                if (refreshRemote) {
                    catalog.detail(baseCard.edition.key)
                } else if (library.chapters(editionId).isEmpty() && library.pages(editionId, null).isEmpty()) {
                    runCatching { catalog.loadManifest(baseCard.edition) }
                }
                if (myGen == editionGen && editionId == currentEditionId && isActive) {
                    refreshSnapshot(editionId, myGen)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (myGen == editionGen && editionId == currentEditionId) {
                    // 若本地已有有效卡片则保留卡片，仅以非阻断 error 提示远端刷新失败
                    val hasLocalCard = _state.value.card?.edition?.id == editionId
                    _state.update {
                        it.copy(
                            loading = false,
                            error = Problem(
                                if (hasLocalCard) {
                                    "远端刷新失败（已保留本地缓存）：${e.message ?: "网络异常"}"
                                } else {
                                    e.message ?: "详情加载失败"
                                },
                                retryable = true,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun watchEditionStreams(editionId: Long, myGen: Long) {
        taskWatchJob?.cancel()
        taskWatchJob = viewModelScope.launch {
            downloads.task(editionId).collect { task ->
                if (myGen != editionGen || editionId != currentEditionId) return@collect
                val offline = db.downloads().offline(editionId) != null
                if (myGen != editionGen || editionId != currentEditionId) return@collect
                _state.update { cur ->
                    cur.copy(
                        task = task,
                        card = cur.card?.takeIf { it.edition.id == editionId }?.copy(offline = offline),
                    )
                }
            }
        }
        progressWatchJob?.cancel()
        progressWatchJob = viewModelScope.launch {
            library.progress(editionId).collect {
                refreshLocalAfterStreamChange(editionId, myGen)
            }
        }
        marksWatchJob?.cancel()
        marksWatchJob = viewModelScope.launch {
            db.library().observeMarks(editionId).collect {
                refreshLocalAfterStreamChange(editionId, myGen)
            }
        }
    }

    private suspend fun refreshLocalAfterStreamChange(editionId: Long, myGen: Long) {
        if (myGen == editionGen && editionId == currentEditionId && _state.value.card?.edition?.id == editionId) {
            try {
                refreshSnapshot(editionId, myGen)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
    }

    private suspend fun refreshSnapshot(editionId: Long, expectedGen: Long) {
        if (expectedGen != editionGen || editionId != currentEditionId) return
        val card = library.card(editionId)
        val versions = library.versions(editionId)
        val ownProgress = db.library().progress(editionId)
        if (expectedGen != editionGen || editionId != currentEditionId) return
        if (ownProgress != null) {
            originAnchor = ReadingAnchor(
                ownProgress.editionId,
                ownProgress.chapterId,
                ownProgress.pageIndex,
                ownProgress.normalizedOffset,
            )
        }
        val anchorForMapping = originAnchor
        val versionRows = versions.map { ver ->
            val actual = db.library().progress(ver.id)?.let {
                com.manbansanhe.app.contract.Progress(
                    ReadingAnchor(it.editionId, it.chapterId, it.pageIndex, it.normalizedOffset),
                    it.mode,
                    it.updatedAt,
                    it.finished,
                )
            }
            val mapped = if (anchorForMapping != null && anchorForMapping.editionId != ver.id) {
                try {
                    library.map(anchorForMapping, ver.id)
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
        val tags = db.catalog().editionTags(editionId).map { t ->
            TagRef(t.source, t.nsKey.ifEmpty { null }, t.rawName, t.displayName)
        }
        val chapters = library.chapters(editionId)
        val marks = db.library().marks(editionId).associate { it.chapterId to it.read }
        val task = db.downloads().forEdition(editionId)?.let {
            com.manbansanhe.app.contract.DownloadTask(it.id, it.editionId, it.generation, it.status, it.done, it.total, it.error)
        }
        if (expectedGen != editionGen || editionId != currentEditionId) return
        _state.update { cur ->
            cur.copy(
                card = card,
                versions = versionRows,
                tags = tags,
                chapters = chapters,
                marks = marks,
                task = task,
                loading = false,
                error = null,
            )
        }
    }

    override fun dispatch(intent: DetailIntent) {
        when (intent) {
            is DetailIntent.Select -> {
                if (intent.editionId == currentEditionId) return
                val curOwn = _state.value.versions.firstOrNull { it.edition.id == currentEditionId }?.actual
                if (curOwn != null) originAnchor = curOwn.anchor
                loadEdition(intent.editionId, refreshRemote = false)
            }
            is DetailIntent.Favorite -> {
                val id = currentEditionId
                val myGen = editionGen
                viewModelScope.launch {
                    library.favorite(id, intent.value)
                    if (myGen == editionGen && id == currentEditionId) {
                        refreshSnapshot(id, myGen)
                    }
                }
            }
            is DetailIntent.Mark -> {
                val id = currentEditionId
                val myGen = editionGen
                viewModelScope.launch {
                    library.mark(id, intent.chapterId, intent.read)
                    if (myGen == editionGen && id == currentEditionId) {
                        refreshSnapshot(id, myGen)
                    }
                }
            }
            is DetailIntent.Read -> {
                val id = currentEditionId
                val curOwn = _state.value.versions.firstOrNull { it.edition.id == id }?.actual
                    ?: _state.value.card?.takeIf { it.edition.id == id }?.progress
                val from = resolveDetailReadAnchor(
                    editionId = id,
                    requestedChapterId = intent.chapterId,
                    preview = intent.preview,
                    ownProgress = curOwn,
                    originAnchor = originAnchor,
                )
                navigateTo(Route.Reader(id, from))
            }
            DetailIntent.Download -> {
                val id = currentEditionId
                val task = _state.value.task
                viewModelScope.launch {
                    when (task?.status) {
                        DownloadStatus.PAUSED, DownloadStatus.FAILED -> downloads.resume(task.id)
                        DownloadStatus.RUNNING, DownloadStatus.QUEUED, DownloadStatus.COMPLETED, DownloadStatus.REMOVING -> Unit
                        null -> downloads.enqueue(id)
                    }
                }
            }
            is DetailIntent.Export -> {
                if (_state.value.exporting) return
                viewModelScope.launch {
                    _state.update { it.copy(exporting = true, error = null) }
                    try {
                        downloads.exportCbz(intent.editionId, intent.target)
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        _state.update { it.copy(error = Problem(e.message ?: "导出 CBZ 失败", retryable = false)) }
                    } finally {
                        _state.update { it.copy(exporting = false) }
                    }
                }
            }
            DetailIntent.Retry -> loadEdition(currentEditionId, refreshRemote = true)
        }
    }
}
