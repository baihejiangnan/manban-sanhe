package com.manbansanhe.app.ui.screen.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.data.extras.EhTagTranslator
import com.manbansanhe.app.data.extras.TranslatedTagMatch
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.PendingSearchHandoff
import com.manbansanhe.app.presentation.summarizeFeedFailures
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.EditionKey
import com.manbansanhe.app.contract.FeedAction
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.SearchFilter
import com.manbansanhe.app.contract.SearchIntent
import com.manbansanhe.app.contract.SearchState
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.ui.designsystem.components.ComicPosterCard
import com.manbansanhe.app.ui.designsystem.components.ElasticGlassSegmentedTabs
import com.manbansanhe.app.ui.designsystem.components.GridAlignedPagerBar
import com.manbansanhe.app.ui.designsystem.components.SourceDockBar
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.contrastOnColor
import com.manbansanhe.app.ui.designsystem.theme.controlAccent
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val context = LocalContext.current
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    val ehDictState by remember(graph) {
        graph?.ehTagTranslator?.state ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val realm = settings?.realm ?: Realm.STANDARD
    val imageLoaders = remember(realm, imageLoaderFor) {
        Source.entries.associateWith { src ->
            imageLoaderFor(ChannelKey(src, if (src == Source.EH) realm else Realm.STANDARD))
        }
    }
    val configuredCols = settings?.portable?.grids?.get(Grid.SEARCH)?.columns ?: 0
    val gridState = rememberLazyGridState()
    var lastConsumedScrollTop by rememberSaveable { mutableLongStateOf(0L) }
    var filterOpen by remember { mutableStateOf(false) }
    var ehTagBannerDismissedForQuery by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val pendingReq = PendingSearchHandoff.consumeRequest()
        if (pendingReq != null && pendingReq.query.isNotBlank()) {
            ehTagBannerDismissedForQuery = pendingReq.query
            onIntent(SearchIntent.Edit(pendingReq.query))
            val targetSrc = pendingReq.source
            if (targetSrc != null) {
                onIntent(
                    SearchIntent.Apply(
                        SearchFilter(
                            sources = setOf(targetSrc),
                            categories = emptySet(),
                            tags = emptySet(),
                            sort = null,
                        ),
                    ),
                )
            } else {
                onIntent(SearchIntent.Submit(pendingReq.query))
            }
        }
    }

    val enabledSources = remember(settings) {
        settings?.sources?.filterValues { it.included }?.keys?.ifEmpty { Source.entries.toSet() } ?: Source.entries.toSet()
    }
    val activeScope: Source? = state.filter.sources.singleOrNull()
    val isEx = realm == Realm.EX
    val activeScopeAccent by animateColorAsState(
        targetValue = if (colors.isMonochrome) colors.accent else (activeScope?.brandColor(isEx) ?: colors.accent),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "searchScopeAccent",
    )
    val filterBadgeCount = state.filter.categories.size + state.filter.tags.size +
        (if (state.filter.sort != null) 1 else 0)

    LaunchedEffect(state.feed.scrollTopId) {
        if (state.feed.scrollTopId > 0L && state.feed.scrollTopId != lastConsumedScrollTop) {
            lastConsumedScrollTop = state.feed.scrollTopId
            gridState.scrollToItem(0)
        }
    }

    val ctx = LocalContext.current
    val silencedKeys by SourceToastSilenceStore.silenced.collectAsState()
    val visibleFailures = remember(state.feed.failures, silencedKeys) {
        SourceToastSilenceStore.filterUnsilenced(state.feed.failures, silencedKeys)
    }
    var lastNotifiedFailureSig by rememberSaveable { mutableStateOf("") }
    val failureSig = remember(visibleFailures, state.feed.loading, state.filter.sources) {
        if (state.feed.loading || visibleFailures.isEmpty()) {
            ""
        } else {
            val scopeSig = state.filter.sources.joinToString(",") { it.name }.ifEmpty { "ALL" }
            "$scopeSig|" + visibleFailures.joinToString("|") { "${it.source?.name}:${it.message}" }
        }
    }
    LaunchedEffect(failureSig) {
        if (failureSig.isEmpty()) {
            lastNotifiedFailureSig = ""
        } else if (failureSig != lastNotifiedFailureSig) {
            lastNotifiedFailureSig = failureSig
            val snapshotFailures = visibleFailures.toList()
            val summary = summarizeFeedFailures(snapshotFailures)
            val retryAction: () -> Unit = {
                lastNotifiedFailureSig = ""
                onIntent(SearchIntent.Browse(FeedAction.Retry(snapshotFailures.singleOrNull()?.source)))
            }
            if (state.feed.cards.isNotEmpty()) {
                GlobalFeedbackBus.toast(
                    message = summary.toastMessage,
                    tone = FeedbackTone.WARNING,
                    durationMs = 5200L,
                    actionLabel = "重试",
                    onAction = retryAction,
                    secondaryActionLabel = "不再提示",
                    onSecondaryAction = {
                        SourceToastSilenceStore.silenceProblems(ctx, snapshotFailures)
                    },
                )
            } else {
                GlobalFeedbackBus.alert(
                    title = summary.title,
                    message = summary.dialogMessage,
                    tone = if (summary.isNetworkIssue) FeedbackTone.WARNING else FeedbackTone.DANGER,
                    confirmLabel = "不再提示",
                    onDismiss = {
                        SourceToastSilenceStore.silenceProblems(ctx, snapshotFailures)
                    },
                    actionLabel = "重试",
                    onAction = retryAction,
                )
            }
        }
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val availWidthDp = (screenWidthDp - 28f).coerceAtLeast(100f)
    val autoCols = max(3, floor((availWidthDp + 10f) / 118f).toInt()).coerceAtMost(6)
    val effectiveCols = if (configuredCols in 1..6) configuredCols else autoCols

    LaunchedEffect(effectiveCols) {
        onIntent(SearchIntent.Browse(FeedAction.Columns(effectiveCols)))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Search Pill Bar (20_search_loaded.png)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.screenBg)
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.BACK, colors.textPrimary, size = 20.dp)
                }

                var searchFocused by remember { mutableStateOf(false) }
                val bloomActive = if (colors.isMonochrome) {
                    searchFocused || state.draft.isNotEmpty()
                } else {
                    searchFocused || state.draft.isNotEmpty() || activeScope != null
                }
                val bloomTint = if (colors.isMonochrome) colors.accent else activeScopeAccent
                val haloColor by animateColorAsState(
                    targetValue = if (bloomActive) {
                        bloomTint.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(240),
                    label = "bloomHalo",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (bloomActive) {
                        bloomTint.copy(alpha = if (colors.isDark) 0.78f else 0.64f)
                    } else if (colors.isDark) {
                        Color(0x33FFFFFF)
                    } else {
                        Color(0x180F172A)
                    },
                    animationSpec = tween(240),
                    label = "bloomBorder",
                )
                val glassBg = Brush.verticalGradient(
                    if (colors.isDark) {
                        listOf(Color(0xD41E283D), Color(0xBA141B2B))
                    } else {
                        listOf(Color(0xEDFFFFFF), Color(0xCCFFFFFF))
                    },
                )

                // 外层 3.5dp Bloom 柔光环容器（随三站品牌色平滑联动）
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(haloColor)
                        .padding(3.5.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .shadow(
                                elevation = 4.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                spotColor = Color.Black.copy(alpha = 0.10f),
                            )
                            .clip(CircleShape)
                            .background(glassBg)
                            .border(if (bloomActive) 1.25.dp else 0.75.dp, borderColor, CircleShape)
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ManbanGlyph(
                            ManbanIconKey.SEARCH,
                            if (bloomActive) bloomTint else colors.textSecondary,
                            size = 16.dp,
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (state.draft.isEmpty()) {
                                AnimatedContent(
                                    targetState = activeScope,
                                    transitionSpec = {
                                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                                            (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
                                    },
                                    label = "searchPlaceholderMorph",
                                ) { scopeTarget ->
                                    val hint = when (scopeTarget) {
                                        null -> "搜书名、标签或 JM/E站番号…"
                                        Source.JM -> "搜 JM 书名、标签或 6 位车牌…"
                                        Source.PICA -> "搜哔咔书名、作者或分区…"
                                        Source.EH -> if (isEx) "搜 Ex站中英标签、画师或 gid/token…" else "搜 E站中英标签、画师或 gid/token…"
                                    }
                                    Text(
                                        text = hint,
                                        fontSize = 13.sp,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            BasicTextField(
                                value = state.draft,
                                onValueChange = {
                                    onIntent(SearchIntent.Edit(it))
                                    onIntent(SearchIntent.Suggest(it))
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 13.5.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium, fontFamily = HarmonyOsSansFontFamily),
                                cursorBrush = SolidColor(bloomTint),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    filterOpen = false
                                    ehTagBannerDismissedForQuery = state.draft
                                    onIntent(SearchIntent.Submit(state.draft))
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { searchFocused = it.isFocused },
                            )
                        }
                        if (state.draft.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(colors.inputBg)
                                    .clickable {
                                        ehTagBannerDismissedForQuery = null
                                        onIntent(SearchIntent.Edit(""))
                                        onIntent(SearchIntent.Suggest(""))
                                    },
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
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text("# 粘贴", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                        }
                        if (state.draft.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(bloomTint.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                                    .border(1.1.dp, bloomTint.copy(alpha = 0.72f), CircleShape)
                                    .clickable {
                                        filterOpen = false
                                        ehTagBannerDismissedForQuery = state.draft
                                        onIntent(SearchIntent.Submit(state.draft))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    "搜索",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = bloomTint,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Scope Strip（轻量独立圆药丸 + 右侧唯一「≡ 筛选」胶囊，与探索/书架统一几何语言）
            val ehTagMatches by produceState(
                initialValue = emptyList<TranslatedTagMatch>(),
                state.draft,
                ehDictState?.entryCount ?: 0,
                ehDictState?.enabled,
                state.filter.sources,
            ) {
                val q = state.draft.trim()
                val includeEh = Source.EH in state.filter.sources
                value = if (includeEh && q.isNotEmpty() && ehDictState?.enabled == true && (ehDictState?.entryCount ?: 0) > 0) {
                    withContext(Dispatchers.Default) {
                        graph?.ehTagTranslator?.reverseSearch(q, limit = 8).orEmpty()
                    }
                } else {
                    emptyList()
                }
            }
            if (ehTagMatches.isNotEmpty() && ehTagBannerDismissedForQuery != state.draft) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.screenBg)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = ManbanSpace.PageHorizontal, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("E站译名:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandColors.Eh)
                    ehTagMatches.forEach { m ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(BrandColors.Eh.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                                .border(0.75.dp, BrandColors.Eh.copy(alpha = 0.42f), CircleShape)
                                .clickable {
                                    val token = m.toEhQueryToken()
                                    ehTagBannerDismissedForQuery = token
                                    // 契约 SearchIntent 中切源意图为 Apply（无 Filter 子类）：先将 sources 切为单选 EH
                                    if (state.filter.sources != setOf(Source.EH)) {
                                        val ehOnlyFilter = state.filter.copy(
                                            sources = setOf(Source.EH),
                                            categories = state.filter.categories.filterTo(mutableSetOf()) { it.source == Source.EH },
                                            tags = state.filter.tags.filterTo(mutableSetOf()) { it.source == Source.EH },
                                            sort = null,
                                        )
                                        onIntent(SearchIntent.Apply(ehOnlyFilter))
                                    }
                                    onIntent(SearchIntent.Edit(token))
                                    onIntent(SearchIntent.Submit(token))
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${EhTagTranslator.translateNamespace(m.namespace)}:${m.zhName}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.Eh,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            val singleSearchSource = enabledSources.singleOrNull()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.screenBg)
                    .padding(horizontal = ManbanSpace.PageHorizontal, vertical = ManbanSpace.Xs),
                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (singleSearchSource != null) {
                    // 单源极简范围栏：用精致单源微标替代冗长空洞的拉宽单胶囊，把视觉重心让给筛选工具
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.cardSolid)
                                .border(0.75.dp, colors.cardBorder, CircleShape)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(singleSearchSource.brandColor(isEx)),
                            )
                            Text(
                                text = "仅搜 ${singleSearchSource.fullNameZh(isEx)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    SourceDockBar(
                        selected = activeScope,
                        isEx = isEx,
                        compact = true,
                        enabledSources = enabledSources,
                        onSelect = { src ->
                            val nextSources = src?.let(::setOf) ?: enabledSources
                            val cleanCats = state.filter.categories.filterTo(mutableSetOf()) { it.source in nextSources }
                            val cleanTags = state.filter.tags.filterTo(mutableSetOf()) { it.source in nextSources }
                            onIntent(SearchIntent.Apply(state.filter.copy(sources = nextSources, categories = cleanCats, tags = cleanTags)))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Right ≡ 筛选 pill（与紧凑版 SourceDockBar 同高 40dp 对齐）
                val filterActive = filterOpen || filterBadgeCount > 0
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (filterActive) activeScopeAccent.copy(alpha = if (colors.isDark) 0.22f else 0.13f) else colors.cardSolid)
                        .border(0.75.dp, if (filterActive) activeScopeAccent.copy(alpha = 0.55f) else colors.cardBorder, CircleShape)
                        .clickable { filterOpen = !filterOpen }
                        .padding(horizontal = ManbanSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.FILTER, if (filterActive) activeScopeAccent else colors.textSecondary, size = 14.dp)
                    Text(
                        text = if (filterBadgeCount > 0) "$filterBadgeCount" else "筛选",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (filterActive) activeScopeAccent else colors.textSecondary,
                        maxLines = 1,
                    )
                }
            }

            // 3. Body Stage + Dropdown Filter Overlay + Docked Pager
            Box(modifier = Modifier.weight(1f)) {
                val showIdleDiscovery = state.feed.cards.isEmpty() && !state.feed.loading && state.feed.pager == null
                val showSearchPager = when (val pg = state.feed.pager) {
                    is Pager.Indexed -> pg.total > 1
                    is Pager.Cursor -> pg.canPrev || pg.canNext
                    null -> false
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(effectiveCols),
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = ManbanSpace.PageHorizontal,
                        end = ManbanSpace.PageHorizontal,
                        top = ManbanSpace.Sm,
                        bottom = if (showSearchPager) 96.dp else ManbanSpace.Xxl,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                    verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    // Direct code detection cards (外圆角 20dp - 内边距 12dp = 内标签同心圆角 8dp)
                    if (state.direct.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "direct_codes", contentType = "search_direct_codes") {
                            val cardOuter = ManbanRadius.Lg
                            val badgeInnerShape = ManbanRadius.concentricShape(cardOuter, ManbanSpace.Sm)
                            Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                                Text("识别到番号 / 链接直达", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                                state.direct.forEach { key ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(cardOuter))
                                            .background(colors.cardSolid)
                                            .border(1.dp, key.source.brandColor().copy(alpha = 0.35f), RoundedCornerShape(cardOuter))
                                            .clickable { onIntent(SearchIntent.Direct(key)) }
                                            .padding(horizontal = ManbanSpace.Md, vertical = ManbanSpace.Sm),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(badgeInnerShape)
                                                    .background(key.source.brandColor())
                                                    .padding(horizontal = ManbanSpace.Xs, vertical = 2.dp),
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
                        item(span = { GridItemSpan(maxLineSpan) }, key = "search_loading", contentType = "search_loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.cardSolid)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ManbanLoader(scene = LoadScene.SEARCH, size = 26.dp)
                                Text(
                                    text = if (state.pending.isNotEmpty()) {
                                        "检索中：${state.pending.joinToString(" · ") { it.shortNameZh() }}"
                                    } else {
                                        "检索中…"
                                    },
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }

                    // Idle Discovery View (重构去乱：单行横滑最近搜索 + 统一液态卡内「热门标签 | 全部分类」弹性玻璃双 Tab)
                    if (showIdleDiscovery) {
                        // 1. 最近搜索：单行横向滑动（不撑破高度）
                        if (state.recent.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "recent_searches", contentType = "search_recent") {
                                Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = ManbanSpace.Xxs),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("最近搜索", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                                        Text(
                                            text = "清空",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textMuted,
                                            modifier = Modifier.clickable { onIntent(SearchIntent.ClearRecent) },
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        state.recent.forEach { term ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.cardSolid)
                                                    .border(0.8.dp, colors.cardBorder, CircleShape)
                                                    .clickable { onIntent(SearchIntent.Submit(term)) }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = term,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2. 统一白/暗玻璃发现卡片：弹性玻璃双 Tab 切换「热门标签 | 全部分类」+ 三站方向性过渡动效
                        if (state.tags.isNotEmpty() || state.categories.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "discovery_dual_tab_card", contentType = "search_discovery") {
                                var discoverTab by rememberSaveable { mutableIntStateOf(0) }
                                val cardOuter = ManbanRadius.Xl
                                val innerShape = ManbanRadius.concentricShape(cardOuter, ManbanSpace.Md)
                                val scopeOrder: (Source?) -> Int = { s ->
                                    when (s) {
                                        null -> 0
                                        Source.JM -> 1
                                        Source.PICA -> 2
                                        Source.EH -> 3
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(cardOuter))
                                        .background(colors.cardSolid)
                                        .border(1.dp, activeScopeAccent.copy(alpha = if (activeScope != null) 0.28f else 0.0f).let { tint ->
                                            if (activeScope != null) tint else colors.cardBorder
                                        }, RoundedCornerShape(cardOuter))
                                        .padding(ManbanSpace.Md),
                                    verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
                                ) {
                                    // 顶排：弹性玻璃双 Tab（品牌色随顶部切站平滑渐变）
                                    ElasticGlassSegmentedTabs(
                                        labels = listOf("热门标签", "全部分类"),
                                        selectedIndex = discoverTab,
                                        accentColor = activeScopeAccent,
                                        onSelect = { discoverTab = it },
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    AnimatedContent(
                                        targetState = Pair(activeScope, discoverTab),
                                        transitionSpec = {
                                            val forward = if (targetState.first != initialState.first) {
                                                scopeOrder(targetState.first) >= scopeOrder(initialState.first)
                                            } else {
                                                targetState.second >= initialState.second
                                            }
                                            val dir = if (forward) 1 else -1
                                            (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { w -> (w * 0.07f * dir).toInt() } +
                                                fadeIn(tween(200))) togetherWith
                                                (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { w -> (-w * 0.07f * dir).toInt() } +
                                                    fadeOut(tween(150)))
                                        },
                                        label = "searchScopeDiscoveryTransition",
                                    ) { (targetScope, targetTab) ->
                                        val allowed = remember(targetScope) {
                                            targetScope?.let(::setOf) ?: Source.entries.toSet()
                                        }
                                        val scopedTags = remember(state.tags, allowed) {
                                            state.tags.filter { it.source in allowed }.distinctBy { it.displayName }
                                        }
                                        val scopedCats = remember(state.categories, allowed) {
                                            state.categories.filter { it.source in allowed }.distinctBy { it.name }
                                        }
                                        if (targetTab == 0) {
                                            if (scopedTags.isEmpty()) {
                                                Text("当前来源暂无热门标签", fontSize = 12.sp, color = colors.textMuted)
                                            } else {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                                                    verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                                                ) {
                                                    scopedTags.take(10).forEach { tag ->
                                                        val cleanLabel = tag.displayName
                                                            .substringAfter(':')
                                                            .ifBlank { tag.displayName }
                                                        Row(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(colors.inputBg)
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
                                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(6.dp)
                                                                    .clip(CircleShape)
                                                                    .background(tag.source.brandColor(isEx)),
                                                            )
                                                            Text(
                                                                text = cleanLabel,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = colors.textPrimary,
                                                                maxLines = 1,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            if (scopedCats.isEmpty()) {
                                                Text("当前来源暂无分类", fontSize = 12.sp, color = colors.textMuted)
                                            } else {
                                                Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                                                    val catRows = remember(scopedCats) { scopedCats.chunked(2) }
                                                    catRows.forEach { rowCats ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                                                        ) {
                                                            rowCats.forEach { cat ->
                                                                Row(
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .clip(innerShape)
                                                                        .background(colors.inputBg)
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
                                                                        .padding(horizontal = ManbanSpace.Sm, vertical = 8.dp),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                                                                        modifier = Modifier.weight(1f),
                                                                    ) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .size(6.dp)
                                                                                .clip(CircleShape)
                                                                                .background(cat.source.brandColor(isEx)),
                                                                        )
                                                                        Text(
                                                                            text = cat.name,
                                                                            fontSize = 12.5.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = colors.textPrimary,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                        )
                                                                    }
                                                                    Text("›", fontSize = 14.sp, color = colors.textMuted)
                                                                }
                                                            }
                                                            if (rowCats.size == 1) Spacer(modifier = Modifier.weight(1f))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. 轻量一行番号直达快捷提示（克制不喧宾夺主）
                        item(span = { GridItemSpan(maxLineSpan) }, key = "direct_examples", contentType = "search_direct_examples") {
                            val samples = listOf(
                                Triple(Source.JM, "JM422866", EditionKey(Source.JM, "422866")),
                                Triple(Source.EH, "EH#2981041", EditionKey(Source.EH, "2981041")),
                                Triple(Source.PICA, "pica_90184a", EditionKey(Source.PICA, "90184a")),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = ManbanSpace.Xxs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                            ) {
                                Text("番号直达：", fontSize = 11.sp, color = colors.textMuted, fontWeight = FontWeight.Medium)
                                samples.forEach { (_, label, key) ->
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textSecondary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.inputBg)
                                            .clickable { onIntent(SearchIntent.Direct(key)) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.feed.cards, key = { it.edition.id }, contentType = { "search_card" }) { card ->
                            val src = card.edition.key.source
                            ComicPosterCard(
                                card = card,
                                imageLoader = imageLoaders.getValue(src),
                                showSourceBadge = true,
                                shelfMode = false,
                                onClick = { onOpenDetail(card.edition.id) },
                            )
                        }
                    }
                }

                // Docked bottom pager bar with soft gradient scrim（仅在超过 1 页或可前后翻页时展示）
                val activePager = state.feed.pager
                if (showSearchPager && activePager != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to colors.screenBg.copy(alpha = 0f),
                                    0.32f to colors.screenBg.copy(alpha = 0.94f),
                                    1f to colors.screenBg,
                                ),
                            )
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                    ) {
                        GridAlignedPagerBar(
                            pager = activePager,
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
                        enabledSources = enabledSources,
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
    enabledSources: Set<Source>,
    onDismiss: () -> Unit,
    onApply: (SearchFilter) -> Unit,
) {
    val colors = LocalManbanColors.current
    val orderedEnabled = remember(enabledSources) {
        Source.entries.filter { it in enabledSources }.ifEmpty { Source.entries }
    }
    var draftSources by remember(state.filter, enabledSources) {
        val base = state.filter.sources.intersect(enabledSources).ifEmpty { enabledSources.ifEmpty { Source.entries.toSet() } }
        mutableStateOf(base)
    }
    var draftCats by remember(state.filter) { mutableStateOf(state.filter.categories) }
    var draftTags by remember(state.filter) { mutableStateOf(state.filter.tags) }
    var draftSort by remember(state.filter) { mutableStateOf(state.filter.sort) }

    val shape = RoundedCornerShape(bottomStart = ManbanRadius.Xl, bottomEnd = ManbanRadius.Xl)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .shadow(16.dp, shape)
            .clip(shape)
            .background(colors.cardSolid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ManbanSpace.PageHorizontal, vertical = ManbanSpace.Md),
        verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
    ) {
        // 1. 排序
        Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
            Text("排序", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs), verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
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
                            .clip(CircleShape)
                            .background(if (active) colors.accentSoft else colors.inputBg)
                            .border(if (active) 1.dp else 0.dp, if (active) colors.accent else Color.Transparent, CircleShape)
                            .clickable { draftSort = sort }
                            .padding(horizontal = ManbanSpace.Sm, vertical = 7.dp),
                    ) {
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) colors.accent else colors.textSecondary)
                    }
                }
            }
        }

        // 2. 来源（仅启用 2+ 源时展示，单源自动省略冗余项）
        if (orderedEnabled.size >= 2) {
            Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                Text("来源", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    orderedEnabled.forEach { src ->
                        val on = src in draftSources
                        val chipAccent = src.controlAccent(colors)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (on) chipAccent.copy(alpha = if (colors.isDark) 0.18f else 0.10f) else colors.inputBg)
                                .border(if (on) 1.2.dp else 0.dp, if (on) chipAccent else Color.Transparent, CircleShape)
                                .clickable {
                                    val next = if (on) draftSources - src else draftSources + src
                                    if (next.isNotEmpty()) {
                                        draftSources = next
                                        draftCats = draftCats.filterTo(mutableSetOf()) { it.source in next }
                                        draftTags = draftTags.filterTo(mutableSetOf()) { it.source in next }
                                    }
                                }
                                .padding(horizontal = ManbanSpace.Sm, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(src.brandColor()),
                            )
                            Text(
                                src.shortNameZh(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (on) chipAccent else colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        // 3. 分类
        val visibleCats = state.categories.filter { it.source in draftSources }
        if (visibleCats.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                Text("分类", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs), verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (draftCats.isEmpty()) colors.accentSoft else colors.inputBg)
                            .border(if (draftCats.isEmpty()) 1.dp else 0.dp, if (draftCats.isEmpty()) colors.accent else Color.Transparent, CircleShape)
                            .clickable { draftCats = emptySet() }
                            .padding(horizontal = ManbanSpace.Sm, vertical = 7.dp),
                    ) {
                        Text("不限", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (draftCats.isEmpty()) colors.accent else colors.textSecondary)
                    }
                    visibleCats.forEach { cat ->
                        val on = cat in draftCats
                        val catAccent = cat.source.controlAccent(colors)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (on) catAccent.copy(alpha = 0.16f) else colors.inputBg)
                                .border(if (on) 1.dp else 0.dp, if (on) catAccent else Color.Transparent, CircleShape)
                                .clickable { draftCats = if (on) draftCats - cat else draftCats + cat }
                                .padding(horizontal = ManbanSpace.Sm, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(cat.source.brandColor()))
                            Text(cat.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) catAccent else colors.textPrimary)
                        }
                    }
                }
            }
        }

        // 4. 标签（洗净英文 namespace 前缀，统一全圆轻药丸）
        val activeTags = state.tags.filter { it.source in draftSources }
        val visibleTags = (draftTags.filter { it.source in draftSources } + activeTags.take(24)).distinct()
        if (visibleTags.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                Text("标签", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs), verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    visibleTags.forEach { tag ->
                        val on = tag in draftTags
                        val tagAccent = tag.source.controlAccent(colors)
                        val label = tag.displayName.substringAfter(':').ifBlank { tag.displayName }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (on) tagAccent.copy(alpha = if (colors.isDark) 0.18f else 0.10f) else colors.inputBg)
                                .border(if (on) 1.2.dp else 0.dp, if (on) tagAccent else Color.Transparent, CircleShape)
                                .clickable { draftTags = if (on) draftTags - tag else draftTags + tag }
                                .padding(horizontal = ManbanSpace.Sm, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(modifier = Modifier.size(5.5.dp).clip(CircleShape).background(tag.source.brandColor()))
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) tagAccent else colors.textPrimary)
                        }
                    }
                }
            }
        }

        // 5. Dual Bottom Capsule Buttons (重置 | 应用)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
        ) {
            Box(
                modifier = Modifier
                    .weight(0.38f)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(colors.inputBg)
                    .clickable {
                        draftSources = enabledSources.ifEmpty { Source.entries.toSet() }
                        draftCats = emptySet()
                        draftTags = emptySet()
                        draftSort = null
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("重置", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            }
            ManbanBeamButton(
                text = "查看结果",
                onClick = {
                    val cleanCats = draftCats.filterTo(mutableSetOf()) { it.source in draftSources }
                    val cleanTags = draftTags.filterTo(mutableSetOf()) { it.source in draftSources }
                    onApply(SearchFilter(draftSources, cleanCats, cleanTags, draftSort))
                },
                height = 42.dp,
                modifier = Modifier.weight(0.62f),
            )
        }
    }
}
