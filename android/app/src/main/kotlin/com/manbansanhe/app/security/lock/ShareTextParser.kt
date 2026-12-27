package com.manbansanhe.app.security.lock

import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed interface ShareTarget {
    data class DirectEdition(val key: EditionKey) : ShareTarget
    data class SearchQuery(val query: String) : ShareTarget
}

private val EH_URL_REGEX = Regex("""https?://(?:e-hentai|exhentai)\.org/g/(\d+)/([0-9a-fA-F]+)""", RegexOption.IGNORE_CASE)
private val JM_URL_REGEX = Regex("""https?://[^/\s]*(?:18comic|jmcomic|jm365|jm-comic)[^/\s]*/(?:album|photo)/(\d+)""", RegexOption.IGNORE_CASE)
private val JM_CODE_REGEX = Regex("""(?i)(?:^|[\s\[(【（])JM#?(\d{4,9})(?:$|[\s\])】）,，。!?])""")
private val JM_ZH_CODE_REGEX = Regex("""(?:禁漫|车牌|番号)[:：\s#]*(\d{5,9})""")
private val PICA_URL_REGEX = Regex("""https?://[^/\s]*pica[^/\s]*/(?:comic|book)/([0-9a-fA-F]{24})""", RegexOption.IGNORE_CASE)
private val PICA_PREFIX_REGEX = Regex("""(?i)(?:^|[\s\[(【（])pica[:#/]([0-9a-fA-F]{24})(?:$|[\s\])】）,，。!?])""")
private val URL_STRIP_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

/**
 * 解析系统「分享到漫瓣」传入的任意文本/链接：
 * - 精准识别 E-Hentai / ExHentai 链接、JM 链接或番号、哔咔链接/ID → DirectEdition 直达详情；
 * - 其余干净文本 → SearchQuery 直达搜索页。
 */
fun parseSharedText(raw: String?): ShareTarget? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null

    EH_URL_REGEX.find(text)?.let { m ->
        val gid = m.groupValues[1]
        val token = m.groupValues[2].lowercase(Locale.ROOT)
        return ShareTarget.DirectEdition(EditionKey(Source.EH, "$gid/$token"))
    }
    JM_URL_REGEX.find(text)?.let { m ->
        return ShareTarget.DirectEdition(EditionKey(Source.JM, m.groupValues[1]))
    }
    JM_CODE_REGEX.find(text)?.let { m ->
        return ShareTarget.DirectEdition(EditionKey(Source.JM, m.groupValues[1]))
    }
    JM_ZH_CODE_REGEX.find(text)?.let { m ->
        return ShareTarget.DirectEdition(EditionKey(Source.JM, m.groupValues[1]))
    }
    PICA_URL_REGEX.find(text)?.let { m ->
        return ShareTarget.DirectEdition(EditionKey(Source.PICA, m.groupValues[1].lowercase(Locale.ROOT)))
    }
    PICA_PREFIX_REGEX.find(text)?.let { m ->
        return ShareTarget.DirectEdition(EditionKey(Source.PICA, m.groupValues[1].lowercase(Locale.ROOT)))
    }

    val cleaned = URL_STRIP_REGEX.replace(text, " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .take(80)
    return if (cleaned.isNotEmpty()) ShareTarget.SearchQuery(cleaned) else null
}

/**
 * 进程内「分享到漫瓣」一次性交接器（严格受 AppLock Gate.Open 保护，解锁后才消费导航）。
 */
object PendingShareHandoff {
    @Volatile
    private var pending: ShareTarget? = null

    private val _tick = MutableStateFlow(0L)
    val tick: StateFlow<Long> = _tick.asStateFlow()

    @Synchronized
    fun post(target: ShareTarget) {
        pending = target
        _tick.value = _tick.value + 1L
    }

    @Synchronized
    fun consume(): ShareTarget? {
        val value = pending
        pending = null
        return value
    }

    @Synchronized
    fun resetForTest() {
        pending = null
        _tick.value = 0L
    }
}
