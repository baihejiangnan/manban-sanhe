package com.manbansanhe.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.manbansanhe.app.contract.AppHost
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.ShellIntent
import com.manbansanhe.app.contract.Tab
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.ui.designsystem.components.BottomNavDock
import com.manbansanhe.app.ui.designsystem.theme.ManbanTheme
import com.manbansanhe.app.ui.screen.bookshelf.BookshelfScreen
import com.manbansanhe.app.ui.screen.detail.DetailScreen
import com.manbansanhe.app.ui.screen.explore.ExploreScreen
import com.manbansanhe.app.ui.screen.lock.LockGateScreen
import com.manbansanhe.app.ui.screen.mine.AboutScreen
import com.manbansanhe.app.ui.screen.mine.CommentsScreen
import com.manbansanhe.app.ui.screen.mine.MineHomeScreen
import com.manbansanhe.app.ui.screen.mine.SettingsScreen
import com.manbansanhe.app.ui.screen.reader.ReaderScreen
import com.manbansanhe.app.ui.screen.search.SearchScreen

/**
 * Single frontend entry point called by MainActivity.
 * Strictly enforces fail-closed gate: business NavHost & screens are ONLY mounted when Gate == Gate.Open.
 */
@Composable
fun AppRoot(host: AppHost) {
    val shellState by host.shell.state.collectAsStateWithLifecycle()
    val settings = shellState.settings

    ManbanTheme(
        theme = settings?.portable?.theme ?: Theme.LIGHT,
        palette = settings?.portable?.palette ?: Palette.INK,
        lightFrost = settings?.lightFrost ?: false,
    ) {
        if (shellState.gate != Gate.Open) {
            LockGateScreen(
                gate = shellState.gate,
                disguise = settings?.disguise ?: Disguise.DEFAULT,
                onIntent = host.shell::dispatch,
            )
            return@ManbanTheme
        }

        UnlockedAppNavHost(
            host = host,
            activeTab = shellState.tab,
            reselect = shellState.reselect,
            navigation = shellState.navigation,
            settings = settings,
        )
    }
}

private object NavDestinations {
    const val HOME = "home"
    const val SEARCH = "search"
    const val DETAIL = "detail/{editionId}"
    const val READER = "reader/{editionId}?fromEdition={fromEdition}&fromChapter={fromChapter}&fromPage={fromPage}"
    const val SETTINGS = "settings"
    const val COMMENTS = "comments"
    const val ABOUT = "about"

    fun detail(editionId: Long) = "detail/$editionId"
    fun reader(editionId: Long, from: ReadingAnchor?): String {
        val base = "reader/$editionId"
        if (from == null) return base
        val ch = Uri.encode(from.chapterId.orEmpty())
        return "$base?fromEdition=${from.editionId}&fromChapter=$ch&fromPage=${from.pageIndex}"
    }
}

