package com.manbansanhe.app.ui.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Tab
import com.manbansanhe.app.ui.designsystem.icons.BottomNavBookshelfIcon
import com.manbansanhe.app.ui.designsystem.icons.BottomNavExploreIcon
import com.manbansanhe.app.ui.designsystem.icons.BottomNavMineIcon
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.SourceDockIcon
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh

/* ============================================================================
   1. UNIFIED TOP SEARCH PILL BAR (Explore / Bookshelf / Mine — 1:1 Prototype)
   ============================================================================ */

@Composable
fun TopSearchPillBar(
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .shadow(
                elevation = if (colors.isDark) 4.dp else 3.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.3f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.3f else 0.08f),
            )
            .clip(shape)
            .background(colors.cardSolid)
            .border(1.dp, colors.cardBorder, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ManbanGlyph(ManbanIconKey.SEARCH, colors.textSecondary, size = 18.dp)
            Text(
                text = "搜索漫画、作者、标签或番号",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingAction != null) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(colors.divider),
            )
            trailingAction()
        }
    }
}

/* ============================================================================
   2. SOURCE DOCK BAR (4-column flat tabs + handcrafted icons + 26dp glider)
   ============================================================================ */

@Composable
fun SourceDockBar(
    selected: Source?,
    isEx: Boolean,
    onSelect: (Source?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val options: List<Source?> = listOf(null, Source.JM, Source.PICA, Source.EH)
    val activeIdx = options.indexOf(selected).coerceAtLeast(0)

    val gliderBrush = when (selected) {
        null -> Brush.horizontalGradient(listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh))
        Source.JM -> Brush.horizontalGradient(listOf(BrandColors.Jm, BrandColors.Jm))
        Source.PICA -> Brush.horizontalGradient(listOf(BrandColors.Pica, BrandColors.Pica))
        Source.EH -> Brush.horizontalGradient(listOf(Source.EH.brandColor(isEx), Source.EH.brandColor(isEx)))
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tabW = maxWidth / 4f
        val gliderOffset by animateDpAsState(
            targetValue = tabW * activeIdx + (tabW - 26.dp) / 2f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "sourceGlider",
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { src ->
                    val active = selected == src
                    val label = src?.fullNameZh(isEx) ?: "全部"
                    val kind = when (src) {
                        null -> "all"
                        Source.JM -> "jm"
                        Source.PICA -> "pica"
                        Source.EH -> "eh"
                    }
                    val textColor = when {
                        !active -> colors.textSecondary
                        src == null -> colors.textPrimary
                        else -> src.brandColor(isEx)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(src) },
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SourceDockIcon(kind = kind, active = active, tint = colors.textSecondary, isEx = isEx, size = 18.dp)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = label,
                            fontSize = 13.5.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                Box(
                    modifier = Modifier
                        .offset(x = gliderOffset)
                        .width(26.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(gliderBrush),
                )
            }
        }
    }
}

/* ============================================================================
   3. PERMANENT FLOATING GLASS BOTTOM NAV DOCK (1:1 Prototype — NO pill boxes!)
   ============================================================================ */

@Composable
fun BottomNavDock(
    activeTab: Tab,
    exploreScrolled: Boolean,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(26.dp)
    val activeIdx = when (activeTab) {
        Tab.EXPLORE -> 0
        Tab.BOOKSHELF -> 1
        Tab.MINE -> 2
    }
    val glowColor = when (activeTab) {
        Tab.EXPLORE -> BrandColors.Jm
        Tab.BOOKSHELF -> BrandColors.Eh
        Tab.MINE -> BrandColors.Pica
    }
    val underlineBrush = when (activeTab) {
        Tab.EXPLORE -> Brush.horizontalGradient(listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh))
        Tab.BOOKSHELF -> Brush.horizontalGradient(listOf(BrandColors.Eh, BrandColors.Eh))
        Tab.MINE -> Brush.horizontalGradient(listOf(BrandColors.Pica, BrandColors.Jm))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(
                    elevation = if (colors.isDark) 16.dp else 12.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.14f),
                )
                .clip(shape)
                .background(colors.dockBg)
                .border(1.dp, colors.dockBorder, shape),
        ) {
            val glowSlot by animateFloatAsState(
                targetValue = activeIdx.toFloat(),
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                label = "navGlowSlot",
            )
            // Seamless full-width ambient radial petal glow behind active tab (never clipped mid-pill)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = ((glowSlot + 0.5f) / 3f) * size.width
                val centerY = size.height * 0.44f
                val r = size.height * 0.92f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = if (colors.isDark) 0.24f else 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(centerX, centerY),
                        radius = r,
                    ),
                    radius = r,
                    center = Offset(centerX, centerY),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomDockTab(
                    label = if (activeTab == Tab.EXPLORE && exploreScrolled) "回顶部" else "探索",
                    active = activeTab == Tab.EXPLORE,
                    activeColor = BrandColors.Jm,
                    underline = underlineBrush,
                    onClick = { onSelect(Tab.EXPLORE) },
                    modifier = Modifier.weight(1f),
                ) { active ->
                    BottomNavExploreIcon(
                        active = active,
                        showBackToTop = exploreScrolled,
                        tint = colors.textMuted,
                        size = 25.dp,
                    )
                }
                BottomDockTab(
                    label = "书架",
                    active = activeTab == Tab.BOOKSHELF,
                    activeColor = BrandColors.Eh,
                    underline = underlineBrush,
                    onClick = { onSelect(Tab.BOOKSHELF) },
                    modifier = Modifier.weight(1f),
                ) { active ->
                    BottomNavBookshelfIcon(
                        active = active,
                        tint = colors.textMuted,
                        size = 25.dp,
                    )
                }
                BottomDockTab(
                    label = "我的",
                    active = activeTab == Tab.MINE,
                    activeColor = BrandColors.Pica,
                    underline = underlineBrush,
                    onClick = { onSelect(Tab.MINE) },
                    modifier = Modifier.weight(1f),
                ) { active ->
                    BottomNavMineIcon(
                        active = active,
                        tint = colors.textMuted,
                        size = 25.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDockTab(
    label: String,
    active: Boolean,
    activeColor: Color,
    underline: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Boolean) -> Unit,
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(active)
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (active) activeColor else colors.textMuted,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(if (active) 22.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(underline),
        )
    }
}

