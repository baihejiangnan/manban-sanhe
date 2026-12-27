package com.manbansanhe.app.data.network

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 智能 DNS 偏好（默认 IPv4 优先 + DoH A 记录兜底）。
 * 用于规避国内移动 IPv6 出口对部分域名的污染/黑洞 IPv6 解析导致 10s 连接超时。
 */
object SmartDnsPrefs {
    data class SmartDnsSettings(
        val preferIpv4Only: Boolean = true,
        val dohFallback: Boolean = true,
    )

    private const val PREFS_NAME = "petalo_smart_dns_v1"
    private const val KEY_PREFER_IPV4_ONLY = "prefer_ipv4_only"
    private const val KEY_DOH_FALLBACK = "doh_fallback"

    private val _state = MutableStateFlow(SmartDnsSettings())
    val state: StateFlow<SmartDnsSettings> = _state.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _state.value = SmartDnsSettings(
            preferIpv4Only = prefs.getBoolean(KEY_PREFER_IPV4_ONLY, true),
            dohFallback = prefs.getBoolean(KEY_DOH_FALLBACK, true),
        )
    }

    fun setPreferIpv4Only(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PREFER_IPV4_ONLY, enabled).apply()
        _state.value = _state.value.copy(preferIpv4Only = enabled)
    }

    fun setDohFallback(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DOH_FALLBACK, enabled).apply()
        _state.value = _state.value.copy(dohFallback = enabled)
    }

    fun setInMemoryForTest(settings: SmartDnsSettings) {
        _state.value = settings
    }
}

private const val SMART_DNS_CACHE_TTL_MS = 5 * 60_000L
private val IPV4_LITERAL_REGEX = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
private val dohJson = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * 判断 IPv6 是否属于已知投毒/黑洞或不可用段。
 * 保留 ::1 回环地址，避免误杀本机调试。
 */
fun isPoisonedOrUnusableIpv6(address: InetAddress): Boolean {
    if (address !is Inet6Address) return false
    if (address.isLoopbackAddress) return false
    val bytes = address.address
    if (bytes.size != 16) return false
    // 2001:c73b::/32（本次报错 2001:c73b:95ef / 2001:c73b:95d0 所在段）
    if (matchesPrefix(bytes, 0x20, 0x01, 0xC7, 0x3B)) return true
    // 2001:0002::/48
    if (matchesPrefix(bytes, 0x20, 0x01, 0x00, 0x02, 0x00, 0x00)) return true
    // 0100::/64（RFC 6666 discard-only）
    if (matchesPrefix(bytes, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)) return true
    // 2001:0db8::/32（文档保留段）
    if (matchesPrefix(bytes, 0x20, 0x01, 0x0D, 0xB8)) return true
    if (address.isAnyLocalAddress || address.isLinkLocalAddress ||
        address.isMulticastAddress || address.isSiteLocalAddress
    ) return true
    return false
}

private fun matchesPrefix(bytes: ByteArray, vararg prefix: Int): Boolean {
    if (bytes.size < prefix.size) return false
    for (i in prefix.indices) {
        if ((bytes[i].toInt() and 0xFF) != prefix[i]) return false
    }
    return true
}

/**
 * 过滤污染 IPv6 并将 IPv4 排在前面。
 * preferIpv4Only 且存在至少一个 IPv4 时仅返回 IPv4，彻底避免移动 IPv6 出口卡死 10 秒。
 */
fun filterAndOrderAddresses(
    raw: List<InetAddress>,
    preferIpv4Only: Boolean,
): List<InetAddress> {
    val ipv4 = raw.filterIsInstance<Inet4Address>().distinct()
    val ipv6 = raw.filterIsInstance<Inet6Address>()
        .filterNot(::isPoisonedOrUnusableIpv6)
        .distinct()
    if (preferIpv4Only && ipv4.isNotEmpty()) return ipv4
    return if (ipv4.isEmpty()) ipv6 else ipv4 + ipv6
}

