package com.manbansanhe.app.ui.screen.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.ChannelKey
import com.manbansanhe.app.contract.Chapter
import com.manbansanhe.app.contract.DetailIntent
import com.manbansanhe.app.contract.DetailState
import com.manbansanhe.app.contract.DownloadStatus
import com.manbansanhe.app.contract.ExcludeRule
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.ChapterStarStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.UpdateTrackerStore
import com.manbansanhe.app.ui.screen.bookshelf.AssignToCollectionDialog
import com.manbansanhe.app.data.prefs.MAX_CHAPTER_NOTE_LEN
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.components.ChapterRibbonBookmarkIcon
import com.manbansanhe.app.presentation.DetailDirectoryMode
import com.manbansanhe.app.presentation.chapterIdsThroughInOrder
import com.manbansanhe.app.presentation.formatFriendlyError
import com.manbansanhe.app.presentation.formatTagSearchQuery
import com.manbansanhe.app.presentation.parseAuthorNames
import com.manbansanhe.app.presentation.resolveDetailDirectoryMode
import com.manbansanhe.app.data.extras.EhTagTranslator
import com.manbansanhe.app.data.extras.RemoteComment
import com.manbansanhe.app.domain.work.CrossSourceCandidate
import com.manbansanhe.app.domain.work.CrossSourceMatcher
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 1:1 Prototype Comic Detail Screen (matching 18_detail_loaded.png):
 * - Atmospheric blurred cover hero fade + floating circular top buttons (< | 🔍 ☆);
 * - Compact hero (cover without duplicate source badge, title, white author pill, meta chips + copyable ID);
 * - Synopsis (expandable) + namespace-tinted dynamic per-source tags card;
 * - Horizontal source-switcher cards showing own progress vs cross-source mapping (ZERO cross-site hub row);
 * - 2-column Chapter Directory or 4-segment Gallery Page Ranges card with active mint progress bar;
 * - Floating frosted bottom action bar (Live Download/Paused/Export CBZ + dark ink Read CTA).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    state: DetailState,
    settings: Settings?,
    onIntent: (DetailIntent) -> Unit,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    imageLoaderFor: (ChannelKey) -> ImageLoader,
    modifier: Modifier = Modifier,
    onSearchAuthor: (String) -> Unit = {},
    onSearchTag: (query: String, source: Source?, label: String?) -> Unit = { q, _, _ -> onSearchAuthor(q) },
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    val ehDictState by remember(graph) {
        graph?.ehTagTranslator?.state ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val realm = settings?.realm ?: Realm.STANDARD
    val isEx = realm == Realm.EX
    val card = state.card
    val edition = card?.edition
    val collectionsSnapshot by BookshelfCollectionStore.snapshot.collectAsState()
    var assignCollectionOpen by remember { mutableStateOf(false) }
    val detailHaptic = LocalHapticFeedback.current

    // 进入详情页自动消除追更新话红点，并记录本地阅读偏好标签与完本状态
    LaunchedEffect(edition?.id, state.chapters.size, card?.chapterCount) {
        val eid = edition?.id ?: return@LaunchedEffect
        val chCount = maxOf(state.chapters.size, card?.chapterCount ?: 0)
        if (chCount > 0) {
            UpdateTrackerStore.markSeen(eid, chCount)
        }
    }
    LaunchedEffect(edition?.id, state.tags.size, card?.progress?.finished) {
        val eid = edition?.id ?: return@LaunchedEffect
        val src = edition.key.source
        val translator = if (ehDictState?.enabled == true) graph?.ehTagTranslator else null
        val displayTags = state.tags.map { tag ->
            if (src == Source.EH && translator != null) translator.translate(tag.namespace, tag.rawName) else tag.displayName
        }
        ReadingStatsStore.recordWorkOpened(
            editionId = eid,
            displayTags = displayTags,
            finished = card?.progress?.finished == true,
        )
    }
    val editionKeyId = edition?.id ?: -1L
    val source = edition?.key?.source
    val channel = remember(source, realm) {
        source?.let { ChannelKey(it, if (it == Source.EH) realm else Realm.STANDARD) }
    }
    val channelImageLoader = remember(channel, imageLoaderFor) {
        channel?.let { imageLoaderFor(it) }
    }
    val currentRow = state.versions.firstOrNull { it.edition.id == edition?.id }
    val mappedCandidate = currentRow?.mapped?.candidate
    val hasOwnProgress = currentRow?.actual != null
    val isPreviewMapped = !hasOwnProgress && mappedCandidate != null

    var synopsisExpanded by remember(editionKeyId) { mutableStateOf(false) }
    var tagsExpanded by remember(editionKeyId) { mutableStateOf(false) }
    var manageMarks by remember(editionKeyId) { mutableStateOf(false) }
    var starOnlyFilter by remember(editionKeyId) { mutableStateOf(false) }
    var noteEditingChapter by remember(editionKeyId) { mutableStateOf<com.manbansanhe.app.contract.Chapter?>(null) }
    var batchHint by remember(editionKeyId) { mutableStateOf<String?>(null) }
    var clearProgressConfirm by remember(editionKeyId) { mutableStateOf(false) }
    var downloadConfirmOpen by remember(editionKeyId) { mutableStateOf(false) }
    var downloadControlOpen by remember(editionKeyId) { mutableStateOf(false) }
    var deleteHalfDownloadConfirm by remember(editionKeyId) { mutableStateOf(false) }
    var pendingExportEditionId by rememberSaveable { mutableLongStateOf(-1L) }

    val starredChapters by remember(context, editionKeyId) {
        if (editionKeyId > 0L) ChapterStarStore.observeStars(context, editionKeyId)
        else kotlinx.coroutines.flow.flowOf(emptySet())
    }.collectAsState(initial = emptySet())

    val chapterNotes by remember(context, editionKeyId) {
        if (editionKeyId > 0L) ChapterStarStore.observeNotes(context, editionKeyId)
        else kotlinx.coroutines.flow.flowOf(emptyMap())
    }.collectAsState(initial = emptyMap())

    var chaptersReversed by remember(editionKeyId) { mutableStateOf(false) }
    var chaptersAllExpanded by remember(editionKeyId) { mutableStateOf(false) }
    var commentSheetOpen by remember(editionKeyId) { mutableStateOf(false) }
    var commentsLoading by remember(editionKeyId) { mutableStateOf(false) }
    var commentsLoadingMore by remember(editionKeyId) { mutableStateOf(false) }
    var commentPage by remember(editionKeyId) { mutableStateOf(1) }
    var commentsHasMore by remember(editionKeyId) { mutableStateOf(true) }
    var commentsError by remember(editionKeyId) { mutableStateOf<String?>(null) }
    var remoteComments by remember(editionKeyId) { mutableStateOf<List<RemoteComment>?>(null) }
    var commentDraft by remember(editionKeyId) { mutableStateOf("") }
    var commentSubmitting by remember(editionKeyId) { mutableStateOf(false) }
    var commentFeedback by remember(editionKeyId) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var likedCommentIds by remember(editionKeyId) { mutableStateOf<Set<String>>(emptySet()) }
    var commentLikeDeltas by remember(editionKeyId) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val detailListState = rememberLazyListState()

    var sourceSheetOpen by remember(editionKeyId) { mutableStateOf(false) }
    var crossLoading by remember(editionKeyId) { mutableStateOf(false) }
    var crossSearchedOnce by remember(editionKeyId) { mutableStateOf(false) }
    var crossCandidates by remember(editionKeyId) { mutableStateOf<List<CrossSourceCandidate>>(emptyList()) }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        val preview = if (text.length > 18) "${text.take(18)}…" else text
        GlobalFeedbackBus.toast("已复制$label：$preview", FeedbackTone.INFO)
    }

    fun loadCommentsIfNeeded(force: Boolean = false) {
        val key = edition?.key ?: return
        val g = graph ?: return
        if (!force && (remoteComments != null || commentsLoading)) return
        commentsLoading = true
        commentsError = null
        commentPage = 1
        commentsHasMore = key.source != Source.EH
        scope.launch {
            val res = g.sourceExtras.fetchComments(key, page = 1)
            commentsLoading = false
            res.onSuccess { list ->
                remoteComments = list
                commentsHasMore = key.source != Source.EH && list.size >= 10
            }.onFailure { commentsError = it.message ?: "评论加载失败" }
        }
    }

    fun loadMoreComments() {
        val key = edition?.key ?: return
        val g = graph ?: return
        if (key.source == Source.EH || commentsLoadingMore || !commentsHasMore) return
        val nextPage = commentPage + 1
        commentsLoadingMore = true
        scope.launch {
            val res = g.sourceExtras.fetchComments(key, page = nextPage)
            commentsLoadingMore = false
            res.onSuccess { more ->
                if (more.isEmpty()) {
                    commentsHasMore = false
                } else {
                    commentPage = nextPage
                    val existing = remoteComments.orEmpty()
                    val seen = existing.map { it.id }.toHashSet()
                    val appended = more.filter { seen.add(it.id) }
                    remoteComments = existing + appended
                    commentsHasMore = more.size >= 10 && appended.isNotEmpty()
                }
            }.onFailure { err ->
                commentFeedback = false to (err.message ?: "加载更多评论失败")
            }
        }
    }

    fun submitComment() {
        val ed = edition ?: return
        val g = graph ?: return
        if (commentSubmitting) return
        val draft = commentDraft
        commentSubmitting = true
        commentFeedback = null
        scope.launch {
            val res = g.sourceExtras.postComment(ed.id, ed.key, draft)
            commentSubmitting = false
            res.onSuccess { posted ->
                commentDraft = ""
                remoteComments = listOf(posted) + remoteComments.orEmpty()
                commentFeedback = true to "评论已发布并同步至「我的评论」"
            }.onFailure { err ->
                commentFeedback = false to (err.message ?: "评论发布失败")
            }
        }
    }

    fun toggleLikePicaComment(c: RemoteComment) {
        val src = source ?: return
        val g = graph ?: return
        if (src != Source.PICA || c.id.startsWith("local_")) return
        val wasLiked = c.id in likedCommentIds
        val prevDelta = commentLikeDeltas[c.id] ?: 0
        val nextLiked = !wasLiked
        likedCommentIds = if (nextLiked) likedCommentIds + c.id else likedCommentIds - c.id
        commentLikeDeltas = commentLikeDeltas + (c.id to (prevDelta + if (nextLiked) 1 else -1))
        scope.launch {
            g.sourceExtras.likeComment(src, c.id).onFailure { err ->
                // 失败回滚乐观状态
                likedCommentIds = if (wasLiked) likedCommentIds + c.id else likedCommentIds - c.id
                commentLikeDeltas = commentLikeDeltas + (c.id to prevDelta)
                commentFeedback = false to (err.message ?: "点赞失败")
            }
        }
    }

    // 进入详情后静默预拉一次评论数，让底部悬浮 Dock 的评论角标实时展示条数
    LaunchedEffect(editionKeyId) {
        if (edition != null && remoteComments == null && !commentsLoading) {
            loadCommentsIfNeeded(force = false)
        }
    }

    LaunchedEffect(commentFeedback) {
        val fb = commentFeedback
        if (fb != null && fb.first) {
            delay(2600)
            commentFeedback = null
        }
    }

    LaunchedEffect(batchHint) {
        if (batchHint != null) {
            delay(2200)
            batchHint = null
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
        if (edition != null && source != null && channelImageLoader != null) {
            val backdropRequest = remember(edition.cover) {
                ImageRequest.Builder(context)
                    .data(edition.cover)
                    .size(Size(96, 136))
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
            ) {
                AsyncImage(
                    model = backdropRequest,
                    imageLoader = channelImageLoader,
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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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
                            onClick = {
                                val nextFav = !card.favorite
                                onIntent(DetailIntent.Favorite(nextFav))
                                edition?.key?.let { key ->
                                    scope.launch {
                                        graph?.sourceExtras?.pushCloudFavoriteIfEnabled(key, nextFav)
                                    }
                                }
                            },
                            onLongClick = {
                                detailHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!card.favorite) {
                                    onIntent(DetailIntent.Favorite(true))
                                    edition?.key?.let { key ->
                                        scope.launch {
                                            graph?.sourceExtras?.pushCloudFavoriteIfEnabled(key, true)
                                        }
                                    }
                                }
                                assignCollectionOpen = true
                            },
                        )
                    }
                }
            }

            // Main Scrollable Body
            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.loading && card == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ManbanLoader(scene = LoadScene.DETAIL, size = 40.dp, label = "正在加载作品详情")
                        }
                    }
                    state.error != null && card == null -> {
                        val errSummary = remember(state.error) {
                            formatFriendlyError(state.error.message, state.error.source)
                        }
                        var lastErrSig by rememberSaveable { mutableStateOf("") }
                        val errSig = "${state.error.source?.name}:${state.error.message}"
                        LaunchedEffect(errSig) {
                            if (errSig != lastErrSig) {
                                lastErrSig = errSig
                                GlobalFeedbackBus.alert(
                                    title = errSummary.title,
                                    message = errSummary.dialogMessage,
                                    tone = if (errSummary.isNetworkIssue) FeedbackTone.WARNING else FeedbackTone.DANGER,
                                    confirmLabel = "知道了",
                                    actionLabel = "重新加载",
                                    onAction = {
                                        lastErrSig = ""
                                        onIntent(DetailIntent.Retry)
                                    },
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = errSummary.title,
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = errSummary.toastMessage,
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable {
                                        lastErrSig = ""
                                        onIntent(DetailIntent.Retry)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 9.dp),
                            ) {
                                Text("重新加载", color = colors.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    card != null && edition != null && source != null && channelImageLoader != null -> {
                        val sourceAccent = source.brandColor(isEx)
                        val directoryMode = resolveDetailDirectoryMode(
                            loading = state.loading,
                            loadedChapterCount = state.chapters.size,
                            declaredChapterCount = card.chapterCount,
                        )
                        val isMultiSeries = directoryMode == DetailDirectoryMode.MULTI_CHAPTER_SERIES
                        val orderedChapters = remember(state.chapters, chaptersReversed, starOnlyFilter, starredChapters, chapterNotes) {
                            val base = if (chaptersReversed) state.chapters.reversed() else state.chapters
                            if (starOnlyFilter) {
                                base.filter { it.chapterId in starredChapters || !chapterNotes[it.chapterId].isNullOrBlank() }
                            } else {
                                base
                            }
                        }
                        val collapsedLimit = 14
                        val hasDirectoryFooter = isMultiSeries && orderedChapters.size > collapsedLimit
                        val needsCollapse = hasDirectoryFooter && !chaptersAllExpanded
                        val visibleChapters = if (needsCollapse) orderedChapters.take(collapsedLimit) else orderedChapters
                        val chapterRows = remember(visibleChapters) { visibleChapters.chunked(2) }
                        val hasChapterRows = isMultiSeries && orderedChapters.isNotEmpty()

                        LazyColumn(
                            state = detailListState,
                            contentPadding = PaddingValues(
                                start = ManbanSpace.PageHorizontal,
                                end = ManbanSpace.PageHorizontal,
                                top = ManbanSpace.Xxs,
                                bottom = 116.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            // 1. Compact Hero（作者双段胶囊：左点搜作者 / 右点一键复制）
                            item(key = "hero", contentType = "hero") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = ManbanSpace.Md),
                                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    val heroCoverShape = RoundedCornerShape(ManbanRadius.Sm)
                                    val heroCoverRequest = remember(edition.cover) {
                                        ImageRequest.Builder(context)
                                            .data(edition.cover)
                                            .size(Size(420, 590))
                                            .precision(Precision.INEXACT)
                                            .crossfade(false)
                                            .build()
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(106.dp)
                                            .aspectRatio(0.71f)
                                            .clip(heroCoverShape)
                                            .background(colors.inputBg)
                                            .border(1.dp, colors.cardBorder, heroCoverShape),
                                    ) {
                                        AsyncImage(
                                            model = heroCoverRequest,
                                            imageLoader = channelImageLoader,
                                            contentDescription = card.work.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        val badgeChapterCount = maxOf(state.chapters.size, card.chapterCount)
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xB80F172A))
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = when {
                                                    badgeChapterCount > 1 -> "$badgeChapterCount 话"
                                                    totalPages > 0 -> "$totalPages 页"
                                                    else -> "已完结"
                                                },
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

                                        // 作者名称格式化 + 双段胶囊（左点站内搜作者 / 右点一键复制）
                                        val parsedAuthors = remember(card.work.author) {
                                            parseAuthorNames(card.work.author)
                                        }
                                        if (parsedAuthors.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.cardSolid)
                                                    .border(1.dp, colors.cardBorder, CircleShape)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = "✎ 未知作者",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textMuted,
                                                )
                                            }
                                        } else {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                parsedAuthors.forEach { authorName ->
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(colors.cardSolid)
                                                            .border(1.dp, colors.cardBorder, CircleShape),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .clickable { onSearchAuthor(authorName) }
                                                                .padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            Text("✎", fontSize = 11.sp, color = sourceAccent, fontWeight = FontWeight.Bold)
                                                            Text(
                                                                text = authorName,
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.textPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.widthIn(max = 132.dp),
                                                            )
                                                            Text("搜", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .width(0.75.dp)
                                                                .height(14.dp)
                                                                .background(colors.divider),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .clickable { copyToClipboard("作者", authorName) }
                                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = "复制",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = colors.textSecondary,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Meta pills: 话数/页数 + 一键复制番号
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            val metaText = when {
                                                state.chapters.size > 1 -> "共 ${state.chapters.size} 话"
                                                totalPages > 0 -> "共 $totalPages 页"
                                                else -> null
                                            }
                                            if (metaText != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (colors.isDark) Color(0x1EFFFFFF) else Color(0x140F172A))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                ) {
                                                    Text(
                                                        text = metaText,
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
                                                    .clickable { copyToClipboard("番号", codeText) }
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

                            // 2. Compact Synopsis + Dynamic Tags Card
                            item(key = "intro_tags", contentType = "intro_tags") {
                                Box(modifier = Modifier.padding(bottom = ManbanSpace.Md)) {
                                DetailSurfaceCard {
                                    val syn = edition.synopsis?.takeIf { it.isNotBlank() } ?: "暂无简介"
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.clickable { synopsisExpanded = !synopsisExpanded }) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = syn,
                                                    fontSize = 13.sp,
                                                    lineHeight = 20.sp,
                                                    color = colors.textSecondary,
                                                    maxLines = if (synopsisExpanded) Int.MAX_VALUE else 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (syn.length > 48) {
                                                    Text(
                                                        text = if (synopsisExpanded) "收起" else "展开",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textPrimary,
                                                        modifier = Modifier.align(Alignment.End),
                                                    )
                                                }
                                            }
                                        }
                                        if (state.tags.isNotEmpty()) {
                                            var longPressedTag by remember { mutableStateOf<Pair<TagRef, String>?>(null) }
                                            DynamicTagsBlock(
                                                source = source,
                                                tags = state.tags,
                                                expanded = tagsExpanded,
                                                ehTranslator = if (ehDictState?.enabled == true) graph?.ehTagTranslator else null,
                                                onToggleExpand = { tagsExpanded = !tagsExpanded },
                                                onTapTag = { tag, displayLabel ->
                                                    onSearchTag(formatTagSearchQuery(tag), source, displayLabel)
                                                },
                                                onLongPressTag = { tag, displayLabel ->
                                                    longPressedTag = tag to displayLabel
                                                },
                                            )
                                            longPressedTag?.let { (tag, displayLabel) ->
                                                DetailTagActionDialog(
                                                    source = source,
                                                    tag = tag,
                                                    displayLabel = displayLabel,
                                                    onDismiss = { longPressedTag = null },
                                                    onSearchCurrentSource = {
                                                        longPressedTag = null
                                                        onSearchTag(formatTagSearchQuery(tag), source, displayLabel)
                                                    },
                                                    onSearchAllSources = {
                                                        longPressedTag = null
                                                        onSearchTag(displayLabel, null, displayLabel)
                                                    },
                                                    onCopy = {
                                                        longPressedTag = null
                                                        copyToClipboard("标签", displayLabel)
                                                    },
                                                    onExclude = {
                                                        longPressedTag = null
                                                        scope.launch {
                                                            // 无命名空间标签（JM / 哔咔）默认建全站排除规则，带 E 站命名空间的标签绑定 EH
                                                            val ruleSource = if (tag.namespace != null) source else null
                                                            runCatching {
                                                                graph?.catalog?.put(
                                                                    ExcludeRule(
                                                                        id = 0L,
                                                                        source = ruleSource,
                                                                        namespace = tag.namespace,
                                                                        rawName = tag.rawName,
                                                                        enabled = true,
                                                                    ),
                                                                )
                                                            }.onSuccess {
                                                                val scopeText = if (ruleSource == null) "全站标签排除" else "标签排除"
                                                                GlobalFeedbackBus.toast(
                                                                    "已加入$scopeText：$displayLabel",
                                                                    FeedbackTone.SUCCESS,
                                                                )
                                                            }.onFailure {
                                                                GlobalFeedbackBus.toast(
                                                                    "添加标签排除失败，请重试",
                                                                    FeedbackTone.DANGER,
                                                                )
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                }
                            }

                            // 3. 专注章节目录卡（移除中间换源卡与评论卡，首屏大幅上提！）
                            item(key = "directory_header", contentType = "directory_header") {
                                    when (directoryMode) {
                                        DetailDirectoryMode.LOADING_SERIES -> {
                                            DetailSurfaceCard {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 12.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    ManbanLoader(scene = LoadScene.DETAIL, size = 24.dp)
                                                    Text(
                                                        text = "正在加载章节目录（预计 ${card.chapterCount} 话）…",
                                                        fontSize = 12.5.sp,
                                                        color = colors.textSecondary,
                                                    )
                                                }
                                            }
                                        }
                                        DetailDirectoryMode.MISSING_SERIES_CHAPTERS -> {
                                            DetailSurfaceCard {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        ) {
                                                            Text(
                                                                text = "章节目录",
                                                                fontSize = 15.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = colors.textPrimary,
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(CircleShape)
                                                                    .background(BrandColors.Danger.copy(alpha = 0.14f))
                                                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                                            ) {
                                                                Text(
                                                                    text = "共 ${card.chapterCount} 话 · 未拉全",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = BrandColors.Danger,
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = "该作品为多话长篇，但本次未能拉取到章节列表（可能网络波动或分流超时）。",
                                                        fontSize = 12.5.sp,
                                                        lineHeight = 18.sp,
                                                        color = colors.textSecondary,
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(sourceAccent)
                                                            .clickable { onIntent(DetailIntent.Retry) }
                                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                                    ) {
                                                        Text(
                                                            text = "重新加载章节目录",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        DetailDirectoryMode.SINGLE_GALLERY -> {
                                            DetailSurfaceCard {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                // 短篇/单话：与长篇统一卡片结构，展示 1 个单话章节 + 精确页码阅读进度条
                                                val curActual = currentRow?.actual
                                                val curPage1 = (curActual?.anchor?.pageIndex ?: mappedCandidate?.pageIndex ?: -1) + 1
                                                val singleCh = state.chapters.firstOrNull()
                                                val singleChId = singleCh?.chapterId
                                                val isFinished = curActual?.finished == true
                                                val hasStarted = curActual != null && (isFinished || curPage1 > 0)
                                                val progressFraction = when {
                                                    isFinished -> 1f
                                                    curActual != null && totalPages > 0 -> (curPage1.toFloat() / totalPages.toFloat()).coerceIn(0.04f, 1f)
                                                    else -> 0f
                                                }
                                                val progressSubtitle = when {
                                                    isFinished && totalPages > 0 -> "✓ 已读完 · 共 $totalPages 页"
                                                    isFinished -> "✓ 已读完"
                                                    curActual != null && totalPages > 0 -> {
                                                        val pct = ((curPage1 * 100) / totalPages).coerceIn(1, 100)
                                                        "已读至第 $curPage1 / $totalPages 页 · $pct%"
                                                    }
                                                    curActual != null -> "已读至第 $curPage1 页"
                                                    totalPages > 0 -> "未开始阅读 · 共 $totalPages 页"
                                                    else -> "点击开始阅读"
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Text(
                                                            text = "章节目录",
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
                                                                text = "单话全本",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.textSecondary,
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = if (isFinished) "清除进度" else "标为已读",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isFinished) BrandColors.Danger else sourceAccent,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable {
                                                                if (isFinished) {
                                                                    clearProgressConfirm = true
                                                                } else {
                                                                    val g = graph ?: return@clickable
                                                                    scope.launch {
                                                                        runCatching {
                                                                            g.library.markSingleGalleryFinished(
                                                                                editionId = edition.id,
                                                                                chapterId = singleChId,
                                                                                lastPageIndex = (totalPages - 1).coerceAtLeast(0),
                                                                                mode = settings?.reader?.mode ?: ReadingMode.WEBTOON,
                                                                            )
                                                                        }.onSuccess { GlobalFeedbackBus.toast("已标为全本读完", FeedbackTone.SUCCESS) }
                                                                    }
                                                                }
                                                            }
                                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                                    )
                                                }

                                                val tileShape = RoundedCornerShape(16.dp)
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(tileShape)
                                                        .background(
                                                            if (hasStarted) sourceAccent.copy(alpha = if (colors.isDark) 0.16f else 0.09f) else colors.inputBg,
                                                        )
                                                        .border(
                                                            width = if (hasStarted) 1.1.dp else 1.dp,
                                                            color = if (hasStarted) sourceAccent.copy(alpha = 0.45f) else colors.divider,
                                                            shape = tileShape,
                                                        )
                                                        .clickable {
                                                            onIntent(DetailIntent.Read(chapterId = singleChId, preview = isPreviewMapped))
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                                        ) {
                                                            Text(
                                                                text = singleCh?.title?.takeIf { it.isNotBlank() } ?: "全一话 · 正文",
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (hasStarted) sourceAccent else colors.textPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = progressSubtitle,
                                                                fontSize = 12.sp,
                                                                color = colors.textSecondary,
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(
                                                                    when {
                                                                        isFinished -> BrandColors.Eh
                                                                        hasStarted -> sourceAccent
                                                                        else -> colors.cardBorder
                                                                    },
                                                                )
                                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                                        ) {
                                                            Text(
                                                                text = when {
                                                                    isFinished -> "✓ 已读"
                                                                    hasStarted -> "P.$curPage1"
                                                                    else -> "未读"
                                                                },
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (hasStarted) Color.White else colors.textSecondary,
                                                            )
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(6.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (colors.isDark) Color(0x22FFFFFF) else Color(0x160F172A),
                                                            ),
                                                    ) {
                                                        if (progressFraction > 0f) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxHeight()
                                                                    .fillMaxWidth(progressFraction)
                                                                    .clip(CircleShape)
                                                                    .background(if (isFinished) BrandColors.Eh else sourceAccent),
                                                            )
                                                        }
                                                    }
                                                }
                                                }
                                            }
                                        }
                                        else -> {
                                                // 长篇多话：已读标记 + 长按章节收藏星芒/写备注 + 只看星标/备注筛选
                                                val readCount = remember(state.chapters, state.marks) {
                                                    state.chapters.count { state.marks[it.chapterId] == true }
                                                }
                                                val markedCount = remember(state.chapters, starredChapters, chapterNotes) {
                                                    state.chapters.count { ch ->
                                                        ch.chapterId in starredChapters || !chapterNotes[ch.chapterId].isNullOrBlank()
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(if (hasChapterRows) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else RoundedCornerShape(16.dp))
                                                        .background(colors.cardSolid)
                                                        .directorySegmentBorder(colors.cardBorder, if (hasChapterRows) CardSegmentEdge.TOP else CardSegmentEdge.FULL, 16.dp)
                                                        .padding(
                                                            start = 16.dp,
                                                            end = 16.dp,
                                                            top = 16.dp,
                                                            bottom = if (hasChapterRows) 6.dp else 16.dp,
                                                        ),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Text(
                                                            text = "章节目录",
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
                                                                text = "已读 $readCount/${state.chapters.size}",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.textSecondary,
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        val ribbonAccent = if (colors.isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
                                                        Row(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (starOnlyFilter) ribbonAccent.copy(alpha = if (colors.isDark) 0.20f else 0.11f) else colors.inputBg,
                                                                )
                                                                .border(
                                                                    width = if (starOnlyFilter) 1.dp else 0.dp,
                                                                    color = if (starOnlyFilter) ribbonAccent.copy(alpha = 0.50f) else Color.Transparent,
                                                                    shape = CircleShape,
                                                                )
                                                                .clickable { starOnlyFilter = !starOnlyFilter }
                                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            ChapterRibbonBookmarkIcon(
                                                                marked = starOnlyFilter || markedCount > 0,
                                                                size = 13.dp,
                                                                inactiveTint = colors.textSecondary,
                                                            )
                                                            Text(
                                                                text = "$markedCount",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (starOnlyFilter) ribbonAccent else colors.textSecondary,
                                                            )
                                                        }
                                                        if (state.chapters.size > 4) {
                                                            Text(
                                                                text = if (chaptersReversed) "倒序↓" else "正序↑",
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.textSecondary,
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .clickable { chaptersReversed = !chaptersReversed }
                                                                    .padding(horizontal = 5.dp, vertical = 3.dp),
                                                            )
                                                        }
                                                        Text(
                                                            text = if (manageMarks) "完成" else "标已读",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (colors.isMonochrome) colors.textPrimary else sourceAccent,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable {
                                                                    manageMarks = !manageMarks
                                                                    if (!manageMarks) batchHint = null
                                                                }
                                                                .padding(horizontal = 5.dp, vertical = 3.dp),
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = batchHint ?: if (manageMarks) {
                                                        "轻点章节切换已读 · 长按可夹丝带书签或写章节备注"
                                                    } else {
                                                        "长按任意章节可夹丝带书签或写章节备注"
                                                    },
                                                    fontSize = 11.sp,
                                                    fontWeight = if (batchHint != null) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (batchHint != null) colors.textPrimary else colors.textMuted,
                                                )

                                                if (manageMarks) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        val allChapterIds = state.chapters.sortedBy { it.ordinal }.map { it.chapterId }
                                                        DetailMarkActionChip("全部已读", sourceAccent, enabled = allChapterIds.isNotEmpty() && graph != null) {
                                                            scope.launch {
                                                                runCatching {
                                                                    graph?.library?.markChaptersBatch(edition.id, allChapterIds, true)
                                                                }.onSuccess {
                                                                    batchHint = "已将全部 ${allChapterIds.size} 话标为已读"
                                                                }.onFailure {
                                                                    batchHint = "批量标记失败，请重试"
                                                                }
                                                            }
                                                        }
                                                        DetailMarkActionChip("全部未读", sourceAccent, enabled = allChapterIds.isNotEmpty() && graph != null) {
                                                            scope.launch {
                                                                runCatching {
                                                                    graph?.library?.markChaptersBatch(edition.id, allChapterIds, false)
                                                                }.onSuccess {
                                                                    batchHint = "已全部标为未读"
                                                                }.onFailure {
                                                                    batchHint = "批量标记失败，请重试"
                                                                }
                                                            }
                                                        }
                                                        DetailMarkActionChip("清除进度", BrandColors.Danger, enabled = graph != null) {
                                                            clearProgressConfirm = true
                                                        }
                                                    }
                                                }

                                                if (orderedChapters.isEmpty()) {
                                                    Text(
                                                        text = "还没有夹书签或备注过的章节，长按任意章节即可标记",
                                                        fontSize = 12.5.sp,
                                                        color = colors.textMuted,
                                                        modifier = Modifier.padding(vertical = 16.dp),
                                                    )
                                                }
                                                }
                                        }
                                    }
                            }
                            if (hasChapterRows) {
                                items(
                                    items = chapterRows,
                                    key = { row -> "ch_row_" + row.joinToString("|") { it.chapterId } },
                                    contentType = { "chapter_row" },
                                ) { rowChapters ->
                                    val isLastRow = rowChapters === chapterRows.last()
                                    val isBottomSegment = isLastRow && !hasDirectoryFooter
                                    val rowShape = if (isBottomSegment) {
                                        RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                                    } else {
                                        RoundedCornerShape(0.dp)
                                    }
                                    val rowEdge = if (isBottomSegment) CardSegmentEdge.BOTTOM else CardSegmentEdge.MIDDLE
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(rowShape)
                                            .background(colors.cardSolid)
                                            .directorySegmentBorder(colors.cardBorder, rowEdge, 16.dp)
                                            .padding(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = 4.dp,
                                                bottom = if (isBottomSegment) 16.dp else 4.dp,
                                            ),
                                    ) {
                                        ChapterDirectoryRow(
                                            rowChapters = rowChapters,
                                            marks = state.marks,
                                            starredChapters = starredChapters,
                                            chapterNotes = chapterNotes,
                                            currentAnchorChapterId = currentRow?.actual?.anchor?.chapterId,
                                            currentPageIndex = currentRow?.actual?.anchor?.pageIndex ?: 0,
                                            hasOwnProgress = hasOwnProgress,
                                            mappedChapterId = mappedCandidate?.chapterId,
                                            sourceAccent = sourceAccent,
                                            manageMarks = manageMarks,
                                            onToggleMark = { id, read -> onIntent(DetailIntent.Mark(id, read)) },
                                            onRead = { id, preview -> onIntent(DetailIntent.Read(chapterId = id, preview = preview)) },
                                            onLongClick = { noteEditingChapter = it },
                                        )
                                    }
                                }
                            }
                            if (hasDirectoryFooter) {
                                item(key = "directory_footer", contentType = "directory_footer") {
                                    val footerShape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(footerShape)
                                            .background(colors.cardSolid)
                                            .directorySegmentBorder(colors.cardBorder, CardSegmentEdge.BOTTOM, 16.dp)
                                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.inputBg)
                                                .clickable { chaptersAllExpanded = !chaptersAllExpanded }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (chaptersAllExpanded) "收起长目录 ▴" else "展开全部 ${orderedChapters.size} 话 ▾",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = sourceAccent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Uiverse 风格：底部渐变柔光护底 + 四合一悬浮液态玻璃 Dock（换源⇄ | 评论💬 | 缓存↓ | 续读▶）
        if (card != null && edition != null && source != null) {
            val sourceAccent = source.brandColor(isEx)
            val task = state.task
            val isOfflineReady = card.offline || task?.status == DownloadStatus.COMPLETED
            val downloadShortLabel = when {
                state.exporting -> "导出"
                isOfflineReady -> "CBZ"
                task == null -> "缓存"
                task.status == DownloadStatus.REMOVING -> "清理"
                task.status == DownloadStatus.FAILED -> "重试"
                task.status == DownloadStatus.PAUSED -> "暂停"
                else -> task.total?.takeIf { it > 0 }?.let { "${(task.done * 100 / it)}%" } ?: "中"
            }
            val downloadIcon = when {
                isOfflineReady -> ManbanIconKey.EXPORT
                task?.status == DownloadStatus.PAUSED -> ManbanIconKey.PLAY
                else -> ManbanIconKey.DOWNLOAD
            }
            val downloadEnabled = !state.exporting && task?.status != DownloadStatus.REMOVING

            val curActual = currentRow?.actual
            val readCta = when {
                curActual?.finished == true -> "重温全本"
                curActual != null -> {
                    val page = curActual.anchor.pageIndex + 1
                    val matchedCh = curActual.anchor.chapterId?.let { chId ->
                        state.chapters.firstOrNull { it.chapterId == chId }
                    }
                    if (state.chapters.size > 1 && matchedCh != null) {
                        "续读 · ${matchedCh.title.take(7)} P.$page"
                    } else if (totalPages > 0) {
                        "续读 · P.$page/$totalPages"
                    } else {
                        "续读 · 第 $page 页"
                    }
                }
                isPreviewMapped -> "预览 · P.${(mappedCandidate?.pageIndex ?: 0) + 1}"
                else -> "开始阅读"
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to colors.screenBg.copy(alpha = 0f),
                            0.48f to colors.screenBg.copy(alpha = 0.78f),
                            1.0f to colors.screenBg,
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                val dockGlass = Brush.verticalGradient(
                    if (colors.isDark) {
                        listOf(Color(0xE0212A3E), Color(0xD6131926))
                    } else {
                        listOf(Color(0xEBFFFFFF), Color(0xD6F6F8FC))
                    },
                )
                val dockRim = Brush.verticalGradient(
                    if (colors.isDark) {
                        listOf(Color(0x38FFFFFF), Color(0x14FFFFFF))
                    } else {
                        listOf(Color(0xF5FFFFFF), Color(0x180F172A))
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (colors.isDark) 18.dp else 14.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.16f),
                            spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.60f else 0.20f),
                        )
                        .clip(CircleShape)
                        .background(dockGlass)
                        .border(1.dp, dockRim, CircleShape)
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 1. 换源快捷舱
                    DetailDockCircleAction(
                        icon = ManbanIconKey.SWITCH_SOURCE,
                        label = "换源",
                        badgeCount = state.versions.size.takeIf { it > 1 },
                        badgeColor = sourceAccent,
                        tint = colors.textPrimary,
                        onClick = { sourceSheetOpen = true },
                    )
                    // 2. 评论快捷舱
                    DetailDockCircleAction(
                        icon = ManbanIconKey.COMMENTS,
                        label = "评论",
                        badgeCount = remoteComments?.size?.takeIf { it > 0 },
                        badgeColor = sourceAccent,
                        tint = colors.textPrimary,
                        onClick = {
                            commentSheetOpen = true
                            loadCommentsIfNeeded(force = false)
                        },
                    )
                    // 3. 缓存 / 导出 CBZ 快捷舱（未下载先弹二次确认；下载中/暂停中弹暂停/继续/删除控制框）
                    DetailDockCircleAction(
                        icon = downloadIcon,
                        label = downloadShortLabel,
                        badgeCount = null,
                        badgeColor = BrandColors.Eh,
                        tint = if (isOfflineReady) BrandColors.Eh else colors.textPrimary,
                        enabled = downloadEnabled,
                        onClick = {
                            when {
                                isOfflineReady -> {
                                    pendingExportEditionId = edition.id
                                    val safeName = card.work.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "comic_${edition.id}" }
                                    cbzLauncher.launch("$safeName.cbz")
                                }
                                task == null -> downloadConfirmOpen = true
                                else -> downloadControlOpen = true
                            }
                        },
                    )

                    // 竖向极细分割线
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(if (colors.isDark) Color(0x26FFFFFF) else Color(0x1A0F172A)),
                    )

                    // 4. 右侧弹性主阅读胶囊
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .shadow(
                                elevation = 6.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.22f),
                                spotColor = Color.Black.copy(alpha = 0.24f),
                            )
                            .clip(CircleShape)
                            .background(colors.pillActiveBg)
                            .clickable {
                                val targetCh = currentRow?.actual?.anchor?.chapterId ?: mappedCandidate?.chapterId
                                onIntent(DetailIntent.Read(chapterId = targetCh, preview = isPreviewMapped))
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.PLAY, colors.pillActiveText, size = 13.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = readCta,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.pillActiveText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    DetailDialogsOverlay(
        card = card,
        edition = edition,
        task = state.task,
        chapterCount = state.chapters.size,
        totalPages = totalPages,
        downloadConfirmOpen = downloadConfirmOpen,
        downloadControlOpen = downloadControlOpen,
        deleteHalfDownloadConfirm = deleteHalfDownloadConfirm,
        clearProgressConfirm = clearProgressConfirm,
        onDismissDownloadConfirm = { downloadConfirmOpen = false },
        onConfirmDownload = {
            downloadConfirmOpen = false
            onIntent(DetailIntent.Download)
            GlobalFeedbackBus.toast("已加入离线下载队列", FeedbackTone.SUCCESS)
        },
        onDismissDownloadControl = { downloadControlOpen = false },
        onPauseOrResume = { taskObj, pause ->
            downloadControlOpen = false
            val g = graph ?: return@DetailDialogsOverlay
            scope.launch {
                runCatching {
                    if (pause) {
                        g.downloads.pause(taskObj.id)
                        GlobalFeedbackBus.toast("已暂停下载", FeedbackTone.INFO)
                    } else {
                        g.downloads.resume(taskObj.id)
                        GlobalFeedbackBus.toast("已继续下载", FeedbackTone.SUCCESS)
                    }
                }
            }
        },
        onRequestDeleteHalfDownload = {
            downloadControlOpen = false
            deleteHalfDownloadConfirm = true
        },
        onDismissDeleteHalfDownload = { deleteHalfDownloadConfirm = false },
        onConfirmDeleteHalfDownload = { eid ->
            deleteHalfDownloadConfirm = false
            val g = graph ?: return@DetailDialogsOverlay
            scope.launch {
                runCatching { g.downloads.remove(setOf(eid)) }
                    .onSuccess { GlobalFeedbackBus.toast("已停止下载并清理已缓存文件", FeedbackTone.SUCCESS) }
                    .onFailure {
                        GlobalFeedbackBus.alert(
                            title = "删除失败",
                            message = "删除下载任务失败，请稍后重试。",
                            tone = FeedbackTone.DANGER,
                        )
                    }
            }
        },
        onDismissClearProgress = { clearProgressConfirm = false },
        onConfirmClearProgress = { eid ->
            clearProgressConfirm = false
            val g = graph ?: return@DetailDialogsOverlay
            scope.launch {
                runCatching { g.library.clearReadingMemory(eid) }
                    .onSuccess { GlobalFeedbackBus.toast("已清除阅读进度与全部已读标记", FeedbackTone.SUCCESS) }
                    .onFailure {
                        GlobalFeedbackBus.alert(
                            title = "清除失败",
                            message = "清除进度失败，请稍后重试。",
                            tone = FeedbackTone.DANGER,
                        )
                    }
            }
        },
    )

    // 长按收藏按钮弹出的「收入自定义书单」弹窗
    if (assignCollectionOpen && edition != null) {
        AssignToCollectionDialog(
            title = "收入自定义书单",
            collections = collectionsSnapshot.collections,
            initialSelectedIds = BookshelfCollectionStore.collectionsForEdition(edition.id),
            onDismiss = { assignCollectionOpen = false },
            onConfirm = { pickedIds ->
                BookshelfCollectionStore.setEditionCollections(edition.id, pickedIds)
                assignCollectionOpen = false
                GlobalFeedbackBus.toast("已更新该作品的书单分类", FeedbackTone.SUCCESS)
            },
        )
    }

    // 长按章节弹出的「液态玻璃星标收藏与备注弹窗」
    val editingChapter = noteEditingChapter
    if (editingChapter != null && edition != null && source != null) {
        ChapterStarNoteSheet(
            chapterTitle = editingChapter.title,
            chapterSubtitle = editingChapter.pageCount?.let { "共 $it 页" } ?: "长篇分话",
            initialStarred = editingChapter.chapterId in starredChapters,
            initialNote = chapterNotes[editingChapter.chapterId].orEmpty(),
            accent = source.brandColor(isEx),
            onToggleStar = {
                val nowStarred = ChapterStarStore.toggleStar(context, edition.id, editingChapter.chapterId)
                GlobalFeedbackBus.toast(
                    if (nowStarred) "已夹丝带书签：${editingChapter.title}" else "已取下书签：${editingChapter.title}",
                    if (nowStarred) FeedbackTone.SUCCESS else FeedbackTone.INFO,
                )
            },
            onSaveNote = { raw ->
                val saved = ChapterStarStore.setNote(context, edition.id, editingChapter.chapterId, raw)
                noteEditingChapter = null
                GlobalFeedbackBus.toast(
                    if (saved != null) "已保存章节备注：$saved" else "已清空章节备注",
                    FeedbackTone.SUCCESS,
                )
            },
            onDismiss = { noteEditingChapter = null },
        )
    }

    // 抽屉 A：全高液态玻璃评论抽屉（支持发评、点赞、一键/长按复制评论、加载更多）
    if (commentSheetOpen && card != null && edition != null && source != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sourceAccent = source.brandColor(isEx)
        ModalBottomSheet(
            onDismissRequest = { commentSheetOpen = false },
            sheetState = sheetState,
            containerColor = colors.glassStrong,
        ) {
            DetailCommentsModalSheetContent(
                source = source,
                sourceAccent = sourceAccent,
                comments = remoteComments,
                loading = commentsLoading,
                loadingMore = commentsLoadingMore,
                hasMore = commentsHasMore,
                error = commentsError,
                draft = commentDraft,
                submitting = commentSubmitting,
                feedback = commentFeedback,
                likedIds = likedCommentIds,
                likeDeltas = commentLikeDeltas,
                onDraftChange = { commentDraft = it },
                onSubmit = ::submitComment,
                onRefresh = { loadCommentsIfNeeded(force = true) },
                onLoadMore = ::loadMoreComments,
                onToggleLike = ::toggleLikePicaComment,
                onCopyComment = { text -> copyToClipboard("评论", text) },
                onClose = { commentSheetOpen = false },
            )
        }
    }

    // 抽屉 B：换源与全站找同本液态玻璃抽屉
    if (sourceSheetOpen && card != null && edition != null && source != null) {
        val sourceAccent = source.brandColor(isEx)
        val orderedVersions = remember(state.versions, edition.id) {
            state.versions.sortedBy { if (it.edition.id == edition.id) 0 else 1 }
        }
        ModalBottomSheet(
            onDismissRequest = { sourceSheetOpen = false },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("换源与全站找同本", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.inputBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text("${state.versions.size} 源", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.inputBg)
                            .clickable { sourceSheetOpen = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 14.dp)
                    }
                }

                Text("已关联来源（点击切换）", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    orderedVersions.forEach { row ->
                        val active = row.edition.id == edition.id
                        val rowSrc = row.edition.key.source
                        val rowBrand = rowSrc.brandColor(isEx)
                        val rowMeta = when {
                            row.actual != null -> {
                                val p = row.actual.anchor.pageIndex + 1
                                if (row.actual.finished) "✓ 已读完" else "当前进度 · 第 $p 页"
                            }
                            row.mapped?.candidate != null -> "已映射进度 · 预览第 ${row.mapped.candidate.pageIndex + 1} 页"
                            active && state.chapters.size > 1 -> "共 ${state.chapters.size} 话"
                            active && totalPages > 0 -> "共 $totalPages 页"
                            else -> "已关联，点击切换"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) rowBrand.copy(alpha = if (colors.isDark) 0.20f else 0.11f) else colors.inputBg)
                                .border(
                                    width = if (active) 1.2.dp else 0.75.dp,
                                    color = if (active) rowBrand.copy(alpha = 0.55f) else colors.cardBorder,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable {
                                    sourceSheetOpen = false
                                    if (!active) onIntent(DetailIntent.Select(row.edition.id))
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(rowBrand))
                                    Text(
                                        text = if (rowSrc == Source.EH && isEx) "Ex站" else rowSrc.shortNameZh(),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) rowBrand else colors.textPrimary,
                                    )
                                    if (active) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(rowBrand)
                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                        ) {
                                            Text("当前", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                                Text(rowMeta, fontSize = 11.5.sp, color = colors.textSecondary)
                            }
                            Text(
                                text = if (active) "使用中" else "切换 ›",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) rowBrand else colors.textMuted,
                            )
                        }
                    }
                }

                // 一键全站并发找同本按钮
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(sourceAccent.copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                        .border(1.dp, sourceAccent.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
                        .clickable(enabled = !crossLoading) {
                            val g = graph ?: return@clickable
                            crossLoading = true
                            crossSearchedOnce = true
                            crossCandidates = emptyList()
                            scope.launch {
                                crossCandidates = CrossSourceMatcher.searchOtherSources(
                                    currentSource = source,
                                    rawTitle = card.work.title,
                                    configStore = g.configStore,
                                    realJm = g.realJmSource,
                                    realPica = g.realPicaSource,
                                    realEh = g.realEhSource,
                                )
                                crossLoading = false
                            }
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ManbanGlyph(ManbanIconKey.SWITCH_SOURCE, sourceAccent, size = 14.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (crossLoading) "正在另外两站并发检索同本…" else "全站并发检索更多同本（JM / 哔咔 / E站）",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = sourceAccent,
                    )
                }

                if (crossLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanLoader(scene = LoadScene.SEARCH, size = 32.dp, label = "检索中…")
                    }
                } else if (crossSearchedOnce) {
                    if (crossCandidates.isEmpty()) {
                        Text(
                            text = "另外两站暂未找到匹配作品，可尝试通过搜索页手动精搜。",
                            fontSize = 12.5.sp,
                            color = colors.textMuted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = crossCandidates,
                                key = { "${it.item.key.source}:${it.item.key.remoteId}" },
                                contentType = { "cross_source_candidate" },
                            ) { cand ->
                                val cSrc = cand.item.key.source
                                val cBrand = cSrc.brandColor(isEx)
                                val cChannel = remember(cSrc, realm) {
                                    ChannelKey(cSrc, if (cSrc == Source.EH) realm else Realm.STANDARD)
                                }
                                val cImageLoader = remember(cChannel, imageLoaderFor) { imageLoaderFor(cChannel) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.cardSolid)
                                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            val g = graph ?: return@clickable
                                            sourceSheetOpen = false
                                            scope.launch {
                                                runCatching {
                                                    val linked = g.catalog.linkCrossSourceCandidate(edition.key, cand.item)
                                                    GlobalFeedbackBus.toast("已关联 ${cSrc.shortNameZh()} 版本并切换", FeedbackTone.SUCCESS)
                                                    onIntent(DetailIntent.Select(linked.id))
                                                }.onFailure { err ->
                                                    GlobalFeedbackBus.alert(
                                                        title = "换源关联失败",
                                                        message = err.message ?: "关联失败，请稍后重试。",
                                                        tone = FeedbackTone.DANGER,
                                                    )
                                                }
                                            }
                                        }
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val candCoverReq = remember(context, cand.item.cover) {
                                        ImageRequest.Builder(context)
                                            .data(cand.item.cover)
                                            .size(Size(140, 196))
                                            .precision(Precision.INEXACT)
                                            .crossfade(false)
                                            .memoryCacheKey(cand.item.cover?.let { "$it@140x196" })
                                            .diskCacheKey(cand.item.cover)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = candCoverReq,
                                        imageLoader = cImageLoader,
                                        contentDescription = cand.item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(46.dp)
                                            .aspectRatio(0.72f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.inputBg),
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(cBrand)
                                                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                            ) {
                                                Text(cSrc.shortNameZh(), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                            }
                                            Text(
                                                text = "匹配 ${(cand.score * 100).toInt()}%",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (cand.score >= 0.7f) BrandColors.Eh else colors.textMuted,
                                            )
                                        }
                                        Text(
                                            text = cand.item.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text("切换 ›", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cBrand)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DetailDialogsOverlay(
    card: com.manbansanhe.app.contract.Card?,
    edition: com.manbansanhe.app.contract.Edition?,
    task: com.manbansanhe.app.contract.DownloadTask?,
    chapterCount: Int,
    totalPages: Int,
    downloadConfirmOpen: Boolean,
    downloadControlOpen: Boolean,
    deleteHalfDownloadConfirm: Boolean,
    clearProgressConfirm: Boolean,
    onDismissDownloadConfirm: () -> Unit,
    onConfirmDownload: () -> Unit,
    onDismissDownloadControl: () -> Unit,
    onPauseOrResume: (com.manbansanhe.app.contract.DownloadTask, Boolean) -> Unit,
    onRequestDeleteHalfDownload: () -> Unit,
    onDismissDeleteHalfDownload: () -> Unit,
    onConfirmDeleteHalfDownload: (Long) -> Unit,
    onDismissClearProgress: () -> Unit,
    onConfirmClearProgress: (Long) -> Unit,
) {
    val colors = LocalManbanColors.current
    if (card == null || edition == null) return

    if (downloadConfirmOpen) {
        val scopeDesc = when {
            chapterCount > 1 -> "全本共 $chapterCount 话"
            totalPages > 0 -> "全本共 $totalPages 页"
            else -> "将拉取全本图片并缓存到本地"
        }
        AlertDialog(
            onDismissRequest = onDismissDownloadConfirm,
            containerColor = colors.cardSolid,
            title = { Text("确认离线下载？", fontWeight = FontWeight.ExtraBold, color = colors.textPrimary) },
            text = {
                Text(
                    text = "将把《${card.work.title}》（$scopeDesc）加入离线下载队列，可在书架「下载中心」随时暂停或删除。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDownload) {
                    Text("开始下载", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDownloadConfirm) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }

    if (downloadControlOpen && task != null && task.status != DownloadStatus.COMPLETED) {
        val isRunningOrQueued = task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.QUEUED
        val statusLabel = when (task.status) {
            DownloadStatus.RUNNING -> "下载中"
            DownloadStatus.QUEUED -> "排队中"
            DownloadStatus.PAUSED -> "已暂停"
            DownloadStatus.FAILED -> "下载失败"
            else -> task.status.name
        }
        AlertDialog(
            onDismissRequest = onDismissDownloadControl,
            containerColor = colors.cardSolid,
            title = { Text("管理下载任务", fontWeight = FontWeight.ExtraBold, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "$statusLabel · 已缓存 ${task.done}/${task.total ?: "?"} 页",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    task.error?.let { err ->
                        Text(err, fontSize = 12.sp, color = BrandColors.Danger)
                    }
                    Text(
                        text = "可选择暂停/继续当前任务，或彻底取消并删除已缓存的半截文件。",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onPauseOrResume(task, isRunningOrQueued) }) {
                    Text(
                        text = if (isRunningOrQueued) "暂停下载" else "继续下载",
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onRequestDeleteHalfDownload) {
                        Text("删除任务", color = BrandColors.Danger, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onDismissDownloadControl) {
                        Text("关闭", color = colors.textSecondary)
                    }
                }
            },
        )
    }

    if (deleteHalfDownloadConfirm) {
        val donePages = task?.done ?: 0
        AlertDialog(
            onDismissRequest = onDismissDeleteHalfDownload,
            containerColor = colors.cardSolid,
            title = { Text("删除下载任务？", fontWeight = FontWeight.ExtraBold, color = colors.textPrimary) },
            text = {
                Text(
                    text = "将停止下载《${card.work.title}》并清理已缓存的 $donePages 页文件，此操作不可恢复。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirmDeleteHalfDownload(edition.id) }) {
                    Text("确认删除", color = BrandColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteHalfDownload) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }

    if (clearProgressConfirm) {
        AlertDialog(
            onDismissRequest = onDismissClearProgress,
            title = { Text("清除阅读记忆？", fontWeight = FontWeight.Bold) },
            text = { Text("将删除当前阅读进度并清除所有章节的已读标记，此操作不会影响收藏。") },
            confirmButton = {
                TextButton(onClick = { onConfirmClearProgress(edition.id) }) {
                    Text("确认清除", color = BrandColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearProgress) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DetailDockCircleAction(
    icon: ManbanIconKey,
    label: String,
    badgeCount: Int?,
    badgeColor: Color,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.45f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0x14FFFFFF) else Color(0x0C0F172A))
                .clickable(enabled = enabled, onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ManbanGlyph(icon = icon, tint = tint, size = 16.dp)
            Text(
                text = label,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = tint.copy(alpha = 0.84f),
                maxLines = 1,
            )
        }
        if (badgeCount != null && badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .padding(horizontal = 4.5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailCircleIconBtn(
    icon: ManbanIconKey,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        ManbanGlyph(icon = icon, tint = tint, size = 16.dp)
    }
}

@Composable
private fun DetailSurfaceCard(content: @Composable () -> Unit) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(16.dp)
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
            .padding(16.dp),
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
    ehTranslator: EhTagTranslator?,
    onToggleExpand: () -> Unit,
    onTapTag: (TagRef, String) -> Unit,
    onLongPressTag: (TagRef, String) -> Unit,
) {
    val colors = LocalManbanColors.current
    val haptic = LocalHapticFeedback.current
    val hasNamespaces = source == Source.EH && tags.any { !it.namespace.isNullOrBlank() }
    fun displayTag(tag: TagRef): String =
        if (source == Source.EH && ehTranslator != null) ehTranslator.translate(tag.namespace, tag.rawName) else tag.displayName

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
                        text = if (ehTranslator != null) EhTagTranslator.translateNamespace(ns) else ns,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                        modifier = Modifier
                            .width(66.dp)
                            .padding(top = 4.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        list.forEach { tag ->
                            val label = displayTag(tag)
                            ProtoTagChip(
                                label = label,
                                color = tagChipColor(tag, source.brandColor()),
                                onClick = { onTapTag(tag, label) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressTag(tag, label)
                                },
                            )
                        }
                    }
                }
            }
            Text(
                text = "收起",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                modifier = Modifier.clickable(onClick = onToggleExpand),
            )
        }
    } else {
        val preview = if (expanded || tags.size <= 6) tags else tags.take(6)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            preview.forEach { tag ->
                val label = displayTag(tag)
                ProtoTagChip(
                    label = label,
                    color = tagChipColor(tag, source.brandColor()),
                    onClick = { onTapTag(tag, label) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressTag(tag, label)
                    },
                )
            }
            if (tags.size > 6) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.divider, CircleShape)
                        .clickable(onClick = onToggleExpand)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (expanded) "收起" else "展开 (${tags.size})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProtoTagChip(
    label: String,
    color: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(8.dp)
    if (colors.isMonochrome) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(colors.inputBg)
                .border(0.75.dp, colors.divider, shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = if (colors.isDark) 0.20f else 0.11f))
            .border(1.dp, color.copy(alpha = if (colors.isDark) 0.32f else 0.22f), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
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
private fun DetailTagActionDialog(
    source: Source,
    tag: TagRef,
    displayLabel: String,
    onDismiss: () -> Unit,
    onSearchCurrentSource: () -> Unit,
    onSearchAllSources: () -> Unit,
    onCopy: () -> Unit,
    onExclude: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val cardShape = RoundedCornerShape(ManbanRadius.Xl)
    val rawSubtitle = remember(tag, displayLabel) {
        val rawExpr = if (!tag.namespace.isNullOrBlank()) "${tag.namespace}:${tag.rawName}" else tag.rawName
        rawExpr.takeIf { !it.equals(displayLabel, ignoreCase = true) }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .widthIn(max = 350.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.18f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.20f),
                )
                .clip(cardShape)
                .background(colors.glassStrong)
                .border(1.dp, colors.glassBorder, cardShape)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "# $displayLabel",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (rawSubtitle != null) {
                    Text(
                        text = rawSubtitle,
                        fontSize = 11.5.sp,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            DetailTagActionRow(
                label = "在 ${source.shortNameZh()} 搜索此标签",
                primary = true,
                onClick = onSearchCurrentSource,
            )
            DetailTagActionRow(
                label = "在全部三站搜索「$displayLabel」",
                onClick = onSearchAllSources,
            )
            DetailTagActionRow(
                label = "复制标签文本",
                onClick = onCopy,
            )
            DetailTagActionRow(
                label = "加入标签排除黑名单",
                dangerous = true,
                onClick = onExclude,
            )
        }
    }
}

@Composable
private fun DetailTagActionRow(
    label: String,
    primary: Boolean = false,
    dangerous: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val bg = when {
        primary -> colors.accent
        dangerous -> BrandColors.Danger.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
        else -> colors.inputBg
    }
    val fg = when {
        primary -> colors.onAccent
        dangerous -> BrandColors.Danger
        else -> colors.textPrimary
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (!primary) Modifier.border(0.75.dp, if (dangerous) BrandColors.Danger.copy(alpha = 0.28f) else colors.divider, CircleShape) else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailMarkActionChip(
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = if (enabled) 0.12f else 0.05f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) accent else colors.textMuted,
            maxLines = 1,
        )
    }
}

private enum class CardSegmentEdge { FULL, TOP, MIDDLE, BOTTOM }

private fun Modifier.directorySegmentBorder(
    color: Color,
    edge: CardSegmentEdge,
    radius: Dp,
): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    val inset = stroke / 2f
    val r = radius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    when (edge) {
        CardSegmentEdge.FULL -> {
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(inset, inset, size.width - inset, size.height - inset),
                        CornerRadius(r),
                    ),
                )
            }
            drawPath(path, color, style = Stroke(stroke))
        }
        CardSegmentEdge.TOP -> {
            val path = Path().apply {
                moveTo(inset, size.height)
                lineTo(inset, inset + r)
                quadraticBezierTo(inset, inset, inset + r, inset)
                lineTo(size.width - inset - r, inset)
                quadraticBezierTo(size.width - inset, inset, size.width - inset, inset + r)
                lineTo(size.width - inset, size.height)
            }
            drawPath(path, color, style = Stroke(stroke))
        }
        CardSegmentEdge.BOTTOM -> {
            val path = Path().apply {
                moveTo(inset, 0f)
                lineTo(inset, size.height - inset - r)
                quadraticBezierTo(inset, size.height - inset, inset + r, size.height - inset)
                lineTo(size.width - inset - r, size.height - inset)
                quadraticBezierTo(size.width - inset, size.height - inset, size.width - inset, size.height - inset - r)
                lineTo(size.width - inset, 0f)
            }
            drawPath(path, color, style = Stroke(stroke))
        }
        CardSegmentEdge.MIDDLE -> {
            drawLine(color, Offset(inset, 0f), Offset(inset, size.height), stroke)
            drawLine(color, Offset(size.width - inset, 0f), Offset(size.width - inset, size.height), stroke)
        }
    }
}

@Composable
private fun ChapterDirectoryRow(
    rowChapters: List<Chapter>,
    marks: Map<String, Boolean>,
    starredChapters: Set<String>,
    chapterNotes: Map<String, String>,
    currentAnchorChapterId: String?,
    currentPageIndex: Int,
    hasOwnProgress: Boolean,
    mappedChapterId: String?,
    sourceAccent: Color,
    manageMarks: Boolean,
    onToggleMark: (String, Boolean) -> Unit,
    onRead: (String, Boolean) -> Unit,
    onLongClick: (Chapter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rowChapters.forEach { ch ->
            val isMarkedRead = marks[ch.chapterId] == true
            val isStarred = ch.chapterId in starredChapters
            val noteText = chapterNotes[ch.chapterId]
            val isActualHere = currentAnchorChapterId == ch.chapterId
            val isMappedHere = !hasOwnProgress && mappedChapterId == ch.chapterId
            val ratio = if (isActualHere && ch.pageCount != null && ch.pageCount > 0) {
                (currentPageIndex + 1f) / ch.pageCount.toFloat()
            } else {
                0f
            }
            SegmentOrChapterTile(
                title = ch.title,
                subtitle = ch.pageCount?.let { "共 $it 页" } ?: "按话懒加载",
                isReading = isActualHere,
                isMapped = isMappedHere,
                isRead = isMarkedRead && !isActualHere,
                isStarred = isStarred,
                note = noteText,
                progressRatio = ratio.coerceIn(0f, 1f),
                accent = sourceAccent,
                onClick = {
                    if (manageMarks) {
                        onToggleMark(ch.chapterId, !isMarkedRead)
                    } else {
                        onRead(ch.chapterId, isMappedHere)
                    }
                },
                onLongClick = { onLongClick(ch) },
                modifier = Modifier.weight(1f),
            )
        }
        if (rowChapters.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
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
    isStarred: Boolean = false,
    note: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(16.dp)
    val hasNote = !note.isNullOrBlank()
    val ribbonColor = if (colors.isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    val ribbonSoft = if (colors.isDark) Color(0x28FB7185) else Color(0x16E11D48)
    val activeHighlight = when {
        isReading -> colors.textPrimary
        isMapped -> BrandColors.Warning
        else -> Color.Transparent
    }
    val bg = when {
        isReading -> colors.accentSoft
        isMapped -> BrandColors.Warning.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
        isStarred -> ribbonSoft
        else -> colors.inputBg
    }
    val borderColor = when {
        isReading -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.50f else 0.55f)
        isMapped -> BrandColors.Warning.copy(alpha = 0.65f)
        isStarred -> ribbonColor.copy(alpha = 0.45f)
        hasNote -> ribbonColor.copy(alpha = 0.32f)
        else -> colors.divider
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(if (isReading || isMapped || isStarred || hasNote) 1.25.dp else 1.dp, borderColor, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isStarred) {
                    ChapterRibbonBookmarkIcon(marked = true, size = 14.dp)
                }
                when {
                    isReading -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.pillActiveBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text("在读", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.pillActiveText)
                        }
                    }
                    isMapped -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BrandColors.Warning)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text("映射", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                    isRead -> {
                        Text("✓ 已读", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                    }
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
        if (hasNote) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(ribbonSoft)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "✎",
                    fontSize = 9.5.sp,
                    color = ribbonColor,
                )
                Text(
                    text = note.orEmpty(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ribbonColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailCommentsModalSheetContent(
    source: Source,
    sourceAccent: Color,
    comments: List<RemoteComment>?,
    loading: Boolean,
    loadingMore: Boolean,
    hasMore: Boolean,
    error: String?,
    draft: String,
    submitting: Boolean,
    feedback: Pair<Boolean, String>?,
    likedIds: Set<String>,
    likeDeltas: Map<String, Int>,
    onDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleLike: (RemoteComment) -> Unit,
    onCopyComment: (String) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.86f)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("站内评论", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                comments?.let { list ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.inputBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text("${list.size} 条", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (loading) "刷新中…" else "刷新",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = sourceAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !loading, onClick = onRefresh)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 14.dp)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.75.dp).background(colors.divider))

        // 中间滚动评论列表
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && comments == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ManbanLoader(scene = LoadScene.DETAIL, size = 34.dp, label = "正在拉取站内评论")
                    }
                }
                error != null && comments.isNullOrEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(error, fontSize = 13.sp, color = BrandColors.Danger)
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onRefresh) {
                            Text("重试加载", color = sourceAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                comments.isNullOrEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无站内评论，来抢第一个沙发吧", fontSize = 13.sp, color = colors.textMuted)
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(comments, key = { it.id }, contentType = { "comment" }) { c ->
                            val isLiked = c.id in likedIds
                            val displayLikes = (c.likes + (likeDeltas[c.id] ?: 0)).coerceAtLeast(0)
                            val canLike = source == Source.PICA && !c.id.startsWith("local_")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.inputBg)
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { onCopyComment(c.content) },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                        if (c.isTop) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(sourceAccent.copy(alpha = 0.18f))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                            ) {
                                                Text("置顶", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = sourceAccent)
                                            }
                                        }
                                        Text(
                                            text = c.author,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (c.timeText.isNotBlank()) {
                                        Text(c.timeText, fontSize = 10.5.sp, color = colors.textMuted)
                                    }
                                }
                                Text(
                                    text = c.content,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = colors.textSecondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (canLike || displayLikes > 0) {
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (isLiked) sourceAccent.copy(alpha = 0.16f) else Color.Transparent)
                                                .then(if (canLike) Modifier.clickable { onToggleLike(c) } else Modifier)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = if (isLiked) "♥" else "♡",
                                                fontSize = 11.5.sp,
                                                color = if (isLiked) sourceAccent else colors.textMuted,
                                            )
                                            if (displayLikes > 0) {
                                                Text(
                                                    text = displayLikes.toString(),
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isLiked) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isLiked) sourceAccent else colors.textMuted,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.cardSolid)
                                            .border(0.75.dp, colors.cardBorder, CircleShape)
                                            .clickable { onCopyComment(c.content) }
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = "复制",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        if (source != Source.EH && hasMore && comments.size >= 10) {
                            item(key = "load_more_comments") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.inputBg)
                                        .clickable(enabled = !loadingMore, onClick = onLoadMore)
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (loadingMore) "正在加载更多评论…" else "加载更多评论 ▾",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = sourceAccent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 底部固定发评栏
        Box(modifier = Modifier.fillMaxWidth().height(0.75.dp).background(colors.divider))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            feedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ok) BrandColors.Eh else BrandColors.Danger,
                )
            }
            val canSubmit = !submitting && draft.trim().isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.inputBg)
                    .border(
                        width = 1.dp,
                        color = if (draft.isNotEmpty()) sourceAccent.copy(alpha = 0.45f) else colors.cardBorder,
                        shape = CircleShape,
                    )
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (draft.isEmpty()) {
                        Text(
                            text = if (source == Source.EH) "发表站内评论（E站至少 10 字）…" else "写下你的看法，发表到原站评论区…",
                            fontSize = 12.5.sp,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 1000) onDraftChange(it) },
                        maxLines = 3,
                        textStyle = TextStyle(
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = colors.textPrimary,
                            fontFamily = HarmonyOsSansFontFamily,
                        ),
                        cursorBrush = SolidColor(sourceAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (canSubmit) onSubmit() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (canSubmit) sourceAccent else colors.cardBorder)
                        .clickable(enabled = canSubmit, onClick = onSubmit)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = if (submitting) "发送中" else "发送",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canSubmit) Color.White else colors.textMuted,
                    )
                }
            }
        }
    }
}

/**
 * 长按章节弹出的液态玻璃「星标收藏与章节备注」弹窗：
 * - 顶部精致手绘矢量金芒星标一键收藏开关；
 * - 最多 40 字自定义备注输入框 + 高频快捷标签一键填入；
 * - 底部「清空备注」与「保存备注」双按钮。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ChapterStarNoteSheet(
    chapterTitle: String,
    chapterSubtitle: String,
    initialStarred: Boolean,
    initialNote: String,
    accent: Color,
    onToggleStar: () -> Unit,
    onSaveNote: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val ribbonColor = if (colors.isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    var starred by remember(chapterTitle, initialStarred) { mutableStateOf(initialStarred) }
    var draft by remember(chapterTitle, initialNote) { mutableStateOf(initialNote) }
    val quickTags = remember { listOf("神回", "名场面", "甜度爆表", "高能", "伏笔", "待重温") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrong,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.Lg)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = ManbanSpace.Md),
            verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = chapterTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$chapterSubtitle · 夹一枚丝带书签或写一句章节备注",
                    fontSize = 11.5.sp,
                    color = colors.textMuted,
                )
            }

            val starShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(starShape)
                    .background(if (starred) ribbonColor.copy(alpha = if (colors.isDark) 0.18f else 0.10f) else colors.inputBg)
                    .border(
                        width = 1.dp,
                        color = if (starred) ribbonColor.copy(alpha = 0.50f) else colors.divider,
                        shape = starShape,
                    )
                    .clickable {
                        starred = !starred
                        onToggleStar()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChapterRibbonBookmarkIcon(
                        marked = starred,
                        size = 22.dp,
                        inactiveTint = colors.textMuted,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = if (starred) "已夹入丝带书签" else "给本话夹上丝带书签",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (starred) ribbonColor else colors.textPrimary,
                        )
                        Text(
                            text = "在章节目录右上角可一键只看书签神回",
                            fontSize = 11.sp,
                            color = colors.textMuted,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (starred) ribbonColor else colors.cardSolid)
                        .border(1.dp, if (starred) ribbonColor else colors.divider, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (starred) "已标记" else "夹书签",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (starred) Color.White else colors.textSecondary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "章节备注",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${draft.length}/$MAX_CHAPTER_NOTE_LEN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMuted,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.inputBg)
                        .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "例如：第 14 页名场面 / 超甜约会回…",
                            fontSize = 13.sp,
                            color = colors.textMuted,
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.length <= MAX_CHAPTER_NOTE_LEN) draft = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 13.5.sp,
                            color = colors.textPrimary,
                            fontFamily = HarmonyOsSansFontFamily,
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSaveNote(draft) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    quickTags.forEach { tag ->
                        val active = draft.trim() == tag
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) accent.copy(alpha = 0.16f) else colors.inputBg)
                                .border(
                                    1.dp,
                                    if (active) accent.copy(alpha = 0.55f) else colors.divider,
                                    CircleShape,
                                )
                                .clickable {
                                    draft = if (active) "" else tag
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = tag,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) accent else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .border(1.dp, colors.divider, CircleShape)
                        .clickable { onSaveNote("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "清空备注",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.pillActiveBg)
                        .clickable { onSaveNote(draft) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "保存备注",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.pillActiveText,
                    )
                }
            }
        }
    }
}