@Composable
private fun UnlockedAppNavHost(
    host: AppHost,
    activeTab: Tab,
    reselect: Long,
    navigation: com.manbansanhe.app.contract.Navigation?,
    settings: com.manbansanhe.app.contract.Settings?,
) {
    val navController = rememberNavController()
    val stateHolder = rememberSaveableStateHolder()

    // Activity-scoped 3 top-level screens & independent scroll states
    val exploreScreen = remember(host) { host.explore() }
    val bookshelfScreen = remember(host) { host.bookshelf() }
    val mineScreen = remember(host) { host.mine() }

    val exploreGridState = rememberLazyGridState()
    val bookshelfGridState = rememberLazyGridState()
    val mineGridState = rememberLazyGridState()

    val exploreScrolled by remember(exploreGridState) {
        derivedStateOf {
            exploreGridState.firstVisibleItemIndex > 0 || exploreGridState.firstVisibleItemScrollOffset > 40
        }
    }

    // Consume shell FIFO navigation events ONLY while unlocked
    LaunchedEffect(navigation?.id) {
        val nav = navigation ?: return@LaunchedEffect
        when (val r = nav.route) {
            is Route.Home -> {
                host.shell.dispatch(ShellIntent.Select(r.tab))
                navController.popBackStack(NavDestinations.HOME, inclusive = false)
            }
            Route.Search -> navController.navigate(NavDestinations.SEARCH) { launchSingleTop = true }
            is Route.Detail -> navController.navigate(NavDestinations.detail(r.editionId))
            is Route.Reader -> navController.navigate(NavDestinations.reader(r.editionId, r.from))
            Route.Settings -> navController.navigate(NavDestinations.SETTINGS) { launchSingleTop = true }
            Route.Comments -> navController.navigate(NavDestinations.COMMENTS) { launchSingleTop = true }
            Route.About -> navController.navigate(NavDestinations.ABOUT) { launchSingleTop = true }
        }
        host.shell.dispatch(ShellIntent.Navigated(nav.id))
    }

    fun selectTabFromSubPage(tab: Tab) {
        host.shell.dispatch(ShellIntent.Select(tab))
        navController.popBackStack(NavDestinations.HOME, inclusive = false)
    }

    NavHost(
        navController = navController,
        startDestination = NavDestinations.HOME,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(NavDestinations.HOME) {
            val exploreState by exploreScreen.state.collectAsStateWithLifecycle()
            val bookshelfState by bookshelfScreen.state.collectAsStateWithLifecycle()
            val mineState by mineScreen.state.collectAsStateWithLifecycle()

            Box(modifier = Modifier.fillMaxSize()) {
                stateHolder.SaveableStateProvider(key = activeTab) {
                    when (activeTab) {
                        Tab.EXPLORE -> ExploreScreen(
                            state = exploreState,
                            settings = settings,
                            gridState = exploreGridState,
                            reselectToken = reselect,
                            onIntent = exploreScreen::dispatch,
                            onToggleCoverVeil = { host.shell.dispatch(ShellIntent.ToggleCoverVeil) },
                            onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                            onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                            imageLoaderFor = host::images,
                        )
                        Tab.BOOKSHELF -> BookshelfScreen(
                            state = bookshelfState,
                            settings = settings,
                            gridState = bookshelfGridState,
                            reselectToken = reselect,
                            onIntent = bookshelfScreen::dispatch,
                            onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                            onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                            imageLoaderFor = host::images,
                        )
                        Tab.MINE -> MineHomeScreen(
                            state = mineState,
                            gridState = mineGridState,
                            reselectToken = reselect,
                            onIntent = mineScreen::dispatch,
                            onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                            onOpenSettings = { host.shell.dispatch(ShellIntent.Go(Route.Settings)) },
                            onOpenComments = { host.shell.dispatch(ShellIntent.Go(Route.Comments)) },
                            onOpenAbout = { host.shell.dispatch(ShellIntent.Go(Route.About)) },
                        )
                    }
                }

                // Permanent Floating Bottom Navigation Dock (never collapses on scroll)
                BottomNavDock(
                    activeTab = activeTab,
                    exploreScrolled = exploreScrolled,
                    onSelect = { host.shell.dispatch(ShellIntent.Select(it)) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        composable(NavDestinations.SEARCH) { entry ->
            val screen = remember(entry, host) { host.search(entry) }
            val state by screen.state.collectAsStateWithLifecycle()
            SearchScreen(
                state = state,
                settings = settings,
                onIntent = screen::dispatch,
                onBack = { navController.popBackStack() },
                onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                imageLoaderFor = host::images,
            )
        }

        composable(
            route = NavDestinations.DETAIL,
            arguments = listOf(navArgument("editionId") { type = NavType.LongType }),
        ) { entry ->
            val editionId = entry.arguments?.getLong("editionId") ?: return@composable
            val screen = remember(entry, host, editionId) { host.detail(entry, editionId) }
            val state by screen.state.collectAsStateWithLifecycle()
            DetailScreen(
                state = state,
                settings = settings,
                onIntent = screen::dispatch,
                onBack = { navController.popBackStack() },
                onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                imageLoaderFor = host::images,
            )
        }

        composable(
            route = NavDestinations.READER,
            arguments = listOf(
                navArgument("editionId") { type = NavType.LongType },
                navArgument("fromEdition") { type = NavType.LongType; defaultValue = -1L },
                navArgument("fromChapter") { type = NavType.StringType; defaultValue = "" },
                navArgument("fromPage") { type = NavType.IntType; defaultValue = -1 },
            ),
        ) { entry ->
            val args = entry.arguments ?: return@composable
            val editionId = args.getLong("editionId")
            val fromEdition = args.getLong("fromEdition")
            val fromChapter = Uri.decode(args.getString("fromChapter").orEmpty()).ifEmpty { null }
            val fromPage = args.getInt("fromPage")
            val fromAnchor = if (fromEdition > 0L && fromPage >= 0) {
                ReadingAnchor(fromEdition, fromChapter, fromPage, 0.0)
            } else {
                null
            }
            val route = remember(editionId, fromAnchor) { Route.Reader(editionId, fromAnchor) }
            val screen = remember(entry, host, route) { host.reader(entry, route) }
            val state by screen.state.collectAsStateWithLifecycle()
            ReaderScreen(
                state = state,
                onIntent = screen::dispatch,
                onBindVolume = host::bindVolume,
                onBack = { navController.popBackStack() },
                imageLoaderFor = host::images,
            )
        }

        composable(NavDestinations.SETTINGS) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            Box(modifier = Modifier.fillMaxSize()) {
                SettingsScreen(
                    state = mineState,
                    onIntent = mineScreen::dispatch,
                    onBack = { navController.popBackStack() },
                )
                BottomNavDock(
                    activeTab = Tab.MINE,
                    exploreScrolled = false,
                    onSelect = ::selectTabFromSubPage,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        composable(NavDestinations.COMMENTS) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            Box(modifier = Modifier.fillMaxSize()) {
                CommentsScreen(
                    state = mineState,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                )
                BottomNavDock(
                    activeTab = Tab.MINE,
                    exploreScrolled = false,
                    onSelect = ::selectTabFromSubPage,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        composable(NavDestinations.ABOUT) {
            Box(modifier = Modifier.fillMaxSize()) {
                AboutScreen(onBack = { navController.popBackStack() })
                BottomNavDock(
                    activeTab = Tab.MINE,
                    exploreScrolled = false,
                    onSelect = ::selectTabFromSubPage,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
