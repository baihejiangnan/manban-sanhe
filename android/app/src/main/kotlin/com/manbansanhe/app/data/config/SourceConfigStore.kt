package com.manbansanhe.app.data.config

import android.content.Context
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class EhRouteConfig(
    val standardHost: String = "e-hentai.org",
    val exHost: String = "exhentai.org",
    val apiUrl: String = "https://api.e-hentai.org/api.php",
    val viewModeParam: String = "dm_e",
    val allowedHostSuffixes: List<String> = listOf(
        "e-hentai.org",
        "exhentai.org",
        "ehgt.org",
        "hath.network",
    ),
)

@Serializable
data class JmRouteConfig(
    val apiDomains: List<String> = listOf(
        "www.cdnutc.cc",
        "www.cdngwc.net",
        "www.cdngwc.club",
        "www.cdnutc.me",
        "www.cdnutc.club",
    ),
    val imageDomains: List<String> = listOf(
        "cdn-msp.jmdanjonproxy.vip",
        "cdn-msp2.jmdanjonproxy.vip",
        "cdn-msp.jmdanjonproxy.xyz",
        "cdn-msp12.jmdanjonproxy.xyz",
        "cdn-msp.jmapiproxy3.cc",
        "cdn-msp2.jmapiproxy3.cc",
        "cdn-msp.jmapiproxy1.cc",
        "cdn-msp.jmapiproxy2.cc",
    ),
    val appVersion: String = "2.1.15",
    val appSecret: String = "185Hcomic3PAPP7R",
    val dataSecret: String = "185Hcomic3PAPP7R",
    val scrambleId: Long = 220980L,
    val scrambleNewId: Long = 268850L,
    val scrambleLatestId: Long = 421926L,
    val allowedHostSuffixes: List<String> = listOf(
        "cdnutc.club",
        "cdnutc.cc",
        "cdnutc.me",
        "cdngwc.net",
        "cdngwc.club",
        "jmdanjonproxy.vip",
        "jmdanjonproxy.xyz",
        "jmapiproxy1.cc",
        "jmapiproxy2.cc",
        "jmapiproxy3.cc",
        "cdnmhwscc.vip",
        "cdnblackmyth.club",
        "cdnbea.cc",
        "cdnzack.cc",
        "jm-comic.cc",
        "18comic.vip",
        "18comic.org",
    ),
)

@Serializable
data class PicaRouteConfig(
    val apiBaseUrl: String = "https://picaapi.picacomic.com",
    val apiKey: String = "C69BAF41DA5ABD1FFEDC6D2FEA56B",
    val hmacSecret: String = "~d}\$Q7\$eIni=V)9\\RK/P.RM4;9[7|@/CA}b~OW!3?EV`:<>M7pddUBL5n|0/*Cn",
    val appVersion: String = "2.2.1.3.3.4",
    val appBuildVersion: String = "45",
    val appUuid: String = "defaultUuid",
    val appPlatform: String = "android",
    val channels: List<String> = listOf("1", "2", "3"),
    val allowedHostSuffixes: List<String> = listOf(
        "picacomic.com",
        "picacomic.net",
        "wikawika.xyz",
        "picaapi.picacomic.com",
        "img.picacomic.com",
        "storage1.picacomic.com",
        "storage-b.picacomic.com",
        "s3.picacomic.com",
    ),
)

@Serializable
data class SourceConfigBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val updatedAt: Long = 0L,
    val eh: EhRouteConfig = EhRouteConfig(),
    val jm: JmRouteConfig = JmRouteConfig(),
    val pica: PicaRouteConfig = PicaRouteConfig(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
    }
}

data class RouteProbeResult(
    val source: Source,
    val host: String,
    val reachable: Boolean,
    val latencyMs: Long,
    val detail: String,
)

/**
 * 线路配置纯算法：可独立于 Android Context 做 JVM 单元测试。
 */
object RouteConfigAlgorithms {
    private val HOST_REGEX = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    fun normalizeHost(raw: String): String? {
        var value = raw.trim()
        if (value.isEmpty()) return null
        value = value.replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")
        value = value.substringBefore('/').substringBefore('?').substringBefore('#')
        value = value.trim().trimEnd('/').trim().lowercase()
        if (value.isEmpty() || !value.contains('.') || value.any { it.isWhitespace() }) return null
        if (!HOST_REGEX.matches(value)) return null
        return value
    }

