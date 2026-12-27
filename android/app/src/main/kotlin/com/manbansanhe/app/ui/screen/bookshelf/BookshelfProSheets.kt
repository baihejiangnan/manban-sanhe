package com.manbansanhe.app.ui.screen.bookshelf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.BookshelfCollectionsSnapshot
import com.manbansanhe.app.data.prefs.ShelfCollection
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace

/**
 * 书架自定义书单横滑条 + 追更检查/有更新筛选胶囊（仅在收藏标签展示）。
 */
@Composable
fun BookshelfCollectionAndUpdateBar(
    snapshot: BookshelfCollectionsSnapshot,
    activeCollectionId: String?,
    onlyUpdated: Boolean,
    updatedTotalCount: Int,
    checkingUpdates: Boolean,
    checkProgressLabel: String?,
    horizontalPadding: Dp,
    onSelectCollection: (String?) -> Unit,
    onOpenCollectionManager: () -> Unit,
    onToggleOnlyUpdated: () -> Unit,
    onCheckUpdates: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(bottom = ManbanSpace.Xs)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 追更检查胶囊
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (checkingUpdates) colors.accent.copy(alpha = 0.16f) else colors.inputBg,
                )
                .border(
                    0.75.dp,
                    if (checkingUpdates) colors.accent.copy(alpha = 0.45f) else colors.divider,
                    CircleShape,
                )
                .clickable(enabled = !checkingUpdates, onClick = onCheckUpdates)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (checkingUpdates) (checkProgressLabel ?: "查更新中…") else "查更新",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (checkingUpdates) colors.accent else colors.textPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }

        // 有更新筛选胶囊（有新话或已激活筛选时显示）
        if (updatedTotalCount > 0 || onlyUpdated) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (onlyUpdated) BrandColors.Danger else BrandColors.Danger.copy(alpha = 0.12f))
                    .clickable(onClick = onToggleOnlyUpdated)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (updatedTotalCount > 0) "有更新 $updatedTotalCount" else "仅看更新",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (onlyUpdated) Color.White else BrandColors.Danger,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // 「全部书单」芯片
        CollectionFilterChip(
            label = "全部书单",
            active = activeCollectionId == null,
            onClick = { onSelectCollection(null) },
        )

        // 用户自定义书单列表
        snapshot.collections.forEach { col ->
            val cnt = snapshot.membership.values.count { col.id in it }
            CollectionFilterChip(
                label = if (cnt > 0) "${col.name} $cnt" else col.name,
                active = activeCollectionId == col.id,
                onClick = {
                    onSelectCollection(if (activeCollectionId == col.id) null else col.id)
                },
            )
        }

        // 管理书单入口
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.cardSolid)
                .border(0.75.dp, colors.divider, CircleShape)
                .clickable(onClick = onOpenCollectionManager)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = "+ 书单",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CollectionFilterChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) colors.accent else colors.inputBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (active) colors.onAccent else colors.textSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 自定义书单管理弹窗（新建 / 重命名 / 删除）。
 */
