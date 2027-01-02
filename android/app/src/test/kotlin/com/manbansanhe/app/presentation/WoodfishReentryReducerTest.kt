package com.manbansanhe.app.presentation

import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.LockMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exhaustive pure-JVM state machine tests for WoodfishReentryReducer covering:
 * - Cold start, background exit (`onStop`), and re-entry with Woodfish disguise ON/OFF
 * - Option 1 stealth-first ordering when Woodfish + App Lock are both enabled
 * - Configuration-change immunity (`isChangingConfigurations = true`)
 * - Duress (`Gate.Woodfish`) and `Gate.Recovery` precedence
 * - Mid-session enable/disable and transient `hideRecents` pause/resume shield
 */
class WoodfishReentryReducerTest {

    @Test
    fun `woodfish without app lock enters woodfish on cold start and re-arms on background stop`() {
        val cold = WoodfishReentryReducer.initIfNeeded(WoodfishGateState(), fastWoodfishEnabled = true)
        assertTrue(cold.woodfishFrontActive)
        assertFalse(cold.appContentMounted)
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(cold, Gate.Open))

        // Long-press "心静" enters comic app
        val unlocked = WoodfishReentryReducer.onWoodfishHoldCompleted(cold)
        assertFalse(unlocked.woodfishFrontActive)
        assertTrue(unlocked.appContentMounted)
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(unlocked, Gate.Open))

        // User exits to home (real onStop) -> immediately re-arms woodfish decoy
        val backgrounded = WoodfishReentryReducer.onHostStop(unlocked, isChangingConfigurations = false)
        assertTrue(backgrounded.woodfishFrontActive)
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(backgrounded, Gate.Open))
    }

    @Test
    fun `woodfish plus app lock shows woodfish first then lock gate after hold then app content`() {
        val lockedGate = Gate.Locked(method = LockMethod.PIN, biometric = true, retryAfterMs = 0L, failed = false)
        val cold = WoodfishReentryReducer.initIfNeeded(WoodfishGateState(), fastWoodfishEnabled = true)

        // Even while Gate is Checking or Locked, stealth-first shows Woodfish decoy
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(cold, Gate.Checking))
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(cold, lockedGate))

        // Long-press "心静" reveals LockGateScreen (PIN/Biometric)
        val afterHold = WoodfishReentryReducer.onWoodfishHoldCompleted(cold)
        assertEquals(RootPresentationSurface.LOCK_GATE, WoodfishReentryReducer.resolveSurface(afterHold, lockedGate))

        // After PIN/Biometric succeeds (Gate.Open), enters comic app
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(afterHold, Gate.Open))

        // Real background stop re-arms Woodfish BEFORE lock gate even tears down UI
        val afterStop = WoodfishReentryReducer.onHostStop(afterHold, isChangingConfigurations = false)
        assertTrue(afterStop.woodfishFrontActive)
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(afterStop, Gate.Checking))
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(afterStop, lockedGate))
    }

    @Test
    fun `configuration change such as rotation or theme switch never kicks user back to woodfish`() {
        val cold = WoodfishReentryReducer.initIfNeeded(WoodfishGateState(), fastWoodfishEnabled = true)
        val unlocked = WoodfishReentryReducer.onWoodfishHoldCompleted(cold)
        val rotated = WoodfishReentryReducer.onHostStop(unlocked, isChangingConfigurations = true)

        assertFalse(rotated.woodfishFrontActive)
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(rotated, Gate.Open))
    }

    @Test
    fun `enabling woodfish in settings keeps user in settings until next real background stop`() {
        val normalStart = WoodfishReentryReducer.initIfNeeded(WoodfishGateState(), fastWoodfishEnabled = false)
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(normalStart, Gate.Open))

        val enabledInSettings = WoodfishReentryReducer.onDisguiseSettingChanged(normalStart, enabled = true)
        assertTrue(enabledInSettings.disguiseEnabled)
        assertFalse(enabledInSettings.woodfishFrontActive)
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(enabledInSettings, Gate.Open))

        val afterExit = WoodfishReentryReducer.onHostStop(enabledInSettings, isChangingConfigurations = false)
        assertTrue(afterExit.woodfishFrontActive)
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(afterExit, Gate.Open))

        // Disabling woodfish clears decoy immediately
        val disabled = WoodfishReentryReducer.onDisguiseSettingChanged(afterExit, enabled = false)
        assertFalse(disabled.disguiseEnabled)
        assertFalse(disabled.woodfishFrontActive)
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(disabled, Gate.Open))
    }

    @Test
    fun `duress woodfish and recovery gates always route to lock gate`() {
        val armed = WoodfishReentryReducer.initIfNeeded(WoodfishGateState(), fastWoodfishEnabled = true)
        assertEquals(RootPresentationSurface.LOCK_GATE, WoodfishReentryReducer.resolveSurface(armed, Gate.Woodfish(merit = 3)))
        assertEquals(
            RootPresentationSurface.LOCK_GATE,
            WoodfishReentryReducer.resolveSurface(armed, Gate.Recovery(reason = "verify", step = 0)),
        )
    }

    @Test
    fun `hideRecents transient shield covers on pause and clears on resume without locking`() {
        val unlocked = WoodfishReentryReducer.onWoodfishHoldCompleted(
            WoodfishReentryReducer.initIfNeeded(WoodfishGateState(), fastWoodfishEnabled = true),
        )
        val paused = WoodfishReentryReducer.onHostPause(unlocked, hideRecentsEnabled = true)
        assertEquals(RootPresentationSurface.WOODFISH_DECOY, WoodfishReentryReducer.resolveSurface(paused, Gate.Open))

        val resumed = WoodfishReentryReducer.onHostResume(paused)
        assertEquals(RootPresentationSurface.APP_CONTENT, WoodfishReentryReducer.resolveSurface(resumed, Gate.Open))
    }
}
