package com.manbansanhe.app.data.extras

import android.content.Context
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceNetworkRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class EhTagDictCache(
    val updatedAt: Long = 0L,
    val entries: Map<String, String> = emptyMap(),
)

data class EhTagDictState(
    val enabled: Boolean = true,
    val entryCount: Int = 0,
    val updatedAt: Long = 0L,
    val syncing: Boolean = false,
    val error: String? = null,
)

data class TranslatedTagMatch(
    val namespace: String,
    val rawName: String,
    val zhName: String,
) {
    fun toEhQueryToken(): String = if (namespace.isNotBlank()) "$namespace:\"$rawName\$\"" else "\"$rawName\$\""
}

/**
 * E站动态中文标签词库（零硬编码静态标签红线）：
 * - 按需从开源 EhTagTranslation/Database Release 拉取 db.text.json 并精简落盘至应用私有目录；
 * - 未下载或用户关闭时静默回退英文原标签，绝不在安装包或源码中写死标签表。
 */
class EhTagTranslator(
    context: Context,
    private val networks: SourceNetworkRegistry,
) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("petalo_eh_tag_dict_v1", Context.MODE_PRIVATE)
    private val cacheFile = File(app.filesDir, "eh_tag_zh_v1.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    private var entries: Map<String, String> = emptyMap()

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<EhTagDictState> = _state.asStateFlow()

    private fun loadInitial(): EhTagDictState {
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val cached = if (cacheFile.isFile) {
            runCatching { json.decodeFromString<EhTagDictCache>(cacheFile.readText()) }.getOrNull()
        } else {
            null
        }
        entries = cached?.entries.orEmpty()
        return EhTagDictState(
            enabled = enabled,
            entryCount = entries.size,
            updatedAt = cached?.updatedAt ?: 0L,
            syncing = false,
            error = null,
        )
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun clearCache() {
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
        entries = emptyMap()
        _state.value = _state.value.copy(entryCount = 0, updatedAt = 0L, error = null)
    }

    fun translate(namespace: String?, rawName: String): String {
        if (!_state.value.enabled || entries.isEmpty()) return rawName
        val cleanRaw = rawName.trim().lowercase()
        val ns = namespace?.trim()?.lowercase().orEmpty()
        if (ns.isNotEmpty()) {
            entries["$ns:$cleanRaw"]?.let { return it }
        }
        entries[cleanRaw]?.let { return it }
        return rawName
    }

    fun translateWithNamespace(namespace: String?, rawName: String): String {
        val zh = translate(namespace, rawName)
        if (!_state.value.enabled || namespace.isNullOrBlank()) return zh
        val nsLabel = translateNamespace(namespace)
        return "$nsLabel:$zh"
    }

    fun reverseSearch(query: String, limit: Int = 12): List<TranslatedTagMatch> {
        val q = query.trim().lowercase()
        if (!_state.value.enabled || q.isEmpty() || entries.isEmpty()) return emptyList()
        val exact = mutableListOf<TranslatedTagMatch>()
        val contains = mutableListOf<TranslatedTagMatch>()
        for ((key, zh) in entries) {
            val idx = key.indexOf(':')
            if (idx <= 0 || idx >= key.lastIndex) continue
            val ns = key.substring(0, idx)
            val raw = key.substring(idx + 1)
            val zhLower = zh.lowercase()
            when {
                zhLower == q || raw == q -> exact.add(TranslatedTagMatch(ns, raw, zh))
                zhLower.contains(q) || raw.contains(q) -> contains.add(TranslatedTagMatch(ns, raw, zh))
            }
            if (exact.size + contains.size >= limit * 3) break
        }
        return (exact + contains).take(limit)
    }

    suspend fun syncFromRemote(customUrls: List<String> = DEFAULT_DICT_URLS): Result<Int> = withContext(Dispatchers.IO) {
        if (_state.value.syncing) return@withContext Result.failure(IOException("词库正在更新中"))
        _state.value = _state.value.copy(syncing = true, error = null)
        runCatching {
            // 仅继承系统代理/VPN 策略（不走 E 站域名白名单拦截器，因为词库托管在 GitHub/CDN）
            val baseClient = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(28, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
            var lastErr: Throwable? = null
            var parsed: Map<String, String>? = null
            for (url in customUrls) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("Accept", "application/json")
                        .header("User-Agent", "Petalo/0.2")
                        .get()
                        .build()
                    baseClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                        val raw = resp.body?.string().orEmpty()
                        val map = parseDbTextJson(raw)
                        if (map.isEmpty()) throw IOException("词库内容为空")
                        parsed = map
                    }
                    break
                } catch (e: Throwable) {
                    lastErr = e
                }
            }
            val finalMap = parsed ?: throw IOException(lastErr?.message ?: "无法下载词库，请确认网络或代理畅通", lastErr)
            val now = System.currentTimeMillis()
            val payload = EhTagDictCache(updatedAt = now, entries = finalMap)
            val tmp = File(app.filesDir, "eh_tag_zh_v1.json.tmp")
            tmp.writeText(json.encodeToString(payload))
            if (!tmp.renameTo(cacheFile)) {
                tmp.copyTo(cacheFile, overwrite = true)
                tmp.delete()
            }
            entries = finalMap
            _state.value = _state.value.copy(
                entryCount = finalMap.size,
                updatedAt = now,
                syncing = false,
                error = null,
            )
            finalMap.size
        }.onFailure { err ->
            _state.value = _state.value.copy(
                syncing = false,
                error = err.message ?: "更新词库失败",
            )
        }
    }

    companion object {
        private const val KEY_ENABLED = "enabled"

        val DEFAULT_DICT_URLS: List<String> = listOf(
            "https://github.com/EhTagTranslation/Database/releases/latest/download/db.text.json",
            "https://cdn.jsdelivr.net/gh/EhTagTranslation/DatabaseReleases@master/db.text.json",
        )

        fun translateNamespace(namespace: String?): String = when (namespace?.trim()?.lowercase()) {
            "language" -> "语言"
            "parody" -> "原作"
            "character" -> "角色"
            "group" -> "社团"
            "artist" -> "画师"
            "male" -> "男性"
            "female" -> "女性"
            "mixed" -> "混合"
            "other" -> "其他"
            "cosplayer" -> "Coser"
            "reclass" -> "重分类"
            "temp" -> "临时"
            else -> namespace.orEmpty()
        }

        /**
         * 纯 JVM 可测：解析 EhTagTranslation 官方 db.text.json 为扁平 "namespace:raw -> 中文名" 索引。
         */
        fun parseDbTextJson(rawJson: String): Map<String, String> {
            val parser = Json { ignoreUnknownKeys = true; isLenient = true }
            val root = parser.parseToJsonElement(rawJson) as? JsonObject ?: return emptyMap()
            val dataArr = root["data"] as? JsonArray ?: return emptyMap()
            val result = LinkedHashMap<String, String>(16_384)
            for (groupEl in dataArr) {
                val group = groupEl as? JsonObject ?: continue
                val ns = group["namespace"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase().orEmpty()
                if (ns.isEmpty() || ns == "rows") continue
                val items = group["data"] as? JsonObject ?: continue
                for ((rawKey, entryEl) in items) {
                    val obj = entryEl as? JsonObject ?: continue
                    val zhName = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (zhName.isNotEmpty()) {
                        val key = rawKey.trim().lowercase()
                        result["$ns:$key"] = zhName
                        result.putIfAbsent(key, zhName)
                    }
                }
            }
            return result
        }
    }
}