@Composable
fun CollectionManagerDialog(
    snapshot: BookshelfCollectionsSnapshot,
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    var newName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editingName by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val cardShape = RoundedCornerShape(ManbanRadius.Xl)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 370.dp)
                .shadow(20.dp, cardShape)
                .clip(cardShape)
                .background(colors.glassStrong)
                .border(1.dp, colors.glassBorder, cardShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("管理自定义书单", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text(
                    text = "完成",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent,
                    modifier = Modifier.clickable(onClick = onDismiss),
                )
            }

            // 新建书单输入框
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .border(0.75.dp, colors.divider, CircleShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (newName.isEmpty()) {
                        Text("输入新书单名称（如：神作）", fontSize = 12.sp, color = colors.textMuted)
                    }
                    BasicTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 16) newName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 13.sp,
                            color = colors.textPrimary,
                            fontFamily = HarmonyOsSansFontFamily,
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(if (newName.isNotBlank()) colors.accent else colors.inputBg)
                        .clickable(enabled = newName.isNotBlank()) {
                            val created = BookshelfCollectionStore.createCollection(newName)
                            if (created != null) {
                                newName = ""
                                GlobalFeedbackBus.toast("已创建书单「${created.name}」", FeedbackTone.SUCCESS)
                            }
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "新建",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (newName.isNotBlank()) colors.onAccent else colors.textMuted,
                    )
                }
            }

            // 已有书单列表
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                snapshot.collections.forEach { col ->
                    val cnt = snapshot.membership.values.count { col.id in it }
                    val isEditing = editingId == col.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.cardSolid)
                            .border(0.75.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isEditing) {
                            BasicTextField(
                                value = editingName,
                                onValueChange = { if (it.length <= 16) editingName = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontFamily = HarmonyOsSansFontFamily,
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "保存",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.accent,
                                modifier = Modifier
                                    .clickable {
                                        if (BookshelfCollectionStore.renameCollection(col.id, editingName)) {
                                            editingId = null
                                            GlobalFeedbackBus.toast("已重命名书单", FeedbackTone.SUCCESS)
                                        }
                                    }
                                    .padding(start = 10.dp),
                            )
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = col.name,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text("$cnt 部作品", fontSize = 11.sp, color = colors.textMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "改名",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                    modifier = Modifier.clickable {
                                        editingId = col.id
                                        editingName = col.name
                                    },
                                )
                                Text(
                                    text = "删除",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.Danger,
                                    modifier = Modifier.clickable {
                                        BookshelfCollectionStore.deleteCollection(col.id)
                                        GlobalFeedbackBus.toast("已删除书单「${col.name}」", FeedbackTone.INFO)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 将单部或多部作品归入自定义书单的多选液态玻璃弹窗（支持书架批量管理与详情页长按收藏双入口）。
 */
@Composable
fun AssignToCollectionDialog(
    title: String,
    collections: List<ShelfCollection>,
    initialSelectedIds: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    val colors = LocalManbanColors.current
    var selectedIds by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }
    var quickCreateName by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val cardShape = RoundedCornerShape(ManbanRadius.Xl)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .shadow(20.dp, cardShape)
                .clip(cardShape)
                .background(colors.glassStrong)
                .border(1.dp, colors.glassBorder, cardShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                collections.forEach { col ->
                    val checked = col.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) colors.accent.copy(alpha = 0.14f) else colors.cardSolid)
                            .border(
                                1.dp,
                                if (checked) colors.accent.copy(alpha = 0.48f) else colors.cardBorder,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                selectedIds = if (checked) selectedIds - col.id else selectedIds + col.id
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = col.name,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (checked) colors.accent else colors.inputBg)
                                .border(1.dp, if (checked) colors.accent else colors.divider, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) ManbanGlyph(ManbanIconKey.CHECK, colors.onAccent, size = 12.dp)
                        }
                    }
                }
            }

            // 快捷新建书单
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (quickCreateName.isEmpty()) {
                        Text("快速新建书单…", fontSize = 12.sp, color = colors.textMuted)
                    }
                    BasicTextField(
                        value = quickCreateName,
                        onValueChange = { if (it.length <= 16) quickCreateName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 12.5.sp,
                            color = colors.textPrimary,
                            fontFamily = HarmonyOsSansFontFamily,
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (quickCreateName.isNotBlank()) colors.accent else colors.inputBg)
                        .clickable(enabled = quickCreateName.isNotBlank()) {
                            val created = BookshelfCollectionStore.createCollection(quickCreateName)
                            if (created != null) {
                                selectedIds = selectedIds + created.id
                                quickCreateName = ""
                            }
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "添加",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (quickCreateName.isNotBlank()) colors.onAccent else colors.textMuted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("取消", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable { onConfirm(selectedIds) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("确认保存", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.onAccent)
                }
            }
        }
    }
}
