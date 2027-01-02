package com.manbansanhe.app.presentation

import android.content.Context
import android.net.Uri
import com.manbansanhe.app.data.local.LocalComicEntry
import com.manbansanhe.app.data.local.LocalComicStore
import kotlinx.coroutines.flow.StateFlow

/**
 * Presentation-layer facade over `LocalComicStore` so `ui/` screens consume local comics
 * without adding direct `ui -> data` cross-layer imports.
 */
object LocalComicBridge {
    val entries: StateFlow<List<LocalComicEntry>> get() = LocalComicStore.entries
    val importing: StateFlow<Boolean> get() = LocalComicStore.importing

    fun init(context: Context) = LocalComicStore.init(context)

    suspend fun importArchive(context: Context, uri: Uri): Result<LocalComicEntry> =
        LocalComicStore.importArchive(context, uri)

    suspend fun importFolder(context: Context, treeUri: Uri): Result<LocalComicEntry> =
        LocalComicStore.importFolder(context, treeUri)

    fun delete(id: String) = LocalComicStore.delete(id)
}
