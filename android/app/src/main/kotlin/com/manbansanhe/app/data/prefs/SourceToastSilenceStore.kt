package com.manbansanhe.app.data.prefs

import android.content.Context
import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 三合一数据源错误胶囊「不再提示」持久化仓库：
 * - 按 `SOURCE:KIND` 粒度记录（例如 `PICA:AUTH` 哔咔未登录、`EH:NETWORK` E站无代理/超时），
 *   避免没有某站账号或代理的用户每次打开探索/搜索反复被同一类提示打扰；
 * - 用户后续登录成功、修改该源代理或在设置页点击「恢复提示」时可自动或手动恢复。
 */
object SourceToastSilenceStore {
    private const val PREF_NAME = "petalo_source_toast_silence_v1"
    private const val KEY_SILENCED = "silenced_keys"

    const val KIND_AUTH = "AUTH"
    const val KIND_NETWORK = "NETWORK"
    const val KIND_OTHER = "OTHER"

    @Volatile
    private var appContext: Context? = null

    private val _silenced = MutableStateFlow<Set<String>>(emptySet())
    val silenced: StateFlow<Set<String>> = _silenced.asStateFlow()

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val stored = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_SILENCED, emptySet())
            .orEmpty()
            .toSet()
        _silenced.value = stored
    }

    fun inferSource(problem: Problem): Source? {
        problem.source?.let { return it }
        val lower = problem.message.lowercase()
        return when {
            lower.contains("pica") || lower.contains("哔咔") -> Source.PICA
            lower.contains("e-hentai") || lower.contains("exhentai") || lower.contains("e站") ||
                Regex("""(^|[^a-z])eh([^a-z]|$)""").containsMatchIn(lower) -> Source.EH
            lower.contains("jmcomic") || lower.contains("18comic") || lower.contains("jm") -> Source.JM
            else -> null
        }
    }

    fun classifyKind(problem: Problem): String {
        val lower = problem.message.lowercase()
        return when {
            lower.contains("登录") ||
                lower.contains("401") ||
                lower.contains("unauthorized") ||
                lower.contains("cookie") ||
                lower.contains("token") -> KIND_AUTH

            lower.contains("timeout") ||
                lower.contains("timed out") ||
                lower.contains("failed to connect") ||
                lower.contains("connect") ||
                lower.contains("dns") ||
                lower.contains("unknownhost") ||
                lower.contains("unable to resolve") ||
                lower.contains("ssl") ||
                lower.contains("handshake") ||
                lower.contains("proxy") ||
                lower.contains("代理") ||
                lower.contains("网络") ||
                lower.contains("超时") ||
                lower.contains("403") ||
                lower.contains("429") ||
                lower.contains("502") ||
                lower.contains("503") -> KIND_NETWORK

            else -> KIND_OTHER
        }
    }

    fun silenceKey(problem: Problem): String {
        val src = inferSource(problem)?.name ?: "GLOBAL"
        return "$src:${classifyKind(problem)}"
    }

    fun filterUnsilenced(
        failures: List<Problem>,
        silencedKeys: Set<String> = _silenced.value,
    ): List<Problem> {
        if (failures.isEmpty() || silencedKeys.isEmpty()) return failures
        return failures.filterNot { silenceKey(it) in silencedKeys }
    }

    fun silenceProblems(context: Context?, failures: List<Problem>) {
        if (failures.isEmpty()) return
        val newKeys = failures.map(::silenceKey)
        updateSet(context) { it + newKeys }
    }

    fun unsilenceSource(context: Context?, source: Source, kind: String? = null) {
        updateSet(context) { cur ->
            cur.filterNot { key ->
                if (kind != null) key == "${source.name}:$kind"
                else key.startsWith("${source.name}:")
            }.toSet()
        }
    }

    fun clearAll(context: Context?) {
        updateSet(context) { emptySet() }
    }

    fun describeKey(key: String): String {
        val parts = key.split(':', limit = 2)
        val srcLabel = when (parts.getOrNull(0)) {
            Source.JM.name -> "JM"
            Source.PICA.name -> "哔咔"
            Source.EH.name -> "E站"
            else -> "通用"
        }
        val kindLabel = when (parts.getOrNull(1)) {
            KIND_AUTH -> "未登录/账号"
            KIND_NETWORK -> "网络/代理"
            else -> "加载异常"
        }
        return "$srcLabel$kindLabel"
    }

    internal fun setInMemoryForTest(keys: Set<String>) {
        _silenced.value = keys
    }

    private fun updateSet(context: Context?, transform: (Set<String>) -> Set<String>) {
        val ctx = context?.applicationContext ?: appContext
        val next = transform(_silenced.value)
        _silenced.value = next
        ctx?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putStringSet(KEY_SILENCED, next)
            ?.apply()
    }
}
