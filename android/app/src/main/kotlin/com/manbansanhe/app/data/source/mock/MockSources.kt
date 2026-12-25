package com.manbansanhe.app.data.source.mock

import android.content.Context
import com.manbansanhe.app.contract.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI

@Serializable
private data class Book(
    val id: String, val title: String, val author: String, val category: String,
    val tags: List<String>, val lengths: List<Int>, val cover: Int,
    val unknown: Int? = null, val work: String? = null, val repeat: Int = 1,
    val synopsis: String? = null,
)

@Serializable
data class LegacyEdition(val source: Source, val remoteId: String, val canonicalId: String,
                         val chapterIds: List<String>) {
    val key get() = EditionKey(source, canonicalId)
}

suspend fun legacyAliases(context: Context): Map<String, LegacyEdition> = withContext(Dispatchers.IO) {
    context.assets.open("mock/legacy-v4/aliases.json").bufferedReader().use { Json.decodeFromString(it.readText()) }
}

private fun Context.catalog(source: Source): () -> String {
    val assets = applicationContext.assets
    return { assets.open("mock/${source.name.lowercase()}/catalog.json").bufferedReader().use { it.readText() } }
}

class MockJmSource(read: () -> String) : MockSource(Source.JM, read) {
    constructor(context: Context) : this(context.catalog(Source.JM))
    override val number = Regex("""(?:jm[_ -]?)?([0-9]+|tide)""", RegexOption.IGNORE_CASE)
    override val url = Regex("""(?:www\.)?(?:18comic\.vip|jmcomic\.me|jmcomic\.org)/album/([0-9]+)(?:/[^/]*)?""")
}

class MockPicaSource(read: () -> String) : MockSource(Source.PICA, read) {
    constructor(context: Context) : this(context.catalog(Source.PICA))
    override val number = Regex("""(?:pica[_ :-]?)?([0-9a-f]{6,24}|tide)""", RegexOption.IGNORE_CASE)
    override val url = Regex("""(?:www\.)?(?:picacomic\.com|picacg\.com)/comics?/([a-fA-F0-9]{6,24})/?""")
}

class MockEhSource(read: () -> String) : MockSource(Source.EH, read) {
    constructor(context: Context) : this(context.catalog(Source.EH))
    override val number = Regex("""(?:eh[_ :-]?)?([0-9]+|tide)""", RegexOption.IGNORE_CASE)
    override val url = Regex("""(?:e-hentai\.org|exhentai\.org)/g/([0-9]+)(?:/[a-zA-Z0-9]+)?/?""")
}

abstract class MockSource(final override val source: Source, read: () -> String) : MangaSource {
    protected abstract val number: Regex
    protected abstract val url: Regex
    private val eh = source == Source.EH
    private val kind = if (eh) "gallery" else "genre"
    final override val capabilities = SourceCapabilities(
        if (eh) PaginationMode.CURSOR else PaginationMode.INDEXED, eh,
        listOf("latest", "title"), if (eh) 1 else 4, setOf(kind)
    )

    private val books by lazy {
        Json.decodeFromString<List<Book>>(read()).flatMap { b ->
            if (b.repeat == 1) listOf(b) else List(b.repeat) {
                b.copy(id = (b.id.toInt() + it).toString(), title = "${b.title} · ${it + 1}")
            }
        }.associateBy { it.id }
    }

    private fun Book.item(): SourceItem {
        val labels = tags.map { tag ->
            val ns = if (eh && ':' in tag) tag.substringBefore(':') else null
            val raw = if (ns == null) tag else tag.substringAfter(':')
            require(ns != "" && raw.isNotEmpty())
            TagRef(source, ns, raw, tag)
        }
        return SourceItem(
            EditionKey(source, id),
            title,
            author,
            "mock://images/cover$cover.png",
            synopsis ?: "$author 的《$title》是一部${category}题材作品。共 ${lengths.sum()} 页。",
            labels,
            listOf(CategoryRef(source, category, category, kind)),
            totalPages = lengths.sum(),
            chapterCount = lengths.size,
        )
    }

    private val items by lazy { books.values.map { it.item() } }

