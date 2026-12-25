package com.manbansanhe.app.domain.reading

import com.manbansanhe.app.contract.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A session is owned by the reader. Opening a new viewport invalidates old settle callbacks. */
class ReadingSession(private val library: Library) {
    private val mutex = Mutex()
    private var generation = 0L
    private var viewport: ReadingAnchor? = null
    private var origin: ReadingAnchor? = null

    suspend fun open(at: ReadingAnchor, previewFrom: ReadingAnchor? = null) = mutex.withLock {
        viewport = at
        origin = previewFrom
        ++generation
    }

    suspend fun map(targetId: Long) = mutex.withLock {
        library.map(checkNotNull(origin ?: viewport), targetId)
    }

    suspend fun settled(session: Long, progress: Progress, userMoved: Boolean) = mutex.withLock {
        val at = progress.anchor
        val previous = viewport
        if (session != generation || previous?.editionId != at.editionId || !userMoved || previous == at)
            return@withLock false
        library.commit(progress)
        viewport = at
        origin = null
        true
    }

    suspend fun close() = mutex.withLock {
        viewport = null
        origin = null
        generation++
    }
}
