package com.manbansanhe.app.presentation

import com.manbansanhe.app.contract.Gate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RootPresentationSurface {
    WOODFISH_DECOY,
    LOCK_GATE,
    APP_CONTENT,
}

data class WoodfishGateState(
    val initialized: Boolean = false,
    val disguiseEnabled: Boolean = false,
    val woodfishFrontActive: Boolean = false,
    val appContentMounted: Boolean = false,
    val recentsTransientShield: Boolean = false,
)

/**
 * Pure-JVM fail-closed state reducer for the Woodfish disguise re-entry gate.
 *
 * Product contract (Option 1 — stealth-first when combined with App Lock):
 * - When Woodfish disguise is enabled, cold start and any real background exit (`onStop` with
 *   `!isChangingConfigurations`) always arm `woodfishFrontActive = true`.
 * - On re-entry, Woodfish decoy is shown FIRST even when `Gate` is `Checking` or `Locked`,
 *   preventing the PIN/Pattern screen from revealing that a "wooden fish" app is locked.
 * - Long-pressing "心静" (1.2s) clears `woodfishFrontActive`: if App Lock is enabled, `LockGateScreen`
 *   immediately appears; if App Lock is off (`Gate.Open`), business content opens directly.
 * - `Gate.Woodfish` (duress PIN) and `Gate.Recovery` always route to `LOCK_GATE` so recovery/duress
 *   flows are never obscured.
 */
object WoodfishReentryReducer {
    fun initIfNeeded(current: WoodfishGateState, fastWoodfishEnabled: Boolean): WoodfishGateState {
        if (current.initialized) return current
        return WoodfishGateState(
            initialized = true,
            disguiseEnabled = fastWoodfishEnabled,
            woodfishFrontActive = fastWoodfishEnabled,
            appContentMounted = !fastWoodfishEnabled,
            recentsTransientShield = false,
        )
    }

    fun onDisguiseSettingChanged(current: WoodfishGateState, enabled: Boolean): WoodfishGateState {
        if (!current.initialized) {
            return initIfNeeded(current, enabled)
        }
        return if (enabled) {
            current.copy(disguiseEnabled = true)
        } else {
            current.copy(
                disguiseEnabled = false,
                woodfishFrontActive = false,
                appContentMounted = true,
                recentsTransientShield = false,
            )
        }
    }

    fun onHostPause(current: WoodfishGateState, hideRecentsEnabled: Boolean): WoodfishGateState =
        if (current.disguiseEnabled && hideRecentsEnabled) {
            current.copy(recentsTransientShield = true)
        } else {
            current
        }

    fun onHostResume(current: WoodfishGateState): WoodfishGateState =
        if (current.recentsTransientShield) {
            current.copy(recentsTransientShield = false)
        } else {
            current
        }

    fun onHostStop(current: WoodfishGateState, isChangingConfigurations: Boolean): WoodfishGateState {
        if (isChangingConfigurations || !current.disguiseEnabled) return current
        return current.copy(
            woodfishFrontActive = true,
            recentsTransientShield = false,
        )
    }

    fun onWoodfishHoldCompleted(current: WoodfishGateState): WoodfishGateState =
        current.copy(
            woodfishFrontActive = false,
            appContentMounted = true,
            recentsTransientShield = false,
        )

    fun resolveSurface(state: WoodfishGateState, gate: Gate): RootPresentationSurface = when {
        gate is Gate.Woodfish || gate is Gate.Recovery -> RootPresentationSurface.LOCK_GATE
        state.woodfishFrontActive || (state.disguiseEnabled && state.recentsTransientShield) ->
            RootPresentationSurface.WOODFISH_DECOY
        gate != Gate.Open -> RootPresentationSurface.LOCK_GATE
        else -> RootPresentationSurface.APP_CONTENT
    }
}

/**
 * Process-level Single Source of Truth for the Woodfish disguise re-entry gate.
 * Driven directly by `MainActivity` lifecycle callbacks (before lock-gate teardown) and
 * `AndroidDisguiseManager`, never by child Composables that can be unmounted on `Gate.Locked`.
 */
object WoodfishReentryController {
    private val _state = MutableStateFlow(WoodfishGateState())
    val state: StateFlow<WoodfishGateState> = _state.asStateFlow()

    fun initIfNeeded(fastWoodfishEnabled: Boolean) {
        _state.update { WoodfishReentryReducer.initIfNeeded(it, fastWoodfishEnabled) }
    }

    fun onDisguiseSettingChanged(enabled: Boolean) {
        _state.update { WoodfishReentryReducer.onDisguiseSettingChanged(it, enabled) }
    }

    fun onHostPause(hideRecentsEnabled: Boolean) {
        _state.update { WoodfishReentryReducer.onHostPause(it, hideRecentsEnabled) }
    }

    fun onHostResume() {
        _state.update { WoodfishReentryReducer.onHostResume(it) }
    }

    fun onHostStop(isChangingConfigurations: Boolean) {
        _state.update { WoodfishReentryReducer.onHostStop(it, isChangingConfigurations) }
    }

    fun onWoodfishHoldCompleted() {
        _state.update { WoodfishReentryReducer.onWoodfishHoldCompleted(it) }
    }
}
