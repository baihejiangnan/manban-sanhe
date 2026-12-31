package com.manbansanhe.app.data.source.jm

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
import com.manbansanhe.app.contract.Query
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceCapabilities
import com.manbansanhe.app.contract.SourceItem
import com.manbansanhe.app.contract.SourceNetworkRegistry
import com.manbansanhe.app.contract.SourcePrefs
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.auth.SourceAuthVault
import com.manbansanhe.app.data.config.RouteConfigAlgorithms
import com.manbansanhe.app.data.config.SourceConfigStore
import com.manbansanhe.app.data.network.SmartIpv4Dns
import com.manbansanhe.app.data.extras.RemoteComment
import com.manbansanhe.app.data.prefs.ExplorePartitionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 真实 JM天堂（禁漫）移动端协议适配器：
 * - 外置 API 域名与图片域名分离（支持分流切换与故障回退）；
 * - 标准 token / tokenparam 头部 + AES-256-ECB 响应自动解密；
 * - 图片反混淆由 JmDescrambleTransform 在网络落盘阶段统一完成。
 */
internal const val JM_API_FALLBACK_LIMIT = 3
internal const val JM_AUTH_EXPIRED_MESSAGE = "JM 登录态已失效或未登录，请在「我的 → JM天堂」重新登录"

data class JmFavoritesFetchResult(
    val items: List<SourceItem>,
    val folderCount: Int,
    val reportedTotal: Int,
    val remoteAddedAtMs: Map<String, Long> = emptyMap(),
)

/**
 * JM 番号 / 车牌直达解析（纯 JVM）：
 * - JM123456 / jm 123456 / jm:123456 / jm#123456（前缀大小写不敏感）；
 * - 纯 5~7 位数字（兼容至 9 位）；
 * - 常见禁漫作品 URL（/album/{id}、/photo/{id}）。
 */