/**
 * 解析标准 DoH JSON（例如阿里/Cloudflare 的 dns-json 响应），仅提取合法公网 A 记录。
 */
fun parseDohJsonARecords(jsonBody: String): List<String> = runCatching {
    val root = dohJson.parseToJsonElement(jsonBody) as? JsonObject ?: return emptyList()
    val answers = root["Answer"] as? JsonArray ?: return emptyList()
    val out = LinkedHashSet<String>()
    for (el in answers) {
        val obj = el as? JsonObject ?: continue
        val type = (obj["type"] as? JsonPrimitive)?.intOrNull ?: continue
        if (type != 1) continue
        val data = (obj["data"] as? JsonPrimitive)?.contentOrNull?.trim() ?: continue
        if (isUsableIpv4Literal(data)) out.add(data)
    }
    out.toList()
}.getOrDefault(emptyList())

private fun isUsableIpv4Literal(value: String): Boolean {
    val match = IPV4_LITERAL_REGEX.matchEntire(value) ?: return false
    val parts = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
    if (parts.any { it !in 0..255 }) return false
    if (parts.all { it == 0 }) return false
    if (parts[0] == 127) return false
    return true
}

/**
 * 智能 DNS：系统解析结果过滤污染 IPv6 并优先 IPv4；当缺少可用 IPv4 时用 DoH A 记录兜底。
 */
object SmartIpv4Dns : Dns {
    private data class CachedLookup(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long,
    )

    private val cache = ConcurrentHashMap<String, CachedLookup>()

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .callTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    private val dohEndpoints = listOf(
        "https://223.5.5.5/resolve",
        "https://1.1.1.1/dns-query",
    )

    override fun lookup(hostname: String): List<InetAddress> {
        val host = hostname.trim()
        if (host.isEmpty()) return Dns.SYSTEM.lookup(hostname)
        if (isIpLiteral(host) || host.equals("localhost", ignoreCase = true)) {
            return Dns.SYSTEM.lookup(host)
        }

        val cacheKey = host.lowercase()
        val now = System.currentTimeMillis()
        cache[cacheKey]?.takeIf { it.expiresAtMs > now && it.addresses.isNotEmpty() }?.let {
            return it.addresses
        }

        val settings = SmartDnsPrefs.state.value
        val systemRaw = runCatching { Dns.SYSTEM.lookup(host) }.getOrDefault(emptyList())
        val filtered = filterAndOrderAddresses(systemRaw, settings.preferIpv4Only)
        if (filtered.any { it is Inet4Address }) {
            cache[cacheKey] = CachedLookup(filtered, now + SMART_DNS_CACHE_TTL_MS)
            return filtered
        }

        if (settings.dohFallback) {
            val viaDoh = queryDohForIpv4(host)
            if (viaDoh.isNotEmpty()) {
                cache[cacheKey] = CachedLookup(viaDoh, now + SMART_DNS_CACHE_TTL_MS)
                return viaDoh
            }
        }

        if (filtered.isNotEmpty()) return filtered
        throw UnknownHostException("无法解析 $host（已过滤污染 IPv6）")
    }

    private fun queryDohForIpv4(hostname: String): List<InetAddress> {
        val encoded = runCatching { URLEncoder.encode(hostname, "UTF-8") }.getOrDefault(hostname)
        for (endpoint in dohEndpoints) {
            val body = runCatching {
                val req = Request.Builder()
                    .url("$endpoint?name=$encoded&type=A")
                    .header("Accept", "application/dns-json")
                    .get()
                    .build()
                dohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body?.string()
                }
            }.getOrNull() ?: continue
            val records = parseDohJsonARecords(body)
            if (records.isEmpty()) continue
            val addresses = records.mapNotNull { ip ->
                runCatching { InetAddress.getByName(ip) }.getOrNull()
            }.filterIsInstance<Inet4Address>()
            if (addresses.isNotEmpty()) return addresses.distinct()
        }
        return emptyList()
    }

    private fun isIpLiteral(host: String): Boolean =
        host.contains(':') || IPV4_LITERAL_REGEX.matches(host)
}
