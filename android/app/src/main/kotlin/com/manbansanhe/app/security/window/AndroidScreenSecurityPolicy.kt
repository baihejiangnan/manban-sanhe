package com.manbansanhe.app.security.window

import android.app.Activity
import android.os.Build
import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import com.manbansanhe.app.contract.*

class AndroidScreenSecurityPolicy : ScreenSecurityPolicy {
    override fun apply(activity: Activity, gate: Gate, foreground: Boolean, prefs: Privacy?) {
        val forced = gate != Gate.Open || !foreground || prefs == null
        val secure = forced || prefs?.preventScreenshots == true
        val hide = secure || prefs?.hideRecents == true
        if (secure || (Build.VERSION.SDK_INT < 33 && hide)) activity.window.addFlags(FLAG_SECURE)
        else activity.window.clearFlags(FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= 33) activity.setRecentsScreenshotEnabled(!hide)
    }

    fun inherit(activity: Activity, dialog: Window) {
        dialog.setFlags(activity.window.attributes.flags and FLAG_SECURE, FLAG_SECURE)
    }
}