    fun promoteDomain(domains: List<String>, preferred: String): List<String> {
        val result = mutableListOf<String>()
        val seen = HashSet<String>()
        val normalizedPreferred = normalizeHost(preferred)
        if (normalizedPreferred != null && seen.add(normalizedPreferred)) {
            result.add(normalizedPreferred)
        }
        for (raw in domains) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val key = trimmed.lowercase()
            if (seen.add(key)) result.add(trimmed)
        }
        return result
    }

    fun reorderDomainsByLatency(domains: List<String>, latencyByHost: Map<String, Long>): List<String> {
        val latency = HashMap<String, Long>()
        for ((host, ms) in latencyByHost) {
            val norm = normalizeHost(host) ?: host.trim().lowercase()
            if (norm.isNotEmpty()) latency[norm] = ms
        }
        val seen = HashSet<String>()
        val unique = mutableListOf<String>()
        for (raw in domains) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            if (seen.add(trimmed.lowercase())) unique.add(trimmed)
        }
        val reachable = mutableListOf<String>()
        val unreachable = mutableListOf<String>()
        for (domain in unique) {
            val key = normalizeHost(domain) ?: domain.lowercase()
            if (latency.containsKey(key)) reachable.add(domain) else unreachable.add(domain)
        }
        val sortedReachable = reachable.sortedBy { domain ->
            latency[normalizeHost(domain) ?: domain.lowercase()] ?: Long.MAX_VALUE
        }
        return sortedReachable + unreachable
    }

    fun mergeRemoteWithBuiltIn(
        remote: SourceConfigBundle,
        builtIn: SourceConfigBundle = SourceConfigBundle(),
    ): SourceConfigBundle {
        fun mergeHosts(primary: List<String>, fallback: List<String>): List<String> {
            val out = mutableListOf<String>()
            val seen = HashSet<String>()
            for (raw in primary + fallback) {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) continue
                if (seen.add(trimmed.lowercase())) out.add(trimmed)
            }
            return out
        }
        fun mergeExact(primary: List<String>, fallback: List<String>): List<String> {
            val out = mutableListOf<String>()
            val seen = HashSet<String>()
            for (raw in primary + fallback) {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) continue
                if (seen.add(trimmed)) out.add(trimmed)
            }
            return out
        }
        val mergedEh = remote.eh.copy(
            allowedHostSuffixes = mergeHosts(remote.eh.allowedHostSuffixes, builtIn.eh.allowedHostSuffixes),
        )
        val mergedJm = remote.jm.copy(
            apiDomains = mergeHosts(remote.jm.apiDomains, builtIn.jm.apiDomains),
            imageDomains = mergeHosts(remote.jm.imageDomains, builtIn.jm.imageDomains),
            allowedHostSuffixes = mergeHosts(remote.jm.allowedHostSuffixes, builtIn.jm.allowedHostSuffixes),
        )
        val mergedPica = remote.pica.copy(
            allowedHostSuffixes = mergeHosts(remote.pica.allowedHostSuffixes, builtIn.pica.allowedHostSuffixes),
            channels = mergeExact(remote.pica.channels, builtIn.pica.channels),
        )
        return remote.copy(
            schemaVersion = maxOf(remote.schemaVersion, builtIn.schemaVersion, SourceConfigBundle.CURRENT_SCHEMA_VERSION),
            updatedAt = if (remote.updatedAt > 0L) remote.updatedAt else builtIn.updatedAt,
            eh = mergedEh,
            jm = mergedJm,
            pica = mergedPica,
        )
    }
}

fun normalizeHost(raw: String): String? = RouteConfigAlgorithms.normalizeHost(raw)
fun promoteDomain(domains: List<String>, preferred: String): List<String> =
    RouteConfigAlgorithms.promoteDomain(domains, preferred)
fun reorderDomainsByLatency(domains: List<String>, latencyByHost: Map<String, Long>): List<String> =
    RouteConfigAlgorithms.reorderDomainsByLatency(domains, latencyByHost)
