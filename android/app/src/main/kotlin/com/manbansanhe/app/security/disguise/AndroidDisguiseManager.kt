package com.manbansanhe.app.security.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.*
import android.os.Build
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.presentation.WoodfishReentryController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 毫秒级同步伪装状态缓存：
 * 让 MainActivity 与 AppRoot 在冷启动第 0 帧（DataStore 异步加载完成之前）就能确定是否处于木鱼伪装态，
 * 彻底杜绝冷启动先闪一帧漫画主界面再切木鱼的露馅现象。
 */
object DisguiseFastCache {
    private const val PREF_NAME = "petalo_disguise_fast_v1"
    private const val KEY_WOODFISH = "woodfish_enabled"

    fun isWoodfishEnabled(context: Context): Boolean {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_WOODFISH)) {
            return prefs.getBoolean(KEY_WOODFISH, false)
        }
        // 升级旧版本首次冷启动尚未写缓存时，直接读一次系统 PackageManager 组件状态兜底（微秒级）
        val enabled = runCatching {
            val fish = ComponentName(app.packageName, "${app.packageName}.WoodfishAlias")
            app.packageManager.getComponentEnabledSetting(fish) == COMPONENT_ENABLED_STATE_ENABLED
        }.getOrDefault(false)
        prefs.edit().putBoolean(KEY_WOODFISH, enabled).apply()
        return enabled
    }

    fun write(context: Context, disguise: Disguise) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WOODFISH, disguise == Disguise.WOODFISH)
            .apply()
    }
}

class AndroidDisguiseManager(
    context: Context, private val store: SettingsStore, private val flush: suspend () -> Unit
) : AppDisguiseManager {
    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val normal = ComponentName(appContext.packageName, "${appContext.packageName}.DefaultAlias")
    private val fish = ComponentName(appContext.packageName, "${appContext.packageName}.WoodfishAlias")
    private val target = MutableStateFlow(Disguise.DEFAULT)
    override val desired = target.asStateFlow()
    private val mutex = Mutex()

    override suspend fun switchTo(value: Disguise) = mutex.withLock {
        store.setDisguise(value)
        DisguiseFastCache.write(appContext, value)
        WoodfishReentryController.onDisguiseSettingChanged(value == Disguise.WOODFISH)
        target.value = value
        apply(value)
    }

    override suspend fun reconcile() = mutex.withLock {
        val saved = store.settings.first().disguise
        DisguiseFastCache.write(appContext, saved)
        WoodfishReentryController.onDisguiseSettingChanged(saved == Disguise.WOODFISH)
        target.value = saved
        apply(saved)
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
