package com.manbansanhe.app.ui.screen.bookshelf

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.LocalComicBridge
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.ui.designsystem.components.ManbanDangerButton
import com.manbansanhe.app.ui.designsystem.components.ManbanDangerLevel
import com.manbansanhe.app.ui.designsystem.components.ManbanSecondaryButton
import com.manbansanhe.app.ui.designsystem.components.ManbanSecondaryStyle
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.RowIconBadge
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import java.io.File

/**
 * Contextual Slot Substitution pill in Bookshelf Row 2 for the Downloaded tab.
 * Matches the exact 29.dp height and hairline capsule geometry of the existing "随缘" pill.
 */
@Composable
fun BookshelfImportPill(
    importing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = modifier
            .height(29.dp)
            .clip(CircleShape)
            .background(colors.cardSolid)
            .border(1.dp, colors.accent.copy(alpha = if (importing) 0.45f else 0.75f), CircleShape)
            .clickable(enabled = !importing, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ManbanGlyph(ManbanIconKey.DOWNLOAD, colors.accent, size = 12.dp)
        Text(
            text = if (importing) "导入中" else "导入",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = colors.accent,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Local imported comic card matching the exact 3:4 grid geometry, radius, and hairline border
 * of online `ComicPosterCard`, with a neutral frosted "本地" badge that never clashes with
 * Kyoto Glaze source colors.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalComicPosterCard(
    title: String,
    coverPath: String?,
    lastReadPage: Int,
    pageCount: Int,
    finished: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val coverShape = RoundedCornerShape(ManbanRadius.Md)
    val badgeBg = if (colors.isDark) Color(0xC8111827) else Color(0xD6FFFFFF)
    val badgeFg = if (colors.isDark) Color(0xFFE5E7EB) else Color(0xFF1F2937)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(coverShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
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
            if (!coverPath.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx)
                        .data(File(coverPath))
                        .crossfade(160)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ManbanGlyph(ManbanIconKey.BOOK, colors.textMuted, size = 24.dp)
                }
            }

            // Neutral frosted "本地" badge (top-left)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .border(0.6.dp, colors.cardBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "本地",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeFg,
                    maxLines = 1,
                )
            }

            // Progress chip (bottom-left)
            val progressText = when {
                finished -> "已读完 · ${pageCount}P"
                lastReadPage > 0 -> "${lastReadPage + 1}/${pageCount}P"
                else -> "未读 · ${pageCount}P"
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xA60F172A))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = progressText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        Text(
            text = title,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
fun LocalDownloadedEmptyPrompt(
    importing: Boolean,
    onImportClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 20.dp),
    ) {
        RowIconBadge(icon = ManbanIconKey.DOWNLOAD, style = Icons.FROST, boxSize = 40.dp)
        Text(
            text = "暂无已下载或本地漫画",
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "支持离线缓存在线作品，或导入本地 CBZ / ZIP / 图片文件夹到私密书库",
            color = colors.textMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        Spacer(modifier = Modifier.height(2.dp))
        ManbanSecondaryButton(
            text = if (importing) "正在导入…" else "导入本地漫画",
            onClick = onImportClick,
            style = ManbanSecondaryStyle.BORDERED,
            enabled = !importing,
            height = 40.dp,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalComicImportSheet(
    onDismiss: () -> Unit,
    onPickArchive: () -> Unit,
    onPickFolder: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val groupShape = RoundedCornerShape(ManbanRadius.Lg)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSolid,
        scrimColor = Color.Black.copy(alpha = 0.42f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ManbanSpace.PageHorizontal)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "导入本地漫画",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                )
                Text(
                    text = "关闭",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(colors.inputBg)
                    .border(0.85.dp, colors.cardBorder, groupShape),
            ) {
                ImportOptionRow(
                    icon = ManbanIconKey.BOOK,
                    title = "导入 CBZ / ZIP 压缩包",
                    subtitle = "自动解压至加密私有书库 · 防相册扫描",
                    onClick = {
                        onDismiss()
                        onPickArchive()
                    },
                )
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                ImportOptionRow(
                    icon = ManbanIconKey.PATH,
                    title = "导入图片文件夹",
                    subtitle = "自然数字排页 · 保留原始画质",
                    onClick = {
                        onDismiss()
                        onPickFolder()
                    },
                )
            }
        }
    }
}

@Composable
private fun ImportOptionRow(
    icon: ManbanIconKey,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RowIconBadge(icon = icon, style = Icons.FROST, boxSize = 34.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textMuted)
        }
        ManbanGlyph(ManbanIconKey.CHEVRON_RIGHT, colors.textMuted, size = 15.dp)
    }
}

@Composable
fun LocalComicDeleteDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Xl)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.cardSolid)
                .border(0.85.dp, colors.cardBorder, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "移除本地漫画？",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
            )
            Text(
                text = "将从漫瓣私有书库删除《$title》及本地阅读进度，不会影响手机相册或原压缩包。",
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = colors.textSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ManbanSecondaryButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = ManbanSecondaryStyle.BORDERED,
                    modifier = Modifier.weight(1f),
                    height = 42.dp,
                )
                ManbanDangerButton(
                    text = "确认删除",
                    onClick = onConfirm,
                    level = ManbanDangerLevel.CONFIRM,
                    modifier = Modifier.weight(1.2f),
                    height = 42.dp,
                )
            }
        }
    }
}

/**
 * Self-contained SAF launcher + import sheet + delete confirmation host for BookshelfScreen,
 * keeping BookshelfScreen concise and under its architecture line ceiling.
 */
@Composable
fun BookshelfLocalOverlayHost(
    importSheetOpen: Boolean,
    onDismissImport: () -> Unit,
    deleteTarget: Pair<String, String>?,
    onDismissDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val archivePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            LocalComicBridge.importArchive(ctx, uri)
                .onSuccess { entry ->
                    GlobalFeedbackBus.toast("已导入《${entry.title}》（${entry.pageCount}P）", FeedbackTone.SUCCESS)
                }
                .onFailure { err ->
                    GlobalFeedbackBus.toast(err.message ?: "导入失败", FeedbackTone.DANGER)
                }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            LocalComicBridge.importFolder(ctx, uri)
                .onSuccess { entry ->
                    GlobalFeedbackBus.toast("已导入《${entry.title}》（${entry.pageCount}P）", FeedbackTone.SUCCESS)
                }
                .onFailure { err ->
                    GlobalFeedbackBus.toast(err.message ?: "导入失败", FeedbackTone.DANGER)
                }
        }
    }
    if (importSheetOpen) {
        LocalComicImportSheet(
            onDismiss = onDismissImport,
            onPickArchive = {
                archivePicker.launch(arrayOf("application/zip", "application/x-cbz", "application/vnd.comicbook+zip", "application/octet-stream"))
            },
            onPickFolder = { folderPicker.launch(null) },
        )
    }
    deleteTarget?.let { (id, title) ->
        LocalComicDeleteDialog(
            title = title,
            onDismiss = onDismissDelete,
            onConfirm = {
                LocalComicBridge.delete(id)
                onDismissDelete()
                GlobalFeedbackBus.toast("已移除《$title》", FeedbackTone.SUCCESS)
            },
        )
    }
}
