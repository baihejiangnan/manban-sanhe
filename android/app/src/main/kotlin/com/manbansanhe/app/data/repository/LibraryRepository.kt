package com.manbansanhe.app.data.repository

import androidx.room.withTransaction
import com.manbansanhe.app.contract.*
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.*
import com.manbansanhe.app.domain.mapping.PageOrder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.map

fun EditionEntity.model() = Edition(id, EditionKey(source, remoteId), title, cover, synopsis)
fun ReadingProgressEntity.model() = Progress(ReadingAnchor(editionId, chapterId, pageIndex, normalizedOffset),
    mode, updatedAt, finished)
fun PageRefEntity.model() = PageRef(editionId, chapterKey.ifEmpty { null }, pageIndex, locator, width, height, revision)

class LibraryRepository(private val db: AppDatabase) : Library {
    private val dao = db.library()
    private val itemStats = ConcurrentHashMap<EditionKey, Pair<Int, Int>>()

    suspend fun upsert(item: SourceItem, verifiedPeers: List<EditionKey> = emptyList()): Edition = db.withTransaction {
        val key = item.key
        item.totalPages?.let { tp -> itemStats[key] = tp to item.chapterCount.coerceAtLeast(1) }
        val old = dao.find(key.source, key.remoteId)
        val row = EditionEntity(old?.id ?: 0, key.source, key.remoteId, item.title, item.cover, item.synopsis)
        val id = if (old == null) {
            val peer = verifiedPeers.mapNotNull { dao.find(it.source, it.remoteId) }
                .map { dao.linkOf(it.id) }.firstOrNull { !it.manual }
            val work = peer?.workId ?: dao.insert(WorkEntity(title = item.title, author = item.author, edited = false))
            dao.insert(row).also { dao.link(WorkEditionLinkEntity(work, it, false)) }
        } else {
            if (old != row) dao.update(row)
            old.id
        }
        row.copy(id = id).model()
    }

    override suspend fun rename(workId: Long, title: String) {
        require(title.isNotBlank())
        check(dao.rename(workId, title.trim()) == 1)
    }

    override suspend fun move(editionId: Long, toWorkId: Long?): Long = db.withTransaction {
        val old = dao.linkOf(editionId)
        val target = toWorkId ?: dao.insert(WorkEntity(title = dao.edition(editionId).title,
            author = dao.work(old.workId).author, edited = false))
        dao.link(WorkEditionLinkEntity(target, editionId, true))
        dao.deleteOrphan(old.workId)
        target
    }

    suspend fun card(id: Long): Card = db.withTransaction {
        val w = dao.work(dao.linkOf(id).workId)
        val ed = dao.edition(id).model()
        val cached = itemStats[ed.key]
        val dbPages = dao.pages(id).size
        val dbChaps = dao.chapters(id).size
        val totalPages = when {
            dbPages > 0 -> dbPages
            cached != null -> cached.first
            else -> null
        }
        val chapterCount = when {
            dbChaps > 0 -> dbChaps
            cached != null -> cached.second
            else -> 1
        }
        Card(
            Work(w.id, w.title, w.author, w.edited),
            ed,
            dao.progress(id)?.model(),
            dao.favorite(id) != null,
            db.downloads().offline(id) != null,
            totalPages = totalPages,
            chapterCount = chapterCount,
        )
    }

    suspend fun versions(id: Long) = db.withTransaction {
        dao.editions(dao.linkOf(id).workId).map { it.model() }
    }

    suspend fun replaceManifest(edition: Edition, chapters: List<ChapterInfo>, pages: Map<String?, List<PageInfo>>) {
        val id = edition.id
        val directory = chapters.mapIndexed { index, c -> ChapterEntity(id, c.id, index, c.title, c.pageCount) }
        val keys = if (directory.isEmpty()) listOf(null) else directory.map { it.chapterId }
        require(keys.size == pages.size && keys.toSet() == pages.keys)
        val rows = keys.flatMapIndexed { i, chapter ->
            val list = pages.getValue(chapter)
            require(list.isNotEmpty() && (directory.getOrNull(i)?.pageCount ?: list.size) == list.size)
            list.mapIndexed { index, p ->
                require(p.revision.isNotEmpty() && '?' !in p.locator && '@' !in p.locator && '#' !in p.locator)
                PageRefEntity(id, chapter.orEmpty(), index, p.locator, p.width, p.height, p.revision)
            }
        }
        db.withTransaction {
            require(dao.edition(id).model().key == edition.key)
            dao.clearPages(id)
            dao.clearChapters(id)
            dao.chapters(directory)
            dao.pages(rows)
        }
    }

    suspend fun chapters(id: Long) = dao.chapters(id).map {
        Chapter(id, it.chapterId, it.ordinal, it.title, it.pageCount)
    }

    suspend fun pages(id: Long, chapter: String?): List<PageRef> {
        require(chapter != "")
        return dao.pages(id, chapter.orEmpty()).map { it.model() }
    }

    suspend fun order(id: Long) = db.withTransaction {
        PageOrder(id, chapters(id), dao.pages(id).map { it.model() })
    }

    override fun progress(editionId: Long) = dao.observeProgress(editionId).map { it?.model() }

    override suspend fun map(from: ReadingAnchor, targetId: Long) = db.withTransaction {
        val a = dao.edition(from.editionId).model().key
        val b = dao.edition(targetId).model().key
        // Only the two explicitly paired tide directories share chapter identities.
        val verified = a == b || (a.remoteId == "tide" && b.remoteId == "tide" &&
            setOf(a.source, b.source) == setOf(Source.JM, Source.PICA))
        order(from.editionId).map(from, order(targetId), dao.progress(targetId)?.model(),
            from.chapterId.takeIf { verified })
    }

    override suspend fun commit(progress: Progress) = db.withTransaction {
        val at = progress.anchor
        require(
            progress.updatedAt >= 0 &&
                at.normalizedOffset.isFinite() &&
                at.normalizedOffset >= 0.0 &&
                at.normalizedOffset < 1.0 &&
                (progress.mode == ReadingMode.WEBTOON || at.normalizedOffset == 0.0),
        )
        require(order(at.editionId).contains(at)) { "目录已变化，请重新定位" }
        val previous = dao.progress(at.editionId)
        if (previous == null || previous.updatedAt <= progress.updatedAt) {
            dao.save(ReadingProgressEntity(at.editionId, at.chapterId, at.pageIndex, at.normalizedOffset,
                progress.mode, progress.updatedAt, progress.finished))
        }
    }

    suspend fun mark(id: Long, chapter: String, read: Boolean) = db.withTransaction {
        require(dao.chapters(id).any { it.chapterId == chapter })
        dao.mark(ChapterMarkEntity(id, chapter, read, System.currentTimeMillis()))
    }

    suspend fun favorite(id: Long, value: Boolean) {
        if (value) dao.favorite(FavoriteEntity(id, System.currentTimeMillis())) else db.shelf().unfavorite(id)
    }
}
