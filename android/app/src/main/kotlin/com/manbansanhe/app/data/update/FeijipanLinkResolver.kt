package com.manbansanhe.app.data.update

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * 小飞机网盘（share.feijipan.com / www.feijix.com）分享链接与专属直链服务
 * `https://fjp-direct-zpgtk.pages.dev` 的解析、标准化、脱敏与状态码分类工具。
 */
object FeijipanLinkResolver {
    const val DIRECT_HOST = "fjp-direct-zpgtk.pages.dev"
    const val DIRECT_ORIGIN = "https://$DIRECT_HOST"

    data class ParsedShare(
        val shareId: String,
        val password: String = "",
        val idx: Int? = null,
    )

    private val shareUrlRegex = Regex(
        pattern = """(?i)(?:https?://)?(?:share\.feijipan\.com|(?:www\.)?feijix\.com|fjp-direct-zpgtk\.pages\.dev)/s/([A-Za-z0-9_-]{4,32})(?![A-Za-z0-9_-])(?:\?([^\s<>"'，。；、）】]+))?""",
    )
    private val shareIdRegex = Regex("""^[A-Za-z0-9_-]{4,32}$""")
    private val passwordRegex = Regex("""^[\u0021-\u007E]{1,16}$""")
    private val textPasswordRegex = Regex(
        pattern = """(?i)(?:提取码|密码|访问码|pwd|code)\s*[:：=]?\s*([\u0021-\u007E]{1,16})""",
    )
    private val sensitiveKeys = setOf("pwd", "code", "sign", "t", "us", "token", "key")
    private val rfc5987FileNameRegex = Regex("""(?i)filename\*\s*=\s*(?:UTF-8''|utf-8'')?([^;\r\n]+)""")
    private val plainFileNameRegex = Regex("""(?i)filename\s*=\s*"?([^";\r\n]+)"?""")

    /**
     * 从分享文本或单个链接中提取小飞机 shareId、可选提取码和可选文件序号。
     * 提取码优先级：`pwdOverride` > URL query (`pwd`/`code`) > 文本中的提取码/密码提示。
     */
    fun extractFromText(
        text: String,
        pwdOverride: String = "",
        idxOverride: Int? = null,
    ): ParsedShare? {
        if (text.isBlank()) return null
        val match = shareUrlRegex.find(text) ?: return null
        val shareId = match.groupValues[1]
        if (!shareIdRegex.matches(shareId)) return null

        val queryString = match.groupValues.getOrNull(2).orEmpty()
        val queryParams = parseQueryParams(queryString)

        val rawPwd = pwdOverride.trim().ifEmpty {
            queryParams["pwd"].orEmpty()
                .ifEmpty { queryParams["code"].orEmpty() }
                .ifEmpty { extractPasswordFromProse(text, match.range) }
                .trim()
        }
        if (rawPwd.isNotEmpty() && !passwordRegex.matches(rawPwd)) {
            return null
        }

        val resolvedIdx = (idxOverride ?: queryParams["idx"]?.toIntOrNull())
            ?.takeIf { it in 1..110 }

        return ParsedShare(
            shareId = shareId,
            password = rawPwd,
            idx = resolvedIdx,
        )
    }

    /**
     * 将任意小飞机分享文本/链接标准化为专属直链：
     * `https://fjp-direct-zpgtk.pages.dev/s/<shareId>`（仅白名单参数 `pwd` 与 `idx`，严禁透传 `url=`）。
     */
    fun resolve(
        text: String,
        pwdOverride: String = "",
        idxOverride: Int? = null,
    ): String? {
        val parsed = extractFromText(text, pwdOverride, idxOverride) ?: return null
        return buildDirectUrl(parsed)
    }

    fun buildDirectUrl(parsed: ParsedShare): String {
        val builder = HttpUrl.Builder()
            .scheme("https")
            .host(DIRECT_HOST)
            .addPathSegment("s")
            .addPathSegment(parsed.shareId)
        if (parsed.password.isNotEmpty()) {
            builder.addQueryParameter("pwd", parsed.password)
        }
        if (parsed.idx != null && parsed.idx in 1..110) {
            builder.addQueryParameter("idx", parsed.idx.toString())
        }
        return builder.build().toString()
    }

