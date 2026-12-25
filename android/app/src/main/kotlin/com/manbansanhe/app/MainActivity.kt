package com.manbansanhe.app

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import java.io.File
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import com.manbansanhe.app.contract.AppHost
import com.manbansanhe.app.contract.BookshelfIntent
import com.manbansanhe.app.contract.BookshelfState
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.DetailIntent
import com.manbansanhe.app.contract.DetailState
import com.manbansanhe.app.contract.ExploreIntent
import com.manbansanhe.app.contract.ExploreState
import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.contract.Privacy
import com.manbansanhe.app.contract.ReaderIntent
import com.manbansanhe.app.contract.ReaderState
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.SearchIntent
import com.manbansanhe.app.contract.SearchState
import com.manbansanhe.app.contract.ShellIntent
import com.manbansanhe.app.contract.ShellState
import com.manbansanhe.app.contract.Turn
import com.manbansanhe.app.contract.VolumeState
import com.manbansanhe.app.di.AppGraph
import com.manbansanhe.app.presentation.BookshelfViewModel
import com.manbansanhe.app.presentation.DetailViewModel
import com.manbansanhe.app.presentation.ExploreViewModel
import com.manbansanhe.app.presentation.MineViewModel
import com.manbansanhe.app.presentation.ReaderViewModel
import com.manbansanhe.app.presentation.SearchViewModel
import com.manbansanhe.app.presentation.ShellViewModel
import com.manbansanhe.app.security.lock.parseDeepLink
import com.manbansanhe.app.ui.AppRoot
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.launch

/**
 * Single Activity host (ARCHITECTURE_CONTRACT §3.5 & §5.1):
 * - Extends FragmentActivity for BiometricPrompt & device credential recovery;
 * - Applies fail-closed ScreenSecurityPolicy BEFORE first Compose frame;
 * - Routes strict manban://detail deep links exclusively through AppLockManager FIFO;
 * - Forwards hardware volume keys to VolumeInterceptor only when unlocked + foreground reader;
 * - Only calls the single frontend entry point: AppRoot(host).
 */
class MainActivity : FragmentActivity() {

    private val graph: AppGraph get() = (application as ManbanApp).graph
    private var foregroundActive = false
    private var currentPrivacy: Privacy? = null
    private var currentGate: Gate = Gate.Checking
    private var volumeEnabledPref = false
    private var readerDialogOpen = false
    private var activeVolumeTurn: ((Turn) -> Unit)? = null
    private var leftToBackground = false

    private lateinit var shellVm: ShellViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Protect window immediately before mounting any UI frame (fail-closed)
        graph.screenSecurity.apply(this, Gate.Checking, foreground = false, prefs = null)
        graph.lockAuth.bind(this)

        // Enqueue strict deep link BEFORE lock evaluation (never directly navigate!),
        // consuming it once so Activity rotation/recreation never replays the same link.
        if (savedInstanceState == null) {
            intent?.let { incoming ->
                parseDeepLink(incoming, deepLinkSeq.getAndIncrement())?.let { link ->
                    graph.lockManager.enqueue(link)
                    setIntent(Intent(incoming).setData(null))
                }
            }
        }

        // First: evaluate independent lock vault BEFORE touching business DB/DataStore!
        lifecycleScope.launch {
            graph.lockManager.foreground()
        }

        shellVm = getOrCreateVm(this, "shell") {
            ShellViewModel(
                lockManager = graph.lockManager,
                settingsStoreProvider = { graph.settingsStore },
                catalogProvider = { graph.catalog },
                onRequestBiometric = { graph.lockManager.authenticate(this@MainActivity) },
                onRequestConfirmRecovery = { graph.lockManager.confirmRecovery(this@MainActivity) },
            )
        }

        lifecycleScope.launch {
            graph.lockManager.gate.collect { gate ->
                currentGate = gate
                syncWindowAndVolume()
                if (gate == Gate.Open) {
                    bindBusinessObservers()
                    graph.warmUpAfterLockCheck()
                }
            }
        }

