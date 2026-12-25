package com.manbansanhe.app.contract

import kotlinx.coroutines.flow.Flow

data class TagRef(val source: Source, val namespace: String?, val rawName: String, val displayName: String)

data class CategoryRef(val source: Source, val id: String, val name: String, val kind: String)

data class ExcludeRule(val id: Long, val source: Source?, val namespace: String?,
                       val rawName: String, val enabled: Boolean)

interface ExcludeRules {
    fun observe(): Flow<List<ExcludeRule>>
    suspend fun put(rule: ExcludeRule)
    suspend fun remove(id: Long)
}

data class SearchFilter(val sources: Set<Source>, val categories: Set<CategoryRef>,
                        val tags: Set<TagRef>, val sort: String?)

data class Query(val text: String, val filter: SearchFilter)

enum class PaginationMode { INDEXED, CURSOR }

data class SourceCapabilities(val pagination: PaginationMode, val namespaces: Boolean,
    val sorts: List<String>, val maxParallel: Int, val categoryKinds: Set<String>)

sealed interface PageRequest {
    val size: Int
    data class Indexed(val page: Int, override val size: Int) : PageRequest {
        init {
            require(page >= 1)
            require(size > 0)
        }
    }

    data class Cursor(val token: String?, override val size: Int) : PageRequest {
        init {
            require(size > 0)
        }
    }
}

sealed interface PageResult<out T> {
    val items: List<T>
    data class Indexed<T>(override val items: List<T>, val page: Int,
                          val totalPages: Int) : PageResult<T> {
        init {
            if (items.isEmpty()) {
                require(page == 1 && totalPages == 0)
            } else {
                require(page in 1..totalPages)
            }
        }
    }

    data class Cursor<T>(override val items: List<T>, val next: String?,
                         val prev: String?) : PageResult<T>
}

data class SourceItem(val key: EditionKey, val title: String, val author: String?,
    val cover: String?, val synopsis: String?, val tags: List<TagRef>,
    val categories: List<CategoryRef>, val totalPages: Int? = null, val chapterCount: Int = 1)

data class ChapterInfo(val id: String, val title: String, val pageCount: Int?)

data class PageInfo(val locator: String, val width: Int?, val height: Int?, val revision: String)

interface MangaSource {
    val source: Source
    val capabilities: SourceCapabilities
    fun parse(input: String): EditionKey?
    suspend fun categories(): List<CategoryRef>
    suspend fun tags(prefix: String): List<TagRef>
    suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem>
    suspend fun detail(remoteId: String): SourceItem
    suspend fun chapters(remoteId: String): List<ChapterInfo>
    suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo>
}
