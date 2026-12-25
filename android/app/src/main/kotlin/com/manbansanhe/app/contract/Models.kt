package com.manbansanhe.app.contract

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable enum class Source { @SerialName("jm") JM, @SerialName("pica") PICA, @SerialName("eh") EH }

@Serializable data class EditionKey(val source: Source, val remoteId: String)

data class Work(val id: Long, val title: String, val author: String?, val edited: Boolean)

data class Edition(val id: Long, val key: EditionKey, val title: String,
                   val cover: String?, val synopsis: String?)

data class WorkEditionLink(val workId: Long, val editionId: Long, val manual: Boolean)

data class Chapter(val editionId: Long, val chapterId: String, val ordinal: Int,
                   val title: String, val pageCount: Int?)

data class PageRef(val editionId: Long, val chapterId: String?, val pageIndex: Int,
                   val locator: String, val width: Int?, val height: Int?, val revision: String)

data class ReadingAnchor(val editionId: Long, val chapterId: String?, val pageIndex: Int,
                         val normalizedOffset: Double) {
    init {
        require(chapterId == null || chapterId.isNotEmpty())
        require(pageIndex >= 0)
        require(normalizedOffset >= 0.0 && normalizedOffset < 1.0)
    }
}

data class Progress(val anchor: ReadingAnchor, val mode: ReadingMode,
                    val updatedAt: Long, val finished: Boolean)

enum class MappingBasis { SAME_CHAPTER, KNOWN_PAGE_ORDER, UNRESOLVED }

data class SourceMappingResult(val from: ReadingAnchor, val targetId: Long,
    val candidate: ReadingAnchor?, val confidence: Double, val basis: MappingBasis,
    val targetProgress: Progress?)

interface Library {
    suspend fun rename(workId: Long, title: String)
    suspend fun move(editionId: Long, toWorkId: Long?): Long
    fun progress(editionId: Long): Flow<Progress?>
    suspend fun map(from: ReadingAnchor, targetId: Long): SourceMappingResult
    suspend fun commit(progress: Progress)
}
