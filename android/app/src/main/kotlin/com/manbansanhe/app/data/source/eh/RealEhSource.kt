package com.manbansanhe.app.data.source.eh

import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.ChapterInfo
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.MangaSource
import com.manbansanhe.app.contract.PageInfo
import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.PageResult
import com.manbansanhe.app.contract.PaginationMode
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceCapabilities
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.SourceNetworkRegistry
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.extras.RemoteComment
import com.manbansanhe.app.data.network.ResolvedImageRequest
import com.manbansanhe.app.data.prefs.ExplorePartitionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * 真实 E-Hentai / ExHentai 适配器：
 * - 显式强制 inline_set=dm_e 统一视图，避免受账号默认视图影响解析失败；
 * - 游标分页（PaginationMode.CURSOR），完整支持 namespace:tag 动态标签与 f_cats 位掩码分类；
 * - 二级跳图页按需解析真实图片直链，并支持单页失败时通过 nl 参数切换 CDN 节点重载。
 */
data class EhThumbRangeResult(
    val pages: List<PageInfo>,
    val totalThumbPages: Int,
    val loadedEndPageExclusive: Int,
    val approxPagesPerThumbPage: Int,
)

data class EhThumbMeta(
    val thumbPageCount: Int,
    val pagesPerThumbPage: Int,
)