        val host = createAppHost()
        setContent {
            AppRoot(host = host)
        }
    }

    private var observersBound = false
    private fun bindBusinessObservers() {
        if (observersBound) return
        observersBound = true
        lifecycleScope.launch {
            graph.settingsStore.settings.collect { settings ->
                currentPrivacy = settings.privacy
                volumeEnabledPref = settings.reader.volumeKeys
                graph.updateRealmCache(settings.realm)
                syncWindowAndVolume()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val parsed = parseDeepLink(intent, deepLinkSeq.getAndIncrement())
        if (parsed != null) {
            setIntent(Intent(intent).setData(null))
            graph.screenSecurity.apply(this, Gate.Checking, foreground = false, prefs = currentPrivacy)
            graph.lockManager.enqueue(parsed)
            currentGate = graph.lockManager.gate.value
            syncWindowAndVolume()
            if (currentGate == Gate.Open) {
                shellVm.pumpDeepLinks()
            }
        } else {
            setIntent(intent)
            syncWindowAndVolume()
        }
    }

    override fun onResume() {
        super.onResume()
        foregroundActive = true
        graph.lockAuth.bind(this)
        if (leftToBackground) {
            leftToBackground = false
            lifecycleScope.launch {
                graph.lockManager.foreground()
            }
        }
        syncWindowAndVolume()
    }

    override fun onPause() {
        foregroundActive = false
        syncWindowAndVolume()
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            leftToBackground = true
            graph.lockManager.background()
        }
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            graph.volumeInterceptor.update(
                VolumeState(
                    resumed = false,
                    unlocked = currentGate == Gate.Open,
                    readerVisible = activeVolumeTurn != null,
                    dialogOpen = readerDialogOpen,
                    enabled = volumeEnabledPref,
                ),
            )
        } else {
            syncWindowAndVolume()
        }
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val turnCallback = activeVolumeTurn
        if (turnCallback != null && graph.volumeInterceptor.dispatch(event, turnCallback)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun syncWindowAndVolume() {
        graph.screenSecurity.apply(this, currentGate, foregroundActive, currentPrivacy)
        graph.volumeInterceptor.update(
            VolumeState(
                resumed = foregroundActive,
                unlocked = currentGate == Gate.Open,
                readerVisible = activeVolumeTurn != null,
                dialogOpen = readerDialogOpen,
                enabled = volumeEnabledPref,
            ),
        )
    }

    private fun createAppHost(): AppHost = object : AppHost {
        override val shell: Screen<ShellState, ShellIntent> get() = shellVm

        override fun explore(): Screen<ExploreState, ExploreIntent> =
            getOrCreateVm(this@MainActivity, "explore") {
                ExploreViewModel(graph.catalog, graph.library, graph.db, graph.settingsStore)
            }

        override fun bookshelf(): Screen<BookshelfState, BookshelfIntent> =
            getOrCreateVm(this@MainActivity, "bookshelf") {
                BookshelfViewModel(graph.shelf, graph.downloads, graph.settingsStore)
            }

        override fun mine(): Screen<MineState, MineIntent> =
            getOrCreateVm(this@MainActivity, "mine") {
                MineViewModel(
                    imageCacheDir = File(applicationContext.cacheDir, "images"),
                    settingsStore = graph.settingsStore,
                    lockManager = graph.lockManager,
                    disguiseManager = graph.disguise,
                    networkRegistry = graph.networks,
                    backupService = graph.backup,
                    shelfRepo = graph.shelf,
                )
            }

        override fun search(owner: ViewModelStoreOwner): Screen<SearchState, SearchIntent> =
            getOrCreateVm(owner, "search") {
                SearchViewModel(graph.catalog, graph.library, graph.db, graph.settingsStore, shellVm::navigate)
            }

        override fun detail(owner: ViewModelStoreOwner, id: Long): Screen<DetailState, DetailIntent> =
            getOrCreateVm(owner, "detail:$id") {
                DetailViewModel(id, graph.catalog, graph.library, graph.downloads, graph.db, shellVm::navigate)
            }

        override fun reader(owner: ViewModelStoreOwner, route: Route.Reader): Screen<ReaderState, ReaderIntent> =
            getOrCreateVm(owner, "reader:${route.editionId}:${route.from}") {
                ReaderViewModel(route, graph.catalog, graph.library, graph.db, graph.networks, graph.settingsStore)
            }

        override fun images(key: ChannelKey): ImageLoader = graph.networks.loader(key)

        override fun bindVolume(dialogOpen: Boolean, turn: ((Turn) -> Unit)?) {
            readerDialogOpen = dialogOpen
            activeVolumeTurn = turn
            syncWindowAndVolume()
        }
    }

    private inline fun <reified VM : ViewModel> getOrCreateVm(
        owner: ViewModelStoreOwner,
        key: String,
        crossinline factory: () -> VM,
    ): VM {
        val provider = ViewModelProvider(
            owner,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = factory() as T
            },
        )
        return provider[key, VM::class.java]
    }

    companion object {
        private val deepLinkSeq = AtomicLong(1L)
    }
}
