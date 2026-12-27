package com.manbansanhe.app.data.prefs

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DownloadPolicyPrefs(
    val wifiOnly: Boolean = false,
    val maxConcurrentTasks: Int = 2,
)

object DownloadPolicyStore {
    private const val PREF_NAME = "petalo_download_policy_v1"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_MAX_CONCURRENT = "max_concurrent_tasks"

    private val _prefs = MutableStateFlow(DownloadPolicyPrefs())
    val prefs: StateFlow<DownloadPolicyPrefs> = _prefs.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val sp = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _prefs.value = DownloadPolicyPrefs(
            wifiOnly = sp.getBoolean(KEY_WIFI_ONLY, false),
            maxConcurrentTasks = sp.getInt(KEY_MAX_CONCURRENT, 2).coerceIn(1, 4),
        )
    }

    fun setWifiOnly(enabled: Boolean) {
        _prefs.value = _prefs.value.copy(wifiOnly = enabled)
        persist()
    }

    fun setMaxConcurrentTasks(count: Int) {
        _prefs.value = _prefs.value.copy(maxConcurrentTasks = count.coerceIn(1, 4))
        persist()
    }

    /** 无 Android Context（JVM 单测）时视为可用，避免误暂停。 */
    fun isCurrentNetworkWifi(): Boolean {
        val app = appContext ?: return true
        return try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (_: Throwable) {
            false
        }
    }

    fun resetForTest() {
        appContext = null
        _prefs.value = DownloadPolicyPrefs()
    }

    private fun persist() {
        val cur = _prefs.value
        appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean(KEY_WIFI_ONLY, cur.wifiOnly)
            ?.putInt(KEY_MAX_CONCURRENT, cur.maxConcurrentTasks)
            ?.apply()
    }
}
