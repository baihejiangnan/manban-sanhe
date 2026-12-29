package com.manbansanhe.app.presentation

import com.manbansanhe.app.contract.Source
import java.util.Locale

private val authorSeparators = Regex("""[/,，、;；|&]""")
private val authorNoise = Regex("""\[[^\]]*\]|【[^】]*】|\([^)]*\)|（[^）]*）""")
private val authorBracketChars = Regex("""[\[\]【】()（）]""")
private val authorWhitespace = Regex("""\s+""")

/**
 * 解析作者字段为规范化的作者名列表：
 * - 空白 / "未知作者" / "unknown"（忽略大小写）返回空列表；
 * - 支持 `/ , ， 、 ; ； | &` 多分隔符拆分；
 * - 清理 `[...]`, `【...】`, `(...)`, `（...）` 噪音；清理后为空则回退为去括号内容；
 * - 忽略大小写去重（保留首个写法），最多 4 个。
 */
fun parseAuthorNames(raw: String?): List<String> {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return emptyList()
    if (text.equals("未知作者", ignoreCase = true) || text.equals("unknown", ignoreCase = true)) {
        return emptyList()
    }
    val result = ArrayList<String>(4)
    val seen = HashSet<String>(4)
    for (part in authorSeparators.split(text)) {
        val original = part.trim()
        if (original.isEmpty()) continue
        val cleaned = authorWhitespace.replace(authorNoise.replace(original, " "), " ").trim()
        val candidate = if (cleaned.isNotEmpty()) {
            cleaned
        } else {
            authorWhitespace.replace(authorBracketChars.replace(original, " "), " ").trim()
        }
        if (candidate.isEmpty()) continue
        val key = candidate.lowercase(Locale.ROOT)
        if (seen.add(key)) {
            result.add(candidate)
            if (result.size >= 4) break
        }
    }
    return result
}

data class PendingSearchRequest(
    val query: String,
    val source: Source? = null,
    val label: String? = null,
)

/** 轻量进程内跨页搜索交接器：只消费一次的待执行搜索请求。 */
object PendingSearchHandoff {
    @Volatile
    private var pendingRequest: PendingSearchRequest? = null

    @Synchronized
    fun post(query: String) {
        postRequest(query, source = null, label = null)
    }

    @Synchronized
    fun consume(): String? = consumeRequest()?.query

    @Synchronized
    fun postRequest(query: String, source: Source? = null, label: String? = null) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            pendingRequest = PendingSearchRequest(query = trimmed, source = source, label = label)
        }
    }

    @Synchronized
    fun consumeRequest(): PendingSearchRequest? {
        val value = pendingRequest
        pendingRequest = null
        return value
    }
}

enum class DetailDirectoryMode {
    LOADING_SERIES,
    MISSING_SERIES_CHAPTERS,
    SINGLE_GALLERY,
    MULTI_CHAPTER_SERIES,
}

/**
 * 详情页目录展示模式判定（纯函数，支持 JVM 单测）：
 * - 已拉取到 >= 2 话：展示长篇多话目录；
 * - 已拉取为 0 话但作品声明 chapterCount > 1：
 *   - 正在加载时展示「正在加载章节目录」；
 *   - 加载已结束仍为 0 话时展示「目录拉取失败/重试」，绝不伪装成「单话全本」；
 * - 其余情况（<= 1 话且非多话缺失）：展示单话全本卡片。
 */
fun resolveDetailDirectoryMode(
    loading: Boolean,
    loadedChapterCount: Int,
    declaredChapterCount: Int,
): DetailDirectoryMode = when {
    loadedChapterCount > 1 -> DetailDirectoryMode.MULTI_CHAPTER_SERIES
    loadedChapterCount == 0 && declaredChapterCount > 1 ->
        if (loading) DetailDirectoryMode.LOADING_SERIES else DetailDirectoryMode.MISSING_SERIES_CHAPTERS
    else -> DetailDirectoryMode.SINGLE_GALLERY
}
