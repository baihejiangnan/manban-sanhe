package com.manbansanhe.app.security.window

import android.app.Activity
import android.os.Build
import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import com.manbansanhe.app.contract.*

class AndroidScreenSecurityPolicy : ScreenSecurityPolicy {
    override fun apply(activity: Activity, gate: Gate, foreground: Boolean, prefs: Privacy?) {
        // 1. 未解锁门禁（Lock / Checking / Woodfish 胁迫态）或显式开启「防截屏保护」时，施加硬件级 FLAG_SECURE；
        // 2. 开启「后台防窥（hideRecents）」时调用系统级 setRecentsScreenshotEnabled(false)，确保 Android 14+/OriginOS 7
        //    在手势上滑瞬间 100% 不泄露内容（不再与系统 Shell Transition 截帧竞态）。
        val failClosed = gate != Gate.Open || prefs == null
        val hardSecure = failClosed || prefs?.preventScreenshots == true
        val hideRecents = hardSecure || prefs?.hideRecents == true
        if (hardSecure) activity.window.addFlags(FLAG_SECURE)
        else activity.window.clearFlags(FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= 33) activity.setRecentsScreenshotEnabled(!hideRecents)
    }

    fun inherit(activity: Activity, dialog: Window) {
        dialog.setFlags(activity.window.attributes.flags and FLAG_SECURE, FLAG_SECURE)
    }
}
