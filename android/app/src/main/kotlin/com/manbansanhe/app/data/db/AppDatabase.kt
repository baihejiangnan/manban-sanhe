package com.manbansanhe.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.manbansanhe.app.data.db.dao.*
import com.manbansanhe.app.data.db.entity.*

@Database(
    entities = [
        WorkEntity::class,
        EditionEntity::class,
        WorkEditionLinkEntity::class,
        ChapterEntity::class,
        PageRefEntity::class,
        ReadingProgressEntity::class,
        ChapterMarkEntity::class,
        FavoriteEntity::class,
        TagEntity::class,
        EditionTagEntity::class,
        CategoryEntity::class,
        EditionCategoryEntity::class,
        ExcludeRuleEntity::class,
        SearchRecentEntity::class,
        DownloadTaskEntity::class,
        DownloadPageEntity::class,
        OfflineEntity::class,
        CommentEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao
    abstract fun catalog(): CatalogDao
    abstract fun downloads(): DownloadDao
    abstract fun shelf(): ShelfDao

    companion object {
        fun open(context: Context) =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "manban.db").build()
    }
}
