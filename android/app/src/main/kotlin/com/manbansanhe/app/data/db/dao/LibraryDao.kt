package com.manbansanhe.app.data.db.dao

import androidx.room.*
import androidx.room.Query
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Insert suspend fun insert(work: WorkEntity): Long
    @Insert suspend fun insert(edition: EditionEntity): Long
    @Update suspend fun update(edition: EditionEntity)
    @Upsert suspend fun link(link: WorkEditionLinkEntity)

    @Query("SELECT * FROM edition WHERE source=:source AND remoteId=:remoteId")
    suspend fun find(source: Source, remoteId: String): EditionEntity?
    @Query("SELECT * FROM edition WHERE id=:id")
    suspend fun edition(id: Long): EditionEntity
    @Query("SELECT * FROM work_edition_link WHERE editionId=:id")
    suspend fun linkOf(id: Long): WorkEditionLinkEntity
    @Query("SELECT * FROM work WHERE id=:id")
    suspend fun work(id: Long): WorkEntity
    @Query("SELECT e.* FROM edition e JOIN work_edition_link l ON e.id=l.editionId WHERE l.workId=:workId ORDER BY e.id")
    suspend fun editions(workId: Long): List<EditionEntity>
    @Query("UPDATE work SET title=:title, edited=1 WHERE id=:id")
    suspend fun rename(id: Long, title: String): Int
    @Query("DELETE FROM work WHERE id=:id AND NOT EXISTS (SELECT 1 FROM work_edition_link WHERE workId=:id)")
    suspend fun deleteOrphan(id: Long)

    @Insert suspend fun chapters(rows: List<ChapterEntity>)
    @Insert suspend fun pages(rows: List<PageRefEntity>)
    @Query("DELETE FROM chapter WHERE editionId=:id")
    suspend fun clearChapters(id: Long)
    @Query("DELETE FROM page_ref WHERE editionId=:id")
    suspend fun clearPages(id: Long)
    @Query("DELETE FROM page_ref WHERE editionId=:id AND chapterKey=:chapterKey")
    suspend fun clearChapterPages(id: Long, chapterKey: String)
    @Query("SELECT * FROM chapter WHERE editionId=:id ORDER BY ordinal")
    suspend fun chapters(id: Long): List<ChapterEntity>
    @Query("""SELECT p.* FROM page_ref p LEFT JOIN chapter c ON p.editionId=c.editionId AND p.chapterKey=c.chapterId
        WHERE p.editionId=:id ORDER BY c.ordinal,p.pageIndex""")
    suspend fun pages(id: Long): List<PageRefEntity>
    @Query("SELECT * FROM page_ref WHERE editionId=:id AND chapterKey=:chapterKey ORDER BY pageIndex")
    suspend fun pages(id: Long, chapterKey: String): List<PageRefEntity>

    @Upsert suspend fun save(row: ReadingProgressEntity)
    @Query("SELECT * FROM reading_progress WHERE editionId=:id")
    fun observeProgress(id: Long): Flow<ReadingProgressEntity?>
    @Query("SELECT * FROM reading_progress WHERE editionId=:id")
    suspend fun progress(id: Long): ReadingProgressEntity?
    @Query("SELECT * FROM reading_progress ORDER BY updatedAt DESC,editionId")
    suspend fun history(): List<ReadingProgressEntity>
    @Upsert suspend fun mark(row: ChapterMarkEntity)
    @Query("SELECT * FROM chapter_mark WHERE editionId=:id ORDER BY chapterId")
    suspend fun marks(id: Long): List<ChapterMarkEntity>
    @Query("SELECT * FROM chapter_mark WHERE editionId=:id ORDER BY chapterId")
    fun observeMarks(id: Long): Flow<List<ChapterMarkEntity>>
    @Query("DELETE FROM reading_progress WHERE editionId=:id")
    suspend fun deleteProgress(id: Long)
    @Query("DELETE FROM chapter_mark WHERE editionId=:id")
    suspend fun deleteMarks(id: Long)
    @Query("SELECT * FROM chapter_mark ORDER BY editionId,chapterId")
    suspend fun allMarks(): List<ChapterMarkEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun favorite(row: FavoriteEntity)
    @Query("SELECT * FROM favorite ORDER BY addedAt DESC,editionId")
    suspend fun favorites(): List<FavoriteEntity>
    @Query("SELECT * FROM favorite WHERE editionId=:id")
    suspend fun favorite(id: Long): FavoriteEntity?
    @Query("UPDATE favorite SET addedAt=:addedAt WHERE editionId=:id")
    suspend fun updateFavoriteAddedAt(id: Long, addedAt: Long)
    @Query("SELECT MAX(f.addedAt) FROM favorite f INNER JOIN edition e ON e.id=f.editionId WHERE e.source=:source")
    suspend fun maxFavoriteAddedAt(source: Source): Long?

    @Query("SELECT id FROM edition WHERE cover LIKE 'mock://%'")
    suspend fun legacyMockEditionIds(): List<Long>
    @Query("SELECT DISTINCT workId FROM work_edition_link WHERE editionId IN (:ids)")
    suspend fun workIdsOfEditions(ids: List<Long>): List<Long>
    @Query("DELETE FROM favorite WHERE editionId IN (:ids)")
    suspend fun deleteFavoritesByEditionIds(ids: List<Long>)
    @Query("DELETE FROM reading_progress WHERE editionId IN (:ids)")
    suspend fun deleteProgressByEditionIds(ids: List<Long>)
    @Query("DELETE FROM chapter_mark WHERE editionId IN (:ids)")
    suspend fun deleteMarksByEditionIds(ids: List<Long>)
    @Query("DELETE FROM chapter WHERE editionId IN (:ids)")
    suspend fun deleteChaptersByEditionIds(ids: List<Long>)
    @Query("DELETE FROM page_ref WHERE editionId IN (:ids)")
    suspend fun deletePagesByEditionIds(ids: List<Long>)
    @Query("DELETE FROM work_edition_link WHERE editionId IN (:ids)")
    suspend fun deleteLinksByEditionIds(ids: List<Long>)
    @Query("DELETE FROM edition WHERE id IN (:ids)")
    suspend fun deleteEditionsByIds(ids: List<Long>)
}
