package com.manbansanhe.app.presentation

import com.manbansanhe.app.contract.Problem
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef

data class FriendlyErrorSummary(
    val title: String,
    val toastMessage: String,
    val dialogMessage: String,
    val isNetworkIssue: Boolean,
)

private val TIMEOUT_PATTERNS = listOf(
    "failed to connect",
    "timed out",
    "timeout",
    "sockettimeout",
    "connectexception",
    "econnrefused",
    "enetunreach",
    "ehostunreach",
)

private val DNS_PATTERNS = listOf(
    "unable to resolve host",
    "unknownhost",
    "nodename",
    "dns",
)

private val SSL_PATTERNS = listOf(
    "ssl",
    "handshake",
    "certpath",
    "trust anchor",
)

private val RESET_PATTERNS = listOf(
    "connection reset",
    "eof",
    "broken pipe",
    "stream was reset",
)

private val AUTH_PATTERNS = listOf(
    "401",
    "unauthorized",
    "登录态",
    "cookie",
    "token",
)

private val RATE_LIMIT_PATTERNS = listOf(
    "403",
    "429",
    "502",
    "503",
    "cloudflare",
)

private val RAW_ERROR_TERMS = listOf(
    "exception",
    "failed to connect",
    "port 443",
    "connectexception",
    "sockettimeout",
)

fun formatFriendlyError(raw: String?, source: Source? = null): FriendlyErrorSummary {
    val text = raw?.trim().orEmpty()
    val lower = text.lowercase()
    val label = source?.let(::sourceDisplayName).orEmpty()

    fun matches(patterns: List<String>) = patterns.any { lower.contains(it) }

    return when {
        matches(TIMEOUT_PATTERNS) -> FriendlyErrorSummary(
            title = "网络连接受限",
            toastMessage = if (label.isNotEmpty()) {
                "网络受限 · ${label}连接超时（请检查代理）"
            } else {
                "网络连接超时，请检查网络或代理"
            },
            dialogMessage = "${label}连接超时，可能是当前网络受限或未开启代理。\n请确认代理已开启并接管本应用，或稍后重试。",
            isNetworkIssue = true,
        )

        matches(DNS_PATTERNS) -> FriendlyErrorSummary(
            title = "域名解析失败",
            toastMessage = "网络异常 · ${label}域名解析失败",
            dialogMessage = "无法解析站点地址，请检查当前网络、DNS 或代理设置。",
            isNetworkIssue = true,
        )

        matches(SSL_PATTERNS) -> FriendlyErrorSummary(
            title = "安全连接失败",
            toastMessage = "网络异常 · ${label}安全握手失败",
            dialogMessage = "TLS 安全连接失败，可能是网络劫持、代理节点不稳定或系统时间不准。",
            isNetworkIssue = true,
        )

        matches(RESET_PATTERNS) -> FriendlyErrorSummary(
            title = "网络连接中断",
            toastMessage = "网络波动 · ${label}连接中断",
            dialogMessage = "网络连接被重置，可能是线路波动或代理不稳定，请重试。",
            isNetworkIssue = true,
        )

        matches(AUTH_PATTERNS) -> FriendlyErrorSummary(
            title = "账号状态异常",
            toastMessage = "${label}账号状态异常，请重新登录",
            dialogMessage = "${label}登录态已失效或需要登录，请前往「我的」重新登录。",
            isNetworkIssue = false,
        )

        matches(RATE_LIMIT_PATTERNS) -> FriendlyErrorSummary(
            title = "站点暂时繁忙",
            toastMessage = "${label}访问受限或繁忙，请稍后重试",
            dialogMessage = "站点暂时限流、拒绝访问或线路维护中，请稍后重试或切换线路。",
            isNetworkIssue = true,
        )

        text.isNotEmpty() && isCleanChineseMessage(text) -> FriendlyErrorSummary(
            title = "加载失败",
            toastMessage = text.take(80),
            dialogMessage = text,
            isNetworkIssue = false,
        )

        else -> FriendlyErrorSummary(
            title = "加载失败",
            toastMessage = "加载失败，请检查网络后重试",
            dialogMessage = "加载失败，请检查网络后重试",
            isNetworkIssue = false,
        )
    }
}

private fun isCleanChineseMessage(text: String): Boolean {
    val lower = text.lowercase()
    if (RAW_ERROR_TERMS.any { lower.contains(it) }) return false
    if (Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b""").containsMatchIn(text)) return false
    return Regex("[\\u4e00-\\u9fff]").containsMatchIn(text)
}

fun sourceDisplayName(source: Source): String = when (source) {
    Source.JM -> "JM"
    Source.PICA -> "哔咔"
    Source.EH -> "E站"
}

private fun inferSources(failures: List<Problem>): List<Source> {
    val found = LinkedHashSet<Source>()
    for (failure in failures) {
        failure.source?.let { found.add(it) }
        val lower = failure.message.lowercase()
        if (lower.contains("jmcomic") || lower.contains("18comic") || lower.contains("jm")) {
            found.add(Source.JM)
        }
        if (lower.contains("picaapi") || lower.contains("picacomic") || lower.contains("哔咔")) {
            found.add(Source.PICA)
        }
        if (lower.contains("e-hentai") || lower.contains("exhentai") ||
            Regex("""(^|[^a-z])eh([^a-z]|$)""").containsMatchIn(lower)
        ) {
            found.add(Source.EH)
        }
    }
    return listOf(Source.JM, Source.PICA, Source.EH).filter { it in found }
}

fun summarizeFeedFailures(failures: List<Problem>): FriendlyErrorSummary {
    if (failures.isEmpty()) return formatFriendlyError(null)

    val sources = inferSources(failures)
    val names = sources.joinToString("、") { sourceDisplayName(it) }
    val combined = failures.joinToString("\n") { it.message }.lowercase()
    val hasTimeout = TIMEOUT_PATTERNS.any { combined.contains(it) }

    if (hasTimeout) {
        return FriendlyErrorSummary(
            title = "网络连接受限",
            toastMessage = if (names.isNotEmpty()) {
                "网络受限 · ${names}连接超时（请检查代理）"
            } else {
                "网络连接受限，请检查网络或代理"
            },
            dialogMessage = "${names}连接超时，可能是当前网络受限或未开启代理。\n请确认代理已开启并接管本应用，或前往「我的 → 线路与代理」测速切换。",
            isNetworkIssue = true,
        )
    }

    val first = failures.first()
    val base = formatFriendlyError(first.message, first.source ?: sources.firstOrNull())
    if (failures.size <= 1 || names.isEmpty()) return base
    return base.copy(
        toastMessage = "$names · ${base.toastMessage}",
        dialogMessage = "$names：${base.dialogMessage}",
    )
}

fun formatTagSearchQuery(tag: TagRef): String {
    return if (tag.source == Source.EH) {
        val raw = tag.rawName.trim()
        if (!tag.namespace.isNullOrBlank()) {
            "${tag.namespace.trim()}:\"$raw$\""
        } else {
            "\"$raw$\""
        }
    } else {
        tag.rawName.trim().ifBlank { tag.displayName.trim() }
    }
}
