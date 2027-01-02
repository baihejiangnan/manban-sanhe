package com.manbansanhe.app.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.manbansanhe.app.contract.AppDisguiseManager
import com.manbansanhe.app.contract.AppLockManager
import com.manbansanhe.app.contract.BackupService
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Progress
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.ScreenSecurityPolicy
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.VolumeInterceptor
import com.manbansanhe.app.data.auth.SourceAuthVault
import com.manbansanhe.app.data.config.RouteProbeResult
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.extras.CheckInHistoryStore
import com.manbansanhe.app.data.extras.EhTagTranslator
import com.manbansanhe.app.data.extras.SourceExtrasService
import com.manbansanhe.app.data.network.ResolvedImageRequest
import com.manbansanhe.app.data.network.SourceNetworks
import com.manbansanhe.app.data.prefs.AndroidPrefsStorageAdapter
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.DownloadPolicyStore
import com.manbansanhe.app.data.prefs.MotionPrefsStore
import com.manbansanhe.app.data.prefs.PrefsSyncAcl
import com.manbansanhe.app.data.prefs.ReaderEnhanceStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.data.repository.CatalogFilters
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import com.manbansanhe.app.data.repository.ShelfRepository
import com.manbansanhe.app.data.source.SwitchableMangaSource
import com.manbansanhe.app.data.update.AppUpdateManager
import com.manbansanhe.app.data.source.eh.RealEhSource
import com.manbansanhe.app.data.source.jm.JmDescrambleTransform
import com.manbansanhe.app.data.source.jm.RealJmSource
import com.manbansanhe.app.data.source.mock.MockEhSource
import com.manbansanhe.app.data.source.mock.MockJmSource
import com.manbansanhe.app.data.source.mock.MockPicaSource
import com.manbansanhe.app.data.source.pica.RealPicaSource
import com.manbansanhe.app.engine.backup.DefaultBackupService
import com.manbansanhe.app.engine.backup.WebDavConfigVault
import com.manbansanhe.app.engine.backup.WebDavSyncManager
import com.manbansanhe.app.engine.download.DefaultDownloadEngine
import com.manbansanhe.app.engine.reader.DefaultVolumeInterceptor
import com.manbansanhe.app.security.disguise.AndroidDisguiseManager
import com.manbansanhe.app.security.lock.AndroidAuthentication
import com.manbansanhe.app.security.lock.AndroidLockVault
import com.manbansanhe.app.security.lock.DefaultAppLockManager
import com.manbansanhe.app.security.window.AndroidScreenSecurityPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Manual constructor-injection graph (ARCHITECTURE_CONTRACT §1.1 & §4.3).
 *
 * CRITICAL ORDERING:
 * Security services (lockVault, lockAuth, lockManager, screenSecurity) are initialized eagerly
 * WITHOUT touching databases/ or filesDir/. Business stores (db, settingsStore, networks, etc.)
 * are lazy so fresh-install AndroidLockVault.read() creates the initial disabled envelope BEFORE
 * any business storage files exist.
 */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // 1. Security layer (zero business filesystem side effects on init)
    val lockVault = AndroidLockVault(appContext)
    val lockAuth = AndroidAuthentication(lockVault)
    val lockManager: AppLockManager = DefaultAppLockManager(lockVault, lockAuth, appScope)
    val screenSecurity: ScreenSecurityPolicy = AndroidScreenSecurityPolicy()
    val volumeInterceptor: VolumeInterceptor = DefaultVolumeInterceptor()

    @Volatile
    private var latestRealm: Realm = Realm.STANDARD

    @Volatile
    private var latestSettings: Settings? = null

    @Volatile
    private var warmedUp: Boolean = false

    // 2. Business & data layer (lazy — touched ONLY after initial lockVault check!)
    val db: AppDatabase by lazy { AppDatabase.open(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val appUpdater: AppUpdateManager by lazy { AppUpdateManager(appContext) }
    val configStore: SourceConfigStore by lazy { SourceConfigStore(appContext) }
    val authVault: SourceAuthVault by lazy { SourceAuthVault(appContext) }

    private val initialSettings: Settings by lazy {
        latestSettings ?: runBlocking(Dispatchers.IO) {
            settingsStore.settings.first().also {
                latestRealm = it.realm
                latestSettings = it
            }
        }
    }

    @Volatile
    private var networksCreated: Boolean = false

    private val jmTransform: JmDescrambleTransform by lazy { JmDescrambleTransform(configStore) }

    val networks: SourceNetworks by lazy {
        networksCreated = true
        SourceNetworks(
            context = appContext,
            db = db,
            store = settingsStore,
            initial = initialSettings,
            configStore = configStore,
            authVault = authVault,
            transformProvider = { key ->
                if (key.source == Source.JM && configStore.isRealMode(Source.JM)) jmTransform else null
            },
            pageLocatorResolver = { key, page, forceReload ->
                if (key.source == Source.EH && page.locator.startsWith(RealEhSource.EH_PAGE_PREFIX)) {
                    realEhSource.resolvePageImage(key, page.locator, useReloadNl = forceReload)
                } else {
                    ResolvedImageRequest(url = page.locator)
                }
            },
        )
    }

    val realEhSource: RealEhSource by lazy {
        RealEhSource(
            configStore = configStore,
            network = networks,
            realmProvider = { latestRealm },
            preferOriginal = { latestSettings?.sources?.get(Source.EH)?.original == true },
            excludeTermsProvider = {
                val rules = catalog.observe().first()
                CatalogFilters.buildEhExcludeTerms(
                    rules = rules,
                    reverseLookup = { q ->
                        val qNorm = CatalogFilters.normalizeTagToken(q)
                        ehTagTranslator.reverseSearch(q, limit = 8)
                            .filter {
                                CatalogFilters.normalizeTagToken(it.zhName) == qNorm ||
                                    CatalogFilters.normalizeTagToken(it.rawName) == qNorm
                            }
                            .map { it.namespace to it.rawName }
                    },
                )
            },
        )
    }

    val realJmSource: RealJmSource by lazy {
        RealJmSource(
            configStore = configStore,
            network = networks,
            authVault = authVault,
            sourcePrefsProvider = { latestSettings?.sources?.get(Source.JM) },
        )
    }

    val realPicaSource: RealPicaSource by lazy {
        RealPicaSource(
            configStore = configStore,
            network = networks,
            authVault = authVault,
            sourcePrefsProvider = { latestSettings?.sources?.get(Source.PICA) },
        )
    }

    val library: LibraryRepository by lazy { LibraryRepository(db) }

    val catalog: CatalogRepository by lazy {
        CatalogRepository(
            db = db,
            library = library,
            adapters = listOf(
                SwitchableMangaSource(realJmSource, MockJmSource(appContext), configStore),
                SwitchableMangaSource(realPicaSource, MockPicaSource(appContext), configStore),
                SwitchableMangaSource(realEhSource, MockEhSource(appContext), configStore),
            ),
            network = networks,
            realm = { latestRealm },
            tagTranslator = { ns, raw -> ehTagTranslator.translate(ns, raw) },
        )
    }

    val shelf: ShelfRepository by lazy { ShelfRepository(db, library) }

    val ehTagTranslator: EhTagTranslator by lazy {
        EhTagTranslator(appContext, networks)
    }

    val checkInStore: CheckInHistoryStore by lazy {
        CheckInHistoryStore(appContext)
    }

    val sourceExtras: SourceExtrasService by lazy {
        SourceExtrasService(
            context = appContext,
            configStore = configStore,
            authVault = authVault,
            networks = networks,
            realJm = realJmSource,
            realPica = realPicaSource,
            realEh = realEhSource,
            catalog = catalog,
            library = library,
            realmProvider = { latestRealm },
            database = db,
            checkInStore = checkInStore,
        )
    }

    val downloads: DefaultDownloadEngine by lazy {
        DefaultDownloadEngine(
            context = appContext,
            db = db,
            catalog = catalog,
            library = library,
            networks = networks,
            realmProvider = { latestRealm },
        )
    }

    val backupService: DefaultBackupService by lazy {
        DefaultBackupService(
            context = appContext,
            db = db,
            catalog = catalog,
            library = library,
            settingsStore = settingsStore,
        )
    }

    val backup: BackupService get() = backupService

    val webDavVault: WebDavConfigVault by lazy { WebDavConfigVault(appContext) }

    val prefsSyncAcl: PrefsSyncAcl by lazy {
        PrefsSyncAcl(AndroidPrefsStorageAdapter(appContext))
    }

    val webDavSync: WebDavSyncManager by lazy {
        WebDavSyncManager(
            vault = webDavVault,
            backupService = backupService,
            prefsAcl = prefsSyncAcl,
            onPrefsRestored = {
                BrandPaletteStore.reload(appContext)
                BookshelfCollectionStore.init(appContext)
                DownloadPolicyStore.init(appContext)
                MotionPrefsStore.init(appContext)
                ReaderEnhanceStore.init(appContext)
                ReadingStatsStore.init(appContext)
            },
        )
    }

    val disguise: AppDisguiseManager by lazy {
        AndroidDisguiseManager(
            context = appContext,
            store = settingsStore,
            flush = { /* Room & DataStore writes are already synced on commit */ },
        )
    }

    fun updateRealmCache(realm: Realm) {
        latestRealm = realm
    }

    fun updateSettingsCache(settings: Settings) {
        latestSettings = settings
        latestRealm = settings.realm
    }

    fun trimMemory(level: Int) {
        if (networksCreated) {
            networks.trimMemory(level)
        }
    }

    private val warmUpMutex = Mutex()

    suspend fun warmUpAfterLockCheck() {
        if (warmedUp) return
        warmUpMutex.withLock {
            if (warmedUp) return
            try {
                migrateUnloggedSourcesDefaultOnce()
                val s = settingsStore.settings.first()
                updateSettingsCache(s)
                disguise.reconcile()
                downloads.recoverOnStart()
                seedPrototypeDemoOnce()
                if (Source.entries.any { configStore.isRealMode(it) }) {
                    runCatching { library.purgeLegacyMockEditions() }
                }
                // 后台轻量化 LRU 清理超额图片磁盘缓存（上限 380MB，绝不触碰 filesDir/offline 已下载漫画）
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching {
                        com.manbansanhe.app.data.network.pruneImageOriginalsCacheByLru(
                            cacheImagesRoot = File(appContext.cacheDir, "images"),
                            maxBytes = 380L * 1024L * 1024L,
                        )
                    }
                }
                warmedUp = true
                // 非阻塞静默节流 WebDAV 同步（仅用户手动开启且满 15 分钟冷却后触发，绝不拖慢冷启动）
                appScope.launch(Dispatchers.IO) {
                    runCatching { webDavSync.syncIfDue() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Leave warmedUp = false so next foreground/Activity launch can retry cleanly
            }
        }
    }

    fun isDeviceNetworkAvailable(): Boolean = runCatching {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    fun isSourceLoggedIn(source: Source): Boolean = when (source) {
        Source.JM -> authVault.isLoggedIn(ChannelKey(Source.JM, Realm.STANDARD))
        Source.PICA -> authVault.isLoggedIn(ChannelKey(Source.PICA, Realm.STANDARD))
        Source.EH -> authVault.isLoggedIn(ChannelKey(Source.EH, Realm.STANDARD)) ||
            authVault.isLoggedIn(ChannelKey(Source.EH, Realm.EX))
    }

    /**
     * 对指定数据源执行轻量网络环境检查（含系统离线检测与 4 秒超时探测）。
     */
    suspend fun probeSourceNetwork(source: Source, realm: Realm = latestRealm): RouteProbeResult {
        if (!isDeviceNetworkAvailable()) {
            return RouteProbeResult(
                source = source,
                host = "",
                reachable = false,
                latencyMs = 0L,
                detail = "当前设备无网络连接",
            )
        }
        return configStore.probeSource(source, realm, networks::client)
    }

    /**
     * 用户登录某数据源成功后：自动启用该源参与三源聚合、解除该源提示静音，并执行一次轻量网络体检。
     */
    suspend fun autoEnableSourceAfterLogin(source: Source): RouteProbeResult {
        runCatching {
            settingsStore.update { cur ->
                val target = cur.sources[source] ?: return@update cur
                if (target.included) cur
                else cur.copy(sources = cur.sources + (source to target.copy(included = true)))
            }
        }
        SourceToastSilenceStore.unsilenceSource(appContext, source)
        return probeSourceNetwork(source, latestRealm)
    }

    /**
     * 退出哔咔或 E 站登录后：若仍有其他启用源，自动关闭已退出源避免首页反复提示未登录。
     */
    suspend fun disableSourceAfterLogout(source: Source) {
        if (source == Source.JM) return
        runCatching {
            settingsStore.update { cur ->
                val target = cur.sources[source] ?: return@update cur
                val otherEnabled = cur.sources.any { (k, v) -> k != source && v.included }
                if (!target.included || !otherEnabled) cur
                else cur.copy(sources = cur.sources + (source to target.copy(included = false)))
            }
        }
    }

    /**
     * 一次性温和迁移：针对从旧版升级上来但尚未登录哔咔或 E 站的用户，默认关闭对应未登录源（保留 JM 启用）。
     * 仅执行一次，后续用户若手动启用不会被强制改回。
     */
    private suspend fun migrateUnloggedSourcesDefaultOnce() {
        val prefs = appContext.getSharedPreferences("petalo_source_migrations_v1", Context.MODE_PRIVATE)
        if (prefs.getBoolean("unlogged_pica_eh_default_off_v1", false)) return
        val picaLogged = isSourceLoggedIn(Source.PICA)
        val ehLogged = isSourceLoggedIn(Source.EH)
        runCatching {
            settingsStore.update { cur ->
                val updated = cur.sources.toMutableMap()
                if (!picaLogged) {
                    updated[Source.PICA]?.let { updated[Source.PICA] = it.copy(included = false) }
                }
                if (!ehLogged) {
                    updated[Source.EH]?.let { updated[Source.EH] = it.copy(included = false) }
                }
                if (updated.values.none { it.included }) {
                    updated[Source.JM]?.let { updated[Source.JM] = it.copy(included = true) }
                }
                cur.copy(sources = updated)
            }
        }
        prefs.edit().putBoolean("unlogged_pica_eh_default_off_v1", true).apply()
    }

    /**
     * One-time initial bookshelf demo seed (only runs when offline demo mode is active or DB empty,
     * never overwrites real user data).
     */
    private suspend fun seedPrototypeDemoOnce() {
        val marker = File(appContext.filesDir, ".prototype_demo_seeded_v1")
        if (kotlinx.coroutines.withContext(Dispatchers.IO) { marker.exists() }) return
        // 如果已启用全部真实源，不强行发假种子请求；保留干净空书架等待用户真实收藏
        if (Source.entries.all { configStore.isRealMode(it) }) {
            kotlinx.coroutines.withContext(Dispatchers.IO) { marker.writeText("real") }
            return
        }
        try {
            val seedFavorites = listOf(
                EditionKey(Source.JM, "422866"),
                EditionKey(Source.JM, "451209"),
                EditionKey(Source.PICA, "90184a"),
                EditionKey(Source.EH, "2981041"),
            )
            val resolved = mutableMapOf<EditionKey, Long>()
            for (key in seedFavorites) {
                if (configStore.isRealMode(key.source)) continue
                val ed = runCatching { catalog.detail(key) }.getOrNull()
                if (ed != null) {
                    resolved[key] = ed.id
                    library.favorite(ed.id, true)
                }
            }
            val now = System.currentTimeMillis()
            resolved[EditionKey(Source.EH, "2981041")]?.let { id ->
                runCatching {
                    library.commit(Progress(ReadingAnchor(id, null, 63, 0.0), ReadingMode.WEBTOON, now - 10_000L, false))
                }
            }
            resolved[EditionKey(Source.JM, "422866")]?.let { id ->
                runCatching {
                    library.commit(Progress(ReadingAnchor(id, "004", 6, 0.0), ReadingMode.MANGA_RTL, now - 20_000L, false))
                }
            }
            runCatching { settingsStore.update { it.copy(grouped = false) } }
            marker.writeText("1")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
        }
    }
}
