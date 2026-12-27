package com.manbansanhe.app.data.db.dao

import androidx.room.*
import androidx.room.Query
import com.manbansanhe.app.contract.Shelf
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.entity.*
import kotlinx.coroutines.flow.Flow

data class ShelfSortRow(
    val editionId: Long,
    val source: Source,
    val title: String,
    val addedAt: Long?,
    val readAt: Long?,
    val finished: Boolean?,
    val completedAt: Long?,
    val author: String? = null,
    val remoteId: String = "",
    val workId: Long = 0L,
)

data class SourceCountRow(val source: Source, val cnt: Int)

@Dao
interface ShelfDao {
    @Query("""SELECT e.id AS editionId, e.source AS source, w.title AS title,
        w.author AS author, e.remoteId AS remoteId, COALESCE(l.workId, 0) AS workId,
        f.addedAt AS addedAt, p.updatedAt AS readAt, p.finished AS finished, o.completedAt AS completedAt
        FROM edition e
        LEFT JOIN work_edition_link l ON l.editionId=e.id
        LEFT JOIN work w ON w.id=l.workId
        LEFT JOIN favorite f ON f.editionId=e.id
        LEFT JOIN reading_progress p ON p.editionId=e.id
        LEFT JOIN offline o ON o.editionId=e.id
        WHERE (:source IS NULL OR e.source=:source) AND
            CASE :shelf WHEN 'FAVORITES' THEN f.addedAt WHEN 'HISTORY' THEN p.updatedAt ELSE o.completedAt END IS NOT NULL""")
    suspend fun sortRows(shelf: Shelf, source: Source?): List<ShelfSortRow>

    @Query("""SELECT e.source AS source, COUNT(*) AS cnt FROM edition e
        LEFT JOIN favorite f ON f.editionId=e.id
        LEFT JOIN reading_progress p ON p.editionId=e.id
        LEFT JOIN offline o ON o.editionId=e.id
        WHERE CASE :shelf WHEN 'FAVORITES' THEN f.addedAt WHEN 'HISTORY' THEN p.updatedAt ELSE o.completedAt END IS NOT NULL
        GROUP BY e.source""")
    suspend fun sourceCounts(shelf: Shelf): List<SourceCountRow>

    @Query("""SELECT e.id FROM edition e
        LEFT JOIN favorite f ON f.editionId=e.id
        LEFT JOIN reading_progress p ON p.editionId=e.id
        LEFT JOIN offline o ON o.editionId=e.id
        WHERE (:source IS NULL OR e.source=:source) AND
            CASE :shelf WHEN 'FAVORITES' THEN f.addedAt WHEN 'HISTORY' THEN p.updatedAt ELSE o.completedAt END IS NOT NULL
        ORDER BY CASE :shelf WHEN 'FAVORITES' THEN f.addedAt WHEN 'HISTORY' THEN p.updatedAt ELSE o.completedAt END DESC,e.id""")
    suspend fun ids(shelf: Shelf, source: Source?): List<Long>
    @Query("DELETE FROM favorite WHERE editionId=:id")
    suspend fun unfavorite(id: Long)
    @Query("DELETE FROM reading_progress WHERE editionId=:id")
    suspend fun deleteProgress(id: Long)
    @Query("DELETE FROM chapter_mark WHERE editionId=:id")
    suspend fun deleteMarks(id: Long)
    @Query("SELECT * FROM comment ORDER BY createdAt DESC,id")
    fun comments(): Flow<List<CommentEntity>>
    @Insert suspend fun add(row: CommentEntity): Long
    @Query("DELETE FROM comment WHERE id=:id")
    suspend fun deleteComment(id: Long)
}