class RealEhSource(
    private val configStore: SourceConfigStore,
    private val network: SourceNetworkRegistry,
    private val realmProvider: () -> Realm,
    private val preferOriginal: () -> Boolean = { false },
    private val excludeTermsProvider: (suspend () -> List<String>)? = null,
) : MangaSource {

    override val source: Source = Source.EH

    override val capabilities: SourceCapabilities = SourceCapabilities(
        pagination = PaginationMode.CURSOR,
        namespaces = true,
        sorts = emptyList(),
        maxParallel = 2,
        categoryKinds = setOf("eh_rank", "eh_cat", ExplorePartitionStore.CUSTOM_KW_KIND),
    )

    // 缓存每个画廊的首页解析结果及单页 nl 重载令牌
    private val detailCache = ConcurrentHashMap<String, EhDetailParsed>()
    private val reloadNlCache = ConcurrentHashMap<String, String>()
    private val resolvedImageCache = ConcurrentHashMap<String, CachedResolvedImage>()

    /** 独立开关：默认 false 时仅容错补拉前 2 页缩略图，避免串行拉满 24 页卡死详情页。 */
    @Volatile
    var fetchAllThumbPages: Boolean = false

    private data class CachedResolvedImage(
        val expiresAtMs: Long,
        val value: ResolvedImageRequest,
    )

    override fun parse(input: String): EditionKey? = EhHtmlParser.parseGalleryKey(input)

    override suspend fun categories(): List<CategoryRef> {
        val ranks = listOf(
            CategoryRef(Source.EH, "rank_day", "即时热门", "eh_rank"),
            CategoryRef(Source.EH, "rank_week", "昨日榜", "eh_rank"),
            CategoryRef(Source.EH, "rank_month", "月榜", "eh_rank"),
            CategoryRef(Source.EH, "rank_all", "历史总榜", "eh_rank"),
            CategoryRef(Source.EH, "rank_watched", "关注更新", "eh_rank"),
        )
        val zhNames = mapOf(
            "Doujinshi" to "同人志",
            "Manga" to "单行本",
            "Artist CG" to "画师CG",
            "Game CG" to "游戏CG",
            "Image Set" to "图集",
            "Cosplay" to "Cosplay",
            "Non-H" to "非H",
            "Western" to "欧美",
            "Asian Porn" to "三次元",
            "Misc" to "杂项",
        )
        val cats = EhHtmlParser.standardCategories.map { (name, _) ->
            CategoryRef(Source.EH, name.lowercase(), zhNames[name] ?: name, "eh_cat")
        }
        return ranks + cats
    }

    override suspend fun tags(prefix: String): List<TagRef> {
        // 严禁硬编码静态标签列表：返回已从真实画廊动态提取并缓存在内存的标签，供前缀补全
        val pool = detailCache.values.flatMap { it.item.tags }.distinctBy { "${it.namespace}:${it.rawName}" }
        if (prefix.isBlank()) return pool.take(24)
        return pool.filter {
            it.rawName.contains(prefix, ignoreCase = true) ||
                it.displayName.contains(prefix, ignoreCase = true) ||
                (it.namespace?.contains(prefix, ignoreCase = true) == true)
        }.take(24)
    }

    override suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem> =
        withContext(Dispatchers.IO) {
            val realm = realmProvider()
            val host = configStore.resolveEhHost(realm)
            val selectedRank = query.filter.categories.firstOrNull {
                it.source == Source.EH && it.kind.endsWith("rank")
            }
            val selectedCats = query.filter.categories.filter {
                it.source == Source.EH && !it.kind.endsWith("rank") && ExplorePartitionStore.extractKeyword(it) == null
            }
            val customKeywords = query.filter.categories
                .filter { it.source == Source.EH }
                .mapNotNull { ExplorePartitionStore.extractKeyword(it) }

            // 排行榜路径（toplists.php 仅存于表站标准域 e-hentai.org；popular / watched 跟随当前表/里站域）
            val rankId = selectedRank?.id
            val isToplist = rankId == "rank_week" || rankId == "rank_month" || rankId == "rank_all"
            val urlBuilder = when (rankId) {
                "rank_day" -> "https://$host/popular".toHttpUrl().newBuilder()
                    .addQueryParameter("inline_set", configStore.current().eh.viewModeParam)
                "rank_week" -> "https://${configStore.current().eh.standardHost}/toplists.php".toHttpUrl().newBuilder()
                    .addQueryParameter("tl", "15")
                "rank_month" -> "https://${configStore.current().eh.standardHost}/toplists.php".toHttpUrl().newBuilder()
                    .addQueryParameter("tl", "13")
                "rank_all" -> "https://${configStore.current().eh.standardHost}/toplists.php".toHttpUrl().newBuilder()
                    .addQueryParameter("tl", "11")
                "rank_watched" -> "https://$host/watched".toHttpUrl().newBuilder()
                    .addQueryParameter("inline_set", configStore.current().eh.viewModeParam)
                else -> "https://$host/".toHttpUrl().newBuilder()
                    .addQueryParameter("inline_set", configStore.current().eh.viewModeParam)
            }

            // 拼接分类位掩码（仅对首页 / 与 /watched 生效；toplists 与 /popular 不支持 f_cats）
            if (!isToplist && rankId != "rank_day" && selectedCats.isNotEmpty()) {
                var mask = 1023
                selectedCats.forEach { c ->
                    val bit = EhHtmlParser.standardCategories
                        .firstOrNull { it.first.equals(c.name, ignoreCase = true) || it.first.equals(c.id, ignoreCase = true) }
                        ?.second ?: 0
                    mask = mask and bit.inv()
                }
                urlBuilder.addQueryParameter("f_cats", mask.toString())
            }

            // 拼接关键词、自定义快捷词、动态标签搜索串与服务端排除标签（-ns:"tag$"）
            val excludeTerms = if (!isToplist) {
                runCatching { excludeTermsProvider?.invoke().orEmpty() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val searchTerms = buildList {
                val text = query.text.trim()
                if (text.isNotEmpty()) add(text)
                customKeywords.forEach { kw -> add(kw) }
                query.filter.tags.filter { it.source == Source.EH }.forEach { t ->
                    val expr = if (!t.namespace.isNullOrBlank()) {
                        "${t.namespace}:\"${t.rawName}\$\""
                    } else {
                        "\"${t.rawName}\$\""
                    }
                    add(expr)
                }
                excludeTerms.forEach { add(it) }
            }
            if (!isToplist && searchTerms.isNotEmpty()) {
                urlBuilder.addQueryParameter("f_search", searchTerms.joinToString(" "))
            }

            // 游标分页 token（格式 next:xxx / prev:xxx / p:N）
            if (request is PageRequest.Cursor && !request.token.isNullOrBlank()) {
                val tok = request.token
                when {
                    tok.startsWith("p:") -> urlBuilder.addQueryParameter("p", tok.removePrefix("p:"))
                    tok.startsWith("next:") -> urlBuilder.addQueryParameter("next", tok.removePrefix("next:"))
                    tok.startsWith("prev:") -> urlBuilder.addQueryParameter("prev", tok.removePrefix("prev:"))
                    else -> urlBuilder.addQueryParameter("next", tok)
                }
            }

            val fetchKey = ChannelKey(Source.EH, if (isToplist) Realm.STANDARD else realm)
            val html = fetchHtml(fetchKey, urlBuilder.build().toString())
            if (!isToplist) checkExAccess(realm, html)
            if (rankId == "rank_watched" && (html.contains("must be logged in", ignoreCase = true) || !html.contains("itg"))) {
                throw IOException("关注更新需登录后查看，请先在「我的 → E站」粘贴登录 Cookie")
            }
            EhHtmlParser.parseGalleryList(html)
        }

    override suspend fun detail(remoteId: String): SourceItem = withContext(Dispatchers.IO) {
        val realm = realmProvider()
        val host = configStore.resolveEhHost(realm)
        val cleanId = remoteId.trim('/')
        val url = "https://$host/g/$cleanId/?p=0&inline_set=ts_m"
        val html = fetchHtml(ChannelKey(Source.EH, realm), url)
        checkExAccess(realm, html)
        val parsed = EhHtmlParser.parseGalleryDetail(html, cleanId)
        detailCache[cleanId] = parsed
        parsed.item
    }

    override suspend fun chapters(remoteId: String): List<ChapterInfo> = emptyList()

    private suspend fun loadDetailCached(cleanId: String, realm: Realm, host: String): EhDetailParsed {
        detailCache[cleanId]?.let { return it }
        val firstHtml = fetchHtml(ChannelKey(Source.EH, realm), "https://$host/g/$cleanId/?p=0&inline_set=ts_m")
        checkExAccess(realm, firstHtml)
        return EhHtmlParser.parseGalleryDetail(firstHtml, cleanId).also { detailCache[cleanId] = it }
    }

    /** 轻量首屏页表：仅拉缩略图页 p=0..min(3, thumbPageCount)（p=0 来自详情缓存，另补 p=1,2），绝不拉满整本。 */
    override suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo> =
        fetchThumbPagesRange(remoteId, 0, THUMB_FIRST_SCREEN_PAGES).pages

    /**
     * 纯参数化缩略图页区间拉取 [startPage, endPageExclusive)，不依赖共享可变开关，无并发竞态。
     * 每个缩略图页独立 runCatching 容错（CancellationException 重抛）并 ensureActive。
     */
    suspend fun fetchThumbPagesRange(
        remoteId: String,
        startPage: Int,
        endPageExclusive: Int,
    ): EhThumbRangeResult = withContext(Dispatchers.IO) {
        val realm = realmProvider()
        val host = configStore.resolveEhHost(realm)
        val cleanId = remoteId.trim('/')
        val cached = loadDetailCached(cleanId, realm, host)
        val totalThumbPages = cached.thumbPageCount.coerceAtLeast(1)
        val start = startPage.coerceIn(0, totalThumbPages)
        val end = endPageExclusive.coerceIn(start, totalThumbPages)
        val key = ChannelKey(Source.EH, realm)

        val collected = LinkedHashSet<String>()
        val fetchedSizes = mutableListOf<Int>()
        for (p in start until end) {
            currentCoroutineContext().ensureActive()
            runCatching {
                if (p == 0) {
                    cached.pageLinks
                } else {
                    val pHtml = fetchHtml(key, "https://$host/g/$cleanId/?p=$p&inline_set=ts_m")
                    EhHtmlParser.parseThumbPageLinks(pHtml)
                }
            }.onSuccess { links ->
                if (links.isNotEmpty()) fetchedSizes.add(links.size)
                collected.addAll(links)
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }

        val approxPerPage = cached.pageLinks.size.takeIf { it > 0 }
            ?: fetchedSizes.firstOrNull()
            ?: 1
        EhThumbRangeResult(
            pages = collected.map { pageUrl ->
                PageInfo(
                    locator = "$EH_PAGE_PREFIX$pageUrl",
                    width = null,
                    height = null,
                    revision = "1",
                )
            },
            totalThumbPages = totalThumbPages,
            loadedEndPageExclusive = end,
            approxPagesPerThumbPage = approxPerPage,
        )
    }

    /** 离线整本下载专用：拉满 0 until minOf(thumbPageCount, 60)，单页容错不中断整本。 */
    suspend fun pagesAll(remoteId: String): List<PageInfo> {
        val realm = realmProvider()
        val host = configStore.resolveEhHost(realm)
        val cleanId = remoteId.trim('/')
        val cached = loadDetailCached(cleanId, realm, host)
        val limit = minOf(cached.thumbPageCount.coerceAtLeast(1), MAX_DOWNLOAD_THUMB_PAGES)
        return fetchThumbPagesRange(remoteId, 0, limit).pages
    }

    /** 读取当前已缓存详情的缩略图分页元信息（总缩略图页数与单缩略图页估算页数）。 */
    fun cachedThumbMeta(remoteId: String): EhThumbMeta? {
        val cleanId = remoteId.trim('/')
        val cached = detailCache[cleanId] ?: return null
        return EhThumbMeta(
            thumbPageCount = cached.thumbPageCount.coerceAtLeast(1),
            pagesPerThumbPage = cached.pageLinks.size.coerceAtLeast(1),
        )
    }

    /** 确保详情元信息就绪（未命中缓存时先拉首页详情）。 */
    suspend fun ensureThumbMeta(remoteId: String): EhThumbMeta {
        cachedThumbMeta(remoteId)?.let { return it }
        detail(remoteId.trim('/'))
        return cachedThumbMeta(remoteId) ?: EhThumbMeta(thumbPageCount = 1, pagesPerThumbPage = 1)
    }

    /**
     * 将跳图页 locator（ehpage://https://...）按需解析为真实图片直链，并缓存 nl 节点供重试切换。
     */
    suspend fun resolvePageImage(key: ChannelKey, locator: String, useReloadNl: Boolean = false): ResolvedImageRequest =
        withContext(Dispatchers.IO) {
            if (!locator.startsWith(EH_PAGE_PREFIX)) {
                return@withContext ResolvedImageRequest(url = locator)
            }
            val rawPageUrl = locator.removePrefix(EH_PAGE_PREFIX)
            val cacheKey = "$rawPageUrl|orig=${preferOriginal()}"
            if (!useReloadNl) {
                val hit = resolvedImageCache[cacheKey]
                if (hit != null) {
                    if (hit.expiresAtMs > System.currentTimeMillis()) {
                        return@withContext hit.value
                    }
                    resolvedImageCache.remove(cacheKey, hit)
                }
            }
            val targetUrl = if (useReloadNl) {
                val nl = reloadNlCache[rawPageUrl]
                if (!nl.isNullOrBlank()) {
                    val sep = if ('?' in rawPageUrl) '&' else '?'
                    "$rawPageUrl${sep}nl=$nl"
                } else {
                    rawPageUrl
                }
            } else {
                rawPageUrl
            }
            val html = fetchHtml(key, targetUrl)
            val parsed = EhHtmlParser.parseImagePage(html)
            if (!parsed.reloadNl.isNullOrBlank()) {
                reloadNlCache[rawPageUrl] = parsed.reloadNl
            }
            val finalImg = if (preferOriginal() && !parsed.originalUrl.isNullOrBlank()) {
                parsed.originalUrl
            } else {
                parsed.imageUrl
            }
            val resolved = ResolvedImageRequest(
                url = finalImg,
                headers = mapOf("Referer" to rawPageUrl),
            )
            resolvedImageCache[cacheKey] = CachedResolvedImage(
                expiresAtMs = System.currentTimeMillis() + RESOLVED_IMAGE_CACHE_TTL_MS,
                value = resolved,
            )
            resolved
        }

    suspend fun fetchComments(remoteId: String): List<RemoteComment> = withContext(Dispatchers.IO) {
        val cleanId = remoteId.trim('/')
        detailCache[cleanId]?.comments?.let { return@withContext it }
        detail(cleanId)
        detailCache[cleanId]?.comments.orEmpty()
    }

    suspend fun fetchFavorites(
        maxPages: Int = 30,
        onProgress: (page: Int, count: Int) -> Unit = { _, _ -> },
    ): List<SourceItem> = withContext(Dispatchers.IO) {
        val realm = realmProvider()
        val host = configStore.resolveEhHost(realm)
        val key = ChannelKey(Source.EH, realm)
        val collected = mutableListOf<SourceItem>()
        val seenIds = HashSet<String>()
        var nextToken: String? = null
        for (p in 0 until maxPages.coerceIn(1, 30)) {
            currentCoroutineContext().ensureActive()
            val builder = "https://$host/favorites.php".toHttpUrl().newBuilder()
                .addQueryParameter("inline_set", "fs_f")
            if (!nextToken.isNullOrBlank()) {
                builder.addQueryParameter("next", nextToken.removePrefix("next:"))
            }
            val html = fetchHtml(key, builder.build().toString())
            if (html.contains("must be logged in", ignoreCase = true) || html.contains("Not logged in", ignoreCase = true)) {
                throw IOException("请先登录 E 站账号后再同步云端收藏")
            }
            val page = EhHtmlParser.parseGalleryList(html)
            for (item in page.items) {
                if (seenIds.add(item.key.remoteId)) collected.add(item)
            }
            onProgress(p + 1, collected.size)
            nextToken = page.next
            if (nextToken.isNullOrBlank() || page.items.isEmpty()) break
        }
        collected
    }

    suspend fun setFavorite(remoteId: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        val parts = remoteId.trim('/').split('/')
        if (parts.size < 2) return@withContext
        val realm = realmProvider()
        val host = configStore.resolveEhHost(realm)
        val url = "https://$host/gallerypopups.php?gid=${parts[0]}&t=${parts[1]}&act=addfav"
        val body = FormBody.Builder()
            .add("favcat", if (favorite) "0" else "favdel")
            .add("favnote", "")
            .add("apply", if (favorite) "Add to Favorites" else "Apply Changes")
            .add("update", "1")
            .build()
        val req = Request.Builder().url(url).post(body).build()
        network.client(ChannelKey(Source.EH, realm)).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("E站云端收藏同步失败 HTTP ${resp.code}")
        }
    }

    suspend fun postComment(remoteId: String, comment: String): String = withContext(Dispatchers.IO) {
        val trimmed = comment.trim()
        if (trimmed.isEmpty()) throw IOException("评论内容不能为空")
        if (trimmed.length < 10) throw IOException("E站要求评论长度至少 10 个字符")
        val parts = remoteId.trim('/').split('/')
        if (parts.size < 2) throw IOException("E站画廊 ID 格式无效，需为 gid/token")
        val gid = parts[0]
        val token = parts[1]
        val cleanId = "$gid/$token"
        val realm = realmProvider()
        val host = configStore.resolveEhHost(realm)
        val url = "https://$host/g/$gid/$token/"
        val body = FormBody.Builder()
            .add("commenttext_new", trimmed)
            .add("postcomment", "Post Comment")
            .build()
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("Referer", url)
            .build()
        val html = network.client(ChannelKey(Source.EH, realm)).newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("E站评论发布失败 HTTP ${resp.code}")
            text
        }
        val err = parseEhPostCommentError(html)
        if (!err.isNullOrBlank()) throw IOException(err)
        detailCache.remove(cleanId)
        "评论已发布"
    }

    private fun fetchHtml(key: ChannelKey, url: String): String {
        val req = Request.Builder().url(url).get().build()
        network.client(key).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("E站请求失败 HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IOException("E站返回内容为空")
        }
    }

    private fun checkExAccess(realm: Realm, html: String) {
        if (realm == Realm.EX && (html.isBlank() || (!html.contains("itg") && !html.contains("gd1") && html.length < 400))) {
            throw IOException("里站访问受限：请先在「我的 → E站」配置有效登录 Cookie")
        }
        if (html.contains("Your IP address has been temporarily banned", ignoreCase = true)) {
            throw IOException("当前出口 IP 触发 E 站访问频率限制，请稍后重试或更换代理节点")
        }
    }

    companion object {
        private val postCommentErrorRegex = Regex(
            """<p[^>]*class\s*=\s*["'][^"']*\bbr\b[^"']*["'][^>]*>(.*?)</p>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val htmlTagRegex = Regex("""<[^>]+>""")

        /**
         * 纯 JVM 可测：解析 E 站发评返回 HTML 中的错误提示或登录失效提示；正常返回 null。
         */
        @JvmStatic
        fun parseEhPostCommentError(html: String): String? {
            if (html.contains("must be logged in", ignoreCase = true) ||
                html.contains("Not logged in", ignoreCase = true)
            ) {
                return "请先登录 E 站账号后再发表评论"
            }
            val match = postCommentErrorRegex.find(html) ?: return null
            val text = match.groupValues[1]
                .replace(htmlTagRegex, "")
                .replace("&nbsp;", " ")
                .trim()
            return text.ifBlank { null }
        }

        const val EH_PAGE_PREFIX = "ehpage://"
        const val THUMB_FIRST_SCREEN_PAGES = 3
        const val MAX_DOWNLOAD_THUMB_PAGES = 60
        private const val RESOLVED_IMAGE_CACHE_TTL_MS = 5 * 60_000L
    }
}