/* ============================================================================
   4. COMIC POSTER CARD (1:1 Prototype: Real Cover + Source Chip + 2-Line Title + "186P · Author")
   ============================================================================ */

@Composable
fun ComicPosterCard(
    card: Card,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showSourceBadge: Boolean = true,
    coverVeil: Boolean = false,
    shelfMode: Boolean = false,
    managing: Boolean = false,
    selected: Boolean = false,
) {
    val colors = LocalManbanColors.current
    val coverShape = RoundedCornerShape(13.dp)
    val source = card.edition.key.source

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.71f)
                .clip(coverShape)
                .background(colors.inputBg)
                .border(
                    width = if (selected) 2.5.dp else 0.5.dp,
                    color = if (selected) colors.accent else colors.divider,
                    shape = coverShape,
                ),
        ) {
            if (coverVeil) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (colors.isDark) Color(0xFF1E2638) else Color(0xFFE2E8F0)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("已遮罩", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                }
            } else {
                AsyncImage(
                    model = card.edition.cover,
                    imageLoader = imageLoader,
                    contentDescription = card.work.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (showSourceBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(source.brandColor())
                        .padding(horizontal = 5.5.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = source.shortNameZh(),
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp,
                    )
                }
            }

            // Bottom-right badge: Reading mode tag in Bookshelf (右翻 / 条漫) or Offline tag
            val modeBadge = if (shelfMode && card.progress != null) {
                when (card.progress.mode) {
                    ReadingMode.MANGA_RTL -> "右翻"
                    ReadingMode.MANGA_LTR -> "左翻"
                    ReadingMode.WEBTOON -> "条漫"
                }
            } else if (card.offline) {
                "离线"
            } else {
                null
            }
            if (modeBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xC80F172A))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                ) {
                    Text(modeBadge, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (managing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.accent else Color(0x880F172A))
                        .border(1.8.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) ManbanGlyph(ManbanIconKey.CHECK, Color.White, size = 13.dp)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = card.work.title,
            fontSize = 12.5.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val sub = if (shelfMode) {
            val totalStr = card.totalPages?.toString() ?: "?"
            when {
                card.progress != null && card.progress.finished -> "已读完 · ${totalStr} 页"
                card.progress != null -> "读至 ${card.progress.anchor.pageIndex + 1}/${totalStr} 页"
                card.chapterCount > 1 -> "${totalStr} 页 · ${card.chapterCount} 话"
                else -> "${totalStr} 页 · 单本"
            }
        } else {
            buildString {
                card.totalPages?.let { append("${it}P") }
                val author = card.work.author?.takeIf { it.isNotBlank() }
                if (author != null) {
                    if (isNotEmpty()) append(" · ")
                    append(author)
                }
                if (isEmpty()) append(source.fullNameZh())
            }
        }
        Text(
            text = sub,
            fontSize = 10.5.sp,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/* ============================================================================
   5. GRID-ALIGNED 3-PIECE PAGER BAR (1:1 Prototype: [ < 上一页 ] [ 1 / 3 ▾ ] [ 下一页 > ])
   ============================================================================ */

@Composable
fun GridAlignedPagerBar(
    pager: Pager,
    onAction: (PageAction) -> Unit,
    modifier: Modifier = Modifier,
    sourceAccent: Source? = null,
) {
    val colors = LocalManbanColors.current
    var jumpOpen by remember { mutableStateOf(false) }

    LaunchedEffect(pager) {
        if (pager !is Pager.Indexed || pager.total <= 1) jumpOpen = false
    }

    val accentBrush = when (sourceAccent) {
        null -> Brush.horizontalGradient(listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh))
        else -> Brush.horizontalGradient(listOf(sourceAccent.brandColor(), sourceAccent.brandColor()))
    }
    val canPrev = when (pager) {
        is Pager.Indexed -> pager.page > 1
        is Pager.Cursor -> pager.canPrev
    }
    val canNext = when (pager) {
        is Pager.Indexed -> pager.page < pager.total
        is Pager.Cursor -> pager.canNext
    }
    val progressRatio by animateFloatAsState(
        targetValue = when (pager) {
            is Pager.Indexed -> if (pager.total > 0) (pager.page.toFloat() / pager.total.toFloat()).coerceIn(0.08f, 1f) else 0f
            is Pager.Cursor -> if (pager.canPrev && !pager.canNext) 1f else if (pager.canPrev) 0.55f else 0.2f
        },
        label = "pagerRatio",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PagerStepCard(
            label = "上一页",
            isPrev = true,
            enabled = canPrev,
            onClick = { onAction(PageAction.Prev) },
            modifier = Modifier.weight(1f),
        )

        // Center Folio Button (Indexed -> opens NumericPageJumpDialog; Cursor -> non-clickable label)
        val folioShape = RoundedCornerShape(14.dp)
        val canJump = pager is Pager.Indexed && pager.total > 1
        Column(
            modifier = Modifier
                .height(44.dp)
                .widthIn(min = 78.dp, max = 132.dp)
                .clip(folioShape)
                .background(if (colors.isDark) Color(0x0DFFFFFF) else Color(0x090F172A))
                .clickable(enabled = canJump) { jumpOpen = true }
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (pager) {
                is Pager.Indexed -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${pager.page}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "/ ${pager.total}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textMuted,
                        )
                        if (pager.total > 1) {
                            ManbanGlyph(ManbanIconKey.CHEVRON_DOWN, colors.textMuted, size = 12.dp)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(colors.divider),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressRatio)
                                .clip(CircleShape)
                                .background(accentBrush),
                        )
                    }
                }
                is Pager.Cursor -> {
                    Text(
                        text = "游标分页",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(accentBrush),
                    )
                }
            }
        }

        PagerStepCard(
            label = "下一页",
            isPrev = false,
            enabled = canNext,
            onClick = { onAction(PageAction.Next) },
            modifier = Modifier.weight(1f),
        )
    }

    if (jumpOpen && pager is Pager.Indexed && pager.total > 1) {
        NumericPageJumpDialog(
            currentPage = pager.page,
            totalPages = pager.total,
            sourceAccent = sourceAccent,
            onDismiss = { jumpOpen = false },
            onJump = { target ->
                jumpOpen = false
                onAction(PageAction.Jump(target))
            },
        )
    }
}