    override fun parse(input: String): EditionKey? {
        val text = input.trim()
        val match = number.matchEntire(text) ?: run {
            val uri = try { URI(text) } catch (_: java.net.URISyntaxException) { return null }
            if (uri.scheme !in setOf("http", "https") || uri.userInfo != null || uri.port != -1) return null
            url.matchEntire(uri.host + uri.rawPath) ?: return null
        }
        return EditionKey(source, match.groupValues[1])
    }

    suspend fun group(id: String) = withContext(Dispatchers.IO) { books[id]?.work }
    suspend fun members(group: String) = withContext(Dispatchers.IO) {
        books.values.filter { it.work == group }.map { EditionKey(source, it.id) }
    }

    override suspend fun categories() = withContext(Dispatchers.IO) {
        items.flatMap { it.categories }.distinctBy { it.kind to it.id }
    }

    override suspend fun tags(prefix: String) = withContext(Dispatchers.IO) {
        items.flatMap { it.tags }.distinctBy { it.namespace to it.rawName }.filter {
            it.displayName.startsWith(prefix, true) || it.rawName.startsWith(prefix, true)
        }
    }

    override suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem> = withContext(Dispatchers.IO) {
        val f = query.filter
        require(eh == (request is PageRequest.Cursor))
        require(f.sort == null || f.sort in capabilities.sorts)
        val matches = items.filter { row ->
            (f.sources.isEmpty() || source in f.sources) &&
                (f.categories.isEmpty() || f.categories.any { c ->
                    c.source == source && row.categories.any { it.kind == c.kind && it.id == c.id }
                }) && f.tags.all { t ->
                    t.source == source && row.tags.any { it.namespace == t.namespace && it.rawName == t.rawName }
                } && (listOf(row.title, row.author.orEmpty(), row.key.remoteId) +
                row.tags.map { it.displayName }).any { it.contains(query.text.trim(), true) }
        }
        val rows = when (f.sort) {
            "title" -> matches.sortedBy { it.title }
            "latest" -> matches.asReversed()
            else -> matches
        }
        val size = request.size
        when (request) {
            is PageRequest.Indexed -> {
                if (rows.isEmpty()) return@withContext PageResult.Indexed(emptyList(), 1, 0)
                val total = (rows.size - 1) / size + 1
                require(request.page <= total)
                PageResult.Indexed(rows.drop((request.page - 1) * size).take(size), request.page, total)
            }
            is PageRequest.Cursor -> {
                val stamp = 31 * query.hashCode() + size
                val start = request.token?.let { token ->
                    val parts = token.split(':')
                    require(parts.size == 3 && parts[1] == stamp.toString() && parts[0] in setOf("after", "before")) {
                        "游标失效，请重新查询"
                    }
                    val index = rows.indexOfFirst { it.key.remoteId == parts[2] }
                    require(index >= 0) { "游标失效，请重新查询" }
                    if (parts[0] == "after") index + 1 else index - size
                } ?: 0
                require(start in rows.indices || request.token == null) { "游标失效，请重新查询" }
                val page = rows.drop(start).take(size)
                PageResult.Cursor(page,
                    if (start + page.size < rows.size) "after:$stamp:${page.last().key.remoteId}" else null,
                    if (start > 0) "before:$stamp:${page.first().key.remoteId}" else null)
            }
        }
    }

    override suspend fun detail(remoteId: String) = withContext(Dispatchers.IO) { books.getValue(remoteId).item() }

    private fun chapter(index: Int) = (index + 1).toString().padStart(3, '0')

    override suspend fun chapters(remoteId: String) = withContext(Dispatchers.IO) {
        val b = books.getValue(remoteId)
        if (b.lengths.size == 1) emptyList() else b.lengths.mapIndexed { i, length ->
            ChapterInfo(chapter(i), "第 ${i + 1} 话", length.takeUnless { i == b.unknown })
        }
    }

    override suspend fun pages(remoteId: String, chapterId: String?) = withContext(Dispatchers.IO) {
        val b = books.getValue(remoteId)
        val single = b.lengths.size == 1
        require(single == (chapterId == null))
        val index = if (single) 0 else b.lengths.indices.first { chapter(it) == chapterId }
        List(b.lengths[index]) { page ->
            val long = remoteId == "tide" && index == 0 && page == 0
            val name = if (long) "long" else "page${(b.cover + page + index) % 6}"
            PageInfo("mock://images/$name.png", 800, if (long) 4800 else 1200, "1")
        }
    }
}
