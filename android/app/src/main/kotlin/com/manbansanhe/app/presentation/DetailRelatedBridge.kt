package com.manbansanhe.app.presentation

import android.content.Context
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.Edition
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.extras.DetailRelatedService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DetailRelatedCardItem(
    val key: EditionKey,
    val title: String,
    val coverUrl: String?,
    val source: Source,
)

data class DetailRelatedPayload(
    val heading: String,
    val items: List<DetailRelatedCardItem>,
)

/**
 * Presentation-layer bridge for `DetailRelatedService`, keeping `DetailRelatedSection.kt`
 * decoupled from `data/` and `di.AppGraph`.
 */
object DetailRelatedBridge {
    fun getCached(editionId: Long): DetailRelatedPayload? =
        DetailRelatedService.getCached(editionId)?.let { res ->
            DetailRelatedPayload(
                heading = res.heading,
                items = res.items.map { item ->
                    DetailRelatedCardItem(
                        key = item.key,
                        title = item.title,
                        coverUrl = item.cover,
                        source = item.key.source,
                    )
                },
            )
        }

    suspend fun loadRelated(
        context: Context,
        edition: Edition,
        authorNames: List<String>,
        tags: List<TagRef>,
    ): DetailRelatedPayload? {
        val graph = (context.applicationContext as? ManbanApp)?.graph ?: return null
        val res = runCatching {
            DetailRelatedService.loadRelated(
                graph = graph,
                edition = edition,
                authorNames = authorNames,
                tags = tags,
            )
        }.getOrNull() ?: return null
        if (res.items.isEmpty()) return null
        return DetailRelatedPayload(
            heading = res.heading,
            items = res.items.map { item ->
                DetailRelatedCardItem(
                    key = item.key,
                    title = item.title,
                    coverUrl = item.cover,
                    source = item.key.source,
                )
            },
        )
    }

    suspend fun resolveEditionId(context: Context, key: EditionKey): Long? = withContext(Dispatchers.IO) {
        val graph = (context.applicationContext as? ManbanApp)?.graph ?: return@withContext null
        runCatching { graph.catalog.detail(key).id }.getOrNull()
    }
}
