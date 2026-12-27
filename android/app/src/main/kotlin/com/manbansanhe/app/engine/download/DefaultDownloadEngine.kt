package com.manbansanhe.app.engine.download

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.DownloadEngine
import com.manbansanhe.app.contract.DownloadScheduler
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.DownloadTask
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.RunKey
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.AppDatabase
import com.manbansanhe.app.data.db.entity.DownloadPageEntity
import com.manbansanhe.app.data.db.entity.DownloadTaskEntity
import com.manbansanhe.app.data.network.SourceNetworks
import com.manbansanhe.app.data.repository.CatalogRepository
import com.manbansanhe.app.data.repository.LibraryRepository
import java.io.BufferedOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private fun DownloadTaskEntity.toModel(): DownloadTask =
    DownloadTask(id, editionId, generation, status, done, total, error)

/** 判断已完成离线记录是否存在尚未下载的章节（纯函数，供 enqueue 残缺完成态判定与 JVM 单测使用）。 */
internal fun hasIncompleteChapters(
    expected: List<Pair<String, Int>>,
    downloadedCounts: Map<String, Int>,
): Boolean {
    if (expected.isEmpty()) return false
    return expected.any { (chapterId, _) -> (downloadedCounts[chapterId] ?: 0) <= 0 }
}

/**
 * Room-authoritative DownloadEngine & streaming SAF CBZ exporter (ARCHITECTURE_CONTRACT §3.6).
 * - Every write checks (taskId, generation, RUNNING) so stale coroutines can never overwrite paused/removed tasks;
 * - clearCompleted() removes COMPLETED queue rows while preserving OfflineEntity & files;
 * - remove()/cleanupRemoved() uses REMOVING tombstones and deletes private files before finishing removal;
 * - exportCbz() acquires a per-edition lease and streams pages directly to SAF ZipOutputStream.
 */
