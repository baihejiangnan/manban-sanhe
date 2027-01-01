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
        val chapters = dao.chapters(id)
        val dbChaps = chapters.size
        val progress = dao.progress(id)?.model()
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
        val currentChapterIndex = if (dbChaps > 1 && progress?.anchor?.chapterId != null) {
            chapters.indexOfFirst { it.chapterId == progress.anchor.chapterId }.takeIf { it >= 0 }
        } else {
            null
        }
        val currentChapterPages = currentChapterIndex?.let { idx ->
            val ch = chapters[idx]
            ch.pageCount?.takeIf { it > 0 }
                ?: dao.pages(id, ch.chapterId).size.takeIf { it > 0 }
        }
        Card(
            Work(w.id, w.title, w.author, w.edited),
            ed,
            progress,
            dao.favorite(id) != null,
            db.downloads().offline(id) != null,
            totalPages = totalPages,
            chapterCount = chapterCount,
            currentChapterIndex = currentChapterIndex,
            currentChapterPages = currentChapterPages,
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
            // 上游偶发某话缺图/页表为空时安全跳过该话页表占位，后续 ensureChapterPages 可按需补拉
            if (list.isEmpty()) return@flatMapIndexed emptyList()
            require((directory.getOrNull(i)?.pageCount ?: list.size) == list.size)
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

    suspend fun edition(id: Long): Edition = dao.edition(id).model()

    suspend fun chapters(id: Long) = dao.chapters(id).map {
        Chapter(id, it.chapterId, it.ordinal, it.title, it.pageCount)
    }

    suspend fun pages(id: Long, chapter: String?): List<PageRef> {
        require(chapter != "")
        return dao.pages(id, chapter.orEmpty()).map { it.model() }
    }

    suspend fun replaceChaptersOnly(editionId: Long, chapters: List<ChapterInfo>) {
        val directory = chapters.mapIndexed { index, c -> ChapterEntity(editionId, c.id, index, c.title, c.pageCount) }
        db.withTransaction {
            dao.clearChapters(editionId)
            dao.chapters(directory)
        }
    }

    suspend fun saveChapterPages(editionId: Long, chapterId: String?, pages: List<PageInfo>) {
        val chapterKey = chapterId.orEmpty()
        val rows = pages.mapIndexed { index, p ->
            PageRefEntity(editionId, chapterKey, index, p.locator, p.width, p.height, p.revision)
        }
        db.withTransaction {
            dao.clearChapterPages(editionId, chapterKey)
            dao.pages(rows)
        }
    }

    suspend fun purgeLegacyMockEditions(): Int = db.withTransaction {
        val ids = dao.legacyMockEditionIds()
        if (ids.isEmpty()) return@withTransaction 0
        val workIds = dao.workIdsOfEditions(ids)
        dao.deleteFavoritesByEditionIds(ids)
        dao.deleteProgressByEditionIds(ids)
        dao.deleteMarksByEditionIds(ids)
        dao.deleteChaptersByEditionIds(ids)
        dao.deletePagesByEditionIds(ids)
        dao.deleteLinksByEditionIds(ids)
        dao.deleteEditionsByIds(ids)
        for (workId in workIds) dao.deleteOrphan(workId)
        ids.size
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

    suspend fun markChaptersBatch(editionId: Long, chapterIds: List<String>, read: Boolean) = db.withTransaction {
        val now = System.currentTimeMillis()
        chapterIds.distinct().forEach { chapterId ->
            dao.mark(ChapterMarkEntity(editionId, chapterId, read, now))
        }
    }

    suspend fun markSingleGalleryFinished(
        editionId: Long,
        chapterId: String?,
        lastPageIndex: Int,
        mode: ReadingMode,
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        dao.save(
            ReadingProgressEntity(
                editionId = editionId,
                chapterId = chapterId,
                pageIndex = lastPageIndex.coerceAtLeast(0),
                normalizedOffset = 0.0,
                mode = mode,
                updatedAt = now,
                finished = true,
            ),
        )
        if (chapterId != null) {
            dao.mark(ChapterMarkEntity(editionId, chapterId, true, now))
        }
    }

    suspend fun clearReadingMemory(editionId: Long) = db.withTransaction {
        dao.deleteProgress(editionId)
        dao.deleteMarks(editionId)
    }

    suspend fun favorite(id: Long, value: Boolean) {
        if (value) dao.favorite(FavoriteEntity(id, System.currentTimeMillis())) else db.shelf().unfavorite(id)
    }
}
