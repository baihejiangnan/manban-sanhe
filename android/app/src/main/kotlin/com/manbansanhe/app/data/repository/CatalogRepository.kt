package com.manbansanhe.app.data.repository

import androidx.room.withTransaction
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.*
import kotlinx.coroutines.flow.map
import com.manbansanhe.app.data.source.mock.MockSource
import com.manbansanhe.app.domain.catalog.CatalogPager

class CatalogRepository(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    adapters: Collection<MangaSource>,
    private val network: SourceNetworkRegistry,
    private val realm: () -> Realm
) : ExcludeRules {
    private val sources = adapters.associateBy { it.source }
    private val dao = db.catalog()

    private suspend fun <T> MangaSource.read(block: suspend () -> T) =
        network.limited(ChannelKey(source, if (source == Source.EH) realm() else Realm.STANDARD), block)

    fun parse(input: String) = sources.values.mapNotNull { it.parse(input) }

    fun sorts(ids: Set<Source>) = sources.values.filter { ids.isEmpty() || it.source in ids }
        .map { it.capabilities.sorts.toSet() }.reduceOrNull { a, b -> a intersect b }.orEmpty().toList()

    fun pager() = CatalogPager(sources.values) { adapter, query, request ->
        val result = adapter.read { adapter.browse(query, request) }
        require(result.items.all { it.key.source == adapter.source })
        cache(result.items)
        result
    }

    private suspend fun peers(key: EditionKey): List<EditionKey> {
        val mock = sources[key.source] as? MockSource ?: return emptyList()
        val group = mock.read { mock.group(key.remoteId) } ?: return emptyList()
        return sources.values.filterIsInstance<MockSource>().flatMap { it.read { it.members(group) } }
            .filter { it != key }
    }

    private suspend fun tag(t: TagRef): Long {
        require(t.namespace != "" && t.rawName.isNotEmpty())
        val ns = t.namespace.orEmpty()
        val id = dao.tagId(t.source, ns, t.rawName)
        val added = dao.save(TagEntity(id ?: 0, t.source, ns, t.rawName, t.displayName, System.currentTimeMillis()))
        return id ?: added
    }

    private suspend fun category(c: CategoryRef): Long {
        val id = dao.categoryId(c.source, c.kind, c.id)
        val added = dao.save(CategoryEntity(id ?: 0, c.source, c.kind, c.id, c.name, System.currentTimeMillis()))
        return id ?: added
    }

    suspend fun cache(items: List<SourceItem>): List<Edition> {
        val groups = items.associate { it.key to peers(it.key) }
        return db.withTransaction {
            items.map { item ->
                val edition = library.upsert(item, groups.getValue(item.key))
                dao.clearTags(edition.id)
                dao.clearCategories(edition.id)
                for (t in item.tags) {
                    require(t.source == item.key.source)
                    dao.attach(EditionTagEntity(edition.id, tag(t)))
                }
                for (c in item.categories) {
                    require(c.source == item.key.source)
                    dao.attach(EditionCategoryEntity(edition.id, category(c)))
                }
                edition
            }
        }
    }

    suspend fun detail(key: EditionKey): Edition {
        val related = listOf(key) + peers(key)
        val items = related.map { member ->
            val a = sources.getValue(member.source)
            a.read { a.detail(member.remoteId) }.also { require(it.key == member) }
        }
        val editions = cache(items)
        for (edition in editions) loadManifest(edition)
        return editions.first()
    }

    suspend fun loadManifest(edition: Edition) {
        val adapter = sources.getValue(edition.key.source)
        val id = edition.key.remoteId
        val chapters = adapter.read { adapter.chapters(id) }
        val keys = if (chapters.isEmpty()) listOf(null) else chapters.map { it.id }
        val pages = keys.associateWith { chapter -> adapter.read { adapter.pages(id, chapter) } }
        library.replaceManifest(edition, chapters, pages)
    }

    suspend fun tags(source: Source, prefix: String): List<TagRef> {
        val a = sources.getValue(source)
        val response = a.read { a.tags(prefix) }
        return db.withTransaction {
            response.forEach { require(it.source == source); tag(it) }
            dao.tags(source).filter { it.rawName.startsWith(prefix, true) || it.displayName.startsWith(prefix, true) }
                .map { TagRef(source, it.nsKey.ifEmpty { null }, it.rawName, it.displayName) }
        }
    }

    suspend fun categories(source: Source): List<CategoryRef> {
        val a = sources.getValue(source)
        val response = a.read { a.categories() }
        return db.withTransaction {
            response.forEach { require(it.source == source); category(it) }
            dao.categories(source).map { CategoryRef(source, it.remoteId, it.name, it.kind) }
        }
    }

    override fun observe() = dao.rules().map { rules ->
        rules.map { r -> ExcludeRule(r.id, r.sourceKey.takeIf { it.isNotEmpty() }?.let(Source::valueOf),
            r.nsKey.ifEmpty { null }, r.rawName, r.enabled) }
    }

    override suspend fun put(rule: ExcludeRule) = db.withTransaction {
        require(rule.namespace != "" && rule.rawName.isNotEmpty())
        val source = rule.source?.name.orEmpty()
        val ns = rule.namespace.orEmpty()
        val id = if (rule.id == 0L) dao.ruleId(source, ns, rule.rawName) ?: 0L else rule.id
        dao.save(ExcludeRuleEntity(id, source, ns, rule.rawName, rule.enabled))
    }

    override suspend fun remove(id: Long) = dao.remove(id)
    val recent = dao.recent()
    suspend fun clearRecent() = dao.clearRecent()

    suspend fun rememberSubmitted(text: String) {
        val query = text.trim()
        if (query.isNotEmpty() && !query.contains("://") && !query.contains('?') && parse(query).isEmpty()) {
            dao.save(SearchRecentEntity(query, System.currentTimeMillis()))
        }
    }
}
