package com.manbansanhe.app.contract

import android.app.Activity
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.StateFlow

enum class LockMethod { PIN, PATTERN }

enum class Disguise { DEFAULT, WOODFISH }

sealed interface Gate {
    data object Checking : Gate
    data class Locked(val method: LockMethod, val biometric: Boolean,
                      val retryAfterMs: Long, val failed: Boolean) : Gate
    data object Open : Gate
    data class Woodfish(val merit: Long) : Gate
    data class Recovery(val reason: String, val step: Int) : Gate
}

data class PendingDeepLink(val id: Long, val key: EditionKey)

data class LockInfo(val method: LockMethod?, val duress: Boolean, val biometric: Boolean)

class LockChange(val current: CharArray?, val method: LockMethod?, val primary: CharArray?,
                 val duress: CharArray?, val biometric: Boolean) {
    fun wipe() {
        current?.fill('\u0000')
        primary?.fill('\u0000')
        duress?.fill('\u0000')
    }
}

interface AppLockManager {
    val gate: StateFlow<Gate>
    val info: StateFlow<LockInfo?>
    fun background()
    suspend fun foreground()
    fun enqueue(link: PendingDeepLink)
    fun peek(): PendingDeepLink?
    fun acknowledge(id: Long)
    suspend fun verify(value: CharArray)
    suspend fun configure(change: LockChange)
    fun authenticate(host: FragmentActivity)
    fun tapWoodfish()
    fun leaveWoodfish(heldMs: Long)
    fun startRecovery()
    fun confirmRecovery(host: FragmentActivity)
}

data class Privacy(val preventScreenshots: Boolean, val hideRecents: Boolean, val coverVeil: Boolean = false)

interface ScreenSecurityPolicy {
    fun apply(activity: Activity, gate: Gate, foreground: Boolean, prefs: Privacy?)
}

interface AppDisguiseManager {
    val desired: StateFlow<Disguise>
    suspend fun switchTo(value: Disguise)
    suspend fun reconcile()
}
