package com.manbansanhe.app.di

import android.content.Context
import com.manbansanhe.app.contract.AppDisguiseManager
import com.manbansanhe.app.contract.AppLockManager
import com.manbansanhe.app.contract.BackupService
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Progress
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.ScreenSecurityPolicy
import java.io.File
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.VolumeInterceptor
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.network.SourceNetworks
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import com.manbansanhe.app.data.repository.ShelfRepository
import com.manbansanhe.app.data.source.mock.MockEhSource
import com.manbansanhe.app.data.source.mock.MockJmSource
import com.manbansanhe.app.data.source.mock.MockPicaSource
import com.manbansanhe.app.engine.backup.DefaultBackupService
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.runBlocking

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
    private var warmedUp: Boolean = false

    // 2. Business & data layer (lazy — touched ONLY after initial lockVault check!)
    val db: AppDatabase by lazy { AppDatabase.open(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }

    private val initialSettings: Settings by lazy {
        runBlocking(Dispatchers.IO) {
            settingsStore.settings.first().also { latestRealm = it.realm }
        }
    }

    val networks: SourceNetworks by lazy {
        SourceNetworks(appContext, db, settingsStore, initialSettings)
    }

    val library: LibraryRepository by lazy { LibraryRepository(db) }

    val catalog: CatalogRepository by lazy {
        CatalogRepository(
            db = db,
            library = library,
            adapters = listOf(
                MockJmSource(appContext),
                MockPicaSource(appContext),
                MockEhSource(appContext),
            ),
            network = networks,
            realm = { latestRealm },
        )
    }

    val shelf: ShelfRepository by lazy { ShelfRepository(db, library) }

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

    val backup: BackupService by lazy {
        DefaultBackupService(
            context = appContext,
            db = db,
            catalog = catalog,
            library = library,
            settingsStore = settingsStore,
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

    private val warmUpMutex = Mutex()

    suspend fun warmUpAfterLockCheck() {
        if (warmedUp) return
        warmUpMutex.withLock {
            if (warmedUp) return
            try {
                val s = settingsStore.settings.first()
                latestRealm = s.realm
                disguise.reconcile()
                downloads.recoverOnStart()
                seedPrototypeDemoOnce()
                warmedUp = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Leave warmedUp = false so next foreground/Activity launch can retry cleanly
            }
        }
    }

    /**
     * One-time prototype visual parity seed (strictly AFTER initial lockVault check!):
     * Populates Bookshelf favorites, reading history, and comments matching 漫瓣三合-A探索版.html
     * so first launch is immediately rich and inspectable; never re-seeds after user clears.
     */
    private suspend fun seedPrototypeDemoOnce() {
        val marker = File(appContext.filesDir, ".prototype_demo_seeded_v1")
        if (marker.exists()) return
        try {
            val seedFavorites = listOf(
                EditionKey(Source.JM, "422866"),
                EditionKey(Source.JM, "451209"),
                EditionKey(Source.JM, "460012"),
                EditionKey(Source.JM, "471190"),
                EditionKey(Source.JM, "489211"),
                EditionKey(Source.JM, "492104"),
                EditionKey(Source.JM, "501288"),
                EditionKey(Source.JM, "504910"),
                EditionKey(Source.JM, "511092"),
                EditionKey(Source.JM, "tide"),
                EditionKey(Source.PICA, "90184a"),
                EditionKey(Source.PICA, "61820f"),
                EditionKey(Source.PICA, "55210e"),
                EditionKey(Source.PICA, "69120d"),
                EditionKey(Source.EH, "2981041"),
                EditionKey(Source.EH, "3150091"),
                EditionKey(Source.EH, "tide"),
            )
            val resolved = mutableMapOf<EditionKey, Long>()
            for (key in seedFavorites) {
                val ed = runCatching { catalog.detail(key) }.getOrNull()
                if (ed != null) {
                    resolved[key] = ed.id
                    library.favorite(ed.id, true)
                }
            }
            val now = System.currentTimeMillis()
            // Seed prototype reading history matching 漫瓣三合-A探索版.html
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
            resolved[EditionKey(Source.JM, "451209")]?.let { id ->
                runCatching {
                    library.commit(Progress(ReadingAnchor(id, "002", 11, 0.0), ReadingMode.WEBTOON, now - 30_000L, false))
                }
            }
            resolved[EditionKey(Source.JM, "tide")]?.let { id ->
                runCatching {
                    library.commit(Progress(ReadingAnchor(id, "001", 0, 0.0), ReadingMode.WEBTOON, now - 40_000L, false))
                }
            }
            // Seed the 3 prototype comments in Mine -> 我的评论
            resolved[EditionKey(Source.JM, "451209")]?.let { shelf.comment(it, "这话的森林色调好漂亮，结尾的留白刚刚好。") }
            resolved[EditionKey(Source.PICA, "90184a")]?.let { shelf.comment(it, "雨夜这几页很适合用条漫模式看。") }
            resolved[EditionKey(Source.EH, "2981041")]?.let { shelf.comment(it, "很喜欢夏日祭那张跨页。") }

            // Enable grouped bookshelf display matching prototype default
            runCatching { settingsStore.update { it.copy(grouped = true) } }
            marker.writeText("1")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
        }
    }
}
