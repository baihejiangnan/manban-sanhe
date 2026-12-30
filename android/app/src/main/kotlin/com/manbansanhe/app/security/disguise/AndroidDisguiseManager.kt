package com.manbansanhe.app.security.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.*
import android.os.Build
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.prefs.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AndroidDisguiseManager(
    context: Context, private val store: SettingsStore, private val flush: suspend () -> Unit
) : AppDisguiseManager {
    private val pm = context.packageManager
    private val normal = ComponentName(context.packageName, "${context.packageName}.DefaultAlias")
    private val fish = ComponentName(context.packageName, "${context.packageName}.WoodfishAlias")
    private val target = MutableStateFlow(Disguise.DEFAULT)
    override val desired = target.asStateFlow()
    private val mutex = Mutex()

    override suspend fun switchTo(value: Disguise) = mutex.withLock {
        store.setDisguise(value)
        target.value = value
        apply(value)
    }

    override suspend fun reconcile() = mutex.withLock {
        target.value = store.settings.first().disguise
        apply(target.value)
    }

    private fun enabled(component: ComponentName) = when (pm.getComponentEnabledSetting(component)) {
        COMPONENT_ENABLED_STATE_DEFAULT -> component == normal
        COMPONENT_ENABLED_STATE_ENABLED -> true
        else -> false
    }

    private suspend fun apply(value: Disguise) = withContext(Dispatchers.IO) {
        val (on, off) = if (value == Disguise.DEFAULT) normal to fish else fish to normal
        if (enabled(on) && !enabled(off)) return@withContext
        flush()
        // 分步先启用目标入口、确认生效后再停用旧入口，规避部分国产 ROM（OriginOS/HyperOS/ColorOS）
        // 在 Android 13+ 批量 setComponentEnabledSettings 时桌面 Launcher 不重建图标缓存的问题。
        pm.setComponentEnabledSetting(on, COMPONENT_ENABLED_STATE_ENABLED, DONT_KILL_APP)
        check(enabled(on)) { "目标桌面入口启用失败" }
        pm.setComponentEnabledSetting(off, COMPONENT_ENABLED_STATE_DISABLED, DONT_KILL_APP)
        check(enabled(on) && !enabled(off)) { "桌面入口切换失败" }
    }
}
