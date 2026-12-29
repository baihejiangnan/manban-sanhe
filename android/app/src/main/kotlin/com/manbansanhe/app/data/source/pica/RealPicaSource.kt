package com.manbansanhe.app.data.source.pica

import android.util.Log
import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.ChapterInfo
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.MangaSource
import com.manbansanhe.app.contract.PageInfo
import com.manbansanhe.app.contract.PageRequest
import com.manbansanhe.app.contract.PageResult
import com.manbansanhe.app.contract.PaginationMode
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceCapabilities
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.SourceNetworkRegistry
import com.manbansanhe.app.contract.SourcePrefs
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.auth.SourceAuthVault
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.extras.RemoteComment
import com.manbansanhe.app.data.prefs.ExplorePartitionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 哔咔车牌 / ObjectId 直达解析（纯 JVM）：
 * - pica_xxxx / pica:xxxx / pica#xxxx（24 位十六进制）；
 * - 纯 24 位十六进制 ObjectId（^[0-9a-fA-F]{24}$）。
 */
internal fun parsePicaEditionKey(input: String): EditionKey? {
    val trimmed = input.trim()
    val picaPrefix = Regex("""^pica[_#:\s-]*([0-9a-fA-F]{24})$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
    if (picaPrefix != null) return EditionKey(Source.PICA, picaPrefix.groupValues[1].lowercase())
    val pureHex24 = Regex("""^[0-9a-fA-F]{24}$""").matchEntire(trimmed)
    if (pureHex24 != null) return EditionKey(Source.PICA, pureHex24.value.lowercase())
    return null
}

/**
 * 真实哔咔漫画（PicACG）协议适配器：
 * - 每次请求动态计算 5 段小写 HMAC-SHA256 签名；
 * - 支持多通道分流（app-channel 1/2/3）、画质档位与加密 Bearer Token 持久化。
 */
class RealPicaSource(
    private val configStore: SourceConfigStore,
    private val network: SourceNetworkRegistry,
    private val authVault: SourceAuthVault,
    private val sourcePrefsProvider: () -> SourcePrefs?,
) : MangaSource {

    override val source: Source = Source.PICA

    override val capabilities: SourceCapabilities = SourceCapabilities(
        pagination = PaginationMode.INDEXED,
        namespaces = false,
        sorts = listOf("latest", "popular", "likes"),
        maxParallel = 4,
        categoryKinds = setOf("pica_rank", "pica_cat", ExplorePartitionStore.CUSTOM_KW_KIND),
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=UTF-8".toMediaType()
    private val channelKey = ChannelKey(Source.PICA, Realm.STANDARD)
    private val cachedTags = ConcurrentHashMap<String, TagRef>()
    @Volatile
    private var cachedCategoriesList: List<CategoryRef>? = null
    @Volatile
    private var cachedCategoriesAt: Long = 0L
    private val categoryLock = Any()

    override fun parse(input: String): EditionKey? = parsePicaEditionKey(input)

    override suspend fun categories(): List<CategoryRef> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cachedCategoriesList?.takeIf { now - cachedCategoriesAt < 10 * 60_000L }?.let { return@withContext it }
        synchronized(categoryLock) {
            val again = System.currentTimeMillis()
            cachedCategoriesList?.takeIf { again - cachedCategoriesAt < 10 * 60_000L }?.let { return@withContext it }
            val ranks = listOf(
                CategoryRef(Source.PICA, "rank_day", "24小时榜", "pica_rank"),
                CategoryRef(Source.PICA, "rank_week", "7日榜", "pica_rank"),
                CategoryRef(Source.PICA, "rank_month", "30日榜", "pica_rank"),
                CategoryRef(Source.PICA, "rank_random", "随机本子", "pica_rank"),
                CategoryRef(Source.PICA, "rank_likes", "最多爱心", "pica_rank"),
                CategoryRef(Source.PICA, "rank_all", "最多指名", "pica_rank"),
            )
            val data = runCatching { apiRequest("categories", "GET") }.getOrNull()
            val arr = data?.jsonObject?.get("categories") as? JsonArray
            val cats = arr?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                if (obj["isWeb"]?.jsonPrimitive?.booleanOrNull == true) return@mapNotNull null
                val title = obj.str("title")
                if (title.isBlank()) null else CategoryRef(Source.PICA, title, title, "pica_cat")
            }.orEmpty()
            val result = ranks + cats
            cachedCategoriesList = result
            cachedCategoriesAt = if (cats.isNotEmpty()) System.currentTimeMillis() else System.currentTimeMillis() - (9 * 60_000L + 30_000L)
            result
        }
    }

    override suspend fun tags(prefix: String): List<TagRef> {
        val list = cachedTags.values.toList()
        if (prefix.isBlank()) return list.take(24)
        return list.filter { it.displayName.contains(prefix, ignoreCase = true) }.take(24)
    }

    override suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem> =
        withContext(Dispatchers.IO) {
            val page = (request as? PageRequest.Indexed)?.page ?: 1
            val selectedRank = query.filter.categories.firstOrNull {
                it.source == Source.PICA && it.kind.endsWith("rank")
            }
            val selectedCat = query.filter.categories.firstOrNull {
                it.source == Source.PICA && !it.kind.endsWith("rank") && ExplorePartitionStore.extractKeyword(it) == null
            }
            val customKeywords = query.filter.categories
                .filter { it.source == Source.PICA }
                .mapNotNull { ExplorePartitionStore.extractKeyword(it) }
            val sortCode = when (selectedRank?.id) {
                "rank_likes" -> "ld"
                "rank_all" -> "vd"
                else -> when (query.filter.sort) {
                    "popular" -> "vd"
                    "likes" -> "ld"
                    else -> "dd"
                }
            }
            val tagKeywords = query.filter.tags.filter { it.source == Source.PICA }.map { it.rawName }
            val keyword = (listOf(query.text.trim()).filter { it.isNotEmpty() } + customKeywords + tagKeywords)
                .distinct()
                .joinToString(" ")

            val data = when {
                keyword.isNotBlank() -> {
                    val payload = buildJsonObject {
                        put("keyword", keyword)
                        put("sort", sortCode)
                    }.toString()
                    apiRequest("comics/advanced-search?page=$page", "POST", payload)
                }
                selectedRank?.id == "rank_day" ->
                    apiRequest("comics/leaderboard?tt=H24&ct=VC", "GET")
                selectedRank?.id == "rank_week" ->
                    apiRequest("comics/leaderboard?tt=D7&ct=VC", "GET")
                selectedRank?.id == "rank_month" ->
                    apiRequest("comics/leaderboard?tt=D30&ct=VC", "GET")
                selectedRank?.id == "rank_random" ->
                    apiRequest("comics/random", "GET")
                else -> {
                    val catParam = selectedCat?.name?.let {
                        "&c=${URLEncoder.encode(it, "UTF-8").replace("+", "%20")}"
                    }.orEmpty()
                    apiRequest("comics?page=$page$catParam&s=$sortCode", "GET")
                }
            }

            // 排行榜与随机接口返回 data.comics 为 JsonArray；常规列表返回 data.comics.docs
            val comicsEl = data.jsonObject["comics"]
            if (comicsEl is JsonArray) {
                val items = comicsEl.mapNotNull { el -> parseComicSummary(el as? JsonObject ?: return@mapNotNull null) }
                return@withContext PageResult.Indexed(
                    items = items,
                    page = 1,
                    totalPages = if (items.isEmpty()) 0 else 1,
                )
            }
            val comicsObj = comicsEl as? JsonObject ?: return@withContext PageResult.Indexed(emptyList(), 1, 0)
            val docs = comicsObj["docs"] as? JsonArray ?: JsonArray(emptyList())
            val pages = comicsObj["pages"]?.jsonPrimitive?.intOrNull ?: if (docs.isEmpty()) 0 else page
            val items = docs.mapNotNull { el -> parseComicSummary(el as? JsonObject ?: return@mapNotNull null) }
            PageResult.Indexed(
                items = items,
                page = if (items.isEmpty()) 1 else page.coerceAtMost(pages.coerceAtLeast(1)),
                totalPages = if (items.isEmpty()) 0 else pages.coerceAtLeast(1),
            )
        }

    override suspend fun detail(remoteId: String): SourceItem = withContext(Dispatchers.IO) {
        val data = apiRequest("comics/$remoteId", "GET")
        val comic = data.jsonObject["comic"]?.jsonObject ?: throw IOException("哔咔详情数据缺失")
        parseComicSummary(comic) ?: throw IOException("哔咔详情解析失败")
    }

    override suspend fun chapters(remoteId: String): List<ChapterInfo> = withContext(Dispatchers.IO) {
        val firstData = apiRequestWithRetry("comics/$remoteId/eps?page=1", "GET")
        val firstEps = firstData.jsonObject["eps"]?.jsonObject ?: return@withContext emptyList()
        val totalPages = (firstEps["pages"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, MAX_CHAPTER_PAGES)
        val collected = mutableListOf<ChapterInfo>()
        collected.addAll(parseEpsDocs(firstEps["docs"] as? JsonArray))

        if (totalPages > 1) {
            val semaphore = Semaphore(3)
            val tailPages = coroutineScope {
                (2..totalPages).map { pageNum ->
                    async {
                        semaphore.withPermit {
                            currentCoroutineContext().ensureActive()
                            runCatching {
                                val data = apiRequestWithRetry("comics/$remoteId/eps?page=$pageNum", "GET")
                                val eps = data.jsonObject["eps"]?.jsonObject
                                parseEpsDocs(eps?.get("docs") as? JsonArray)
                            }.onFailure { err ->
                                runCatching { Log.w("PetaloPica", "chapters($remoteId) page=$pageNum failed: ${err.message}") }
                            }.getOrDefault(emptyList())
                        }
                    }
                }.awaitAll()
            }
            tailPages.forEach(collected::addAll)
        }
        normalizePicaChapters(collected)
    }

    override suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo> = withContext(Dispatchers.IO) {
        val requestedOrder = chapterId?.takeIf { it.isNotBlank() } ?: "1"
        val primaryResult = runCatching { fetchOrderPages(remoteId, requestedOrder) }
        val primaryPages = primaryResult.getOrNull()
        if (!primaryPages.isNullOrEmpty()) return@withContext primaryPages

        // 哔咔部分作品首话 order 并非 1（或 chapterId 未传/已失效）：
        // 自动查第 1 页 eps 提取真实最小 order 并回退加载一次，避免直接报加载失败。
        val primaryError = primaryResult.exceptionOrNull()
        val isAuthError = primaryError?.message?.contains("登录") == true
        if (!isAuthError && (chapterId.isNullOrBlank() || requestedOrder == "1")) {
            val firstEpsPage = runCatching {
                val data = apiRequestWithRetry("comics/$remoteId/eps?page=1", "GET")
                val eps = data.jsonObject["eps"]?.jsonObject
                parseEpsDocs(eps?.get("docs") as? JsonArray)
            }.getOrDefault(emptyList())
            val fallbackOrder = resolvePicaFallbackChapterOrder(requestedOrder, firstEpsPage)
            if (fallbackOrder != null) {
                val fallbackPages = runCatching { fetchOrderPages(remoteId, fallbackOrder) }.getOrNull()
                if (!fallbackPages.isNullOrEmpty()) return@withContext fallbackPages
            }
        }
        if (primaryError != null) throw primaryError
        emptyList()
    }

    private suspend fun fetchOrderPages(remoteId: String, order: String): List<PageInfo> {
        val firstData = apiRequestWithRetry("comics/$remoteId/order/$order/pages?page=1", "GET")
        val firstPagesObj = firstData.jsonObject["pages"]?.jsonObject ?: return emptyList()
        val totalPages = (firstPagesObj["pages"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, MAX_IMAGE_PAGES)
        val out = mutableListOf<PageInfo>()
        out.addAll(parsePageDocs(firstPagesObj["docs"] as? JsonArray))

        if (totalPages > 1) {
            val semaphore = Semaphore(3)
            val tailBatches = coroutineScope {
                (2..totalPages).map { pageNum ->
                    async {
                        semaphore.withPermit {
                            currentCoroutineContext().ensureActive()
                            val data = apiRequestWithRetry("comics/$remoteId/order/$order/pages?page=$pageNum", "GET")
                            val obj = data.jsonObject["pages"]?.jsonObject
                            parsePageDocs(obj?.get("docs") as? JsonArray)
                        }
                    }
                }.awaitAll()
            }
            tailBatches.forEach(out::addAll)
        }
        return out
    }

    private fun parseEpsDocs(docs: JsonArray?): List<ChapterInfo> {
        if (docs == null) return emptyList()
        val out = ArrayList<ChapterInfo>(docs.size)
        for (el in docs) {
            val obj = el as? JsonObject ?: continue
            val order = obj["order"]?.jsonPrimitive?.intOrNull ?: continue
            val title = obj.str("title").ifBlank { "第 $order 话" }
            out.add(ChapterInfo(id = order.toString(), title = title, pageCount = null))
        }
        return out
    }

    private fun parsePageDocs(docs: JsonArray?): List<PageInfo> {
        if (docs == null) return emptyList()
        val out = ArrayList<PageInfo>(docs.size)
        for (el in docs) {
            val media = (el as? JsonObject)?.get("media") as? JsonObject ?: continue
            val url = buildMediaUrl(media) ?: continue
            out.add(PageInfo(locator = url, width = null, height = null, revision = "1"))
        }
        return out
    }

    private suspend fun apiRequestWithRetry(
        path: String,
        method: String,
        jsonBody: String? = null,
        requireToken: Boolean = true,
        retries: Int = 1,
    ): JsonElement {
        var lastErr: Throwable? = null
        for (attempt in 0..retries) {
            currentCoroutineContext().ensureActive()
            try {
                return apiRequest(path, method, jsonBody, requireToken)
            } catch (e: Throwable) {
                lastErr = e
                val msg = e.message.orEmpty()
                if (attempt >= retries || msg.contains("登录") || msg.contains("HTTP 401") || msg.contains("HTTP 404")) {
                    throw e
                }
                delay(350L * (attempt + 1))
            }
        }
        throw lastErr ?: IOException("哔咔请求失败")
    }

    suspend fun login(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("email", email.trim())
                put("password", password)
            }.toString()
            val data = apiRequest("auth/sign-in", "POST", payload, requireToken = false)
            val token = data.jsonObject.str("token")
            if (token.isBlank()) throw IOException("未返回有效 Token")
            authVault.saveToken(channelKey, token, username = email.trim())
            cachedCategoriesList = null
            cachedCategoriesAt = 0L
            email.trim()
        }
    }

    suspend fun punchIn(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val data = apiRequest("users/punch-in", "POST", "{}").jsonObject
            val res = data["res"] as? JsonObject
            val status = res?.str("status").orEmpty()
            if (status.equals("ok", ignoreCase = true)) {
                "今日哔咔打卡成功！"
            } else {
                "今日已完成打卡"
            }
        }
    }

    suspend fun fetchComments(comicId: String, page: Int = 1): List<RemoteComment> = withContext(Dispatchers.IO) {
        val data = apiRequest("comics/$comicId/comments?page=$page", "GET").jsonObject
        val result = mutableListOf<RemoteComment>()
        fun parseOne(obj: JsonObject, isTop: Boolean): RemoteComment? {
            val content = obj.str("content")
            if (content.isBlank()) return null
            val userObj = obj["_user"] as? JsonObject
            val author = userObj?.str("name").orEmpty().ifBlank { "哔咔骑士" }
            val createdAt = obj.str("created_at").take(10)
            val likes = obj["likesCount"]?.jsonPrimitive?.intOrNull ?: 0
            return RemoteComment(
                id = obj.str("_id").ifBlank { "${comicId}_${result.size}" },
                author = author,
                content = content,
                timeText = createdAt,
                likes = likes,
                isTop = isTop,
            )
        }
        (data["topComments"] as? JsonArray)?.forEach { el ->
            (el as? JsonObject)?.let { parseOne(it, true) }?.let(result::add)
        }
        val docs = (data["comments"] as? JsonObject)?.get("docs") as? JsonArray
        docs?.forEach { el ->
            (el as? JsonObject)?.let { parseOne(it, false) }?.let(result::add)
        }
        result.distinctBy { it.id }
    }

    suspend fun fetchFavorites(
        maxPages: Int = 50,
        onProgress: (page: Int, count: Int) -> Unit = { _, _ -> },
    ): List<SourceItem> = withContext(Dispatchers.IO) {
        val out = mutableListOf<SourceItem>()
        val seenIds = HashSet<String>()
        for (p in 1..maxPages.coerceIn(1, 50)) {
            val data = apiRequest("users/favourite?s=dd&page=$p", "GET").jsonObject
            val comicsObj = data["comics"] as? JsonObject ?: break
            val docs = comicsObj["docs"] as? JsonArray ?: break
            if (docs.isEmpty()) break
            for (el in docs) {
                val parsed = parseComicSummary(el as? JsonObject ?: continue) ?: continue
                if (seenIds.add(parsed.key.remoteId)) out.add(parsed)
            }
            onProgress(p, out.size)
            val totalPages = comicsObj["pages"]?.jsonPrimitive?.intOrNull ?: 1
            if (p >= totalPages) break
        }
        out
    }

    suspend fun postComment(comicId: String, content: String): String = withContext(Dispatchers.IO) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) throw IOException("评论内容不能为空")
        val payload = buildJsonObject { put("content", trimmed) }.toString()
        apiRequest("comics/$comicId/comments", "POST", payload, requireToken = true)
        "评论已发布"
    }

    suspend fun likeComment(commentId: String): Boolean = withContext(Dispatchers.IO) {
        val data = apiRequest("comments/$commentId/like", "POST", "{}", requireToken = true)
        data.jsonObject.str("action").equals("like", ignoreCase = true)
    }

    suspend fun toggleFavorite(comicId: String) = withContext(Dispatchers.IO) {
        apiRequest("comics/$comicId/favourite", "POST", "{}")
    }

    private fun parseComicSummary(obj: JsonObject): SourceItem? {
        val id = obj.str("_id").ifBlank { obj.str("id") }
        if (id.isBlank()) return null
        val title = obj.str("title").ifBlank { "PICA#$id" }
        val author = obj.str("author").ifBlank { null }
        val cover = (obj["thumb"] as? JsonObject)?.let(::buildMediaUrl)
        val cats = (obj["categories"] as? JsonArray)?.mapNotNull { el ->
            val c = el.jsonPrimitive.contentOrNull?.trim().orEmpty()
            if (c.isEmpty()) null else CategoryRef(Source.PICA, c, c, "pica_cat")
        }.orEmpty()
        val tags = (obj["tags"] as? JsonArray)?.mapNotNull { el ->
            val t = el.jsonPrimitive.contentOrNull?.trim().orEmpty()
            if (t.isEmpty()) null else TagRef(Source.PICA, null, t, t).also { cachedTags[t] = it }
        }.orEmpty()
        val pagesCount = obj["pagesCount"]?.jsonPrimitive?.intOrNull
        val epsCount = obj["epsCount"]?.jsonPrimitive?.intOrNull ?: 1
        return SourceItem(
            key = EditionKey(Source.PICA, id),
            title = title,
            author = author,
            cover = cover,
            synopsis = obj.str("description").ifBlank { null },
            tags = tags,
            categories = cats,
            totalPages = pagesCount,
            chapterCount = epsCount.coerceAtLeast(1),
        )
    }

    private fun buildMediaUrl(media: JsonObject): String? =
        normalizeMediaUrl(media.str("fileServer"), media.str("path"))

    companion object {
        private const val MAX_CHAPTER_PAGES = 50
        private const val MAX_IMAGE_PAGES = 60

        /**
         * 哔咔章节去重并按数字话号升序排列（纯 JVM 可测）。
         */
        internal fun normalizePicaChapters(raw: List<ChapterInfo>): List<ChapterInfo> {
            val byId = LinkedHashMap<String, ChapterInfo>(raw.size)
            for (ch in raw) {
                val key = ch.id.trim()
                if (key.isEmpty()) continue
                val existing = byId[key]
                if (existing == null || (existing.title.isBlank() && ch.title.isNotBlank())) {
                    byId[key] = ch.copy(id = key)
                }
            }
            return byId.values.sortedWith(
                compareBy<ChapterInfo> { it.id.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.id },
            )
        }

        /**
         * 当默认/请求的首话 order 加载为空或失败时，从 eps 列表选出真实最小 order 作为兜底。
         */
        internal fun resolvePicaFallbackChapterOrder(
            requestedOrder: String?,
            firstPageChapters: List<ChapterInfo>,
        ): String? {
            val normalized = normalizePicaChapters(firstPageChapters)
            val candidate = normalized.firstOrNull()?.id?.takeIf { it.isNotBlank() } ?: return null
            return if (candidate == requestedOrder?.trim()) null else candidate
        }
        /**
         * 规范化哔咔图片直链：
         * - path 以 `tobeimg/` 开头时走 `https://img.picacomic.com/<rest>`（严禁加 `/static/`）；
         * - path 以 `tobs/` 开头时走 `https://storage-b.picacomic.com/static/<rest>`；
         * - 其余路径按 `fileServer/static/path`（若已含 `static/` 则不重复拼接）。
         */
        fun normalizeMediaUrl(fileServer: String, rawPath: String): String? {
            val server = fileServer.trim().trimEnd('/')
            val path = rawPath.trim().trimStart('/')
            if (path.isBlank()) return null
            if (path.startsWith("http://") || path.startsWith("https://")) return path
            return when {
                path.startsWith("tobeimg/") ->
                    "https://img.picacomic.com/${path.removePrefix("tobeimg/")}"
                path.startsWith("tobs/") ->
                    "https://storage-b.picacomic.com/static/${path.removePrefix("tobs/")}"
                server.isBlank() -> null
                path.startsWith("static/") -> "$server/$path"
                else -> "$server/static/$path"
            }
        }

        /**
         * 从 imgproxy 形式的 `.../rs:fill:.../aHR0cHM6Ly9....jpg` 中解码出原始源图直链作为兜底。
         */
        fun decodeImgProxyOriginUrl(url: String): String? {
            val lastSeg = url.substringAfterLast('/').substringBefore('?')
            val b64 = lastSeg.substringBeforeLast('.', missingDelimiterValue = lastSeg)
            if (b64.length < 16) return null
            return runCatching {
                val padded = b64.replace('-', '+').replace('_', '/').let { s ->
                    val rem = s.length % 4
                    if (rem == 0) s else s + "=".repeat(4 - rem)
                }
                val decoded = java.util.Base64.getDecoder().decode(padded).toString(Charsets.UTF_8)
                if (decoded.startsWith("https://") || decoded.startsWith("http://")) decoded else null
            }.getOrNull()
        }
    }

    private fun apiRequest(
        path: String,
        method: String,
        jsonBody: String? = null,
        requireToken: Boolean = true,
    ): JsonElement {
        val cfg = configStore.current().pica
        val token = authVault.token(channelKey)
        if (requireToken && token.isNullOrBlank()) {
            throw IOException("哔咔漫画需登录后浏览，请先在「我的 → 哔咔漫画」登录账号")
        }
        val prefs = sourcePrefsProvider()
        val channel = configStore.resolvePicaChannel(prefs?.apiRoute)
        val quality = prefs?.quality ?: Quality.STANDARD
        val headers = PicaSigner.buildHeaders(
            path = path,
            method = method,
            cfg = cfg,
            channel = channel,
            quality = quality,
            bearerToken = if (requireToken) token else null,
        )
        val url = "${cfg.apiBaseUrl.trimEnd('/')}/${path.trimStart('/')}"
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        if (method.equals("POST", ignoreCase = true)) {
            reqBuilder.post((jsonBody ?: "{}").toRequestBody(jsonMedia))
        } else {
            reqBuilder.get()
        }
        val client = network.client(channelKey).newBuilder()
            .callTimeout(18, TimeUnit.SECONDS)
            .build()
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 401) {
                runCatching { Log.w("PetaloPica", "apiRequest($path) HTTP 401 -> clear stale Pica token: ${raw.take(120)}") }
                authVault.clear(channelKey)
                throw IOException("哔咔登录已过期，请重新登录")
            }
            if (!resp.isSuccessful) {
                throw IOException("哔咔请求失败 HTTP ${resp.code}")
            }
            val obj = json.parseToJsonElement(raw).jsonObject
            val code = obj["code"]?.jsonPrimitive?.intOrNull ?: 200
            if (code != 200) {
                throw IOException(obj.str("message").ifBlank { "哔咔错误 $code" })
            }
            return obj["data"] ?: JsonObject(emptyMap())
        }
    }

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
