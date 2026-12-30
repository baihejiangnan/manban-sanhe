package com.manbansanhe.app.data.db.dao

import androidx.room.*
import androidx.room.Query
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.db.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT id FROM tag WHERE source=:source AND nsKey=:ns AND rawName=:raw")
    suspend fun tagId(source: Source, ns: String, raw: String): Long?
    @Query("SELECT id FROM category WHERE source=:source AND kind=:kind AND remoteId=:remote")
    suspend fun categoryId(source: Source, kind: String, remote: String): Long?
    @Upsert suspend fun save(row: TagEntity): Long
    @Upsert suspend fun save(row: CategoryEntity): Long
    @Upsert suspend fun attach(row: EditionTagEntity)
    @Upsert suspend fun attach(row: EditionCategoryEntity)
    @Query("DELETE FROM edition_tag WHERE editionId=:id")
    suspend fun clearTags(id: Long)
    @Query("DELETE FROM edition_category WHERE editionId=:id")
    suspend fun clearCategories(id: Long)
    @Query("SELECT * FROM tag WHERE source=:source ORDER BY displayName,id")
    suspend fun tags(source: Source): List<TagEntity>
    @Query("SELECT * FROM tag ORDER BY displayName,id")
    suspend fun allTags(): List<TagEntity>
    @Query("SELECT * FROM edition WHERE source != :excludeSource ORDER BY id DESC LIMIT 300")
    suspend fun otherSourceEditions(excludeSource: Source): List<EditionEntity>
    @Query("SELECT * FROM edition WHERE source IN (:sources) AND cover LIKE 'http%' ORDER BY id DESC LIMIT :limit")
    suspend fun recentRealEditions(sources: List<Source>, limit: Int): List<EditionEntity>
    @Query("SELECT * FROM category WHERE source=:source ORDER BY id")
    suspend fun categories(source: Source): List<CategoryEntity>
    @Query("SELECT t.* FROM tag t JOIN edition_tag e ON e.tagId=t.id WHERE e.editionId=:id ORDER BY t.id")
    suspend fun editionTags(id: Long): List<TagEntity>
    @Query("SELECT c.* FROM category c JOIN edition_category e ON e.categoryId=c.id WHERE e.editionId=:id ORDER BY c.id")
    suspend fun editionCategories(id: Long): List<CategoryEntity>

    @Query("SELECT * FROM exclude_rule ORDER BY id")
    fun rules(): Flow<List<ExcludeRuleEntity>>
    @Query("SELECT id FROM exclude_rule WHERE sourceKey=:source AND nsKey=:ns AND rawName=:raw")
    suspend fun ruleId(source: String, ns: String, raw: String): Long?
    @Upsert suspend fun save(rule: ExcludeRuleEntity)
    @Query("DELETE FROM exclude_rule WHERE id=:id")
    suspend fun remove(id: Long)

    @Upsert suspend fun save(row: SearchRecentEntity)
    @Query("SELECT query FROM search_recent ORDER BY usedAt DESC,query")
    fun recent(): Flow<List<String>>
    @Query("DELETE FROM search_recent")
    suspend fun clearRecent()
}
