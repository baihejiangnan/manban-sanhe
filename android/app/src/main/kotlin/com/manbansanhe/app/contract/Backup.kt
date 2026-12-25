package com.manbansanhe.app.contract

import android.net.Uri
import kotlinx.serialization.Serializable

@Serializable data class FavoriteV5(val key: EditionKey, val title: String, val addedAt: Long)

@Serializable data class HistoryV5(val key: EditionKey, val chapterId: String?,
    val pageIndex: Int, val normalizedOffset: Double, val mode: ReadingMode,
    val updatedAt: Long, val finished: Boolean)

@Serializable data class MarkV5(val key: EditionKey, val chapterId: String,
    val read: Boolean, val updatedAt: Long)

@Serializable data class PortablePrefs(val theme: Theme, val palette: Palette,
    val icons: Icons, val splash: Boolean, val style: ReaderLoadStyle,
    val grids: Map<Grid, GridPrefs>)

@Serializable data class BackupV5(val schemaVersion: Int = 5, val exportedAt: Long,
    val favorites: List<FavoriteV5>, val readingHistory: List<HistoryV5>,
    val readChapters: List<MarkV5>, val preferences: PortablePrefs)

data class ImportPreview(val token: String, val version: Int, val addFavorites: Int,
    val updateHistory: Int, val updateMarks: Int, val kept: Int,
    val skipped: List<String>, val preferences: PortablePrefs?)

interface BackupService {
    suspend fun export(target: Uri)
    suspend fun preview(input: Uri): ImportPreview
    suspend fun merge(token: String, applyPreferences: Boolean)
    fun discard(token: String)
}
