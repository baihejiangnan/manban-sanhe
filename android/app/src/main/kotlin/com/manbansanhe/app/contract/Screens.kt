package com.manbansanhe.app.contract

import android.graphics.Rect
import android.net.Uri

data class Card(val work: Work, val edition: Edition, val progress: Progress?,
                val favorite: Boolean, val offline: Boolean,
                val totalPages: Int? = null, val chapterCount: Int = 1,
                val currentChapterIndex: Int? = null, val currentChapterPages: Int? = null)

sealed interface Pager {
    data class Indexed(val page: Int, val total: Int) : Pager
    data class Cursor(val canPrev: Boolean, val canNext: Boolean) : Pager
}

sealed interface PageAction {
    data object Prev : PageAction
    data object Next : PageAction
    data class Jump(val page: Int) : PageAction
}

data class Feed(val cards: List<Card>, val pager: Pager?, val loading: Boolean,
    val isRefreshing: Boolean, val failures: List<Problem>, val scrollTopId: Long)

sealed interface FeedAction {
    data class Page(val action: PageAction) : FeedAction
    data class Columns(val effective: Int) : FeedAction
    data class Retry(val source: Source?) : FeedAction
    data object Refresh : FeedAction
}

data class ExploreState(val feed: Feed, val source: Source?, val categories: List<CategoryRef>,
                        val selected: CategoryRef?)

sealed interface ExploreIntent {
    data class Browse(val action: FeedAction) : ExploreIntent
    data class Switch(val source: Source?) : ExploreIntent
    data class Category(val value: CategoryRef?) : ExploreIntent
}

data class SearchState(val feed: Feed, val draft: String, val filter: SearchFilter,
    val tags: List<TagRef>, val categories: List<CategoryRef>, val sorts: List<String>,
    val recent: List<String>, val direct: List<EditionKey>, val pending: Set<Source>)

sealed interface SearchIntent {
    data class Edit(val text: String) : SearchIntent
    data class Submit(val text: String) : SearchIntent
    data class Clipboard(val text: String) : SearchIntent
    data class Apply(val filter: SearchFilter) : SearchIntent
    data class Suggest(val prefix: String) : SearchIntent
    data class Direct(val key: EditionKey) : SearchIntent
    data class Browse(val action: FeedAction) : SearchIntent
    data object ClearRecent : SearchIntent
}

data class VersionRow(val edition: Edition, val actual: Progress?, val mapped: SourceMappingResult?)

data class DetailState(val card: Card?, val versions: List<VersionRow>, val tags: List<TagRef>,
    val chapters: List<Chapter>, val marks: Map<String, Boolean>, val task: DownloadTask?,
    val loading: Boolean, val exporting: Boolean, val error: Problem?)

sealed interface DetailIntent {
    data class Select(val editionId: Long) : DetailIntent
    data class Favorite(val value: Boolean) : DetailIntent
    data class Mark(val chapterId: String, val read: Boolean) : DetailIntent
    data class Read(val chapterId: String?, val preview: Boolean) : DetailIntent
    data object Download : DetailIntent
    data class Export(val editionId: Long, val target: Uri) : DetailIntent
    data object Retry : DetailIntent
}

data class Region(val page: PageRef, val bounds: Rect, val scale: Float)

data class ReaderState(val anchor: ReadingAnchor?, val channel: ChannelKey?, val chapters: List<Chapter>,
    val pages: List<PageRef>, val tiles: List<Tile>, val versions: List<VersionRow>,
    val mapping: SourceMappingResult?, val prefs: ReaderPrefs, val loading: Boolean,
    val loadId: Long, val error: Problem?)

sealed interface ReaderIntent {
    data class Visible(val regions: List<Region>) : ReaderIntent
    data class Settled(val at: ReadingAnchor, val userMoved: Boolean) : ReaderIntent
    data class Step(val turn: Turn) : ReaderIntent
    data class Jump(val at: ReadingAnchor) : ReaderIntent
    data class Switch(val editionId: Long, val preview: Boolean) : ReaderIntent
    data class Preferences(val value: ReaderPrefs) : ReaderIntent
    data object Retry : ReaderIntent
    data object Exit : ReaderIntent
}

data class ClearPlan(val token: String, val shelf: Shelf, val source: Source?,
                     val editionIds: Set<Long>)

data class BookshelfState(val feed: Feed, val shelf: Shelf, val source: Source?,
    val grouped: Boolean, val selected: Set<Long>, val confirm: ClearPlan?,
    val queue: List<DownloadTask>, val managing: Boolean)

sealed interface BookshelfIntent {
    data class Scope(val shelf: Shelf, val source: Source?) : BookshelfIntent
    data class Browse(val action: FeedAction) : BookshelfIntent
    data class Group(val enabled: Boolean) : BookshelfIntent
    data class Select(val ids: Set<Long>) : BookshelfIntent
    data class RequestClear(val selectionOnly: Boolean) : BookshelfIntent
    data class Confirm(val token: String) : BookshelfIntent
    data object CancelClear : BookshelfIntent
    data class Manage(val open: Boolean) : BookshelfIntent
    data class Pause(val taskId: String) : BookshelfIntent
    data class Resume(val taskId: String) : BookshelfIntent
    data object PauseAll : BookshelfIntent
    data object ResumeAll : BookshelfIntent
    data object ClearCompleted : BookshelfIntent
}

data class Comment(val id: Long, val editionId: Long, val body: String, val createdAt: Long)

data class SourceAccount(
    val source: Source,
    val loggedIn: Boolean,
    val username: String,
    val routeLabel: String,
)

data class MineState(val settings: Settings?, val lock: LockInfo?, val comments: List<Comment>,
    val preview: ImportPreview?, val cacheBytes: Long?, val busy: Boolean,
    val message: String?, val error: Problem?,
    val accounts: Map<Source, SourceAccount> = emptyMap())

sealed interface MineIntent {
    data class Appearance(val theme: Theme, val palette: Palette, val icons: Icons,
                          val splash: Boolean, val lightFrost: Boolean) : MineIntent
    data class QuickTheme(val theme: Theme) : MineIntent
    data class QuickIconStyle(val icons: Icons) : MineIntent
    data class ToggleAccount(val source: Source, val loggedIn: Boolean, val routeLabel: String? = null) : MineIntent
    data class Layout(val grid: Grid, val prefs: GridPrefs) : MineIntent
    data class Reading(val prefs: ReaderPrefs) : MineIntent
    data class Clipboard(val enabled: Boolean) : MineIntent
    data class Network(val source: Source, val prefs: SourcePrefs) : MineIntent
    data class EhRealm(val value: Realm) : MineIntent
    data class Protect(val value: Privacy) : MineIntent
    class ConfigureLock(val change: LockChange) : MineIntent
    data class Icon(val value: Disguise) : MineIntent
    data class Export(val target: Uri) : MineIntent
    data class Preview(val input: Uri) : MineIntent
    data class Merge(val token: String, val prefs: Boolean) : MineIntent
    data object Discard : MineIntent
    data object ClearCache : MineIntent
    data object DismissMessage : MineIntent
}
