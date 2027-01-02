package com.manbansanhe.app.ui.screen.mine

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.manbansanhe.app.BuildConfig
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.R
import kotlinx.coroutines.launch
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.RowIconBadge
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.accentColor
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import java.util.Locale

/* ============================================================================
   4. COMMENTS & ABOUT SUB-SCREENS
   ============================================================================ */

@Composable
fun CommentsScreen(
    state: MineState,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    var cardMetaByEdition by remember { mutableStateOf<Map<Long, Pair<Source, String>>>(emptyMap()) }
    val timeFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA) }

    LaunchedEffect(state.comments, graph) {
        val g = graph ?: return@LaunchedEffect
        val missing = state.comments.map { it.editionId }.distinct().filter { it !in cardMetaByEdition }
        if (missing.isEmpty()) return@LaunchedEffect
        val resolved = buildMap<Long, Pair<Source, String>> {
            putAll(cardMetaByEdition)
            for (eid in missing) {
                runCatching { g.library.card(eid) }.getOrNull()?.let { c ->
                    put(eid, c.edition.key.source to c.work.title)
                }
            }
        }
        cardMetaByEdition = resolved
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        SubPageTopBar(title = "我的评论", onBack = onBack)
        if (state.comments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("暂无评论记录", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("在作品详情页发表的评论会自动同步记录在这里", color = colors.textMuted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.comments, key = { it.id }) { comment ->
                    val meta = cardMetaByEdition[comment.editionId]
                    val src = meta?.first
                    val title = meta?.second ?: "作品 #${comment.editionId}"
                    val timeText = remember(comment.createdAt) {
                        runCatching { timeFmt.format(java.util.Date(comment.createdAt)) }.getOrDefault("")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenDetail(comment.editionId) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (src != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(src.brandColor())
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(src.shortNameZh(), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    }
                                }
                                Text(
                                    text = title,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (timeText.isNotEmpty()) {
                                Text(timeText, fontSize = 10.5.sp, color = colors.textMuted)
                            }
                        }
                        Text(comment.body, fontSize = 13.5.sp, lineHeight = 20.sp, color = colors.textSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "删除记录",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        scope.launch { runCatching { graph?.shelf?.deleteComment(comment.id) } }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            Text("查看作品 ›", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        SubPageTopBar(title = "关于与致谢", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_petal_art),
                contentDescription = "漫瓣 Petalo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(16.dp)),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("漫瓣 · Petalo", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text("v${BuildConfig.VERSION_NAME} · Kotlin + Jetpack Compose", fontSize = 12.sp, color = colors.textMuted)
            }
            MineCardContainer {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("核心特性", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 三源（JM天堂 / 哔咔漫画 / E站）独立通道、独立代理与线路隔离\n" +
                            "• 跨源换源进度映射、离线下载与 CBZ 打包导出\n" +
                            "• 应用锁、防截屏遮罩与静心木鱼伪装",
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = colors.textSecondary,
                    )
                }
            }
            MineCardContainer {
                Column(modifier = Modifier.padding(ManbanSpace.Md), verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text("设计参考与开源致谢", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 交互与三源架构参考：jmcomic-next、PicaComic-Mod、PicaX、Venera、EhViewer、Mihon\n" +
                            "• 字体：HarmonyOS Sans",
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

/* ============================================================================
   5. SHARED PROTOTYPE SETTINGS CARDS & ROWS
   ============================================================================ */

@Composable
private fun SubPageTopBar(title: String, onBack: () -> Unit) {
    val colors = LocalManbanColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.headerStuckBg)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = 20.dp)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.75.dp).background(colors.headerHairline))
    }
}

@Composable
internal fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalManbanColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 4.dp),
        )
        MineCardContainer(content = content)
    }
}

@Composable
internal fun MineCardContainer(content: @Composable () -> Unit) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Lg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 4.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.28f else 0.05f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.28f else 0.05f),
            )
            .clip(shape)
            .background(colors.cardSolid)
            .border(1.dp, colors.cardBorder, shape),
    ) {
        content()
    }
}

@Composable
internal fun RowHairline() {
    val colors = LocalManbanColors.current
    HorizontalDivider(color = colors.divider, thickness = 0.75.dp, modifier = Modifier.padding(start = ManbanSpace.SettingsDividerStart))
}

@Composable
internal fun ProtoRowItem(
    icon: ManbanIconKey,
    iconStyle: Icons,
    title: String,
    subtitle: String,
    tail: String,
    brandDots: List<Color>? = null,
    highlightDot: Boolean = false,
    tailHighlight: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
    ) {
        RowIconBadge(icon = icon, style = iconStyle, boxSize = ManbanSize.Md)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xxs),
        ) {
            if (highlightDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444)),
                )
            }
            if (!brandDots.isNullOrEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(end = ManbanSpace.Xxs),
                ) {
                    brandDots.forEach { dot ->
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
                    }
                }
            }
            if (tail.isNotEmpty()) {
                Text(
                    text = tail,
                    fontSize = 12.5.sp,
                    fontWeight = if (tailHighlight) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (tailHighlight) colors.accent else colors.textSecondary,
                )
            }
            ManbanGlyph(ManbanIconKey.CHEVRON_RIGHT, colors.textMuted, size = ManbanSize.Xs)
        }
    }
}

@Composable
internal fun ProtoSwitchRow(
    icon: ManbanIconKey,
    iconStyle: Icons,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
    ) {
        RowIconBadge(icon = icon, style = iconStyle, boxSize = ManbanSize.Md)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ProtoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun SelectChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Sm)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    accent.copy(alpha = if (colors.isDark) 0.16f else 0.09f)
                } else {
                    colors.inputBg
                },
            )
            .border(
                width = if (selected) 1.25.dp else 0.75.dp,
                color = if (selected) accent else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) accent else colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


@Composable
internal fun SoftAuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.inputBg)
            .border(
                width = if (focused) 1.35.dp else 0.75.dp,
                color = if (focused) accentColor.copy(alpha = 0.75f) else colors.cardBorder,
                shape = shape,
            )
            .padding(horizontal = 14.dp, vertical = if (singleLine) 13.dp else 11.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.5.sp,
                    color = colors.textMuted,
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    fontFamily = HarmonyOsSansFontFamily,
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        trailing?.invoke()
    }
}