fun mergeRemoteWithBuiltIn(
    remote: SourceConfigBundle,
    builtIn: SourceConfigBundle = SourceConfigBundle(),
): SourceConfigBundle = RouteConfigAlgorithms.mergeRemoteWithBuiltIn(remote, builtIn)

data class RouteOptimizationSummary(
    val results: List<RouteProbeResult>,
    val jmBestApi: String?,
    val jmBestImage: String?,
    val jmBestImageMs: Long?,
    val optimizedApplied: Boolean,
)

/**
 * 外置热配置存储：
 * - 所有三源域名、API 版本号、签名/加密参数均抽离为可持久化与远端覆盖的 JSON 配置；
 * - 管理每个源「真实站点 / 离线演示」模式开关（默认开启真实站点，无代理环境可随时切回演示）。
 */
class SourceConfigStore(context: Context) {
    private val app = context.applicationContext
    private val configFile = File(app.filesDir, "source_config_v1.json")
    private val prefs = app.getSharedPreferences("petalo_source_modes_v1", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _config = MutableStateFlow(loadPersistedConfig())
    val config: StateFlow<SourceConfigBundle> = _config.asStateFlow()

    private val _realSourceEnabled = MutableStateFlow(loadSourceModes())
    val realSourceEnabled: StateFlow<Map<Source, Boolean>> = _realSourceEnabled.asStateFlow()

    fun current(): SourceConfigBundle = _config.value

    fun isRealMode(source: Source): Boolean = _realSourceEnabled.value[source] ?: true

    fun setRealMode(source: Source, enabled: Boolean) {
        val next = _realSourceEnabled.value + (source to enabled)
        _realSourceEnabled.value = next
        prefs.edit().putBoolean("real_${source.name.lowercase()}", enabled).apply()
    }

    fun resolveEhHost(realm: Realm): String =
        if (realm == Realm.EX) current().eh.exHost else current().eh.standardHost

    fun resolveJmApiDomain(routeName: String?): String {
        val list = current().jm.apiDomains
        if (routeName != null && routeName.contains(".")) return routeName.removePrefix("https://").removePrefix("http://").trimEnd('/')
        val idx = when (routeName?.trim()) {
            "分流 2", "route2", "2" -> 1
            "分流 3", "route3", "3" -> 2
            "分流 4", "route4", "4" -> 3
            else -> 0
        }
        return list.getOrElse(idx) { list.first() }
    }

    fun resolveJmImageDomain(routeName: String?): String {
        val list = current().jm.imageDomains
        if (routeName != null && routeName.contains(".")) return routeName.removePrefix("https://").removePrefix("http://").trimEnd('/')
        val idx = when (routeName?.trim()) {
            "图域 2", "img2", "2" -> 1
            "图域 3", "img3", "3" -> 2
            "图域 4", "img4", "4" -> 3
            else -> 0
        }
        return list.getOrElse(idx) { list.first() }
    }

    fun resolvePicaChannel(routeName: String?): String = when (routeName?.trim()) {
        "分流 2", "2", "channel2" -> "2"
        "分流 3", "3", "channel3" -> "3"
        else -> "1"
    }

    fun isHostAllowed(key: ChannelKey, host: String): Boolean {
        val h = host.lowercase().trim()
        if (h.isEmpty()) return false
        val cfg = current()
        return when (key.source) {
            Source.EH -> {
                // E-Hentai / ExHentai image nodes can be H@H IP or *.hath.network hosts
                val isIp = h.all { it.isDigit() || it == '.' || it == ':' }
                isIp || cfg.eh.allowedHostSuffixes.any { suffix ->
                    h == suffix || h.endsWith(".$suffix")
                }
            }
            Source.JM -> {
                val extra = cfg.jm.apiDomains + cfg.jm.imageDomains + cfg.jm.allowedHostSuffixes
                extra.any { domain ->
                    val d = domain.lowercase().removePrefix("www.")
                    h == d || h.endsWith(".$d") || h == domain.lowercase()
                }
            }
            Source.PICA -> {
                val baseHost = cfg.pica.apiBaseUrl
                    .removePrefix("https://").removePrefix("http://").substringBefore('/').lowercase()
                val all = cfg.pica.allowedHostSuffixes + baseHost
                all.any { suffix -> h == suffix || h.endsWith(".$suffix") } ||
                    // PicACG image CDNs frequently use third-party S3/storage hosts returned in JSON media.fileServer
                    h.contains("pica") || h.contains("wikawika") || h.contains("amazonaws") || h.contains("cloudfront") || h.contains("bika")
            }
        }
    }

    fun lastRemoteConfigUrl(): String = prefs.getString(KEY_REMOTE_CONFIG_URL, "").orEmpty()

    private fun saveRemoteConfigUrl(url: String) {
        prefs.edit().putString(KEY_REMOTE_CONFIG_URL, url).apply()
    }

    fun isCustomOverrideActive(): Boolean = configFile.isFile && _config.value.updatedAt > 0L

    fun registerJmImageDomain(rawHost: String): Boolean {
        val host = normalizeHost(rawHost) ?: return false
        val cur = current()
        val jm = cur.jm
        val firstMatches = jm.imageDomains.firstOrNull()?.equals(host, ignoreCase = true) == true
        val hasExactSuffix = jm.allowedHostSuffixes.any { it.equals(host, ignoreCase = true) }
        if (firstMatches && hasExactSuffix) return false
        val next = cur.copy(
            updatedAt = System.currentTimeMillis(),
            jm = jm.copy(
                imageDomains = promoteDomain(jm.imageDomains, host),
                allowedHostSuffixes = if (hasExactSuffix) jm.allowedHostSuffixes else jm.allowedHostSuffixes + host,
            ),
        )
        persistConfig(next)
        return true
    }

    fun applyOptimizedJmDomains(bestApiDomains: List<String>, bestImageDomains: List<String>): Boolean {
        val cur = current()
        val newApi = combineHosts(bestApiDomains, cur.jm.apiDomains)
        val newImage = combineHosts(bestImageDomains, cur.jm.imageDomains)
        if (newApi == cur.jm.apiDomains && newImage == cur.jm.imageDomains) return false
        val next = cur.copy(
            updatedAt = System.currentTimeMillis(),
            jm = cur.jm.copy(apiDomains = newApi, imageDomains = newImage),
        )
        persistConfig(next)
        return true
    }

    fun resetToBuiltIn(): SourceConfigBundle {
        runCatching { if (configFile.exists()) configFile.delete() }
        val builtIn = SourceConfigBundle()
        _config.value = builtIn
        return builtIn
    }

    suspend fun updateFromJson(rawJson: String): Result<SourceConfigBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = json.decodeFromString<SourceConfigBundle>(rawJson)
            val merged = mergeRemoteWithBuiltIn(parsed).copy(updatedAt = System.currentTimeMillis())
            require(merged.jm.apiDomains.isNotEmpty() && merged.jm.imageDomains.isNotEmpty()) {
                "JM 域名配置不能为空"
            }
            persistConfig(merged)
            merged
        }
    }

    suspend fun updateFromUrl(url: String, client: OkHttpClient): Result<SourceConfigBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
                "仅支持 http/https 配置链接"
            }
            val fetchClient = client.newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(12, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder().url(trimmed).get().build()
            val raw = fetchClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("配置拉取失败 HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val result = updateFromJson(raw)
            val bundle = result.getOrThrow()
            saveRemoteConfigUrl(trimmed)
            bundle
        }
    }

    suspend fun probeAll(
        realm: Realm,
        clientFor: (ChannelKey) -> OkHttpClient,
    ): List<RouteProbeResult> = probeAndOptimizeAll(realm, clientFor).results

    /**
     * 对单个数据源执行轻量网络环境探测（4 秒连接超时），供登录自动启用或「线路与代理」体检使用。
     */
    suspend fun probeSource(
        source: Source,
        realm: Realm,
        clientFor: (ChannelKey) -> OkHttpClient,
    ): RouteProbeResult = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val cfg = current()
        when (source) {
            Source.JM -> {
                val host = cfg.jm.apiDomains.mapNotNull { normalizeHost(it) }.firstOrNull()
                    ?: "www.cdnmhwscc.vip"
                probeSingleSource(
                    source = Source.JM,
                    key = ChannelKey(Source.JM, Realm.STANDARD),
                    url = "https://$host/",
                    host = host,
                    clientFor = clientFor,
                )
            }
            Source.PICA -> {
                val host = normalizeHost(cfg.pica.apiBaseUrl)
                    ?: cfg.pica.apiBaseUrl.substringAfter("://").substringBefore('/')
                probeSingleSource(
                    source = Source.PICA,
                    key = ChannelKey(Source.PICA, Realm.STANDARD),
                    url = cfg.pica.apiBaseUrl.trimEnd('/') + "/",
                    host = host,
                    clientFor = clientFor,
                )
            }
            Source.EH -> {
                val ehHost = resolveEhHost(realm)
                probeSingleSource(
                    source = Source.EH,
                    key = ChannelKey(Source.EH, realm),
                    url = "https://$ehHost/",
                    host = ehHost,
                    clientFor = clientFor,
                )
            }
        }
    }

    suspend fun probeAndOptimizeAll(
        realm: Realm,
        clientFor: (ChannelKey) -> OkHttpClient,
        onBeforeJmProbe: (suspend () -> Unit)? = null,
    ): RouteOptimizationSummary {
        if (onBeforeJmProbe != null) {
            runCatching { withTimeout(5_000L) { onBeforeJmProbe.invoke() } }
        }
        val cfg = current()
        return coroutineScope {
            val jmDeferred = async(Dispatchers.IO) { probeAndOptimizeJm(cfg, clientFor) }
            val picaDeferred = async(Dispatchers.IO) {
                probeSingleSource(
                    source = Source.PICA,
                    key = ChannelKey(Source.PICA, Realm.STANDARD),
                    url = cfg.pica.apiBaseUrl.trimEnd('/') + "/",
                    host = normalizeHost(cfg.pica.apiBaseUrl) ?: cfg.pica.apiBaseUrl.substringAfter("://").substringBefore('/'),
                    clientFor = clientFor,
                )
            }
            val ehDeferred = async(Dispatchers.IO) {
                val ehHost = resolveEhHost(realm)
                probeSingleSource(
                    source = Source.EH,
                    key = ChannelKey(Source.EH, realm),
                    url = "https://$ehHost/",
                    host = ehHost,
                    clientFor = clientFor,
                )
            }
            val jm = jmDeferred.await()
            val pica = picaDeferred.await()
            val eh = ehDeferred.await()
            RouteOptimizationSummary(
                results = listOf(jm.result, pica, eh),
                jmBestApi = jm.bestApi,
                jmBestImage = jm.bestImage,
                jmBestImageMs = jm.bestImageMs,
                optimizedApplied = jm.applied,
            )
        }
    }

    private data class JmOptimizationOutcome(
        val result: RouteProbeResult,
        val bestApi: String?,
        val bestImage: String?,
        val bestImageMs: Long?,
        val applied: Boolean,
    )

    private data class HostProbe(
        val host: String,
        val reachable: Boolean,
        val latencyMs: Long,
        val detail: String,
    )

    private fun shortProbeClient(client: OkHttpClient): OkHttpClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    private suspend fun probeSingleSource(
        source: Source,
        key: ChannelKey,
        url: String,
        host: String,
        clientFor: (ChannelKey) -> OkHttpClient,
    ): RouteProbeResult {
        if (!isRealMode(source)) {
            return RouteProbeResult(source, "离线演示", true, 0L, "演示模式")
        }
        val start = System.nanoTime()
        return try {
            val req = Request.Builder().url(url).head().build()
            shortProbeClient(clientFor(key)).newCall(req).execute().use { resp ->
                val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                RouteProbeResult(source, host, resp.code in 200..499, ms, "HTTP ${resp.code}")
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            RouteProbeResult(source, host, false, ms, e.message ?: "连接失败")
        }
    }

    private suspend fun probeAndOptimizeJm(
        cfg: SourceConfigBundle,
        clientFor: (ChannelKey) -> OkHttpClient,
    ): JmOptimizationOutcome {
        if (!isRealMode(Source.JM)) {
            return JmOptimizationOutcome(
                result = RouteProbeResult(Source.JM, "离线演示", true, 0L, "演示模式"),
                bestApi = null,
                bestImage = null,
                bestImageMs = null,
                applied = false,
            )
        }
        val key = ChannelKey(Source.JM, Realm.STANDARD)
        val client = shortProbeClient(clientFor(key))
        val apiHosts = cfg.jm.apiDomains.mapNotNull { normalizeHost(it) }.distinct().take(5)
        val imageHosts = cfg.jm.imageDomains.mapNotNull { normalizeHost(it) }.distinct().take(6)
        return coroutineScope {
            val apiDeferred = apiHosts.map { host ->
                async(Dispatchers.IO) { probeHost(host, "https://$host/", client) }
            }
            val imageDeferred = imageHosts.map { host ->
                async(Dispatchers.IO) { probeHost(host, "https://$host/", client) }
            }
            val apiProbes = apiDeferred.awaitAll()
            val imageProbes = imageDeferred.awaitAll()
            val apiLatency = apiProbes.filter { it.reachable }.associate { it.host to it.latencyMs }
            val imageLatency = imageProbes.filter { it.reachable }.associate { it.host to it.latencyMs }
            val orderedApi = reorderDomainsByLatency(apiHosts, apiLatency)
            val orderedImage = reorderDomainsByLatency(imageHosts, imageLatency)
            val bestApiProbe = apiProbes.filter { it.reachable }.minByOrNull { it.latencyMs }
            val bestImageProbe = imageProbes.filter { it.reachable }.minByOrNull { it.latencyMs }
            val applied = if (apiHosts.isNotEmpty() || imageHosts.isNotEmpty()) {
                applyOptimizedJmDomains(orderedApi, orderedImage)
            } else {
                false
            }
            val bestApiHost = bestApiProbe?.host ?: apiHosts.firstOrNull().orEmpty()
            val detail = buildString {
                if (bestApiProbe == null) {
                    append("所有 API 节点不可达")
                } else {
                    append(if (applied) "已自动优选并持久化" else "顺序保持")
                    append(" · 最快 API ${bestApiProbe.latencyMs}ms")
                }
                if (bestImageProbe != null) {
                    append(" · 图床 ${bestImageProbe.host} (${bestImageProbe.latencyMs}ms)")
                } else if (imageHosts.isNotEmpty()) {
                    append(" · 图床节点不可达")
                }
            }
            JmOptimizationOutcome(
                result = RouteProbeResult(
                    source = Source.JM,
                    host = bestApiHost.ifEmpty { "未知节点" },
                    reachable = bestApiProbe != null,
                    latencyMs = bestApiProbe?.latencyMs ?: 0L,
                    detail = detail,
                ),
                bestApi = bestApiProbe?.host,
                bestImage = bestImageProbe?.host,
                bestImageMs = bestImageProbe?.latencyMs,
                applied = applied,
            )
        }
    }

    private fun probeHost(host: String, url: String, client: OkHttpClient): HostProbe {
        val start = System.nanoTime()
        return try {
            val req = Request.Builder().url(url).head().build()
            client.newCall(req).execute().use { resp ->
                val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                HostProbe(host, resp.code in 200..499, ms, "HTTP ${resp.code}")
            }
        } catch (e: Throwable) {
            val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            HostProbe(host, false, ms, e.message ?: "连接失败")
        }
    }

    private fun combineHosts(primary: List<String>, fallback: List<String>): List<String> {
        val out = mutableListOf<String>()
        val seen = HashSet<String>()
        for (raw in primary + fallback) {
            val host = normalizeHost(raw) ?: continue
            if (seen.add(host.lowercase())) out.add(host)
        }
        return out
    }

    private fun persistConfig(bundle: SourceConfigBundle) {
        configFile.writeText(json.encodeToString(bundle))
        _config.value = bundle
    }

    private fun loadPersistedConfig(): SourceConfigBundle {
        return runCatching {
            if (configFile.isFile) {
                val parsed = json.decodeFromString<SourceConfigBundle>(configFile.readText())
                if (parsed.schemaVersion < SourceConfigBundle.CURRENT_SCHEMA_VERSION) {
                    SourceConfigBundle()
                } else {
                    parsed
                }
            } else {
                SourceConfigBundle()
            }
        }.getOrDefault(SourceConfigBundle())
    }

    private fun loadSourceModes(): Map<Source, Boolean> = Source.entries.associateWith { src ->
        // 默认先保持真实站点开启；测试或离线可随时切换
        prefs.getBoolean("real_${src.name.lowercase()}", true)
    }

    private companion object {
        const val KEY_REMOTE_CONFIG_URL = "remote_config_url"
    }
}