internal fun parseJmEditionKey(input: String): EditionKey? {
    val trimmed = input.trim()
    val urlMatch = Regex("""(?:album|photo)/(\d{4,10})""", RegexOption.IGNORE_CASE).find(trimmed)
    if (urlMatch != null) return EditionKey(Source.JM, urlMatch.groupValues[1])
    val codeMatch = Regex("""^jm[#:\s-]*(\d{4,10})$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
    if (codeMatch != null) return EditionKey(Source.JM, codeMatch.groupValues[1])
    val pureDigits = Regex("""^\d{5,9}$""").matchEntire(trimmed)
    if (pureDigits != null) return EditionKey(Source.JM, pureDigits.value)
    return null
}

/**
 * 解析单条 JM 收藏记录中可能附带的收藏时间（秒或毫秒），仅接受合理 Unix 时间戳。
 */
internal fun parseJmFavoriteAddedAtMs(obj: JsonObject): Long? {
    for (key in listOf("addtime", "favorite_time", "fav_time")) {
        val prim = obj[key] as? JsonPrimitive ?: continue
        val raw = prim.contentOrNull?.trim().orEmpty()
        val v = raw.toLongOrNull() ?: continue
        when {
            v in 1_000_000_000L..99_999_999_999L -> return v * 1_000L
            v > 1_000_000_000_000L && v < 4_000_000_000_000L -> return v
        }
    }
    return null
}

data class JmDailyInfo(
    val dailyId: String,
    val checkedInToday: Boolean = false,
    val rawJson: String = "",
)

enum class JmCheckInStatus { SUCCESS, ALREADY_CHECKED_IN }

data class JmCheckInResult(
    val status: JmCheckInStatus,
    val message: String = "",
    val dailyId: String = "",
) {
    val alreadyCheckedIn: Boolean get() = status == JmCheckInStatus.ALREADY_CHECKED_IN
    val code: Int get() = if (status == JmCheckInStatus.SUCCESS) 0 else 1
    val msg: String get() = message
}

internal fun isJmAuthExpiredError(e: Throwable): Boolean {
    return generateSequence(e) { it.cause }
        .mapNotNull { it.message }
        .any { msg -> msg.contains("401") || msg.contains("請先登入會員") || msg.contains("请先登录") }
}

class RealJmSource(
    private val configStore: SourceConfigStore,
    private val network: SourceNetworkRegistry,
    private val authVault: SourceAuthVault,
    private val sourcePrefsProvider: () -> SourcePrefs?,
) : MangaSource {

    override val source: Source = Source.JM

    override val capabilities: SourceCapabilities = SourceCapabilities(
        pagination = PaginationMode.INDEXED,
        namespaces = false,
        sorts = listOf("latest", "popular", "likes"),
        maxParallel = 4,
        categoryKinds = setOf("jm_rank", "jm_cat", ExplorePartitionStore.CUSTOM_KW_KIND),
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val channelKey = ChannelKey(Source.JM, Realm.STANDARD)
    private val cachedTags = ConcurrentHashMap<String, TagRef>()
    private val cachedChapters = ConcurrentHashMap<String, List<ChapterInfo>>()
    @Volatile
    private var preferredApiDomain: String? = null
    private val settingSynced = AtomicBoolean(false)
    private val dynamicSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var cachedCategoriesList: List<CategoryRef>? = null
    @Volatile
    private var cachedCategoriesAt: Long = 0L
    private val categoryMutex = Mutex()

    override fun parse(input: String): EditionKey? = parseJmEditionKey(input)

    override suspend fun categories(): List<CategoryRef> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cachedCategoriesList?.takeIf { now - cachedCategoriesAt < 10 * 60_000L }?.let { return@withContext it }
        categoryMutex.withLock {
            val again = System.currentTimeMillis()
            cachedCategoriesList?.takeIf { again - cachedCategoriesAt < 10 * 60_000L }?.let { return@withContext it }
            val ranks = listOf(
                CategoryRef(Source.JM, "rank_day", "日榜", "jm_rank"),
                CategoryRef(Source.JM, "rank_week", "周榜", "jm_rank"),
                CategoryRef(Source.JM, "rank_month", "月榜", "jm_rank"),
                CategoryRef(Source.JM, "rank_all", "最多观看", "jm_rank"),
                CategoryRef(Source.JM, "rank_likes", "最多收藏", "jm_rank"),
            )
            val data = runCatching { apiGet("/categories") }.getOrNull()
            val parsed = data?.jsonObject?.get("categories")?.let { el ->
                (el as? JsonArray)?.mapNotNull { item ->
                    val obj = item as? JsonObject ?: return@mapNotNull null
                    val slug = obj.str("slug").ifBlank { obj.str("CID") }
                    val name = obj.str("name")
                    if (slug.isNotBlank() && name.isNotBlank() && slug != "0") {
                        CategoryRef(Source.JM, slug, name, "jm_cat")
                    } else null
                }
            }.orEmpty()
            val cats = parsed.ifEmpty {
                listOf(
                    CategoryRef(Source.JM, "doujin", "同人", "jm_cat"),
                    CategoryRef(Source.JM, "single", "单本", "jm_cat"),
                    CategoryRef(Source.JM, "short", "短篇", "jm_cat"),
                    CategoryRef(Source.JM, "hanman", "韩漫", "jm_cat"),
                    CategoryRef(Source.JM, "meiman", "美漫", "jm_cat"),
                    CategoryRef(Source.JM, "another", "其他", "jm_cat"),
                )
            }
            val result = ranks + cats
            // 仅当远端拉取成功时缓存 10 分钟；降级兜底缓存 45 秒避免高频风暴重试
            cachedCategoriesList = result
            cachedCategoriesAt = if (parsed.isNotEmpty()) System.currentTimeMillis() else System.currentTimeMillis() - (9 * 60_000L + 15_000L)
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
                it.source == Source.JM && it.kind.endsWith("rank")
            }
            val selectedCat = query.filter.categories.firstOrNull {
                it.source == Source.JM && !it.kind.endsWith("rank") && ExplorePartitionStore.extractKeyword(it) == null
            }
            val customKeywords = query.filter.categories
                .filter { it.source == Source.JM }
                .mapNotNull { ExplorePartitionStore.extractKeyword(it) }
            val sortCode = when (selectedRank?.id) {
                "rank_day" -> "mv_t"
                "rank_week" -> "mv_w"
                "rank_month" -> "mv_m"
                "rank_all" -> "mv"
                "rank_likes" -> "tf"
                else -> when (query.filter.sort) {
                    "popular" -> "mv"
                    "likes" -> "tf"
                    else -> "mr"
                }
            }
            val tagKeywords = query.filter.tags.filter { it.source == Source.JM }.map { it.rawName }
            val searchWord = (listOf(query.text.trim()).filter { it.isNotEmpty() } + customKeywords + tagKeywords)
                .distinct()
                .joinToString(" ")

            val data = if (searchWord.isNotBlank()) {
                apiGet(
                    "/search",
                    mapOf(
                        "search_query" to searchWord,
                        "page" to page.toString(),
                        "o" to sortCode,
                    ),
                )
            } else {
                apiGet(
                    "/categories/filter",
                    mapOf(
                        "page" to page.toString(),
                        "o" to sortCode,
                        "c" to (selectedCat?.id ?: "0"),
                    ),
                )
            }

            val obj = data.jsonObject
            val contentArr = obj["content"] as? JsonArray ?: JsonArray(emptyList())
            val totalCount = obj["total"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                ?: obj["total"]?.jsonPrimitive?.intOrNull
                ?: contentArr.size
            val perPage = contentArr.size.coerceAtLeast(request.size.coerceAtLeast(20))
            val totalPages = if (contentArr.isEmpty()) 0 else maxOf(page, (totalCount + perPage - 1) / perPage)
            val imgDomain = currentImageDomain()

            val items = contentArr.mapNotNull { el ->
                val itemObj = el as? JsonObject ?: return@mapNotNull null
                val id = itemObj.str("id").ifBlank { return@mapNotNull null }
                val title = itemObj.str("name").ifBlank { "JM$id" }
                val author = itemObj.str("author").ifBlank { null }
                val cover = "https://$imgDomain/media/albums/${id}_3x4.jpg"
                val catTitle = (itemObj["category"] as? JsonObject)?.str("title").orEmpty()
                val subCatTitle = (itemObj["category_sub"] as? JsonObject)?.str("title").orEmpty()
                val cats = buildList {
                    if (catTitle.isNotBlank()) add(CategoryRef(Source.JM, catTitle, catTitle, "jm_cat"))
                    if (subCatTitle.isNotBlank() && !subCatTitle.equals(catTitle, ignoreCase = true)) {
                        add(CategoryRef(Source.JM, subCatTitle, subCatTitle, "jm_sub_cat"))
                    }
                }
                val itemTags = (itemObj["tags"] as? JsonArray)?.mapNotNull { tEl ->
                    val raw = tEl.jsonPrimitive.contentOrNull?.trim().orEmpty()
                    if (raw.isEmpty()) null else TagRef(Source.JM, null, raw, raw).also { cachedTags[raw] = it }
                }.orEmpty()
                SourceItem(
                    key = EditionKey(Source.JM, id),
                    title = title,
                    author = author,
                    cover = cover,
                    synopsis = itemObj.str("description").ifBlank { null },
                    tags = itemTags,
                    categories = cats,
                    totalPages = null,
                    chapterCount = 1,
                )
            }
            val pageResult = PageResult.Indexed(items = items, page = if (items.isEmpty()) 1 else page, totalPages = totalPages)
            if (!settingSynced.get()) {
                dynamicSyncScope.launch { syncDynamicImageHostIfNeeded() }
            }
            pageResult
        }

    override suspend fun detail(remoteId: String): SourceItem = withContext(Dispatchers.IO) {
        try {
            detailInternal(remoteId)
        } catch (e: Throwable) {
            runCatching { Log.w("PetaloJM", "detail($remoteId) failed: ${e.javaClass.simpleName}: ${e.message}") }
            throw e
        }
    }

    /**
     * 轻量极速拉取单本 JM 漫画的真实标签（专供标签排除过滤在列表/搜索接口缺失 tags 时按需补查）：
     * - 单域名短超时（4s/5s/6s），绝不拖垮列表加载；失败静默返回 null 由上层回退处理；
     * - 命中后自动注册进内存 cachedTags 供管理页发现使用。
     */
    suspend fun fetchAlbumTagsQuick(remoteId: String): List<TagRef>? = withContext(Dispatchers.IO) {
        runCatching {
            val obj = apiGetQuick("/album", mapOf("id" to remoteId)).jsonObject
            (obj["tags"] as? JsonArray)?.mapNotNull { el ->
                val t = el.jsonPrimitive.contentOrNull?.trim().orEmpty()
                if (t.isEmpty()) null else TagRef(Source.JM, null, t, t).also { cachedTags[t] = it }
            }.orEmpty()
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }.getOrNull()
    }

    private suspend fun detailInternal(remoteId: String): SourceItem = run {
        val obj = apiGet("/album", mapOf("id" to remoteId)).jsonObject
        val id = obj.str("id").ifBlank { remoteId }
        val title = obj.str("name").ifBlank { "JM$id" }
        val authors = (obj["author"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.filter { it.isNotBlank() }.orEmpty()
        val tags = (obj["tags"] as? JsonArray)?.mapNotNull { el ->
            val t = el.jsonPrimitive.contentOrNull?.trim().orEmpty()
            if (t.isEmpty()) null else TagRef(Source.JM, null, t, t).also { cachedTags[t] = it }
        }.orEmpty()

        val seriesArr = obj["series"] as? JsonArray ?: JsonArray(emptyList())
        val chapters = if (seriesArr.isNotEmpty()) {
            seriesArr.mapIndexedNotNull { idx, el ->
                val s = el as? JsonObject ?: return@mapIndexedNotNull null
                val cid = s.str("id").ifBlank { return@mapIndexedNotNull null }
                val sort = s.str("sort").ifBlank { (idx + 1).toString() }
                val name = s.str("name").ifBlank { "第 $sort 话" }
                ChapterInfo(id = cid, title = name, pageCount = null)
            }
        } else {
            emptyList()
        }
        cachedChapters[id] = chapters

        val imgDomain = currentImageDomain()
        SourceItem(
            key = EditionKey(Source.JM, id),
            title = title,
            author = authors.joinToString(" / ").ifBlank { null },
            cover = "https://$imgDomain/media/albums/${id}_3x4.jpg",
            synopsis = obj.str("description").ifBlank { null },
            tags = tags,
            categories = emptyList(),
            totalPages = null,
            chapterCount = chapters.size.coerceAtLeast(1),
        )
    }

    override suspend fun chapters(remoteId: String): List<ChapterInfo> = withContext(Dispatchers.IO) {
        cachedChapters[remoteId] ?: run {
            detail(remoteId)
            cachedChapters[remoteId].orEmpty()
        }
    }

    override suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo> = withContext(Dispatchers.IO) {
        try {
            pagesInternal(remoteId, chapterId)
        } catch (e: Throwable) {
            runCatching { Log.w("PetaloJM", "pages($remoteId, $chapterId) failed: ${e.javaClass.simpleName}: ${e.message}") }
            throw e
        }
    }

    private suspend fun pagesInternal(remoteId: String, chapterId: String?): List<PageInfo> {
        val targetId = chapterId?.takeIf { it.isNotBlank() } ?: remoteId
        val obj = apiGet("/chapter", mapOf("id" to targetId)).jsonObject
        val imagesArr = obj["images"] as? JsonArray ?: JsonArray(emptyList())
        val imgDomain = currentImageDomain()
        return imagesArr.mapNotNull { el ->
            val file = el.jsonPrimitive.contentOrNull?.trim().orEmpty()
            if (file.isEmpty()) return@mapNotNull null
            PageInfo(
                locator = "https://$imgDomain/media/photos/$targetId/$file",
                width = null,
                height = null,
                revision = "1",
            )
        }
    }

    suspend fun login(username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cfg = configStore.current().jm
            val domains = orderedApiDomains(cfg.apiDomains).take(3)
            // 登录前清理旧 AVS，避免残留失效会话干扰登录（与 JMComic-Crawler-Python 一致）
            authVault.clear(channelKey)
            val loginClient = network.client(channelKey).newBuilder()
                .dns(SmartIpv4Dns)
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .writeTimeout(8, TimeUnit.SECONDS)
                .callTimeout(16, TimeUnit.SECONDS)
                .build()
            var lastErr: Throwable? = null

            for (domain in domains) {
                try {
                    runCatching { Log.i("PetaloJM", "login trying $domain ...") }
                    val ts = System.currentTimeMillis() / 1000L
                    val form = FormBody.Builder()
                        .add("username", username.trim())
                        .add("password", password)
                        .build()
                    val req = Request.Builder()
                        .url("https://$domain/login")
                        .post(form)
                        .header("User-Agent", JM_APP_USER_AGENT)
                        .header("token", JmCrypto.buildToken(ts, cfg.appSecret))
                        .header("tokenparam", JmCrypto.buildTokenParam(ts, cfg.appVersion))
                        .build()
                    val obj = executeAndDecrypt(req, ts, cfg.dataSecret, clientOverride = loginClient).jsonObject
                    val avs = obj.str("s").ifBlank { null }
                    val jwt = obj.str("jwttoken").ifBlank { null }
                    val nick = obj.str("username").ifBlank { username.trim() }
                    val uid = obj.str("uid").ifBlank { obj.str("user_id") }
                    if (avs == null && jwt == null) {
                        val serverMsg = obj.str("message").ifBlank { obj.str("errorMsg") }
                        throw IOException(serverMsg.ifBlank { "登录响应缺少有效会话凭据" })
                    }
                    preferredApiDomain = domain
                    val respKeys = obj.keys.joinToString(",")
                    authVault.saveJmSession(
                        avs = avs,
                        jwtToken = jwt,
                        username = nick,
                        apiDomains = cfg.apiDomains,
                        userId = uid.ifBlank { null },
                    )
                    runCatching {
                        Log.i(
                            "PetaloJM",
                            "login SUCCESS on $domain user=$nick keys=[$respKeys] hasAvs=${!avs.isNullOrBlank()} hasJwt=${!jwt.isNullOrBlank()}",
                        )
                    }
                    return@runCatching nick
                } catch (e: Throwable) {
                    lastErr = e
                    runCatching { Log.w("PetaloJM", "login($domain) failed: ${e.javaClass.simpleName}: ${e.message}") }
                    // 明确的账号/密码错误不必继续轮询其它节点
                    val msg = e.message.orEmpty()
                    if (msg.contains("密码") || msg.contains("密碼") || msg.contains("帳號") || msg.contains("账号") ||
                        msg.contains("password", ignoreCase = true) || msg.contains("驗證") || msg.contains("验证")
                    ) {
                        throw e
                    }
                }
            }
            throw IOException("JM 登录失败：${lastErr?.message ?: "所有节点不可达"}", lastErr)
        }
    }

    suspend fun fetchComments(aid: String, page: Int = 1): List<RemoteComment> = withContext(Dispatchers.IO) {
        val data = apiGet("/forum", mapOf("mode" to "manhua", "aid" to aid, "page" to page.toString())).jsonObject
        val arr = data["list"] as? JsonArray ?: return@withContext emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val content = obj.str("content").replace(Regex("""<[^>]+>"""), "").trim()
            if (content.isBlank()) return@mapNotNull null
            RemoteComment(
                id = obj.str("CID").ifBlank { "${aid}_${obj.str("addtime")}" },
                author = obj.str("nickname").ifBlank { obj.str("username").ifBlank { "JM 漫友" } },
                content = content,
                timeText = obj.str("addtime"),
                likes = obj["likes"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: obj["likes"]?.jsonPrimitive?.intOrNull ?: 0,
            )
        }
    }

    suspend fun fetchFavorites(
        maxPages: Int = 50,
        onProgress: (page: Int, count: Int) -> Unit = { _, _ -> },
    ): List<SourceItem> = fetchFavoritesDetailed(maxPages = maxPages, onProgress = onProgress).items

    suspend fun fetchFavoritesDetailed(
        maxPages: Int = 50,
        onProgress: (page: Int, count: Int) -> Unit = { _, _ -> },
    ): JmFavoritesFetchResult = withContext(Dispatchers.IO) {
        if (!authVault.isLoggedIn(channelKey)) {
            throw IOException("请先在「我的 → JM天堂」登录账号后再同步云端收藏")
        }
        val imgDomain = currentImageDomain()
        val out = mutableListOf<SourceItem>()
        val seenIds = HashSet<String>()
        val remoteAddedAt = mutableMapOf<String, Long>()
        val folderIds = mutableListOf("0")
        var reportedTotal = 0
        val pageLimit = maxPages.coerceIn(1, 50)

        // folder_id="0" 即全部收藏且 o="mr" 按收藏时间倒序：先完整分页拉取，自定义文件夹仅补漏。
        suspend fun fetchFolder(folderId: String): Int {
            var folderTotal = 0
            var folderSeenCount = 0
            for (p in 1..pageLimit) {
                currentCoroutineContext().ensureActive()
                val obj = apiGet(
                    "/favorite",
                    mapOf(
                        "page" to p.toString(),
                        "folder_id" to folderId,
                        "o" to "mr",
                    ),
                ).jsonObject
                if (p == 1) {
                    for (f in (obj["folder_list"] as? JsonArray).orEmpty()) {
                        val fo = f as? JsonObject ?: continue
                        val fid = fo.str("FID").ifBlank { fo.str("fid").ifBlank { fo.str("id") } }
                        if (fid.isNotBlank() && fid != "0" && fid !in folderIds) {
                            folderIds.add(fid)
                        }
                    }
                }
                val arr = obj["list"] as? JsonArray ?: break
                val total = obj["total"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: obj["total"]?.jsonPrimitive?.intOrNull
                    ?: 0
                if (p == 1) {
                    folderTotal = total
                    if (folderId == "0" && folderTotal > 0) reportedTotal = folderTotal
                }
                runCatching {
                    Log.i(
                        "PetaloJM",
                        "fetchFavorites folder=$folderId page=$p count=${arr.size} total=$total seen=$folderSeenCount",
                    )
                }
                if (arr.isEmpty()) break
                folderSeenCount += arr.size
                for (el in arr) {
                    val itemObj = el as? JsonObject ?: continue
                    val id = itemObj.str("id").ifBlank { continue }
                    if (!seenIds.add(id)) continue
                    parseJmFavoriteAddedAtMs(itemObj)?.let { remoteAddedAt[id] = it }
                    val title = itemObj.str("name").ifBlank { "JM$id" }
                    val author = itemObj.str("author").ifBlank { null }
                    out.add(
                        SourceItem(
                            key = EditionKey(Source.JM, id),
                            title = title,
                            author = author,
                            cover = "https://$imgDomain/media/albums/${id}_3x4.jpg",
                            synopsis = itemObj.str("description").ifBlank { null },
                            tags = emptyList(),
                            categories = emptyList(),
                            totalPages = null,
                            chapterCount = 1,
                        ),
                    )
                }
                onProgress(p, out.size)
                if (folderTotal > 0 && folderSeenCount >= folderTotal) break
            }
            return folderTotal
        }

        var index = 0
        while (index < folderIds.size) {
            currentCoroutineContext().ensureActive()
            val fid = folderIds[index++]
            fetchFolder(fid)
        }
        JmFavoritesFetchResult(
            items = out,
            folderCount = folderIds.size,
            reportedTotal = if (reportedTotal > 0) reportedTotal else out.size,
            remoteAddedAtMs = remoteAddedAt,
        )
    }

    suspend fun fetchDailyInfo(): Result<JmDailyInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = authVault.jmUserId()
                ?: throw IOException("未找到 JM 用户 UID，请在「我的 → JM天堂」重新登录后再签到")
            val obj = apiGet("/daily", mapOf("user_id" to uid)).jsonObject
            val nested = obj["data"] as? JsonObject
            val dailyId = obj.str("daily_id").ifBlank { nested?.str("daily_id").orEmpty() }
            val checkedToday = isJmDailyChecked(obj) || (nested != null && isJmDailyChecked(nested))
            JmDailyInfo(dailyId = dailyId, checkedInToday = checkedToday, rawJson = obj.toString())
        }
    }

    suspend fun dailyCheckIn(): Result<JmCheckInResult> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = authVault.jmUserId()
                ?: throw IOException("未找到 JM 用户 UID，请在「我的 → JM天堂」重新登录后再签到")
            val info = fetchDailyInfo().getOrThrow()
            val dailyId = info.dailyId.trim()
            if (dailyId.isBlank()) throw IOException("JM 未返回 daily_id，暂时无法签到")
            val form = FormBody.Builder()
                .add("user_id", uid)
                .add("daily_id", dailyId)
                .build()
            val response = try {
                apiPostFormOnce("/daily_chk", form)
            } catch (e: Throwable) {
                val msg = e.message.orEmpty()
                if (isJmAlreadyCheckedMessage(msg)) {
                    return@runCatching JmCheckInResult(
                        status = JmCheckInStatus.ALREADY_CHECKED_IN,
                        message = msg.ifBlank { "今日已签到" },
                        dailyId = dailyId,
                    )
                }
                throw e
            }
            val obj = response as? JsonObject
            val dataObj = obj?.get("data") as? JsonObject
            val dataCode = dataObj?.get("code")?.jsonPrimitive?.intOrNull
                ?: (obj?.get("data")?.jsonPrimitive?.let { runCatching { it.content.toInt() }.getOrNull() })
            val msg = listOfNotNull(
                obj?.str("msg")?.ifBlank { null },
                obj?.str("message")?.ifBlank { null },
                obj?.str("error")?.ifBlank { null },
                dataObj?.str("msg")?.ifBlank { null },
                dataObj?.str("message")?.ifBlank { null },
            ).joinToString(" ").ifBlank { response.toString() }
            when {
                dataCode == 1 || isJmAlreadyCheckedMessage(msg) -> JmCheckInResult(
                    status = JmCheckInStatus.ALREADY_CHECKED_IN,
                    message = msg.ifBlank { "今日已签到" },
                    dailyId = dailyId,
                )
                dataCode != null && dataCode != 0 -> throw IOException(msg.ifBlank { "JM 签到失败（code=$dataCode）" })
                response is JsonArray && response.isEmpty() -> throw IOException("JM 签到返回空数据，请稍后重试")
                !obj?.str("error").isNullOrBlank() -> throw IOException(msg)
                else -> JmCheckInResult(
                    status = JmCheckInStatus.SUCCESS,
                    message = msg.ifBlank { "签到成功" },
                    dailyId = dailyId,
                )
            }
        }
    }

    private fun isJmAlreadyCheckedMessage(text: String): Boolean {
        val lower = text.lowercase()
        return text.contains("已經簽到") || text.contains("已经签到") ||
            text.contains("簽到過") || text.contains("签到过") ||
            lower.contains("finished") || lower.contains("already")
    }

    private fun isJmDailyChecked(obj: JsonObject): Boolean {
        for (key in listOf("is_check", "is_checked", "checked", "checked_in", "signed")) {
            val el = obj[key] as? JsonPrimitive ?: continue
            val v = el.contentOrNull?.trim().orEmpty()
            if (v == "1" || v.equals("true", ignoreCase = true)) return true
        }
        return false
    }

    suspend fun postComment(aid: String, comment: String): String = withContext(Dispatchers.IO) {
        val trimmed = comment.trim()
        if (trimmed.isEmpty()) throw IOException("评论内容不能为空")
        val jwt = authVault.token(channelKey)
        val avs = authVault.jmAvs()
        if (jwt.isNullOrBlank() && avs.isNullOrBlank()) {
            throw IOException("请先在「我的 → JM天堂」登录账号后再发表评论")
        }
        val form = FormBody.Builder()
            .add("comment", trimmed)
            .add("aid", aid)
            .build()
        val response = apiPostFormOnce("/comment", form)
        val obj = response as? JsonObject
        val status = obj?.str("status").orEmpty().lowercase()
        val msg = listOfNotNull(
            obj?.str("msg")?.ifBlank { null },
            obj?.str("message")?.ifBlank { null },
        ).joinToString(" ").trim()
        if (status == "fail" || status == "error") {
            throw IOException(msg.ifBlank { "评论发布失败" })
        }
        msg.ifBlank { "评论已发布" }
    }

    private fun apiPostFormOnce(path: String, form: FormBody): JsonElement {
        val cfg = configStore.current().jm
        val domain = orderedApiDomains(cfg.apiDomains).first()
        val jwt = authVault.token(channelKey)
        val avs = authVault.jmAvs()
        val ts = System.currentTimeMillis() / 1000L
        val reqBuilder = Request.Builder()
            .url("https://$domain$path")
            .post(form)
            .header("User-Agent", JM_APP_USER_AGENT)
            .header("token", JmCrypto.buildToken(ts, cfg.appSecret))
            .header("tokenparam", JmCrypto.buildTokenParam(ts, cfg.appVersion))
        if (!jwt.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $jwt")
        if (!avs.isNullOrBlank()) reqBuilder.header("Cookie", "AVS=$avs")
        val res = executeAndDecrypt(reqBuilder.build(), ts, cfg.dataSecret)
        preferredApiDomain = domain
        return res
    }

    suspend fun toggleFavorite(aid: String) = withContext(Dispatchers.IO) {
        val cfg = configStore.current().jm
        val domain = orderedApiDomains(cfg.apiDomains).first()
        val ts = System.currentTimeMillis() / 1000L
        val jwt = authVault.token(channelKey)
        val avs = authVault.jmAvs()
        val form = FormBody.Builder().add("aid", aid).build()
        val reqBuilder = Request.Builder()
            .url("https://$domain/favorite")
            .post(form)
            .header("User-Agent", JM_APP_USER_AGENT)
            .header("token", JmCrypto.buildToken(ts, cfg.appSecret))
            .header("tokenparam", JmCrypto.buildTokenParam(ts, cfg.appVersion))
        if (!jwt.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $jwt")
        }
        if (!avs.isNullOrBlank()) {
            reqBuilder.header("Cookie", "AVS=$avs")
        }
        executeAndDecrypt(reqBuilder.build(), ts, cfg.dataSecret)
    }

    fun resetPreferredApiDomain() {
        preferredApiDomain = null
    }

    /**
     * 从远端 /setting 动态发现最新图床域名并置顶持久化；任何异常都静默降级，不影响主流程。
     */
    suspend fun syncDynamicImageHostIfNeeded(force: Boolean = false): String? {
        if (!force && !settingSynced.compareAndSet(false, true)) return null
        if (force) settingSynced.set(true)
        val response = runCatching { withTimeout(5_000L) { apiGet("/setting") } }.getOrNull()
        val host = response?.let { extractSettingImageHost(it) }
        if (host == null) {
            settingSynced.set(false)
            return null
        }
        configStore.registerJmImageDomain(host)
        return host
    }

    private fun extractSettingImageHost(element: JsonElement): String? {
        val root = element as? JsonObject ?: return null
        val obj = (root["data"] as? JsonObject) ?: root
        val candidates = mutableListOf<String>()
        for (key in listOf("img_host", "imgHost")) {
            val value = obj[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (value.isNotEmpty()) candidates.add(value)
        }
        (obj["cdn_list"] as? JsonArray)?.forEach { item ->
            val raw = when (item) {
                is JsonPrimitive -> item.contentOrNull
                is JsonObject -> item.str("host").ifBlank { item.str("url") }.ifBlank { item.str("domain") }
                else -> null
            }
            if (!raw.isNullOrBlank()) candidates.add(raw)
        }
        return candidates.firstNotNullOfOrNull { RouteConfigAlgorithms.normalizeHost(it) }
    }

    private fun orderedApiDomains(allDomains: List<String>): List<String> {
        val preferred = preferredApiDomain
        val configured = currentApiDomain()
        return buildList {
            if (!preferred.isNullOrBlank()) add(preferred)
            add(configured)
            addAll(allDomains)
        }.distinct()
    }

    private fun currentApiDomain(): String =
        configStore.resolveJmApiDomain(sourcePrefsProvider()?.apiRoute)

    private fun currentImageDomain(): String =
        configStore.resolveJmImageDomain(sourcePrefsProvider()?.imageRoute)

    private suspend fun apiGetQuick(path: String, params: Map<String, String> = emptyMap()): JsonElement {
        val cfg = configStore.current().jm
        val domain = orderedApiDomains(cfg.apiDomains).first()
        val jwt = authVault.token(channelKey)
        val avs = authVault.jmAvs()
        val apiClient = network.client(channelKey).newBuilder()
            .dns(SmartIpv4Dns)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
        currentCoroutineContext().ensureActive()
        val ts = System.currentTimeMillis() / 1000L
        val urlBuilder = "https://$domain$path".toHttpUrl().newBuilder()
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val builtUrl = urlBuilder.build()
        val reqBuilder = Request.Builder()
            .url(builtUrl)
            .get()
            .header("User-Agent", JM_APP_USER_AGENT)
            .header("token", JmCrypto.buildToken(ts, cfg.appSecret))
            .header("tokenparam", JmCrypto.buildTokenParam(ts, cfg.appVersion))
        if (!jwt.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $jwt")
        }
        val jarCookies = authVault.loadCookiesFor(channelKey, builtUrl)
        if (jarCookies.none { it.name == "AVS" } && !avs.isNullOrBlank()) {
            reqBuilder.header("Cookie", "AVS=$avs")
        }
        val builtReq = reqBuilder.build()
        val call = apiClient.newCall(builtReq)
        val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause != null) runCatching { call.cancel() }
        }
        return try {
            val res = executeAndDecrypt(builtReq, ts, cfg.dataSecret, clientOverride = apiClient, prebuiltCall = call)
            preferredApiDomain = domain
            res
        } finally {
            cancelHandle.dispose()
        }
    }

    private suspend fun apiGet(path: String, params: Map<String, String> = emptyMap()): JsonElement {
        val cfg = configStore.current().jm
        val domains = orderedApiDomains(cfg.apiDomains).take(JM_API_FALLBACK_LIMIT)
        val jwt = authVault.token(channelKey)
        val avs = authVault.jmAvs()
        val apiClient = network.client(channelKey).newBuilder()
            .dns(SmartIpv4Dns)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
        var lastErr: Throwable? = null

        for (domain in domains) {
            currentCoroutineContext().ensureActive()
            val ts = System.currentTimeMillis() / 1000L
            val builtReq: Request
            try {
                val urlBuilder = "https://$domain$path".toHttpUrl().newBuilder()
                params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
                val builtUrl = urlBuilder.build()
                val reqBuilder = Request.Builder()
                    .url(builtUrl)
                    .get()
                    .header("User-Agent", JM_APP_USER_AGENT)
                    .header("token", JmCrypto.buildToken(ts, cfg.appSecret))
                    .header("tokenparam", JmCrypto.buildTokenParam(ts, cfg.appVersion))
                if (!jwt.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $jwt")
                }
                val jarCookies = authVault.loadCookiesFor(channelKey, builtUrl)
                if (jarCookies.none { it.name == "AVS" } && !avs.isNullOrBlank()) {
                    reqBuilder.header("Cookie", "AVS=$avs")
                }
                builtReq = reqBuilder.build()
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                lastErr = e
                continue
            }
            val call = apiClient.newCall(builtReq)
            // 协程取消（退出页面/切源）立即取消底层 OkHttp Call，避免僵尸请求继续占并发槽位
            val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                if (cause != null) runCatching { call.cancel() }
            }
            try {
                val res = executeAndDecrypt(builtReq, ts, cfg.dataSecret, clientOverride = apiClient, prebuiltCall = call)
                preferredApiDomain = domain
                return res
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                currentCoroutineContext().ensureActive()
                if (isJmAuthExpiredError(e)) {
                    runCatching { Log.w("PetaloJM", "apiGet($domain$path) 401 auth expired -> clearing stale JM session") }
                    authVault.clear(channelKey)
                    throw IOException(JM_AUTH_EXPIRED_MESSAGE, e)
                }
                lastErr = e
                runCatching { Log.w("PetaloJM", "apiGet($domain$path) failed: ${e.message}") }
            } finally {
                cancelHandle.dispose()
            }
        }
        currentCoroutineContext().ensureActive()
        throw IOException("JM 接口请求失败：${lastErr?.message ?: "所有节点不可达"}", lastErr)
    }

    private companion object {
        const val JM_APP_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 9; V1938CT Build/PQ3A.190705.11211212; wv) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/91.0.4472.114 Safari/537.36"
    }

    private fun executeAndDecrypt(
        req: Request,
        ts: Long,
        dataSecret: String,
        clientOverride: okhttp3.OkHttpClient? = null,
        prebuiltCall: Call? = null,
    ): JsonElement {
        val client = clientOverride ?: network.client(channelKey)
        (prebuiltCall ?: client.newCall(req)).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errHint = runCatching {
                    val w = json.parseToJsonElement(body).jsonObject
                    w.str("errorMsg").ifBlank { w.str("message") }
                }.getOrDefault("")
                throw IOException(if (errHint.isNotBlank()) "JM HTTP ${resp.code}: $errHint" else "JM HTTP ${resp.code}")
            }
            if (body.isBlank()) throw IOException("JM 响应为空")
            val wrapper = json.parseToJsonElement(body).jsonObject
            val code = wrapper["code"]?.jsonPrimitive?.intOrNull ?: 200
            if (code != 200) {
                val msg = wrapper.str("errorMsg").ifBlank { wrapper.str("message").ifBlank { "JM 返回错误码 $code" } }
                throw IOException(msg)
            }
            val dataEl = wrapper["data"] ?: throw IOException("JM 缺少 data 字段")
            return if (dataEl is JsonPrimitive && dataEl.isString) {
                val decrypted = JmCrypto.decryptData(dataEl.content, ts, dataSecret)
                json.parseToJsonElement(decrypted)
            } else {
                dataEl
            }
        }
    }

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

}
