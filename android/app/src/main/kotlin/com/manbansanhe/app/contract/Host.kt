package com.manbansanhe.app.contract

import androidx.lifecycle.ViewModelStoreOwner
import coil3.ImageLoader
import kotlinx.coroutines.flow.StateFlow

interface Screen<S, I> {
    val state: StateFlow<S>
    fun dispatch(intent: I)
}

enum class Tab { EXPLORE, BOOKSHELF, MINE }

enum class Shelf { FAVORITES, HISTORY, DOWNLOADED }

sealed interface Route {
    data class Home(val tab: Tab) : Route
    data object Search : Route
    data class Detail(val editionId: Long) : Route
    data class Reader(val editionId: Long, val from: ReadingAnchor?) : Route
    data object Settings : Route
    data object Comments : Route
    data object About : Route
}

data class Navigation(val id: Long, val route: Route)

data class Problem(val message: String, val retryable: Boolean, val source: Source? = null)

data class ShellState(val gate: Gate, val tab: Tab, val reselect: Long,
    val navigation: Navigation?, val settings: Settings?, val error: Problem?)

sealed interface ShellIntent {
    data class Select(val tab: Tab) : ShellIntent
    data class Go(val route: Route) : ShellIntent
    data class Navigated(val id: Long) : ShellIntent
    class Verify(val secret: CharArray) : ShellIntent {
        fun wipe() = secret.fill('\u0000')
    }
    data object Biometric : ShellIntent
    data object Tap : ShellIntent
    data class HoldTitle(val durationMs: Long) : ShellIntent
    data object Recover : ShellIntent
    data object ConfirmRecovery : ShellIntent
    data object ToggleCoverVeil : ShellIntent
}

interface AppHost {
    val shell: Screen<ShellState, ShellIntent>
    fun explore(): Screen<ExploreState, ExploreIntent>
    fun bookshelf(): Screen<BookshelfState, BookshelfIntent>
    fun mine(): Screen<MineState, MineIntent>
    fun search(owner: ViewModelStoreOwner): Screen<SearchState, SearchIntent>
    fun detail(owner: ViewModelStoreOwner, id: Long): Screen<DetailState, DetailIntent>
    fun reader(owner: ViewModelStoreOwner, route: Route.Reader): Screen<ReaderState, ReaderIntent>
    fun images(key: ChannelKey): ImageLoader
    fun bindVolume(dialogOpen: Boolean, turn: ((Turn) -> Unit)?)
}
