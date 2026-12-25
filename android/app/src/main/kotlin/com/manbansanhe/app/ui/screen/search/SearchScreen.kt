package com.manbansanhe.app.ui.screen.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import com.manbansanhe.app.contract.CategoryRef
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.SearchIntent
import com.manbansanhe.app.contract.SearchState
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.ui.designsystem.components.ComicPosterCard
import com.manbansanhe.app.ui.designsystem.components.GridAlignedPagerBar
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlin.math.floor
import kotlin.math.max

/**
 * 1:1 Prototype Search Screen (matching 20_search_loaded.png & 21_search_filter_loaded.png):
 * - Top bar: back button + accent-bordered white search pill (# 粘贴 + 搜索);
 * - Scope strip: 全部 / ● JM / ● 哔咔 / ● E站 + right ≡ 筛选 pill;
 * - Idle body: 最近搜索, dynamic 热门标签, 3-column dynamic 全部分类 cards, # 直达示例;
 * - Dropdown Filter Sheet sliding right under the scope strip over dimmed scrim;
 * - Docked bottom pager bar over soft gradient scrim.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: SearchState,
    settings: Settings?,
    onIntent: (SearchIntent) -> Unit,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val realm = settings?.realm ?: Realm.STANDARD
    val coverVeil = settings?.privacy?.coverVeil == true
    val configuredCols = settings?.portable?.grids?.get(Grid.SEARCH)?.columns ?: 0
    val gridState = rememberLazyGridState()
    var lastConsumedScrollTop by rememberSaveable { mutableLongStateOf(0L) }
    var filterOpen by remember { mutableStateOf(false) }

    val activeScope: Source? = state.filter.sources.singleOrNull()
    val filterBadgeCount = state.filter.categories.size + state.filter.tags.size +
        (if (state.filter.sort != null) 1 else 0)

    LaunchedEffect(state.feed.scrollTopId) {
        if (state.feed.scrollTopId > 0L && state.feed.scrollTopId != lastConsumedScrollTop) {
            lastConsumedScrollTop = state.feed.scrollTopId
            gridState.scrollToItem(0)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        val availWidthDp = (maxWidth.value - 28f).coerceAtLeast(100f)
        val autoCols = max(3, floor((availWidthDp + 10f) / 118f).toInt()).coerceAtMost(6)
        val effectiveCols = if (configuredCols in 1..6) configuredCols else autoCols

        LaunchedEffect(effectiveCols) {
            onIntent(SearchIntent.Browse(FeedAction.Columns(effectiveCols)))
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Search Pill Bar (20_search_loaded.png)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.screenBg)
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.BACK, colors.textPrimary, size = 20.dp)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(1.3.dp, colors.accent.copy(alpha = 0.55f), CircleShape)
                        .padding(start = 13.dp, end = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.SEARCH, colors.textSecondary, size = 16.dp)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.draft.isEmpty()) {
                            Text(
                                text = "搜书名、标签或 JM/E站番号…",
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = state.draft,
                            onValueChange = {
                                onIntent(SearchIntent.Edit(it))
                                onIntent(SearchIntent.Suggest(it))
                            },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.5.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                filterOpen = false
                                onIntent(SearchIntent.Submit(state.draft))
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.draft.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.inputBg)
                                .clickable { onIntent(SearchIntent.Edit("")) },
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.CLOSE, colors.textMuted, size = 12.dp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.inputBg)
                            .clickable {
                                val text = clipboard.getText()?.text?.trim().orEmpty()
                                if (text.isNotEmpty()) {
                                    onIntent(SearchIntent.Clipboard(text))
                                } else {
                                    onIntent(SearchIntent.Edit("JM422866"))
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text("# 粘贴", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                    }
                    if (state.draft.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.pillActiveBg)
                                .clickable {
                                    filterOpen = false
                                    onIntent(SearchIntent.Submit(state.draft))
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text("搜索", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.pillActiveText)
                        }
                    }
                }
            }

            // 2. Scope Strip (全部 | ● JM | ● 哔咔 | ● E站 + ≡ 筛选)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.screenBg)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val scopes: List<Source?> = listOf(null, Source.JM, Source.PICA, Source.EH)
                    scopes.forEach { src ->
                        val active = activeScope == src
                        Column(
                            modifier = Modifier.clickable {
                                val nextSources = src?.let(::setOf) ?: Source.entries.toSet()
                                val cleanCats = state.filter.categories.filterTo(mutableSetOf()) { it.source in nextSources }
                                val cleanTags = state.filter.tags.filterTo(mutableSetOf()) { it.source in nextSources }
                                onIntent(SearchIntent.Apply(state.filter.copy(sources = nextSources, categories = cleanCats, tags = cleanTags)))
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (src != null) {
                                    Box(modifier = Modifier.size(6.5.dp).clip(CircleShape).background(src.brandColor()))
                                }
                                Text(
                                    text = src?.shortNameZh() ?: "全部",
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (active) colors.textPrimary else colors.textSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (active) 20.dp else 0.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(src?.brandColor() ?: colors.textPrimary),
                            )
                        }
                    }
                }

                // Right ≡ 筛选 pill
                val filterActive = filterOpen || filterBadgeCount > 0
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (filterActive) colors.accentSoft else colors.inputBg)
                        .border(1.dp, if (filterActive) colors.accent.copy(alpha = 0.55f) else Color.Transparent, CircleShape)
                        .clickable { filterOpen = !filterOpen }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.FILTER, if (filterActive) colors.accent else colors.textSecondary, size = 13.dp)
                    Text(
                        text = if (filterBadgeCount > 0) "筛选 $filterBadgeCount" else "筛选",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (filterActive) colors.accent else colors.textSecondary,
                    )
                }
            }
            HorizontalDivider(color = colors.headerHairline, thickness = 0.6.dp)

            // 3. Body Stage + Dropdown Filter Overlay + Docked Pager
            Box(modifier = Modifier.weight(1f)) {
                val showIdleDiscovery = state.feed.cards.isEmpty() && !state.feed.loading && state.feed.pager == null

                LazyVerticalGrid(
                    columns = GridCells.Fixed(effectiveCols),
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = if (state.feed.pager != null) 96.dp else 32.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // Direct code detection cards
                    if (state.direct.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "direct_codes") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("识别到番号 / 链接直达", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                                state.direct.forEach { key ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.cardSolid)
                                            .border(1.dp, key.source.brandColor().copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                            .clickable { onIntent(SearchIntent.Direct(key)) }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(key.source.brandColor())
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            ) {
                                                Text(key.source.shortNameZh(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(key.remoteId, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                        }
                                        Text("立即打开 ›", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = key.source.brandColor())
                                    }
                                }
                            }
                        }
                    }

                    // Streaming Liquid Drops loader while searching
                    if (state.pending.isNotEmpty() || state.feed.loading) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "search_loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.cardSolid)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ManbanLoader(scene = LoadScene.SEARCH, size = 26.dp)
                                Text(
                                    text = if (state.pending.isNotEmpty()) {
                                        "正在流式检索：${state.pending.joinToString(" / ") { it.fullNameZh() }}"
                                    } else {
                                        "正在三源聚合检索..."
                                    },
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }

                    // Failures
                    if (state.feed.failures.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "search_failures") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BrandColors.Danger.copy(alpha = 0.10f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    state.feed.failures.joinToString("；") { it.message },
                                    fontSize = 12.sp,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    onIntent(SearchIntent.Browse(FeedAction.Retry(state.feed.failures.singleOrNull()?.source)))
                                }) {
                                    Text("重试", color = BrandColors.Danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Idle Discovery View (1:1 20_search_loaded.png — ZERO hardcoded tags!)
                    if (showIdleDiscovery) {
                        if (state.recent.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "recent_searches") {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("最近搜索", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                                        Text(
                                            text = "清空",
                                            fontSize = 12.sp,
                                            color = colors.textMuted,
                                            modifier = Modifier.clickable { onIntent(SearchIntent.ClearRecent) },
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        state.recent.forEach { term ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.cardSolid)
                                                    .border(0.8.dp, colors.cardBorder, CircleShape)
                                                    .clickable { onIntent(SearchIntent.Submit(term)) }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                            ) {
                                                Text(term, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.tags.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "dynamic_hot_tags") {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("热门标签", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                                        Text(
                                            text = "多选筛选 ›",
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                            modifier = Modifier.clickable { filterOpen = true },
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        state.tags.distinctBy { it.displayName }.take(14).forEach { tag ->
                                            val label = if (tag.namespace != null) "#${tag.namespace}:${tag.rawName}" else "#${tag.displayName}"
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.cardSolid)
                                                    .clickable {
                                                        onIntent(
                                                            SearchIntent.Apply(
                                                                state.filter.copy(
                                                                    sources = setOf(tag.source),
                                                                    tags = setOf(tag),
                                                                    categories = emptySet(),
                                                                ),
                                                            ),
                                                        )
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                            ) {
                                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.categories.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "dynamic_all_cats") {
                                val uniqueCats = remember(state.categories) { state.categories.distinctBy { it.name } }
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("全部分类", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                                        Text("${uniqueCats.size}", fontSize = 12.sp, color = colors.textMuted, fontWeight = FontWeight.SemiBold)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        uniqueCats.chunked(3).forEach { rowCats ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                rowCats.forEach { cat ->
                                                    Row(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(colors.cardSolid)
                                                            .clickable {
                                                                onIntent(
                                                                    SearchIntent.Apply(
                                                                        state.filter.copy(
                                                                            sources = setOf(cat.source),
                                                                            categories = setOf(cat),
                                                                            tags = emptySet(),
                                                                        ),
                                                                    ),
                                                                )
                                                            }
                                                            .padding(horizontal = 11.dp, vertical = 11.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            cat.name,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(cat.source.brandColor()),
                                                        )
                                                    }
                                                }
                                                repeat(3 - rowCats.size) { Spacer(modifier = Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // # 直达示例 strip (20_search_loaded.png)
                        item(span = { GridItemSpan(maxLineSpan) }, key = "direct_examples") {
                            val samples = listOf(
                                Triple(Source.JM, "JM422866", EditionKey(Source.JM, "422866")),
                                Triple(Source.EH, "EH#2981041", EditionKey(Source.EH, "2981041")),
                                Triple(Source.PICA, "pica_90184a", EditionKey(Source.PICA, "90184a")),
                                Triple(Source.JM, "潮汐试读 tide", EditionKey(Source.JM, "tide")),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("# 直达示例", fontSize = 11.5.sp, color = colors.textMuted, fontWeight = FontWeight.SemiBold)
                                samples.forEach { (src, label, key) ->
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.inputBg)
                                            .clickable { onIntent(SearchIntent.Direct(key)) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(src.brandColor()))
                                        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                    } else {
                        items(state.feed.cards, key = { it.edition.id }) { card ->
                            val src = card.edition.key.source
                            val channel = ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD)
                            ComicPosterCard(
                                card = card,
                                imageLoader = imageLoaderFor(channel),
                                showSourceBadge = true,
                                coverVeil = coverVeil,
                                shelfMode = false,
                                onClick = { onOpenDetail(card.edition.id) },
                            )
                        }
                    }
                }

                // Docked bottom pager bar with soft gradient scrim
                state.feed.pager?.let { pager ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to colors.screenBg.copy(alpha = 0f),
                                    0.28f to colors.screenBg.copy(alpha = 0.96f),
                                    1f to colors.screenBg,
                                ),
                            )
                            .navigationBarsPadding()
                            .padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 12.dp),
                    ) {
                        GridAlignedPagerBar(
                            pager = pager,
                            sourceAccent = activeScope,
                            onAction = { onIntent(SearchIntent.Browse(FeedAction.Page(it))) },
                        )
                    }
                }

                // Dropdown Filter Panel sliding smoothly from top (1:1 21_search_filter_loaded.png)
                androidx.compose.animation.AnimatedVisibility(
                    visible = filterOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.36f))
                            .clickable { filterOpen = false },
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = filterOpen,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                ) {
                    SearchFilterDropdownPanel(
                        state = state,
                        onDismiss = { filterOpen = false },
                        onApply = { next ->
                            filterOpen = false
                            onIntent(SearchIntent.Apply(next))
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchFilterDropdownPanel(
    state: SearchState,
    onDismiss: () -> Unit,
    onApply: (SearchFilter) -> Unit,
) {
    val colors = LocalManbanColors.current
    var draftSources by remember(state.filter) { mutableStateOf(state.filter.sources.ifEmpty { Source.entries.toSet() }) }
    var draftCats by remember(state.filter) { mutableStateOf(state.filter.categories) }
    var draftTags by remember(state.filter) { mutableStateOf(state.filter.tags) }
    var draftSort by remember(state.filter) { mutableStateOf(state.filter.sort) }

    val shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, shape)
            .clip(shape)
            .background(colors.cardSolid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 结果排序
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("结果排序", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text("即时重排", fontSize = 11.5.sp, color = colors.textMuted)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf<String?>(null) + state.sorts).forEach { sort ->
                    val active = draftSort == sort
                    val label = when (sort) {
                        null -> "综合"
                        "latest" -> "最新"
                        "title" -> "标题"
                        else -> sort
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.accentSoft else colors.inputBg)
                            .border(1.dp, if (active) colors.accent else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { draftSort = sort }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) colors.accent else colors.textSecondary)
                    }
                }
            }
        }

        // 2. 来源范围
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("来源范围", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Source.entries.forEach { src ->
                    val on = src in draftSources
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) src.brandColor() else colors.inputBg)
                            .clickable {
                                val next = if (on) draftSources - src else draftSources + src
                                if (next.isNotEmpty()) {
                                    draftSources = next
                                    draftCats = draftCats.filterTo(mutableSetOf()) { it.source in next }
                                    draftTags = draftTags.filterTo(mutableSetOf()) { it.source in next }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(src.fullNameZh(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else colors.textSecondary)
                    }
                }
            }
        }

        // 3. 全部分类（动态来源）
        val visibleCats = state.categories.filter { it.source in draftSources }
        if (visibleCats.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("全部分类", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text("随来源自动切换", fontSize = 11.5.sp, color = colors.textMuted)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (draftCats.isEmpty()) colors.accentSoft else colors.inputBg)
                            .border(1.dp, if (draftCats.isEmpty()) colors.accent else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { draftCats = emptySet() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text("不限", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (draftCats.isEmpty()) colors.accent else colors.textSecondary)
                    }
                    visibleCats.forEach { cat ->
                        val on = cat in draftCats
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (on) cat.source.brandColor().copy(alpha = 0.16f) else colors.inputBg)
                                .border(1.dp, if (on) cat.source.brandColor() else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { draftCats = if (on) draftCats - cat else draftCats + cat }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(cat.source.brandColor()))
                            Text(cat.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) cat.source.brandColor() else colors.textPrimary)
                        }
                    }
                }
            }
        }

        // 4. 组合标签（动态来源）
        val activeTags = state.tags.filter { it.source in draftSources }
        val visibleTags = (draftTags.filter { it.source in draftSources } + activeTags.take(24)).distinct()
        if (visibleTags.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("组合标签", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text("可多选叠加（AND）", fontSize = 11.5.sp, color = colors.textMuted)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleTags.forEach { tag ->
                        val on = tag in draftTags
                        val label = if (tag.namespace != null) "#${tag.namespace}:${tag.rawName}" else "#${tag.displayName}"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (on) tag.source.brandColor() else colors.inputBg)
                                .clickable { draftTags = if (on) draftTags - tag else draftTags + tag }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else colors.textPrimary)
                        }
                    }
                }
            }
        }

        // 5. Dual Bottom Buttons (重置条件 | 查看结果)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(0.4f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.inputBg)
                    .clickable {
                        draftSources = Source.entries.toSet()
                        draftCats = emptySet()
                        draftTags = emptySet()
                        draftSort = null
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("重置条件", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            }
            Box(
                modifier = Modifier
                    .weight(0.6f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.pillActiveBg)
                    .clickable {
                        val cleanCats = draftCats.filterTo(mutableSetOf()) { it.source in draftSources }
                        val cleanTags = draftTags.filterTo(mutableSetOf()) { it.source in draftSources }
                        onApply(SearchFilter(draftSources, cleanCats, cleanTags, draftSort))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("应用并查看结果", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.pillActiveText)
            }
        }
    }
}