class DefaultDownloadEngine(
    private val context: Context,
    private val db: AppDatabase,
    private val catalog: CatalogRepository,
    private val library: LibraryRepository,
    private val networks: SourceNetworks,
    private val realmProvider: () -> Realm,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val stepDelayMs: Long = 160L,
) : DownloadEngine, DownloadScheduler {

    private val dao = db.downloads()
    private val offlineRoot = File(context.applicationContext.filesDir, "offline")
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeKeys = ConcurrentHashMap<String, RunKey>()
    private val editionLocks = ConcurrentHashMap<Long, Mutex>()

    private fun editionMutex(editionId: Long): Mutex = editionLocks.computeIfAbsent(editionId) { Mutex() }

    override val queue: Flow<List<DownloadTask>> = dao.queue().map { list -> list.map { it.toModel() } }

    override fun task(editionId: Long): Flow<DownloadTask?> = dao.observe(editionId).map { it?.toModel() }

    /** Re-queues interrupted RUNNING/QUEUED tasks and resumes pending REMOVING cleanup on startup. */
    suspend fun recoverOnStart() = withContext(io) {
        val pendingRemovals = dao.tasks(listOf(DownloadStatus.REMOVING))
        for (row in pendingRemovals) {
            cleanupRemoved(listOf(RunKey(row.id, row.generation)))
        }
        val toRun = dao.tasks(listOf(DownloadStatus.QUEUED, DownloadStatus.RUNNING))
        val now = System.currentTimeMillis()
        for (row in toRun) {
            val key = if (row.status == DownloadStatus.RUNNING) {
                val updated = dao.transition(row.id, row.generation, DownloadStatus.RUNNING, DownloadStatus.QUEUED, now)
                if (updated == 1) RunKey(row.id, row.generation + 1) else continue
            } else {
                RunKey(row.id, row.generation)
            }
            schedule(key)
        }
    }

    override suspend fun enqueue(editionId: Long) {
        val keyToSchedule: RunKey? = editionMutex(editionId).withLock {
            db.withTransaction {
                val offline = dao.offline(editionId)
                if (offline != null && !isOfflineRecordIncomplete(editionId, offline)) {
                    return@withTransaction null
                }
                val existing = dao.forEdition(editionId)
                val now = System.currentTimeMillis()
                when (existing?.status) {
                    null -> {
                        val id = UUID.randomUUID().toString()
                        dao.insert(
                            DownloadTaskEntity(
                                id = id,
                                editionId = editionId,
                                generation = 1L,
                                status = DownloadStatus.QUEUED,
                                done = 0,
                                total = null,
                                error = null,
                                updatedAt = now,
                            ),
                        )
                        RunKey(id, 1L)
                    }
                    DownloadStatus.PAUSED, DownloadStatus.FAILED, DownloadStatus.COMPLETED -> {
                        val updated = dao.transition(existing.id, existing.generation, existing.status, DownloadStatus.QUEUED, now)
                        if (updated == 1) RunKey(existing.id, existing.generation + 1L) else null
                    }
                    DownloadStatus.QUEUED -> RunKey(existing.id, existing.generation)
                    DownloadStatus.RUNNING -> RunKey(existing.id, existing.generation)
                    DownloadStatus.REMOVING -> null
                }
            }
        }
        keyToSchedule?.let { schedule(it) }
    }

    private suspend fun isOfflineRecordIncomplete(editionId: Long, offline: com.manbansanhe.app.data.db.entity.OfflineEntity): Boolean {
        val downloaded = dao.pages(offline.taskId)
        if (downloaded.size < offline.pageCount) return true
        val chapters = library.chapters(editionId)
        if (chapters.isNotEmpty()) {
            val counts = downloaded.groupingBy { it.chapterKey }.eachCount()
            val expected = chapters.map { ch -> ch.chapterId to (ch.pageCount ?: 0) }
            return hasIncompleteChapters(expected, counts)
        }
        val localRootPages = library.pages(editionId, null).size
        return localRootPages > offline.pageCount
    }

    override suspend fun pause(taskId: String) {
        val row = dao.task(taskId) ?: return
        if (row.status != DownloadStatus.RUNNING && row.status != DownloadStatus.QUEUED) return
        val changed = dao.transition(row.id, row.generation, row.status, DownloadStatus.PAUSED, System.currentTimeMillis())
        if (changed == 1) cancel(taskId)
    }

    override suspend fun resume(taskId: String) {
        val row = dao.task(taskId) ?: return
        if (row.status != DownloadStatus.PAUSED && row.status != DownloadStatus.FAILED) return
        val changed = dao.transition(row.id, row.generation, row.status, DownloadStatus.QUEUED, System.currentTimeMillis())
        if (changed == 1) schedule(RunKey(row.id, row.generation + 1L))
    }

    override suspend fun pauseAll() {
        val targets = dao.tasks(listOf(DownloadStatus.QUEUED, DownloadStatus.RUNNING))
        val now = System.currentTimeMillis()
        for (row in targets) {
            if (dao.transition(row.id, row.generation, row.status, DownloadStatus.PAUSED, now) == 1) {
                cancel(row.id)
            }
        }
    }

    override suspend fun resumeAll() {
        val targets = dao.tasks(listOf(DownloadStatus.PAUSED))
        val now = System.currentTimeMillis()
        for (row in targets) {
            if (dao.transition(row.id, row.generation, DownloadStatus.PAUSED, DownloadStatus.QUEUED, now) == 1) {
                schedule(RunKey(row.id, row.generation + 1L))
            }
        }
    }

    override suspend fun clearCompleted() {
        dao.clearCompleted()
    }

    override suspend fun remove(editionIds: Set<Long>) {
        if (editionIds.isEmpty()) return
        val keys = mutableListOf<RunKey>()
        for (eid in editionIds) {
            editionMutex(eid).withLock {
                val key = db.withTransaction {
                    val offline = dao.offline(eid)
                    val task = dao.forEdition(eid)
                    val now = System.currentTimeMillis()
                    val runKey = when {
                        task != null -> {
                            val nextGen = task.generation + 1L
                            dao.transition(task.id, task.generation, task.status, DownloadStatus.REMOVING, now)
                            RunKey(task.id, nextGen)
                        }
                        offline != null -> {
                            dao.insert(
                                DownloadTaskEntity(
                                    id = offline.taskId,
                                    editionId = eid,
                                    generation = 1L,
                                    status = DownloadStatus.REMOVING,
                                    done = offline.pageCount,
                                    total = offline.pageCount,
                                    error = null,
                                    updatedAt = now,
                                ),
                            )
                            RunKey(offline.taskId, 1L)
                        }
                        else -> null
                    }
                    if (offline != null) dao.deleteOffline(eid)
                    runKey
                }
                if (key != null) keys.add(key)
            }
        }
        cleanupRemoved(keys)
    }

    suspend fun cleanupRemoved(keys: List<RunKey>) = withContext(io) {
        for (key in keys) {
            cancel(key.taskId)
            val row = dao.task(key.taskId) ?: continue
            if (row.status != DownloadStatus.REMOVING) continue
            editionMutex(row.editionId).withLock {
                val taskDir = File(offlineRoot, key.taskId)
                val deleted = !taskDir.exists() || taskDir.deleteRecursively()
                if (deleted) {
                    db.withTransaction {
                        dao.deletePages(key.taskId)
                        dao.finishRemoval(key.taskId, row.generation)
                    }
                }
            }
        }
    }

    override suspend fun schedule(key: RunKey) {
        synchronized(activeJobs) {
            val existingJob = activeJobs[key.taskId]
            val existingKey = activeKeys[key.taskId]
            if (existingJob != null && existingJob.isActive && existingKey == key) {
                return
            }
            existingJob?.cancel()
            activeKeys[key.taskId] = key
            val job = scope.launch {
                runTask(key)
            }
            activeJobs[key.taskId] = job
            job.invokeOnCompletion {
                synchronized(activeJobs) {
                    if (activeJobs[key.taskId] === job) {
                        activeJobs.remove(key.taskId)
                        activeKeys.remove(key.taskId)
                    }
                }
            }
        }
    }

    override suspend fun cancel(taskId: String) {
        synchronized(activeJobs) {
            activeKeys.remove(taskId)
            activeJobs.remove(taskId)?.cancel()
        }
    }

    private val runningSlotIds = mutableSetOf<String>()

    private suspend fun acquireDownloadSlot(taskId: String) {
        while (true) {
            kotlin.coroutines.coroutineContext.ensureActive()
            val limit = com.manbansanhe.app.data.prefs.DownloadPolicyStore.prefs.value.maxConcurrentTasks.coerceIn(1, 4)
            val acquired = synchronized(runningSlotIds) {
                if (taskId in runningSlotIds || runningSlotIds.size < limit) {
                    runningSlotIds.add(taskId)
                    true
                } else {
                    false
                }
            }
            if (acquired) return
            delay(200L)
        }
    }

    private fun releaseDownloadSlot(taskId: String) {
        synchronized(runningSlotIds) {
            runningSlotIds.remove(taskId)
        }
    }

    private suspend fun runTask(key: RunKey) = withContext(io) {
        acquireDownloadSlot(key.taskId)
        try {
        val now = System.currentTimeMillis()
        if (dao.start(key.taskId, key.generation, now) != 1) return@withContext
        val task = dao.task(key.taskId) ?: return@withContext
        val editionId = task.editionId

        if (com.manbansanhe.app.data.prefs.DownloadPolicyStore.prefs.value.wifiOnly &&
            !com.manbansanhe.app.data.prefs.DownloadPolicyStore.isCurrentNetworkWifi()
        ) {
            dao.checkpoint(
                key.taskId,
                key.generation,
                DownloadStatus.PAUSED,
                task.done,
                task.total,
                "已暂停：已开启仅 Wi-Fi 下载",
                System.currentTimeMillis(),
            )
            return@withContext
        }

        try {
            val card = library.card(editionId)
            val edition = card.edition
            // 下载前统一拉齐全话 / EH 全页（修复多话只下第 1 话、EH 超长画集只下前 120 页即标 COMPLETED）
            val allPages = catalog.ensureAllPagesForDownload(edition)
            check(allPages.isNotEmpty()) { "暂无可下载页清单" }

            val total = allPages.size
            val existingByOrdinal = dao.pages(key.taskId).associateBy { it.ordinal }
            val channel = ChannelKey(
                edition.key.source,
                if (edition.key.source == Source.EH) realmProvider() else Realm.STANDARD,
            )
            val taskDir = File(offlineRoot, key.taskId)
            check(taskDir.mkdirs() || taskDir.isDirectory) { "无法创建离线目录" }

            var verifiedDone = 0
            for ((ordinal, page) in allPages.withIndex()) {
                ensureActive()
                val currentRow = dao.task(key.taskId)
                if (currentRow == null || currentRow.generation != key.generation || currentRow.status != DownloadStatus.RUNNING) {
                    return@withContext
                }
                if (com.manbansanhe.app.data.prefs.DownloadPolicyStore.prefs.value.wifiOnly &&
                    !com.manbansanhe.app.data.prefs.DownloadPolicyStore.isCurrentNetworkWifi()
                ) {
                    dao.checkpoint(
                        key.taskId,
                        key.generation,
                        DownloadStatus.PAUSED,
                        verifiedDone,
                        total,
                        "已暂停：已开启仅 Wi-Fi 下载",
                        System.currentTimeMillis(),
                    )
                    return@withContext
                }
                val existingPage = existingByOrdinal[ordinal]
                if (existingPage != null) {
                    val file = File(offlineRoot, existingPage.relativePath)
                    if (file.isFile && file.length() == existingPage.bytes && sha256(file) == existingPage.digest) {
                        verifiedDone++
                        continue
                    }
                }

                val srcFile = networks.file(channel, page)
                val ext = srcFile.extension.lowercase().ifBlank { "png" }
                val relPath = "${key.taskId}/${ordinal.toString().padStart(6, '0')}.$ext"
                val targetFile = File(offlineRoot, relPath)
                val tmpFile = File(taskDir, "${ordinal}_g${key.generation}.part")
                val digest = try {
                    copyAndHash(srcFile, tmpFile)
                } catch (t: Throwable) {
                    tmpFile.delete()
                    throw t
                }
                ensureActive()
                val sizeBytes = tmpFile.length()
                Files.move(tmpFile.toPath(), targetFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                verifiedDone++

                val pageEntity = DownloadPageEntity(
                    editionId = editionId,
                    chapterKey = page.chapterId.orEmpty(),
                    pageIndex = page.pageIndex,
                    taskId = key.taskId,
                    ordinal = ordinal,
                    relativePath = relPath,
                    bytes = sizeBytes,
                    digest = digest,
                )
                try {
                    dao.record(key, pageEntity, verifiedDone, total, System.currentTimeMillis())
                } catch (_: IllegalStateException) {
                    // Generation or status changed (paused/removed); stop cleanly without touching DB
                    return@withContext
                }
                if (stepDelayMs > 0L) delay(stepDelayMs)
            }

            editionMutex(editionId).withLock {
                val currentRow = dao.task(key.taskId)
                if (currentRow != null && currentRow.generation == key.generation && currentRow.status == DownloadStatus.RUNNING) {
                    dao.complete(key, total, System.currentTimeMillis())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            dao.checkpoint(
                id = key.taskId,
                generation = key.generation,
                status = DownloadStatus.FAILED,
                done = dao.task(key.taskId)?.done ?: 0,
                total = dao.task(key.taskId)?.total,
                error = t.message ?: "下载失败",
                now = System.currentTimeMillis(),
            )
        }
        } finally {
            releaseDownloadSlot(key.taskId)
        }
    }

    override suspend fun exportCbz(editionId: Long, target: Uri) = withContext(io) {
        editionMutex(editionId).withLock {
            val offline = checkNotNull(dao.offline(editionId)) { "该版本尚未完成离线下载，无法导出 CBZ" }
            val pages = dao.pages(offline.taskId).sortedBy { it.ordinal }
            check(pages.isNotEmpty() && pages.size == offline.pageCount) { "离线页清单不完整，无法导出 CBZ" }

            // Pre-validate every page path, existence, size AND SHA-256 BEFORE opening user's SAF target!
            val rootCanonical = offlineRoot.canonicalFile.toPath()
            val validatedFiles = pages.mapIndexed { idx, row ->
                ensureActive()
                val file = File(offlineRoot, row.relativePath).canonicalFile
                require(file.toPath().startsWith(rootCanonical)) { "非法离线路径" }
                check(file.isFile && file.length() == row.bytes) { "缺少离线页 #${idx + 1}" }
                check(sha256(file) == row.digest) { "离线页 #${idx + 1} 校验和损坏，无法导出" }
                file
            }

            val resolver = context.applicationContext.contentResolver
            try {
                val outStream = checkNotNull(resolver.openOutputStream(target, "wt")) { "无法打开目标导出文件" }
                val buffer = ByteArray(16 * 1024)
                ZipOutputStream(BufferedOutputStream(outStream, 32 * 1024)).use { zip ->
                    validatedFiles.forEachIndexed { idx, file ->
                        ensureActive()
                        val ext = file.extension.lowercase().ifBlank { "png" }
                        val entryName = "${(idx + 1).toString().padStart(6, '0')}.$ext"
                        zip.putNextEntry(ZipEntry(entryName))
                        file.inputStream().use { input ->
                            while (true) {
                                ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                zip.write(buffer, 0, n)
                            }
                        }
                        zip.closeEntry()
                    }
                    zip.finish()
                }
            } catch (t: Throwable) {
                // 写入失败或取消时尽力删除 SAF 半成品文件（含 "wt" 覆盖前的目标），随后原样重抛
                runCatching { DocumentsContract.deleteDocument(resolver, target) }
                throw t
            }
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun copyAndHash(src: File, dst: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        src.inputStream().use { input ->
            dst.outputStream().use { output ->
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                    output.write(buf, 0, n)
                }
                output.fd.sync()
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
