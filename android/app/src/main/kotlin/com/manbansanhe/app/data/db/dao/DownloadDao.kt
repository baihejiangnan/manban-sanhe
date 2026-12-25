package com.manbansanhe.app.data.db.dao

import androidx.room.*
import androidx.room.Query
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.RunKey
import com.manbansanhe.app.data.db.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_task ORDER BY updatedAt DESC,id")
    fun queue(): Flow<List<DownloadTaskEntity>>
    @Query("SELECT * FROM download_task WHERE editionId=:editionId")
    fun observe(editionId: Long): Flow<DownloadTaskEntity?>
    @Query("SELECT * FROM download_task WHERE editionId=:editionId")
    suspend fun forEdition(editionId: Long): DownloadTaskEntity?
    @Query("SELECT * FROM download_task WHERE id=:id")
    suspend fun task(id: String): DownloadTaskEntity?
    @Query("SELECT * FROM download_task WHERE status IN (:states) ORDER BY updatedAt,id")
    suspend fun tasks(states: List<DownloadStatus>): List<DownloadTaskEntity>
    @Insert suspend fun insert(row: DownloadTaskEntity)
    @Query("""UPDATE download_task SET status=:next,generation=generation+1,error=NULL,updatedAt=:now
        WHERE id=:id AND generation=:generation AND status=:expected""")
    suspend fun transition(id: String, generation: Long, expected: DownloadStatus, next: DownloadStatus, now: Long): Int
    @Query("""UPDATE download_task SET status='RUNNING',updatedAt=:now
        WHERE id=:id AND generation=:generation AND status='QUEUED'""")
    suspend fun start(id: String, generation: Long, now: Long): Int
    @Query("""UPDATE download_task SET status=:status,done=:done,total=:total,error=:error,updatedAt=:now
        WHERE id=:id AND generation=:generation AND status='RUNNING'""")
    suspend fun checkpoint(id: String, generation: Long, status: DownloadStatus, done: Int,
                           total: Int?, error: String?, now: Long): Int
    @Query("DELETE FROM download_task WHERE status='COMPLETED'")
    suspend fun clearCompleted()
    @Query("DELETE FROM download_task WHERE id=:id AND generation=:generation AND status='REMOVING'")
    suspend fun finishRemoval(id: String, generation: Long): Int

    @Query("SELECT * FROM download_page WHERE taskId=:id ORDER BY ordinal")
    suspend fun pages(id: String): List<DownloadPageEntity>
    @Query("""SELECT p.* FROM download_page p JOIN offline o ON p.taskId=o.taskId AND p.editionId=o.editionId
        WHERE p.editionId=:id AND p.chapterKey=:chapterKey AND p.pageIndex=:page""")
    suspend fun offlinePage(id: Long, chapterKey: String, page: Int): DownloadPageEntity?
    @Query("DELETE FROM download_page WHERE taskId=:id")
    suspend fun deletePages(id: String)
    @Query("SELECT * FROM offline WHERE editionId=:id")
    suspend fun offline(id: Long): OfflineEntity?
    @Query("DELETE FROM offline WHERE editionId=:id")
    suspend fun deleteOffline(id: Long)
    @Upsert suspend fun save(row: DownloadPageEntity)
    @Insert suspend fun publish(row: OfflineEntity)

    @Transaction
    suspend fun record(key: RunKey, page: DownloadPageEntity, done: Int, total: Int?, now: Long) {
        require(key.taskId == page.taskId && task(key.taskId)?.editionId == page.editionId)
        check(checkpoint(key.taskId, key.generation, DownloadStatus.RUNNING, done, total, null, now) == 1)
        save(page)
    }

    @Transaction
    suspend fun complete(key: RunKey, count: Int, now: Long) {
        val id = checkNotNull(task(key.taskId)).editionId
        val rows = pages(key.taskId)
        check(count > 0 && rows.size == count && rows.indices.all { rows[it].ordinal == it && rows[it].editionId == id })
        check(checkpoint(key.taskId, key.generation, DownloadStatus.COMPLETED, count, count, null, now) == 1)
        publish(OfflineEntity(id, key.taskId, count, now))
    }
}
