package com.manbansanhe.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manbansanhe.app.contract.AppDisguiseManager
import com.manbansanhe.app.contract.AppLockManager
import com.manbansanhe.app.contract.BackupService
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Screen
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceAccount
import com.manbansanhe.app.contract.SourceNetworkRegistry
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import com.manbansanhe.app.data.repository.ShelfRepository
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MineViewModel(
    private val imageCacheDir: File,
    private val settingsStore: SettingsStore,
    private val lockManager: AppLockManager,
    private val disguiseManager: AppDisguiseManager,
    private val networkRegistry: SourceNetworkRegistry,
    private val backupService: BackupService,
    private val shelfRepo: ShelfRepository,
) : ViewModel(), Screen<MineState, MineIntent> {

    private val _state = MutableStateFlow(
        MineState(
            settings = null,
            lock = lockManager.info.value,
            comments = emptyList(),
            preview = null,
            cacheBytes = null,
            busy = false,
            message = null,
            error = null,
            accounts = mapOf(
                Source.JM to SourceAccount(Source.JM, true, "jm_reader_09", "分流 1"),
                Source.PICA to SourceAccount(Source.PICA, true, "pica_vip", "分流 2"),
                Source.EH to SourceAccount(Source.EH, false, "eh_reader", "表站"),
            ),
        ),
    )
    override val state: StateFlow<MineState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsStore.settings
                .catch { e -> _state.update { it.copy(error = Problem(e.message ?: "读取设置失败", retryable = false)) } }
                .collect { settings -> _state.update { it.copy(settings = settings) } }
        }
        viewModelScope.launch {
            lockManager.info.collect { info -> _state.update { it.copy(lock = info) } }
        }
        viewModelScope.launch {
            shelfRepo.comments.collect { list -> _state.update { it.copy(comments = list) } }
        }
        refreshCacheSize()
    }

    private var cacheSizeJob: Job? = null
    private var cacheGen = 0L

    private suspend fun computeCacheBytes(): Long = withContext(Dispatchers.IO) {
        if (!imageCacheDir.exists()) 0L
        else imageCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun refreshCacheSize() {
        val myGen = ++cacheGen
        cacheSizeJob?.cancel()
        cacheSizeJob = viewModelScope.launch {
            val bytes = computeCacheBytes()
            if (myGen == cacheGen) {
                _state.update { it.copy(cacheBytes = bytes) }
            }
        }
    }

    private fun runUpdate(successMsg: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                block()
                if (successMsg != null) {
                    _state.update { it.copy(message = successMsg) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(error = Problem(e.message ?: "操作失败", retryable = false)) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    override fun dispatch(intent: MineIntent) {
        when (intent) {
            is MineIntent.Appearance -> runUpdate {
                settingsStore.update { cur ->
                    cur.copy(
                        portable = cur.portable.copy(
                            theme = intent.theme,
                            palette = intent.palette,
                            icons = intent.icons,
                            splash = intent.splash,
                        ),
                        lightFrost = intent.lightFrost,
                    )
                }
            }
            is MineIntent.QuickTheme -> runUpdate {
                settingsStore.update { cur ->
                    cur.copy(portable = cur.portable.copy(theme = intent.theme))
                }
            }
            is MineIntent.QuickIconStyle -> runUpdate {
                settingsStore.update { cur ->
                    cur.copy(portable = cur.portable.copy(icons = intent.icons))
                }
            }
            is MineIntent.ToggleAccount -> {
                _state.update { cur ->
                    val existing = cur.accounts[intent.source] ?: SourceAccount(intent.source, false, "reader", "默认")
                    val next = existing.copy(
                        loggedIn = intent.loggedIn,
                        routeLabel = intent.routeLabel ?: existing.routeLabel,
                    )
                    cur.copy(
                        accounts = cur.accounts + (intent.source to next),
                        message = if (intent.loggedIn) "${intent.source.name} 演示账号已在线" else "${intent.source.name} 已切换为离线态",
                    )
                }
            }
            is MineIntent.Layout -> runUpdate {
                settingsStore.update { cur ->
                    cur.copy(
                        portable = cur.portable.copy(
                            grids = cur.portable.grids + (intent.grid to intent.prefs),
                        ),
                    )
                }
            }
            is MineIntent.Reading -> runUpdate {
                settingsStore.update { cur ->
                    cur.copy(
                        portable = cur.portable.copy(style = intent.prefs.style),
                        reader = intent.prefs,
                    )
                }
            }
            is MineIntent.Clipboard -> runUpdate {
                settingsStore.update { it.copy(clipboard = intent.enabled) }
            }
            is MineIntent.Network -> runUpdate("已更新 ${intent.source.name} 独立网络通道") {
                val realm = if (intent.source == Source.EH) (_state.value.settings?.realm ?: Realm.STANDARD) else Realm.STANDARD
                networkRegistry.configure(ChannelKey(intent.source, realm), intent.prefs)
                SourceToastSilenceStore.unsilenceSource(null, intent.source, SourceToastSilenceStore.KIND_NETWORK)
            }
            is MineIntent.EhRealm -> runUpdate("E站分区已切换") {
                settingsStore.update { it.copy(realm = intent.value) }
                networkRegistry.clear(ChannelKey(Source.EH, Realm.STANDARD))
                networkRegistry.clear(ChannelKey(Source.EH, Realm.EX))
            }
            is MineIntent.Protect -> runUpdate {
                settingsStore.update { it.copy(privacy = intent.value) }
            }
            is MineIntent.ConfigureLock -> runUpdate("应用锁配置已更新") {
                try {
                    lockManager.configure(intent.change)
                } finally {
                    intent.change.wipe()
                }
            }
            is MineIntent.Icon -> runUpdate("桌面图标设置已保存") {
                disguiseManager.switchTo(intent.value)
            }
            is MineIntent.Export -> runUpdate("备份 v5 已导出（不含锁与代理信息）") {
                backupService.export(intent.target)
            }
            is MineIntent.Preview -> runUpdate {
                val preview = backupService.preview(intent.input)
                _state.update { it.copy(preview = preview) }
            }
            is MineIntent.Merge -> runUpdate("备份已按较新进度合并") {
                backupService.merge(intent.token, intent.prefs)
                _state.update { it.copy(preview = null) }
            }
            MineIntent.Discard -> {
                _state.value.preview?.let { backupService.discard(it.token) }
                _state.update { it.copy(preview = null) }
            }
            MineIntent.ClearCache -> runUpdate("图片磁盘缓存已清理（离线文件完好保留）") {
                val myGen = ++cacheGen
                cacheSizeJob?.cancel()
                networkRegistry.clear(ChannelKey(Source.JM, Realm.STANDARD))
                networkRegistry.clear(ChannelKey(Source.PICA, Realm.STANDARD))
                networkRegistry.clear(ChannelKey(Source.EH, Realm.STANDARD))
                networkRegistry.clear(ChannelKey(Source.EH, Realm.EX))
                val bytes = computeCacheBytes()
                if (myGen == cacheGen) {
                    _state.update { it.copy(cacheBytes = bytes) }
                }
            }
            MineIntent.DismissMessage -> _state.update { it.copy(message = null, error = null) }
        }
    }
}
