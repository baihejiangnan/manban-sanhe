package com.manbansanhe.app.data.db.entity

import androidx.room.*
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Source

@Entity(
    tableName = "work",
    indices = [Index(value = ["title"])]
)
data class WorkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String?,
    val edited: Boolean
)

@Entity(
    tableName = "edition",
    indices = [Index(value = ["source", "remoteId"], unique = true)]
)
data class EditionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: Source,
    val remoteId: String,
    val title: String,
    val cover: String?,
    val synopsis: String?
) {
    init {
        require(remoteId.isNotEmpty())
    }
}

@Entity(
    tableName = "work_edition_link",
    indices = [Index(value = ["workId"])],
    foreignKeys = [
        ForeignKey(WorkEntity::class, ["id"], ["workId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class WorkEditionLinkEntity(
    val workId: Long,
    @PrimaryKey val editionId: Long,
    val manual: Boolean
)

@Entity(
    tableName = "chapter",
    primaryKeys = ["editionId", "chapterId"],
    indices = [Index(value = ["editionId", "ordinal"], unique = true)],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class ChapterEntity(
    val editionId: Long,
    val chapterId: String,
    val ordinal: Int,
    val title: String,
    val pageCount: Int?
) {
    init {
        require(chapterId.isNotEmpty() && ordinal >= 0 && (pageCount == null || pageCount > 0))
    }
}

@Entity(
    tableName = "page_ref",
    primaryKeys = ["editionId", "chapterKey", "pageIndex"],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class PageRefEntity(
    val editionId: Long,
    val chapterKey: String,
    val pageIndex: Int,
    val locator: String,
    val width: Int?,
    val height: Int?,
    val revision: String
) {
    init {
        require(pageIndex >= 0 && locator.isNotEmpty())
    }
}

@Entity(
    tableName = "reading_progress",
    indices = [Index(value = ["updatedAt"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class ReadingProgressEntity(
    @PrimaryKey val editionId: Long,
    val chapterId: String?,
    val pageIndex: Int,
    val normalizedOffset: Double,
    val mode: ReadingMode,
    val updatedAt: Long,
    val finished: Boolean
) {
    init {
        require(chapterId != "" && pageIndex >= 0 && normalizedOffset >= 0 && normalizedOffset < 1)
    }
}

@Entity(
    tableName = "chapter_mark",
    primaryKeys = ["editionId", "chapterId"],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class ChapterMarkEntity(
    val editionId: Long,
    val chapterId: String,
    val read: Boolean,
    val updatedAt: Long
) {
    init {
        require(chapterId.isNotEmpty())
    }
}

@Entity(
    tableName = "favorite",
    indices = [Index(value = ["addedAt"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class FavoriteEntity(
    @PrimaryKey val editionId: Long,
    val addedAt: Long
)

@Entity(
    tableName = "tag",
    indices = [Index(value = ["source", "nsKey", "rawName"], unique = true), Index(value = ["source", "displayName"])]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: Source,
    val nsKey: String,
    val rawName: String,
    val displayName: String,
    val fetchedAt: Long
) {
    init {
        require(rawName.isNotEmpty())
    }
}

@Entity(
    tableName = "edition_tag",
    primaryKeys = ["editionId", "tagId"],
    indices = [Index(value = ["tagId"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tagId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class EditionTagEntity(
    val editionId: Long,
    val tagId: Long
)

@Entity(
    tableName = "category",
    indices = [Index(value = ["source", "kind", "remoteId"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: Source,
    val kind: String,
    val remoteId: String,
    val name: String,
    val fetchedAt: Long
) {
    init {
        require(kind.isNotEmpty() && remoteId.isNotEmpty())
    }
}

@Entity(
    tableName = "edition_category",
    primaryKeys = ["editionId", "categoryId"],
    indices = [Index(value = ["categoryId"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class EditionCategoryEntity(
    val editionId: Long,
    val categoryId: Long
)

@Entity(
    tableName = "exclude_rule",
    indices = [Index(value = ["sourceKey", "nsKey", "rawName"], unique = true), Index(value = ["enabled", "sourceKey"])]
)
data class ExcludeRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceKey: String,
    val nsKey: String,
    val rawName: String,
    val enabled: Boolean
) {
    init {
        require(rawName.isNotEmpty() && (sourceKey.isEmpty() || Source.entries.any { it.name == sourceKey }))
    }
}

@Entity(
    tableName = "search_recent",
    indices = [Index(value = ["usedAt"])]
)
data class SearchRecentEntity(
    @PrimaryKey val query: String,
    val usedAt: Long
)

@Entity(
    tableName = "download_task",
    indices = [Index(value = ["editionId"], unique = true), Index(value = ["status", "updatedAt"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.RESTRICT)
    ]
)
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val editionId: Long,
    val generation: Long,
    val status: DownloadStatus,
    val done: Int,
    val total: Int?,
    val error: String?,
    val updatedAt: Long
)

@Entity(
    tableName = "download_page",
    primaryKeys = ["editionId", "chapterKey", "pageIndex"],
    indices = [Index(value = ["taskId", "ordinal"], unique = true), Index(value = ["relativePath"], unique = true)],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.RESTRICT)
    ]
)
data class DownloadPageEntity(
    val editionId: Long,
    val chapterKey: String,
    val pageIndex: Int,
    val taskId: String,
    val ordinal: Int,
    val relativePath: String,
    val bytes: Long,
    val digest: String
) {
    init {
        require(pageIndex >= 0 && ordinal >= 0 && taskId.isNotEmpty())
        require(relativePath.split('/').none { it.isEmpty() || it == "." || it == ".." })
        require('\\' !in relativePath && ':' !in relativePath && '\u0000' !in relativePath)
    }
}

@Entity(
    tableName = "offline",
    indices = [Index(value = ["taskId"], unique = true), Index(value = ["completedAt"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.RESTRICT)
    ]
)
data class OfflineEntity(
    @PrimaryKey val editionId: Long,
    val taskId: String,
    val pageCount: Int,
    val completedAt: Long
)

@Entity(
    tableName = "comment",
    indices = [Index(value = ["editionId"]), Index(value = ["createdAt"])],
    foreignKeys = [
        ForeignKey(EditionEntity::class, ["id"], ["editionId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class CommentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val editionId: Long,
    val body: String,
    val createdAt: Long
)