@Composable
private fun PagerStepCard(
    label: String,
    isPrev: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(16.dp)
    val bg = if (enabled) colors.cardSolid else colors.inputBg
    val fg = if (enabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.56f)

    Row(
        modifier = modifier
            .fillMaxHeight()
            .then(
                if (enabled) Modifier.shadow(
                    elevation = if (colors.isDark) 4.dp else 2.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.1f),
                ) else Modifier,
            )
            .clip(shape)
            .background(bg)
            .then(if (enabled) Modifier.border(1.dp, colors.cardBorder, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPrev) {
            ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, fg, size = 14.dp)
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
        )
        if (!isPrev) {
            Spacer(modifier = Modifier.width(4.dp))
            ManbanGlyph(ManbanIconKey.CHEVRON_RIGHT, fg, size = 14.dp)
        }
    }
}

/* ============================================================================
   6. UNIFIED NUMERIC DIRECT-JUMP MODAL (1:1 Prototype — 17_page_jump_loaded.png)
   ============================================================================ */

internal fun parseJumpInput(raw: String): Int? {
    val normalized = buildString(raw.length) {
        for (ch in raw) {
            when {
                ch in '０'..'９' -> append(('0'.code + (ch.code - '０'.code)).toChar())
                ch.isWhitespace() || ch == ',' || ch == '，' -> Unit
                else -> append(ch)
            }
        }
    }
    if (normalized.isEmpty() || !normalized.all { it in '0'..'9' }) return null
    val stripped = normalized.trimStart('0').ifEmpty { "0" }
    if (stripped.length > 10) return Int.MAX_VALUE
    val asLong = stripped.toLongOrNull() ?: return Int.MAX_VALUE
    return asLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

@Composable
fun NumericPageJumpDialog(
    currentPage: Int,
    totalPages: Int,
    sourceAccent: Source?,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
) {
    val colors = LocalManbanColors.current
    val accentBrush = when (sourceAccent) {
        null -> Brush.horizontalGradient(listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh))
        else -> Brush.horizontalGradient(listOf(sourceAccent.brandColor(), sourceAccent.brandColor()))
    }
    var text by remember(currentPage, totalPages) { mutableStateOf(currentPage.toString()) }
    val focusRequester = remember { FocusRequester() }

    val parsed = parseJumpInput(text)
    val clamped = parsed?.coerceIn(1, totalPages)
    val meterRatio by animateFloatAsState(
        targetValue = ((clamped ?: currentPage).toFloat() / totalPages.coerceAtLeast(1).toFloat()).coerceIn(0.05f, 1f),
        label = "jumpMeter",
    )

    val hintText = when {
        text.isBlank() -> "请输入 1 – $totalPages 之间的页码"
        parsed == null -> "请输入有效数字页码"
        parsed > totalPages -> "超出上限，将自动定位到末页（第 $totalPages 页）"
        parsed < 1 -> "低于下限，将自动定位到首页（第 1 页）"
        clamped == currentPage -> "当前正在第 $currentPage 页"
        else -> "将直达第 $clamped / $totalPages 页"
    }

    val quickSteps: List<Pair<String, Int>> = remember(currentPage, totalPages) {
        if (totalPages <= 4) {
            listOf("首页" to 1, "末页" to totalPages)
        } else {
            val delta = when {
                totalPages >= 100 -> 10
                totalPages >= 30 -> 5
                else -> 2
            }
            val backTarget = (currentPage - delta).coerceAtLeast(1)
            val fwdTarget = (currentPage + delta).coerceAtMost(totalPages)
            listOf(
                "首页" to 1,
                (if (backTarget == currentPage) "-$delta" else "第 $backTarget 页") to backTarget,
                (if (fwdTarget == currentPage) "+$delta" else "第 $fwdTarget 页") to fwdTarget,
                "末页" to totalPages,
            )
        }
    }

    fun submit() {
        val target = clamped ?: return
        onJump(target)
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 336.dp)
                .shadow(20.dp, cardShape)
                .clip(cardShape)
                .background(colors.cardSolid)
                .border(1.dp, colors.cardBorder, cardShape)
                .padding(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("跳转页码", fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text("1 – $totalPages", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 14.dp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Input field + dark ink 前往 button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSolid)
                        .border(1.5.dp, colors.divider, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("第", fontSize = 13.sp, color = colors.textMuted, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicTextField(
                        value = text,
                        onValueChange = { if (it.length <= 16) text = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submit() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                    )
                    Text("/ $totalPages", fontSize = 13.sp, color = colors.textMuted, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (clamped != null) colors.pillActiveBg else colors.inputBg)
                        .clickable(enabled = clamped != null) { submit() }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "前往",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (clamped != null) colors.pillActiveText else colors.textMuted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Full-width gradient position meter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.inputBg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(meterRatio)
                        .clip(CircleShape)
                        .background(accentBrush),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = hintText, fontSize = 11.5.sp, color = colors.textMuted)
            Spacer(modifier = Modifier.height(12.dp))

            // Segmented quick step bar (首页 | 末页 or 4-slot)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.inputBg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                quickSteps.forEachIndexed { idx, (label, target) ->
                    val enabled = target != currentPage
                    if (idx > 0) {
                        Box(modifier = Modifier.width(1.dp).height(16.dp).background(colors.divider))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = enabled) { onJump(target) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (enabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.5f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/* ============================================================================
   7. PROTOTYPE iOS-STYLE EMERALD TOGGLE SWITCH (14_mine_settings_390.png)
   ============================================================================ */

@Composable
fun ProtoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) BrandColors.SwitchGreen else (if (colors.isDark) Color(0x33FFFFFF) else Color(0x260F172A)),
        label = "swTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "swThumb",
    )
    Box(
        modifier = modifier
            .width(44.dp)
            .height(26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