    /**
     * 日志与界面展示脱敏：移除 `pwd`、`code`、`sign`、`t`、`us` 等敏感参数。
     */
    fun redactUrlForDisplay(url: String): String {
        val parsed = url.toHttpUrlOrNull()
        if (parsed != null) {
            val builder = parsed.newBuilder()
            for (name in parsed.queryParameterNames) {
                if (name.lowercase() in sensitiveKeys) {
                    builder.removeAllQueryParameters(name)
                }
            }
            return builder.build().toString()
        }
        return url.replace(
            Regex("""(?i)([?&])(pwd|code|sign|t|us|token|key)=[^&\s]+"""),
            "$1$2=[redacted]",
        )
    }

    fun extractHost(url: String): String =
        url.toHttpUrlOrNull()?.host.orEmpty()

    fun parseContentDispositionFileName(header: String?): String {
        if (header.isNullOrBlank()) return ""
        rfc5987FileNameRegex.find(header)?.groupValues?.getOrNull(1)?.trim()?.let { encoded ->
            val decoded = runCatching {
                URLDecoder.decode(encoded.trim('"'), StandardCharsets.UTF_8.name())
            }.getOrDefault(encoded)
            if (decoded.isNotBlank()) return sanitizeFileName(decoded)
        }
        plainFileNameRegex.find(header)?.groupValues?.getOrNull(1)?.trim()?.let { raw ->
            if (raw.isNotBlank()) return sanitizeFileName(raw)
        }
        return ""
    }

    fun classifyDirectLinkError(
        statusCode: Int,
        bodySnippet: String = "",
        retryAfter: String? = null,
    ): FeijipanHttpError {
        val body = bodySnippet.trim()
        val lower = body.lowercase()
        return when (statusCode) {
            403 -> when {
                body.contains("提取码错误") || body.contains("密码错误") || lower.contains("invalid pwd") || lower.contains("wrong password") ->
                    FeijipanHttpError("小飞机网盘提取码不正确，请检查后重试", needPassword = true)

                body.contains("提取码") || body.contains("密码") || lower.contains("?pwd") || lower.contains("pwd=") ->
                    FeijipanHttpError("该小飞机分享需要提取码，请输入后重试", needPassword = true)

                body.contains("免登录") || body.contains("风控") || body.contains("大小") || body.contains("限制") ->
                    FeijipanHttpError(
                        "当前文件暂不支持免登录直链（可能超限或触发风控），建议切换 GitHub 备用路线或通过原分享页下载",
                        needPassword = false,
                    )

                else ->
                    FeijipanHttpError("小飞机直链访问被拒绝（HTTP 403），请确认分享状态或切换备用路线", needPassword = false)
            }

            400 -> FeijipanHttpError("暂不支持文件夹分享或链接参数无效，请使用单个 APK 文件分享链接")
            410 -> FeijipanHttpError("该小飞机网盘分享已过期、被删除或编号无效")
            429 -> {
                val waitHint = retryAfter?.trim()?.takeIf { it.isNotEmpty() }?.let { "（请 ${it} 秒后再试）" }.orEmpty()
                FeijipanHttpError("小飞机直链触发频率限制$waitHint，可稍后重试或切换 GitHub 备用路线")
            }

            in 500..599 -> FeijipanHttpError("小飞机直链服务暂时异常（HTTP $statusCode），请稍后重试或切换 GitHub 备用路线")
            else -> FeijipanHttpError("小飞机直链解析失败（HTTP $statusCode），建议切换 GitHub 备用路线")
        }
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) continue
            val parts = pair.split('=', limit = 2)
            if (parts.size != 2) continue
            val key = parts[0].trim().lowercase()
            val value = runCatching {
                URLDecoder.decode(parts[1].trim(), StandardCharsets.UTF_8.name())
            }.getOrDefault(parts[1].trim())
            if (key.isNotEmpty() && value.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun extractPasswordFromProse(text: String, urlRange: IntRange): String {
        val outsideUrl = buildString {
            if (urlRange.first > 0) append(text.substring(0, urlRange.first)).append(' ')
            if (urlRange.last + 1 < text.length) append(text.substring(urlRange.last + 1))
        }
        val candidate = textPasswordRegex.find(outsideUrl)?.groupValues?.getOrNull(1).orEmpty()
            .trimEnd(',', '.', ';', ')', ']', '}', '"', '\'')
        if (candidate.startsWith("http://", ignoreCase = true) || candidate.startsWith("https://", ignoreCase = true)) {
            return ""
        }
        return candidate
    }

    private fun sanitizeFileName(raw: String): String =
        raw.substringAfterLast('/').substringAfterLast('\\').trim()
}
