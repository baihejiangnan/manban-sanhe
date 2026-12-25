package com.manbansanhe.app.contract

import android.net.Uri
import kotlinx.coroutines.flow.Flow

enum class DownloadStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, REMOVING }

data class DownloadTask(val id: String, val editionId: Long, val generation: Long,
    val status: DownloadStatus, val done: Int, val total: Int?, val error: String?)

data class RunKey(val taskId: String, val generation: Long)

interface DownloadScheduler {
    suspend fun schedule(key: RunKey)
    suspend fun cancel(taskId: String)
}

interface DownloadEngine {
    val queue: Flow<List<DownloadTask>>
    fun task(editionId: Long): Flow<DownloadTask?>
    suspend fun enqueue(editionId: Long)
    suspend fun pause(taskId: String)
    suspend fun resume(taskId: String)
    suspend fun pauseAll()
    suspend fun resumeAll()
    suspend fun clearCompleted()
    suspend fun remove(editionIds: Set<Long>)
    suspend fun exportCbz(editionId: Long, target: Uri)
}
