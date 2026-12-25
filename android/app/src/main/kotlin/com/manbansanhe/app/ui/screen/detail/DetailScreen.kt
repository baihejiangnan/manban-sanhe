package com.manbansanhe.app.ui.screen.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.DetailIntent
import com.manbansanhe.app.contract.DetailState
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.contract.VersionRow
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.delay

/**
 * 1:1 Prototype Comic Detail Screen (matching 18_detail_loaded.png):
 * - Atmospheric blurred cover hero fade + floating circular top buttons (< | 🔍 ☆);
 * - Compact hero (cover without duplicate source badge, title, white author pill, meta chips + copyable ID);
 * - Synopsis (expandable) + namespace-tinted dynamic per-source tags card;
 * - Horizontal source-switcher cards showing own progress vs cross-source mapping (ZERO cross-site hub row);
 * - 2-column Chapter Directory or 4-segment Gallery Page Ranges card with active mint progress bar;
 * - Floating frosted bottom action bar (Live Download/Paused/Export CBZ + dark ink Read CTA).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    state: DetailState,
    settings: Settings?,
    onIntent: (DetailIntent) -> Unit,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val realm = settings?.realm ?: Realm.STANDARD
    val isEx = realm == Realm.EX
    val card = state.card
    val edition = card?.edition
    val source = edition?.key?.source
    val currentRow = state.versions.firstOrNull { it.edition.id == edition?.id }
    val mappedCandidate = currentRow?.mapped?.candidate
    val hasOwnProgress = currentRow?.actual != null
    val isPreviewMapped = !hasOwnProgress && mappedCandidate != null

    var synopsisExpanded by remember(edition?.id) { mutableStateOf(false) }
    var tagsExpanded by remember(edition?.id) { mutableStateOf(false) }
    var manageMarks by remember(edition?.id) { mutableStateOf(false) }
    var copiedToast by remember { mutableStateOf<String?>(null) }
    var pendingExportEditionId by rememberSaveable { mutableLongStateOf(-1L) }

    LaunchedEffect(copiedToast) {
        if (copiedToast != null) {
            delay(1800)
            copiedToast = null
        }
    }

    val cbzLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.comicbook+zip"),
    ) { uri ->
        val eid = pendingExportEditionId
        pendingExportEditionId = -1L
        if (uri != null && eid > 0L) {
            onIntent(DetailIntent.Export(eid, uri))
        }
    }

    val totalPages = remember(card?.totalPages, state.chapters) {
        val chSum = state.chapters.mapNotNull { it.pageCount }.sum()
        when {
            chSum > 0 -> chSum
            (card?.totalPages ?: 0) > 0 -> card!!.totalPages!!
            else -> 0
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        // Atmospheric blurred cover backdrop at top (18_detail_loaded.png)
        if (edition != null && source != null) {
            val channel = remember(source, realm) { ChannelKey(source, if (source == Source.EH) realm else Realm.STANDARD) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
            ) {
                AsyncImage(
                    model = edition.cover,
                    imageLoader = imageLoaderFor(channel),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(26.dp)
                        .alpha(if (colors.isDark) 0.34f else 0.42f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to colors.screenBg.copy(alpha = if (colors.isDark) 0.25f else 0.12f),
                                0.58f to colors.screenBg.copy(alpha = 0.72f),
                                1.0f to colors.screenBg,
                            ),
                        ),
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Floating Translucent Top Action Bar (< | 🔍 ☆)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DetailCircleIconBtn(
                    icon = ManbanIconKey.CHEVRON_LEFT,
                    tint = Color.White,
                    bg = Color(0x5A1E293B),
                    onClick = onBack,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailCircleIconBtn(
                        icon = ManbanIconKey.SEARCH,
                        tint = Color.White,
                        bg = Color(0x5A1E293B),
                        onClick = onOpenSearch,
                    )
                    if (card != null) {
                        DetailCircleIconBtn(
                            icon = if (card.favorite) ManbanIconKey.STAR_FILLED else ManbanIconKey.STAR,
                            tint = if (card.favorite) Color(0xFFFBBF24) else Color.White,
                            bg = if (card.favorite) Color(0x99332612) else Color(0x5A1E293B),
                            onClick = { onIntent(DetailIntent.Favorite(!card.favorite)) },
                        )
                    }
                }
            }

            // Main Scrollable Body
            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.loading && card == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ManbanLoader(scene = LoadScene.DETAIL, size = 44.dp, label = "正在加载作品详情")
                        }
                    }
                    state.error != null && card == null -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(state.error.message, color = BrandColors.Danger, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(onClick = { onIntent(DetailIntent.Retry) }) {
                                Text("重新加载", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    card != null && edition != null && source != null -> {
                        val channel = ChannelKey(source, if (source == Source.EH) realm else Realm.STANDARD)
                        val sourceAccent = source.brandColor(isEx)

                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            // 1. Compact Hero (18_detail_loaded.png — ZERO duplicate source badge on cover!)
                            item(key = "hero") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(108.dp)
                                            .aspectRatio(0.71f)
                                            .shadow(
                                                elevation = 10.dp,
                                                shape = RoundedCornerShape(14.dp),
                                                ambientColor = Color.Black.copy(alpha = 0.25f),
                                                spotColor = Color.Black.copy(alpha = 0.25f),
                                            )
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.inputBg),
                                    ) {
                                        AsyncImage(
                                            model = edition.cover,
                                            imageLoader = imageLoaderFor(channel),
                                            contentDescription = card.work.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        // Subtle bottom-right status tag matching 18_detail_loaded.png
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xB80F172A))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = if (state.chapters.size <= 1) "已完结" else "${state.chapters.size} 话",
                                                color = Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = card.work.title,
                                            fontSize = 18.sp,
                                            lineHeight = 24.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        // White Author Pill (18_detail_loaded.png)
                                        val authorText = card.work.author?.takeIf { it.isNotBlank() } ?: "未知作者"
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.cardSolid)
                                                    .border(1.dp, colors.cardBorder, CircleShape)
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = "✎ $authorText",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                ManbanGlyph(ManbanIconKey.CHEVRON_RIGHT, colors.textMuted, size = 12.dp)
                                            }
                                        }

                                        // Meta pills: Page count + Copyable source#id chip
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (totalPages > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (colors.isDark) Color(0x1EFFFFFF) else Color(0x140F172A))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                ) {
                                                    Text(
                                                        text = "共 $totalPages 页",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.textSecondary,
                                                    )
                                                }
                                            }
                                            val codeText = "${source.name}#${edition.key.remoteId}"
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(sourceAccent.copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                                                    .border(1.dp, sourceAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                        cm?.setPrimaryClip(ClipData.newPlainText("comic_id", codeText))
                                                        copiedToast = "已复制番号 $codeText"
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = codeText,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = sourceAccent,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Synopsis + Namespace-Colored Dynamic Tags Card (18_detail_loaded.png)
                            item(key = "intro_tags") {
                                DetailSurfaceCard {
                                    val syn = edition.synopsis?.takeIf { it.isNotBlank() } ?: "暂无简介"
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(modifier = Modifier.clickable { synopsisExpanded = !synopsisExpanded }) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = syn,
                                                    fontSize = 13.sp,
                                                    lineHeight = 20.sp,
                                                    color = colors.textSecondary,
                                                    maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (syn.length > 48) {
                                                    Text(
                                                        text = if (synopsisExpanded) "收起 ▴" else "展开 ▾",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textPrimary,
                                                        modifier = Modifier.align(Alignment.End),
                                                    )
                                                }
                                            }
                                        }
                                        if (state.tags.isNotEmpty()) {
                                            DynamicTagsBlock(
                                                source = source,
                                                tags = state.tags,
                                                expanded = tagsExpanded,
                                                onToggleExpand = { tagsExpanded = !tagsExpanded },
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. Horizontal Source Switcher Card (18_detail_loaded.png — ZERO cross-site search hub row!)
                            if (state.versions.size > 1) {
                                item(key = "versions") {
                                    DetailSurfaceCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = "来源与换源",
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = colors.textPrimary,
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(colors.inputBg)
                                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                                    ) {
                                                        Text(
                                                            text = "${state.versions.size} 源",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.textSecondary,
                                                        )
                                                    }
                                                }
                                                Text("点选切换 · 进度映射", fontSize = 11.5.sp, color = colors.textMuted)
                                            }
                                            val orderedVersions = remember(state.versions, edition.id) {
                                                state.versions.sortedBy { if (it.edition.id == edition.id) 0 else 1 }
                                            }
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                items(orderedVersions, key = { it.edition.id }) { row ->
                                                    ProtoVersionSwitchCard(
                                                        row = row,
                                                        active = row.edition.id == edition.id,
                                                        isEx = isEx,
                                                        totalPagesHint = if (row.edition.id == edition.id) totalPages else 0,
                                                        chapterCountHint = if (row.edition.id == edition.id) state.chapters.size else 0,
                                                        onClick = { onIntent(DetailIntent.Select(row.edition.id)) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. 2-Column Chapter Directory or Gallery Page Segments Card (18_detail_loaded.png)
                            item(key = "chapters_card") {
                                DetailSurfaceCard {
                                    val isSingleGallery = state.chapters.size <= 1
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            ) {
                                                Text(
                                                    text = if (isSingleGallery) "画廊页段" else "章节目录",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = colors.textPrimary,
                                                )
                                                val readCount = if (isSingleGallery) {
                                                    val curP = (currentRow?.actual?.anchor?.pageIndex ?: -1) + 1
                                                    if (curP <= 0 || totalPages <= 0) 0 else ((curP * 4) / totalPages).coerceIn(0, 4)
                                                } else {
                                                    state.marks.values.count { it }
                                                }
                                                val totalBadge = if (isSingleGallery) 4 else state.chapters.size
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colors.inputBg)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                                ) {
                                                    Text(
                                                        text = "已读 $readCount/$totalBadge",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textSecondary,
                                                    )
                                                }
                                            }
                                            if (!isSingleGallery) {
                                                Text(
                                                    text = if (manageMarks) "完成标记" else "标记已读",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.accent,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { manageMarks = !manageMarks }
                                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                                )
                                            } else if (totalPages > 0) {
                                                Text("共 $totalPages 页", fontSize = 12.sp, color = colors.textMuted)
                                            }
                                        }

                                        if (isSingleGallery) {
                                            val curPage1 = (currentRow?.actual?.anchor?.pageIndex
                                                ?: mappedCandidate?.pageIndex
                                                ?: -1) + 1
                                            val pages = totalPages.coerceAtLeast(4)
                                            val q1 = (pages / 4).coerceAtLeast(1)
                                            val q2 = (pages / 2).coerceAtLeast(q1 + 1)
                                            val q3 = ((pages * 3) / 4).coerceAtLeast(q2 + 1)
                                            val segments = listOf(
                                                Triple("序幕 / 扉页", 1, q1),
                                                Triple("中前段", (q1 + 1).coerceAtMost(pages), q2),
                                                Triple("高潮段", (q2 + 1).coerceAtMost(pages), q3),
                                                Triple("终幕 / 后记", (q3 + 1).coerceAtMost(pages), pages),
                                            )
                                            val singleChId = state.chapters.firstOrNull()?.chapterId
                                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                                segments.chunked(2).forEach { pair ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                                    ) {
                                                        pair.forEach { (label, fromP, toP) ->
                                                            val inSeg = curPage1 in fromP..toP
                                                            val doneSeg = curPage1 > toP
                                                            val segRatio = if (inSeg && toP >= fromP) {
                                                                ((curPage1 - fromP + 1).toFloat() / (toP - fromP + 1).toFloat()).coerceIn(0.08f, 1f)
                                                            } else {
                                                                0f
                                                            }
                                                            SegmentOrChapterTile(
                                                                title = label,
                                                                subtitle = "P.$fromP ~ P.$toP",
                                                                isReading = inSeg && hasOwnProgress,
                                                                isMapped = inSeg && isPreviewMapped,
                                                                isRead = doneSeg && hasOwnProgress,
                                                                progressRatio = if (inSeg) segRatio else 0f,
                                                                accent = sourceAccent,
                                                                onClick = { onIntent(DetailIntent.Read(chapterId = singleChId, preview = isPreviewMapped)) },
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                                state.chapters.chunked(2).forEach { rowChapters ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                                    ) {
                                                        rowChapters.forEach { ch ->
                                                            val isMarkedRead = state.marks[ch.chapterId] == true
                                                            val isActualHere = currentRow?.actual?.anchor?.chapterId == ch.chapterId
                                                            val isMappedHere = !hasOwnProgress && mappedCandidate?.chapterId == ch.chapterId
                                                            val ratio = if (isActualHere && ch.pageCount != null && ch.pageCount > 0) {
                                                                ((currentRow?.actual?.anchor?.pageIndex ?: 0) + 1f) / ch.pageCount.toFloat()
                                                            } else {
                                                                0f
                                                            }
                                                            SegmentOrChapterTile(
                                                                title = ch.title,
                                                                subtitle = ch.pageCount?.let { "共 $it 页" } ?: "按页清单加载",
                                                                isReading = isActualHere,
                                                                isMapped = isMappedHere,
                                                                isRead = isMarkedRead && !isActualHere,
                                                                progressRatio = ratio.coerceIn(0f, 1f),
                                                                accent = sourceAccent,
                                                                onClick = {
                                                                    if (manageMarks) {
                                                                        onIntent(DetailIntent.Mark(ch.chapterId, !isMarkedRead))
                                                                    } else {
                                                                        onIntent(DetailIntent.Read(chapterId = ch.chapterId, preview = isMappedHere))
                                                                    }
                                                                },
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                        }
                                                        if (rowChapters.size == 1) {
                                                            Spacer(modifier = Modifier.weight(1f))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Frosted Bottom Bar (18_detail_loaded.png: Left White Pill + Right Dark Ink Read CTA)
            if (card != null && edition != null) {
                val task = state.task
                val downloadBtnLabel = when {
                    state.exporting -> "导出中..."
                    card.offline -> "导出 CBZ"
                    task == null -> "离线缓存"
                    task.status == DownloadStatus.COMPLETED -> "导出 CBZ"
                    task.status == DownloadStatus.REMOVING -> "清理中..."
                    task.status == DownloadStatus.FAILED -> "重试下载"
                    task.status == DownloadStatus.PAUSED -> {
                        val pct = task.total?.takeIf { it > 0 }?.let { "${(task.done * 100 / it)}%" } ?: "${task.done}P"
                        "已暂停 $pct"
                    }
                    else -> {
                        val pct = task.total?.takeIf { it > 0 }?.let { "${(task.done * 100 / it)}%" } ?: "${task.done}P"
                        "缓存中 $pct"
                    }
                }
                val downloadIcon = when {
                    card.offline || task?.status == DownloadStatus.COMPLETED -> ManbanIconKey.EXPORT
                    task?.status == DownloadStatus.PAUSED -> ManbanIconKey.PLAY
                    else -> ManbanIconKey.DOWNLOAD
                }
                val downloadEnabled = !state.exporting && task?.status != DownloadStatus.REMOVING

                val pageSuffix = if (totalPages > 0) " / $totalPages 页" else " 页"
                val readCta = when {
                    currentRow?.actual?.finished == true -> "重温全本"
                    currentRow?.actual != null -> "继续阅读 · 第 ${currentRow.actual.anchor.pageIndex + 1}$pageSuffix"
                    isPreviewMapped -> "按映射预览 · 第 ${(mappedCandidate?.pageIndex ?: 0) + 1}$pageSuffix"
                    else -> "开始阅读"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.glassStrong)
                        .border(0.75.dp, colors.headerHairline)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val leftShape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .weight(0.37f)
                            .height(48.dp)
                            .shadow(
                                elevation = if (colors.isDark) 4.dp else 3.dp,
                                shape = leftShape,
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                spotColor = Color.Black.copy(alpha = 0.08f),
                            )
                            .clip(leftShape)
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, leftShape)
                            .clickable(enabled = downloadEnabled) {
                                if (card.offline || task?.status == DownloadStatus.COMPLETED) {
                                    pendingExportEditionId = edition.id
                                    val safeName = card.work.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "comic_${edition.id}" }
                                    cbzLauncher.launch("$safeName.cbz")
                                } else {
                                    onIntent(DetailIntent.Download)
                                }
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ManbanGlyph(downloadIcon, colors.textPrimary, size = 16.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = downloadBtnLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val rightShape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .weight(0.63f)
                            .height(48.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = rightShape,
                                ambientColor = Color.Black.copy(alpha = 0.22f),
                                spotColor = Color.Black.copy(alpha = 0.22f),
                            )
                            .clip(rightShape)
                            .background(colors.pillActiveBg)
                            .clickable {
                                val targetCh = currentRow?.actual?.anchor?.chapterId ?: mappedCandidate?.chapterId
                                onIntent(DetailIntent.Read(chapterId = targetCh, preview = isPreviewMapped))
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.PLAY, colors.pillActiveText, size = 14.dp)
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = readCta,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.pillActiveText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Subtle copied toast pill
        copiedToast?.let { tip ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
                    .clip(CircleShape)
                    .background(Color(0xE60F172A))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(tip, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DetailCircleIconBtn(
    icon: ManbanIconKey,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ManbanGlyph(icon = icon, tint = tint, size = 19.dp)
    }
}

@Composable
private fun DetailSurfaceCard(content: @Composable () -> Unit) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 4.dp else 3.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.30f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.30f else 0.06f),
            )
            .clip(shape)
            .background(colors.cardSolid)
            .border(1.dp, colors.cardBorder, shape)
            .padding(14.dp),
    ) {
        content()
    }
}

private fun tagChipColor(tag: TagRef, fallback: Color): Color {
    val ns = tag.namespace?.lowercase()
    return when (ns) {
        "language" -> Color(0xFF059669)
        "artist", "group", "parody", "character" -> Color(0xFF7C3AED)
        "female", "male", "genre", "style" -> Color(0xFFDB2777)
        else -> fallback
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicTagsBlock(
    source: Source,
    tags: List<TagRef>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val hasNamespaces = source == Source.EH && tags.any { !it.namespace.isNullOrBlank() }

    if (hasNamespaces && expanded) {
        val grouped = tags.groupBy { it.namespace ?: "misc" }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            grouped.forEach { (ns, list) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = ns,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                        modifier = Modifier
                            .width(66.dp)
                            .padding(top = 5.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        list.forEach { tag ->
                            ProtoTagChip(label = tag.displayName, color = tagChipColor(tag, source.brandColor()))
                        }
                    }
                }
            }
            Text(
                text = "收起分组标签 ▴",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                modifier = Modifier.clickable(onClick = onToggleExpand),
            )
        }
    } else {
        val preview = if (expanded || tags.size <= 6) tags else tags.take(6)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            preview.forEach { tag ->
                ProtoTagChip(label = tag.displayName, color = tagChipColor(tag, source.brandColor()))
            }
            if (tags.size > 6) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleExpand)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (expanded) "收起 ▴" else "全部 ${tags.size} 标签 ▾",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtoTagChip(label: String, color: Color) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = if (colors.isDark) 0.20f else 0.11f))
            .border(1.dp, color.copy(alpha = if (colors.isDark) 0.32f else 0.22f), shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (colors.isDark) color.copy(alpha = 0.95f) else color,
        )
    }
}

@Composable
private fun ProtoVersionSwitchCard(
    row: VersionRow,
    active: Boolean,
    isEx: Boolean,
    totalPagesHint: Int,
    chapterCountHint: Int,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val src = row.edition.key.source
    val brand = src.brandColor(isEx)
    val shape = RoundedCornerShape(14.dp)

    val statusChipText = when {
        row.actual?.finished == true -> "✓ 已读完"
        row.actual != null && totalPagesHint > 0 -> {
            val pct = (((row.actual.anchor.pageIndex + 1) * 100) / totalPagesHint).coerceIn(1, 100)
            "已读 $pct%"
        }
        row.actual != null -> "第 ${row.actual.anchor.pageIndex + 1} 页"
        row.mapped?.candidate != null -> "映射 ${(row.mapped.confidence * 100).toInt()}%"
        else -> "未读"
    }
    val statusChipColor = when {
        row.actual != null -> BrandColors.Eh
        row.mapped?.candidate != null -> BrandColors.Warning
        else -> colors.textMuted
    }

    Column(
        modifier = Modifier
            .width(164.dp)
            .clip(shape)
            .background(if (active) colors.cardSolid else colors.inputBg)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) brand else colors.divider,
                shape = shape,
            )
            .clickable(onClick = onClick),
    ) {
        // Top colored bar (18_detail_loaded.png)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (active) brand else brand.copy(alpha = 0.65f)),
        )
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(brand)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = src.shortNameZh(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (colors.isDark) Color(0x1EFFFFFF) else Color(0x100F172A))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (active) "当前源" else row.edition.key.remoteId,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (active) {
                    ManbanGlyph(ManbanIconKey.CHECK, brand, size = 14.dp)
                } else {
                    Text("切换", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(statusChipColor.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = statusChipText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusChipColor,
                        maxLines = 1,
                    )
                }
                Text(
                    text = if (chapterCountHint > 1) "$chapterCountHint 话" else "单本画廊",
                    fontSize = 10.5.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SegmentOrChapterTile(
    title: String,
    subtitle: String,
    isReading: Boolean,
    isMapped: Boolean,
    isRead: Boolean,
    progressRatio: Float,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(14.dp)
    val activeHighlight = when {
        isReading -> accent
        isMapped -> BrandColors.Warning
        else -> Color.Transparent
    }
    val bg = when {
        isReading -> accent.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
        isMapped -> BrandColors.Warning.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
        else -> colors.inputBg
    }
    val borderColor = when {
        isReading -> accent.copy(alpha = 0.65f)
        isMapped -> BrandColors.Warning.copy(alpha = 0.65f)
        else -> colors.divider
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(if (isReading || isMapped) 1.3.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isReading -> activeHighlight
                    isRead -> colors.textMuted
                    else -> colors.textPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            when {
                isReading -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("在读", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                isMapped -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrandColors.Warning)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("映射", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                isRead -> {
                    Text("✓ 已读", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                }
            }
        }
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if ((isReading || isMapped) && progressRatio > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(activeHighlight.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressRatio.coerceIn(0.08f, 1f))
                        .clip(CircleShape)
                        .background(activeHighlight),
                )
            }
        }
    }
}
