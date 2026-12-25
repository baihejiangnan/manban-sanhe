package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.AppLockManager
import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.Navigation
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.ShellIntent
import com.manbansanhe.app.contract.ShellState
import com.manbansanhe.app.contract.Tab
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.repository.CatalogRepository
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ShellViewModel(
    private val lockManager: AppLockManager,
    private val settingsStoreProvider: () -> SettingsStore,
    private val catalogProvider: () -> CatalogRepository,
    private val onRequestBiometric: () -> Unit,
    private val onRequestConfirmRecovery: () -> Unit,
) : ViewModel(), Screen<ShellState, ShellIntent> {

    private val navIdGen = AtomicLong(1L)
    private val navQueue = ArrayDeque<QueuedNav>()
    private var resolvingDeepLinkId: Long? = null
    private var deepLinkJob: Job? = null
    private var deepLinkGen = 0L

    private data class QueuedNav(val nav: Navigation, val deepLinkId: Long? = null)

    private val _state = MutableStateFlow(
        ShellState(
            gate = lockManager.gate.value,
            tab = Tab.EXPLORE,
            reselect = 0L,
            navigation = null,
            settings = null,
            error = null,
        ),
    )
    override val state: StateFlow<ShellState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Wait until initial lock envelope check finishes before touching DataStore/Room (§4.3)
            lockManager.gate.first { it != Gate.Checking }
            settingsStoreProvider().settings
                .catch { e ->
                    _state.update { it.copy(error = Problem(e.message ?: "配置读取异常", retryable = false)) }
                }
                .collect { settings ->
                    _state.update { it.copy(settings = settings, error = null) }
                }
        }
        viewModelScope.launch {
            lockManager.gate.collect { gate ->
                if (gate != Gate.Open) {
                    synchronized(navQueue) {
                        deepLinkGen++
                        deepLinkJob?.cancel()
                        deepLinkJob = null
                        navQueue.clear()
                        resolvingDeepLinkId = null
                    }
                    _state.update { it.copy(gate = gate, navigation = null) }
                } else {
                    _state.update { it.copy(gate = gate) }
                    pumpDeepLinks()
                }
            }
        }
    }

    fun navigate(route: Route) {
        if (_state.value.gate != Gate.Open) return
        enqueueNavigation(route, deepLinkId = null)
    }

    fun pumpDeepLinks() {
        if (_state.value.gate != Gate.Open) return
        val pending = lockManager.peek() ?: return
        val myGen: Long
        synchronized(navQueue) {
            if (resolvingDeepLinkId == pending.id || navQueue.any { it.deepLinkId == pending.id }) return
            resolvingDeepLinkId = pending.id
            myGen = ++deepLinkGen
            deepLinkJob?.cancel()
        }
        deepLinkJob = viewModelScope.launch {
            try {
                val edition = catalogProvider().detail(pending.key)
                val stillValid = synchronized(navQueue) { myGen == deepLinkGen && _state.value.gate == Gate.Open }
                if (stillValid) {
                    enqueueNavigation(Route.Detail(edition.id), deepLinkId = pending.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val stillValid = synchronized(navQueue) { myGen == deepLinkGen && _state.value.gate == Gate.Open }
                if (stillValid) {
                    lockManager.acknowledge(pending.id)
                    _state.update { it.copy(error = Problem(e.message ?: "无法打开目标作品", retryable = false)) }
                }
            } finally {
                synchronized(navQueue) {
                    if (myGen == deepLinkGen && resolvingDeepLinkId == pending.id) {
                        resolvingDeepLinkId = null
                    }
                }
            }
        }
    }

    private fun enqueueNavigation(route: Route, deepLinkId: Long?) {
        val nav = Navigation(navIdGen.getAndIncrement(), route)
        val head = synchronized(navQueue) {
            navQueue.addLast(QueuedNav(nav, deepLinkId))
            navQueue.first().nav
        }
        _state.update { it.copy(navigation = head) }
    }

    override fun dispatch(intent: ShellIntent) {
        when (intent) {
            is ShellIntent.Select -> {
                if (_state.value.gate != Gate.Open) return
                _state.update { cur ->
                    if (cur.tab == intent.tab) cur.copy(reselect = cur.reselect + 1L)
                    else cur.copy(tab = intent.tab)
                }
            }
            is ShellIntent.Go -> navigate(intent.route)
            is ShellIntent.Navigated -> {
                val (ackLinkId, nextHead) = synchronized(navQueue) {
                    val first = navQueue.firstOrNull()
                    if (first != null && first.nav.id == intent.id) {
                        navQueue.removeFirst()
                        first.deepLinkId to navQueue.firstOrNull()?.nav
                    } else {
                        null to navQueue.firstOrNull()?.nav
                    }
                }
                if (ackLinkId != null) {
                    lockManager.acknowledge(ackLinkId)
                    pumpDeepLinks()
                }
                _state.update { it.copy(navigation = nextHead) }
            }
            is ShellIntent.Verify -> {
                viewModelScope.launch {
                    lockManager.verify(intent.secret)
                }
            }
            ShellIntent.Biometric -> onRequestBiometric()
            ShellIntent.Tap -> lockManager.tapWoodfish()
            is ShellIntent.HoldTitle -> lockManager.leaveWoodfish(intent.durationMs)
            ShellIntent.Recover -> lockManager.startRecovery()
            ShellIntent.ConfirmRecovery -> onRequestConfirmRecovery()
            ShellIntent.ToggleCoverVeil -> {
                viewModelScope.launch {
                    try {
                        settingsStoreProvider().update { cur ->
                            cur.copy(privacy = cur.privacy.copy(coverVeil = !cur.privacy.coverVeil))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }
}
