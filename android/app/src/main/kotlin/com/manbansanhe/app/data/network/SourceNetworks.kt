package com.manbansanhe.app.data.network

import android.content.Context
import coil3.ImageLoader
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.prefs.SettingsStore
import com.manbansanhe.app.data.prefs.validateSourcePrefs
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.*
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector

private class SessionCookies : CookieJar {
    private val cookies = mutableListOf<Cookie>()

    @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (cookie in cookies) {
            this.cookies.removeAll { it.name == cookie.name && it.path == cookie.path && it.domain == cookie.domain }
            if (cookie.expiresAt > System.currentTimeMillis()) this.cookies.add(cookie)
        }
    }

    @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> {
        cookies.removeAll { it.expiresAt <= System.currentTimeMillis() }
        return cookies.filter { it.matches(url) }
    }

    @Synchronized fun clear() = cookies.clear()
}

internal class Channel(val key: ChannelKey, val prefs: SourcePrefs) {
    init {
        require(key.realm != Realm.EX || key.source == Source.EH)
        validateSourcePrefs(key.source, prefs)
    }

    private val cookies = SessionCookies()
    private val permits = Semaphore(prefs.parallel)
    private val jobs = mutableSetOf<Job>()
    private var retired = false
    private var nextStart = 0L

    val client = OkHttpClient.Builder().apply {
        dispatcher(Dispatcher().apply {
            maxRequests = prefs.parallel
            maxRequestsPerHost = prefs.parallel
        })
        connectionPool(ConnectionPool())
        cookieJar(cookies)
        followRedirects(false)
        followSslRedirects(false)
        when (val policy = prefs.proxy) {
            ProxyPolicy.FollowSystem -> ProxySelector.getDefault()?.let { proxySelector(it) }
            ProxyPolicy.Direct -> proxy(Proxy.NO_PROXY)
            is ProxyPolicy.Http -> proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(policy.host, policy.port)))
        }
        // The Phase 1 host allowlist is empty. Reject before DNS, proxies or redirects.
        addInterceptor { throw IOException("Mock 通道禁止网络连接") }
    }.build()

    suspend fun <T> limited(block: suspend () -> T): T = coroutineScope {
        val job = coroutineContext.job
        synchronized(jobs) {
            if (retired) throw CancellationException()
            jobs.add(job)
        }
        try {
            permits.withPermit {
                val wait = synchronized(jobs) {
                    val now = System.nanoTime()
                    val start = maxOf(now, nextStart)
                    nextStart = start + 1_000_000L
                    (start - now) / 1_000_000L
                }
                if (wait > 0) delay(wait)
                ensureActive()
                block().also { ensureActive() }
            }
        } finally {
            synchronized(jobs) { jobs.remove(job) }
        }
    }

    fun retire() {
        val active = synchronized(jobs) { retired = true; jobs.toList() }
        active.forEach { it.cancel() }
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
        cookies.clear()
    }
}

class SourceNetworks(
    context: Context, db: AppDatabase, private val store: SettingsStore, initial: Settings
) : SourceNetworkRegistry {
    private val app = context.applicationContext
    private val images = PrivateImages(app, db)
    private val prefs = initial.sources.toMutableMap()
    private val mutex = Mutex()
    private val channels = mutableMapOf<ChannelKey, Entry>()

    private inner class Entry(val channel: Channel) {
        val directory = File(app.cacheDir, "images/${channel.key.source}/${channel.key.realm}")
        val loader = lazy {
            LocalImageLoaderFactory(app, images, channel).create(channel.key, channel.client, directory)
        }

        fun close() {
            channel.retire()
            if (loader.isInitialized()) {
                loader.value.memoryCache?.clear()
                loader.value.diskCache?.clear()
                loader.value.shutdown()
            }
            check(directory.deleteRecursively()) { "分源缓存清理失败" }
        }
    }

    @Synchronized private fun entry(key: ChannelKey) =
        channels.getOrPut(key) { Entry(Channel(key, prefs.getValue(key.source))) }

    override fun client(key: ChannelKey) = entry(key).channel.client
    @Synchronized override fun loader(key: ChannelKey): ImageLoader = entry(key).loader.value
    override fun transform(key: ChannelKey): ImageTransform? {
        require(key.source == Source.EH || key.realm == Realm.STANDARD)
        return null
    }
    override suspend fun <T> limited(key: ChannelKey, block: suspend () -> T) = entry(key).channel.limited(block)

    suspend fun file(key: ChannelKey, page: PageRef): File {
        val e = entry(key)
        return e.channel.limited { images.resolve(e.directory, e.channel, page) }
    }

    override suspend fun configure(key: ChannelKey, prefs: SourcePrefs): Unit = mutex.withLock {
        require(key.source == Source.EH || key.realm == Realm.STANDARD)
        validateSourcePrefs(key.source, prefs)
        store.update { it.copy(sources = it.sources + (key.source to prefs)) }
        withContext(NonCancellable + Dispatchers.IO) {
            synchronized(this@SourceNetworks) {
                this@SourceNetworks.prefs[key.source] = prefs
                channels.remove(key)?.close()
            }
        }
    }

    override suspend fun clear(key: ChannelKey) = mutex.withLock {
        withContext(Dispatchers.IO) {
            synchronized(this@SourceNetworks) {
                val old = entry(key)
                channels.remove(key)
                old.close()
            }
        }
    }
}
