package com.manbansanhe.app.ui.screen.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.manbansanhe.app.contract.Edition
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.presentation.DetailRelatedBridge
import com.manbansanhe.app.presentation.DetailRelatedCardItem
import com.manbansanhe.app.presentation.DetailRelatedPayload
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.launch

/**
 * Zero-jump, lazy-loaded horizontal "Same Author / Related Recommendations" rail mounted at the
 * tail of `DetailScreen`'s `LazyColumn`. Stays completely silent (zero height) when empty/failed.
 */
@Composable
fun DetailRelatedSection(
    edition: Edition,
    authorNames: List<String>,
    tags: List<TagRef>,
    isEx: Boolean,
    imageLoader: ImageLoader,
    onOpenDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var payload by remember(edition.id) { mutableStateOf<DetailRelatedPayload?>(DetailRelatedBridge.getCached(edition.id)) }
    var openingKey by remember(edition.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(edition.id, authorNames, tags) {
        if (payload == null) {
            payload = DetailRelatedBridge.loadRelated(context, edition, authorNames, tags)
        }
    }

    AnimatedVisibility(
        visible = payload != null && payload!!.items.isNotEmpty(),
        enter = fadeIn(tween(240)),
        modifier = modifier.fillMaxWidth(),
    ) {
        val data = payload ?: return@AnimatedVisibility
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = data.heading,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${data.items.size} 部",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(data.items, key = { "${it.source.name}:${it.key.remoteId}" }) { item ->
                    RelatedMiniCard(
                        item = item,
                        isEx = isEx,
                        imageLoader = imageLoader,
                        busy = openingKey == item.key.remoteId,
                        onClick = {
                            if (openingKey != null) return@RelatedMiniCard
                            openingKey = item.key.remoteId
                            scope.launch {
                                val targetId = DetailRelatedBridge.resolveEditionId(context, item.key)
                                openingKey = null
                                if (targetId != null) {
                                    onOpenDetail(targetId)
                                } else {
                                    GlobalFeedbackBus.toast("无法打开该作品详情，请稍后重试", FeedbackTone.INFO)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RelatedMiniCard(
    item: DetailRelatedCardItem,
    isEx: Boolean,
    imageLoader: ImageLoader,
    busy: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val coverShape = RoundedCornerShape(ManbanRadius.Md)
    val badgeColor = item.source.brandColor(isEx)

    Column(
        modifier = Modifier
            .width(106.dp)
            .clip(coverShape)
            .clickable(enabled = !busy, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(coverShape)
                .background(colors.inputBg)
                .border(0.85.dp, colors.cardBorder, coverShape),
        ) {
            if (!item.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx)
                        .data(item.coverUrl)
                        .crossfade(160)
                        .build(),
                    imageLoader = imageLoader,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = item.source.shortNameZh(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = item.title,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
