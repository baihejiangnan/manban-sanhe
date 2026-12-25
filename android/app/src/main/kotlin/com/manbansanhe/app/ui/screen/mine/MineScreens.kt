package com.manbansanhe.app.ui.screen.mine

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.R
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.GridPrefs
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.LockChange
import com.manbansanhe.app.contract.LockMethod
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.ProxyPolicy
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourceAccount
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.components.TopSearchPillBar
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.RowIconBadge
import com.manbansanhe.app.ui.designsystem.icons.WoodfishEmblem
import com.manbansanhe.app.ui.designsystem.motion.ConcreteReaderStyles
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.motion.RandomSwitchPreviewIcon
import com.manbansanhe.app.ui.designsystem.motion.labelZh
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.accentColor
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.fullNameZh
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import com.manbansanhe.app.ui.designsystem.theme.stageNameZh
import com.manbansanhe.app.ui.screen.lock.PatternLockPad
import com.manbansanhe.app.ui.screen.lock.PinKeypadInput
import java.util.Locale

private val OvalPetalShape = GenericShape { size, _ ->
    addOval(Rect(0f, 0f, size.width, size.height))
}

private fun Grid.labelZh(): String = when (this) {
    Grid.EXPLORE -> "首页探索"
    Grid.FAVORITES -> "收藏夹"
    Grid.DOWNLOADED -> "已下载"
    Grid.HISTORY -> "历史观看"
    Grid.SEARCH -> "搜索结果"
}

private fun Theme.labelZh(): String = when (this) {
    Theme.LIGHT -> "浅色"
    Theme.DARK -> "深色"
    Theme.SYSTEM -> "跟随系统"
}

private fun Icons.labelZh(): String = when (this) {
    Icons.FROST -> "磨砂浮雕"
    Icons.TRI_COLOR -> "三原色"
    Icons.BASALT -> "深岩灰"
}

private fun Palette.labelZh(): String = when (this) {
    Palette.INK -> "墨蓝"
    Palette.ROSE -> "绯樱"
    Palette.PINE -> "松翠"
    Palette.AMBER -> "琥珀"
    Palette.WISTERIA -> "藤紫"
}

/* ============================================================================
   1. MINE HOME SCREEN (1:1 Match to 07_mine_home.png — Account Petals Stage Card!)
   ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineHomeScreen(
    state: MineState,
    gridState: LazyGridState,
    reselectToken: Long,
    onIntent: (MineIntent) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val settings = state.settings
    val iconStyle = settings?.portable?.icons ?: Icons.FROST
    val isEx = settings?.realm == Realm.EX
    var bloomed by rememberSaveable { mutableStateOf(true) }
    var activeAccountSource by remember { mutableStateOf<Source?>(null) }
    var lastReselect by rememberSaveable { mutableLongStateOf(reselectToken) }

    LaunchedEffect(reselectToken) {
        if (reselectToken != lastReselect) {
            lastReselect = reselectToken
            gridState.animateScrollToItem(0)
        }
    }

    val accounts = remember(state.accounts, isEx) {
        mapOf(
            Source.JM to (state.accounts[Source.JM] ?: SourceAccount(Source.JM, true, "漫瓣旅人", "分流 1")),
            Source.PICA to (state.accounts[Source.PICA] ?: SourceAccount(Source.PICA, true, "漫瓣旅人", "分流 2")),
            Source.EH to (state.accounts[Source.EH] ?: SourceAccount(Source.EH, false, "游客模式", if (isEx) "里站" else "表站")),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding(),
    ) {
        // Unified Top Search Pill Bar + Quick Dark/Light Moon Toggle (07_mine_home.png)
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            TopSearchPillBar(
                onOpenSearch = onOpenSearch,
                trailingAction = {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable {
                                val next = if (colors.isDark) Theme.LIGHT else Theme.DARK
                                onIntent(MineIntent.QuickTheme(next))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(
                            icon = if (colors.isDark) ManbanIconKey.SUN else ManbanIconKey.MOON,
                            tint = colors.textPrimary,
                            size = 19.dp,
                        )
                    }
                },
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            state = gridState,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Signature 3-Petal Account Stage Card (07_mine_home.png)
            item(key = "account_stage") {
                AccountStageCard(
                    bloomed = bloomed,
                    accounts = accounts,
                    isEx = isEx,
                    onToggleBloom = { bloomed = !bloomed },
                    onTapSource = { activeAccountSource = it },
                )
            }

            // Section 1: 内容与记录 (Phase 1 product redline: ONLY 我的评论; Tag Exclusion UI deferred!)
            item(key = "mine_content_group") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "内容与记录",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    MineCardContainer {
                        ProtoRowItem(
                            icon = ManbanIconKey.COMMENTS,
                            iconStyle = iconStyle,
                            title = "我的评论",
                            subtitle = "三站已发布的漫画评论与回复",
                            tail = "${state.comments.size} 条",
                            onClick = onOpenComments,
                        )
                    }
                }
            }

            // Section 2: 系统与关于 (+ quick icon style cycler pill "磨砂浮雕 ↻")
            item(key = "mine_system_group") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "系统与关于",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.cardSolid)
                                .border(1.dp, colors.cardBorder, CircleShape)
                                .clickable {
                                    val all = Icons.entries
                                    val next = all[(all.indexOf(iconStyle) + 1) % all.size]
                                    onIntent(MineIntent.QuickIconStyle(next))
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = iconStyle.labelZh(),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary,
                            )
                            ManbanGlyph(ManbanIconKey.REFRESH, colors.textMuted, size = 12.dp)
                        }
                    }
                    MineCardContainer {
                        ProtoRowItem(
                            icon = ManbanIconKey.SETTINGS,
                            iconStyle = iconStyle,
                            title = "设置",
                            subtitle = "外观布局、阅读交互、分源网络与隐私安全",
                            tail = "",
                            onClick = onOpenSettings,
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(start = 60.dp))
                        ProtoRowItem(
                            icon = ManbanIconKey.ABOUT,
                            iconStyle = iconStyle,
                            title = "关于与致谢",
                            subtitle = "漫瓣三合 A 探索版 · 架构说明与参考项目",
                            tail = "v14",
                            onClick = onOpenAbout,
                        )
                    }
                }
            }
        }
    }

    // Account quick sheet when tapping one of the 3 liquid-glass petals
    activeAccountSource?.let { src ->
        val acc = accounts[src]!!
        ModalBottomSheet(
            onDismissRequest = { activeAccountSource = null },
            containerColor = colors.glassStrong,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(src.brandColor(isEx)),
                        )
                        Text(
                            text = "${src.stageNameZh(isEx)} · 账号与分流",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = if (acc.loggedIn) "已登录" else "未登录",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (acc.loggedIn) BrandColors.Eh else colors.textMuted,
                    )
                }

                Text(
                    text = "Phase 1 为本地三源演示账号状态；真实站点登录态与 Cookie / Token 隔离将在 Phase 2 接入。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.textMuted,
                )

                val routes = when (src) {
                    Source.JM -> listOf("分流 1", "分流 2", "分流 3")
                    Source.PICA -> listOf("分流 1", "分流 2", "分流 3")
                    Source.EH -> listOf("表站", "里站")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    routes.forEach { rt ->
                        val active = acc.routeLabel == rt || (src == Source.EH && ((rt == "里站") == isEx))
                        SelectChip(
                            label = rt,
                            selected = active,
                            accent = src.brandColor(rt == "里站"),
                        ) {
                            onIntent(MineIntent.ToggleAccount(src, acc.loggedIn, rt))
                            if (src == Source.EH) {
                                onIntent(MineIntent.EhRealm(if (rt == "里站") Realm.EX else Realm.STANDARD))
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onIntent(MineIntent.ToggleAccount(src, !acc.loggedIn, acc.routeLabel))
                        activeAccountSource = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (acc.loggedIn) colors.inputBg else src.brandColor(isEx),
                        contentColor = if (acc.loggedIn) colors.textPrimary else Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Text(
                        text = if (acc.loggedIn) "模拟退出当前站点账号" else "模拟一键登录（演示态）",
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

/* ============================================================================
   ACCOUNT PETALS STAGE CARD — 1:1 PORT OF proto.css:2093-2375 & 07_mine_home.png
   ============================================================================ */

@Composable
private fun AccountStageCard(
    bloomed: Boolean,
    accounts: Map<Source, SourceAccount>,
    isEx: Boolean,
    onToggleBloom: () -> Unit,
    onTapSource: (Source) -> Unit,
) {
    val colors = LocalManbanColors.current
    val density = LocalDensity.current

    val cardHeight by animateDpAsState(
        targetValue = if (bloomed) 192.dp else 72.dp,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "stageHeight",
    )
    val cardRadius by animateDpAsState(
        targetValue = if (bloomed) 24.dp else 22.dp,
        animationSpec = tween(300),
        label = "stageRadius",
    )
    val arcSize by animateDpAsState(
        targetValue = if (bloomed) 84.dp else 72.dp,
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "arcSize",
    )
    val bloomProgress by animateFloatAsState(
        targetValue = if (bloomed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bloomProg",
    )

    val jmAcc = accounts[Source.JM]!!
    val picaAcc = accounts[Source.PICA]!!
    val ehAcc = accounts[Source.EH]!!
    val onlineCount = listOf(jmAcc, picaAcc, ehAcc).count { it.loggedIn }

    val cardShape = RoundedCornerShape(cardRadius)
    val cardBgBrush = if (colors.isDark) {
        Brush.linearGradient(listOf(Color(0xDC1E2638), Color(0xBD121826)))
    } else {
        Brush.linearGradient(listOf(Color(0xEBFFFFFF), Color(0xBDFFFFFF)))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .shadow(
                elevation = if (colors.isDark) 10.dp else 8.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
            )
            .clip(cardShape)
            .background(cardBgBrush)
            .border(1.dp, colors.cardBorder, cardShape)
            .clickable(
                enabled = !bloomed,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleBloom,
            ),
    ) {
        val stageW = maxWidth

        // 3-point soft ambient radial wash matching .stage-ambient
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x22FF8A00), Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.20f),
                    radius = size.width * 0.48f,
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.84f, size.height * 0.20f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1CEC4899), Color.Transparent),
                    center = Offset(size.width * 0.72f, size.height * 0.62f),
                    radius = size.width * 0.48f,
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.72f, size.height * 0.62f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x2110B981), Color.Transparent),
                    center = Offset(size.width * 0.46f, size.height * 0.90f),
                    radius = size.width * 0.46f,
                ),
                radius = size.width * 0.46f,
                center = Offset(size.width * 0.46f, size.height * 0.90f),
            )
        }

        // Compact 72dp Collapsed Summary Strip (3 Live Mini Status Pills + Chevron)
        if (bloomProgress < 0.9f) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 82.dp, end = 12.dp)
                    .alpha((1f - bloomProgress * 1.4f).coerceIn(0f, 1f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Spacer(modifier = Modifier.weight(1f))
                MiniAccountChip("JM", BrandColors.Jm, jmAcc.loggedIn)
                MiniAccountChip("哔咔", BrandColors.Pica, picaAcc.loggedIn)
                MiniAccountChip(if (isEx) "Ex站" else "E站", Source.EH.brandColor(isEx), ehAcc.loggedIn)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CHEVRON_DOWN, colors.textSecondary, size = 13.dp)
                }
            }
        }

        // 3 Radiating Elliptical Liquid-Glass Petals (exact transforms & counter-rotated horizontal labels)
        if (bloomProgress > 0.02f) {
            val scaleFactor = (stageW.value / 362f).coerceIn(0.86f, 1.15f)
            LiquidAccountPetal(
                width = (232f * scaleFactor).dp,
                height = 56.dp,
                offsetX = (58f * scaleFactor).dp,
                offsetY = 8.dp,
                angleDeg = 1.5f,
                progress = bloomProgress,
                gradient = if (colors.isDark) {
                    Brush.linearGradient(listOf(Color(0x38FF8A00), Color(0x66FFAE48)))
                } else {
                    Brush.linearGradient(listOf(Color(0x28FF8A00), Color(0x57FFAE48)))
                },
                dotColor = BrandColors.Jm,
                title = "JM天堂",
                sub = "${if (jmAcc.loggedIn) "已登录" else "未登录"} · ${jmAcc.routeLabel}",
                online = jmAcc.loggedIn,
                onClick = { onTapSource(Source.JM) },
            )
            LiquidAccountPetal(
                width = (220f * scaleFactor).dp,
                height = 56.dp,
                offsetX = (48f * scaleFactor).dp,
                offsetY = 34.dp,
                angleDeg = 18.5f,
                progress = bloomProgress,
                gradient = if (colors.isDark) {
                    Brush.linearGradient(listOf(Color(0x38EC4899), Color(0x66F472B6)))
                } else {
                    Brush.linearGradient(listOf(Color(0x28EC4899), Color(0x57F472B6)))
                },
                dotColor = BrandColors.Pica,
                title = "哔咔漫画",
                sub = "${if (picaAcc.loggedIn) "已登录" else "未登录"} · ${picaAcc.routeLabel}",
                online = picaAcc.loggedIn,
                onClick = { onTapSource(Source.PICA) },
            )
            LiquidAccountPetal(
                width = (192f * scaleFactor).dp,
                height = 54.dp,
                offsetX = (36f * scaleFactor).dp,
                offsetY = 55.dp,
                angleDeg = 34f,
                progress = bloomProgress,
                gradient = when {
                    isEx -> Brush.linearGradient(listOf(Color(0x4A047857), Color(0x80065F46)))
                    colors.isDark -> Brush.linearGradient(listOf(Color(0x3810B981), Color(0x6634D399)))
                    else -> Brush.linearGradient(listOf(Color(0x2910B981), Color(0x5934D399)))
                },
                dotColor = Source.EH.brandColor(isEx),
                title = if (isEx) "ExHentai" else "E站",
                sub = "${if (ehAcc.loggedIn) "已登录" else "未登录"} · ${if (isEx) "里站" else "表站"}",
                online = ehAcc.loggedIn,
                onClick = { onTapSource(Source.EH) },
            )
        }

        // Top-Left Quarter-Circle Frosted Arc Trigger + 3 Brand Status Arcs
        val arcShape = RoundedCornerShape(bottomEndPercent = 100)
        val arcBg = if (colors.isDark) {
            Brush.linearGradient(listOf(Color(0xEB2E3852), Color(0xB31A2132)))
        } else {
            Brush.linearGradient(listOf(Color(0xF0FFFFFF), Color(0x8FFFFFFF)))
        }
        Box(
            modifier = Modifier
                .size(arcSize)
                .shadow(
                    elevation = 8.dp,
                    shape = arcShape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.10f),
                )
                .clip(arcShape)
                .background(arcBg)
                .clickable(onClick = onToggleBloom),
        ) {
            // 3 curved colored arc segments hugging the quarter-circle edge
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = with(density) { 2.5.dp.toPx() }
                val r = size.width - pad
                val ovalTopLeft = Offset(-r, -r)
                val ovalSize = Size(r * 2f, r * 2f)
                val sw = with(density) { 3.5.dp.toPx() }
                // Top-right arc: JM orange (2°..27°)
                drawArc(
                    color = BrandColors.Jm.copy(alpha = if (jmAcc.loggedIn) 1f else 0.24f),
                    startAngle = 2f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Mid arc: Pica pink (32°..57°)
                drawArc(
                    color = BrandColors.Pica.copy(alpha = if (picaAcc.loggedIn) 1f else 0.24f),
                    startAngle = 32f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                // Bottom-left arc: EH emerald (62°..88°)
                drawArc(
                    color = Source.EH.brandColor(isEx).copy(alpha = if (ehAcc.loggedIn) 1f else 0.24f),
                    startAngle = 62f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = ovalTopLeft,
                    size = ovalSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }

            Column(
                modifier = Modifier.padding(start = 11.dp, top = if (bloomed) 11.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                if (bloomed) {
                    Text("×", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, lineHeight = 11.sp)
                    Text("收起", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 13.sp)
                } else {
                    Text("展开", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 13.sp)
                }
                Text(
                    text = "$onlineCount/3 在线",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    lineHeight = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun LiquidAccountPetal(
    width: Dp,
    height: Dp,
    offsetX: Dp,
    offsetY: Dp,
    angleDeg: Float,
    progress: Float,
    gradient: Brush,
    dotColor: Color,
    title: String,
    sub: String,
    online: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val slideX = (-42f * (1f - progress))
    val scale = 0.42f + 0.58f * progress

    Box(
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .size(width = width, height = height)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.06f, 0.5f)
                rotationZ = angleDeg
                translationX = slideX
                scaleX = scale
                scaleY = scale
                alpha = progress.coerceIn(0f, 1f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // Draw elliptical liquid-glass body separately so counter-rotated text is NEVER clipped!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = 8.dp,
                    shape = OvalPetalShape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.10f),
                )
                .clip(OvalPetalShape)
                .background(gradient)
                .border(
                    width = 1.2.dp,
                    color = if (colors.isDark) Color(0x38FFFFFF) else Color(0xDBFFFFFF),
                    shape = OvalPetalShape,
                ),
        )
        // Counter-rotate inner content so text stays perfectly horizontal and unclipped
        Column(
            modifier = Modifier
                .padding(end = 26.dp)
                .graphicsLayer { rotationZ = -angleDeg },
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (online) dotColor else dotColor.copy(alpha = 0.35f)),
                )
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
            }
            Text(
                text = sub,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MiniAccountChip(label: String, color: Color, online: Boolean) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (online) color.copy(alpha = if (colors.isDark) 0.22f else 0.12f) else colors.inputBg)
            .border(1.dp, if (online) color.copy(alpha = 0.30f) else colors.divider, CircleShape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (online) color else Color.Transparent)
                .border(1.5.dp, if (online) Color.Transparent else color.copy(alpha = 0.45f), CircleShape),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (online) colors.textPrimary else colors.textMuted,
            maxLines = 1,
        )
    }
}

/* ============================================================================
   2. FULL 5-GROUP SETTINGS SCREEN (1:1 Match to 14_mine_settings_390.png,
      15_mine_motion_390.png & 22_woodfish_loaded.png)
   ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MineState,
    onIntent: (MineIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val settings = state.settings
    val iconStyle = settings?.portable?.icons ?: Icons.FROST

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var appearanceSheetOpen by remember { mutableStateOf(false) }
    var iconStyleSheetOpen by remember { mutableStateOf(false) }
    var gridSheetOpen by remember { mutableStateOf(false) }
    var motionSheetOpen by remember { mutableStateOf(false) }
    var networkSheetOpen by remember { mutableStateOf(false) }
    var lockSheetOpen by remember { mutableStateOf(false) }
    var disguiseSheetOpen by remember { mutableStateOf(false) }
    var probeTip by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onIntent(MineIntent.Export(uri))
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onIntent(MineIntent.Preview(uri))
    }

    val q = searchQuery.trim().lowercase(Locale.ROOT)
    fun matches(vararg keywords: String): Boolean =
        q.isEmpty() || keywords.any { it.lowercase(Locale.ROOT).contains(q) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        // Sticky Header: "< 设置" + right search icon (14_mine_settings_390.png)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.headerStuckBg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = 20.dp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "设置",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(
                        icon = if (searchOpen) ManbanIconKey.CLOSE else ManbanIconKey.SEARCH,
                        tint = colors.textPrimary,
                        size = 19.dp,
                    )
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(13.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.SEARCH, colors.textMuted, size = 16.dp)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text("查找设置项（主题、动效、木鱼、备份…）", fontSize = 12.5.sp, color = colors.textMuted)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(colors.headerHairline),
            )
        }

        if (settings == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ManbanLoader(scene = LoadScene.DETAIL, size = 40.dp, label = "正在读取配置")
            }
        } else {
            val p = settings.portable
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                (state.message ?: probeTip)?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accentSoft)
                            .border(1.dp, colors.accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(msg, fontSize = 12.sp, color = colors.accent, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            probeTip = null
                            onIntent(MineIntent.DismissMessage)
                        }) {
                            Text("知道了", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                state.error?.let { err ->
                    Text(err.message, fontSize = 12.sp, color = BrandColors.Danger)
                }

                // Group 1: 外观与布局 (14_mine_settings_390.png)
                if (matches("主题", "浅色", "深色", "强调色", "图标风格", "网格", "列数", "通透", "省电")) {
                    SettingsSection(title = "外观与布局") {
                        ProtoRowItem(
                            icon = ManbanIconKey.THEME,
                            iconStyle = iconStyle,
                            title = "主题模式",
                            subtitle = "深浅外观与 5 款主题强调色（${p.palette.labelZh()}）",
                            tail = p.theme.labelZh(),
                            onClick = { appearanceSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.ICON_STYLE,
                            iconStyle = iconStyle,
                            title = "图标风格",
                            subtitle = "磨砂浮雕、三原色与深岩灰圆角方框",
                            tail = p.icons.labelZh(),
                            onClick = { iconStyleSheetOpen = true },
                        )
                        RowHairline()
                        val customCount = p.grids.values.count { it.columns > 0 }
                        ProtoRowItem(
                            icon = ManbanIconKey.COLUMNS,
                            iconStyle = iconStyle,
                            title = "网格列数与每页数量",
                            subtitle = "首页、收藏夹、历史观看、下载与搜索",
                            tail = if (customCount == 0) "自适应" else "已自定义 $customCount 项",
                            onClick = { gridSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.GLASS,
                            iconStyle = iconStyle,
                            title = "通透动效",
                            subtitle = "省电模式切换为轻量纯色背景",
                            tail = if (settings.lightFrost) "省电纯色" else "轻量通透",
                            onClick = {
                                onIntent(MineIntent.Appearance(p.theme, p.palette, p.icons, p.splash, !settings.lightFrost))
                            },
                        )
                    }
                }

                // Group 2: 阅读与交互 (14_mine_settings_390.png)
                if (matches("阅读", "翻页", "加载", "动效", "开屏", "音量", "剪贴板", "oled", "常亮")) {
                    SettingsSection(title = "阅读与交互") {
                        ProtoRowItem(
                            icon = ManbanIconKey.MOTION,
                            iconStyle = iconStyle,
                            title = "阅读器翻页加载",
                            subtitle = "6 款加载动效任选或每次随机切换",
                            tail = settings.reader.style.labelZh(),
                            onClick = { motionSheetOpen = true },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.SPLASH,
                            iconStyle = iconStyle,
                            title = "开屏加载动画",
                            subtitle = "漫瓣三叶旋启动动效，轻触可跳过",
                            checked = p.splash,
                            onCheckedChange = {
                                onIntent(MineIntent.Appearance(p.theme, p.palette, p.icons, it, settings.lightFrost))
                            },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.VOLUME,
                            iconStyle = iconStyle,
                            title = "硬件音量键翻页",
                            subtitle = "阅读页接管侧键翻页，不弹出系统音量条",
                            checked = settings.reader.volumeKeys,
                            onCheckedChange = {
                                onIntent(MineIntent.Reading(settings.reader.copy(volumeKeys = it)))
                            },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.CLIPBOARD,
                            iconStyle = iconStyle,
                            title = "剪贴板自动检测",
                            subtitle = "打开搜索时识别漫画链接和番号",
                            checked = settings.clipboard,
                            onCheckedChange = { onIntent(MineIntent.Clipboard(it)) },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.BOOK,
                            iconStyle = iconStyle,
                            title = "阅读器 OLED 纯黑底色",
                            subtitle = "同时保持阅读屏幕常亮（${if (settings.reader.keepOn) "常亮开" else "常亮关"}）",
                            checked = settings.reader.oled,
                            onCheckedChange = {
                                onIntent(MineIntent.Reading(settings.reader.copy(oled = it)))
                            },
                        )
                    }
                }

                // Group 3: 分源与网络 (14_mine_settings_390.png)
                if (matches("分源", "网络", "代理", "画质", "并发", "线路", "探活", "eh", "jm", "哔咔")) {
                    SettingsSection(title = "分源与网络") {
                        val anyHttp = settings.sources.values.any { it.proxy is ProxyPolicy.Http }
                        val anyDirect = settings.sources.values.any { it.proxy is ProxyPolicy.Direct }
                        val proxySummary = when {
                            anyHttp -> "独立代理"
                            anyDirect -> "部分直连"
                            else -> "跟随 VPN"
                        }
                        ProtoRowItem(
                            icon = ManbanIconKey.SOURCES,
                            iconStyle = iconStyle,
                            title = "分源策略与画质",
                            subtitle = "代理、聚合开关、线路、画质与并发",
                            tail = proxySummary,
                            onClick = { networkSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.HOTFIX,
                            iconStyle = iconStyle,
                            title = "更新线路配置",
                            subtitle = "本地三源通道自检（Phase 1 离线演示）",
                            tail = "探活",
                            onClick = {
                                probeTip = "三源隔离通道状态正常：JM 独立池 · 哔咔独立池 · ${if (settings.realm == Realm.EX) "Ex里站" else "E表站"}单并发池"
                            },
                        )
                    }
                }

                // Group 4: 隐私与安全 (14_mine_settings_390.png & 22_woodfish_loaded.png)
                if (matches("隐私", "安全", "锁", "木鱼", "伪装", "图标", "截屏", "后台", "防窥", "遮罩")) {
                    SettingsSection(title = "隐私与安全") {
                        val lockTail = when {
                            state.lock?.method != null -> buildString {
                                append(if (state.lock.method == LockMethod.PIN) "数字密码" else "图案锁")
                                if (state.lock.duress) append(" · 木鱼")
                            }
                            else -> "未开启"
                        }
                        ProtoRowItem(
                            icon = ManbanIconKey.LOCK,
                            iconStyle = iconStyle,
                            title = "应用锁与胁迫木鱼",
                            subtitle = "PIN / 图案 / 生物识别与胁迫木鱼伪装",
                            tail = lockTail,
                            onClick = { lockSheetOpen = true },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.DISGUISE,
                            iconStyle = iconStyle,
                            title = "应用图标与名称伪装",
                            subtitle = "仅支持 默认漫瓣三合 / 静心木鱼",
                            tail = if (settings.disguise == Disguise.WOODFISH) "木鱼" else "漫瓣三合",
                            onClick = { disguiseSheetOpen = true },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.SHIELD,
                            iconStyle = iconStyle,
                            title = "封面隐私遮罩",
                            subtitle = "公共场合一键模糊主页与书架封面",
                            checked = settings.privacy.coverVeil,
                            onCheckedChange = {
                                onIntent(MineIntent.Protect(settings.privacy.copy(coverVeil = it)))
                            },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.BG_GUARD,
                            iconStyle = iconStyle,
                            title = "后台防窥",
                            subtitle = "隐藏系统最近任务缩略图快照",
                            checked = settings.privacy.hideRecents,
                            onCheckedChange = {
                                onIntent(MineIntent.Protect(settings.privacy.copy(hideRecents = it)))
                            },
                        )
                        RowHairline()
                        ProtoSwitchRow(
                            icon = ManbanIconKey.FLAG_SECURE,
                            iconStyle = iconStyle,
                            title = "防截屏保护",
                            subtitle = "开启 Android FLAG_SECURE 禁止截屏录屏",
                            checked = settings.privacy.preventScreenshots,
                            onCheckedChange = {
                                onIntent(MineIntent.Protect(settings.privacy.copy(preventScreenshots = it)))
                            },
                        )
                    }
                }

                // Group 5: 数据与存储
                if (matches("数据", "存储", "备份", "导出", "导入", "缓存", "清理")) {
                    SettingsSection(title = "数据与存储") {
                        ProtoRowItem(
                            icon = ManbanIconKey.BACKUP,
                            iconStyle = iconStyle,
                            title = "导出 JSON 备份（v5）",
                            subtitle = "收藏、进度与偏好（不含应用锁与代理）",
                            tail = "导出",
                            onClick = { exportBackupLauncher.launch("manban-backup-v5.json") },
                        )
                        RowHairline()
                        ProtoRowItem(
                            icon = ManbanIconKey.PATH,
                            iconStyle = iconStyle,
                            title = "导入并预览备份",
                            subtitle = "兼容 v5 / v4，自动按较新进度合并",
                            tail = "导入",
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        )
                        RowHairline()
                        val cacheStr = state.cacheBytes?.let { bytes ->
                            String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                        } ?: "计算中"
                        ProtoRowItem(
                            icon = ManbanIconKey.CLEAR_CACHE,
                            iconStyle = iconStyle,
                            title = "清理图片磁盘缓存",
                            subtitle = "仅清缩略图与页面缓存，不删离线下载",
                            tail = cacheStr,
                            onClick = { onIntent(MineIntent.ClearCache) },
                        )
                    }
                }
            }
        }
    }

    // Sheet 1: Appearance (Theme + 5 Palettes)
    if (appearanceSheetOpen && settings != null) {
        val p = settings.portable
        ModalBottomSheet(onDismissRequest = { appearanceSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("主题模式与强调色", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Theme.entries.forEach { t ->
                        SelectChip(t.labelZh(), p.theme == t, colors.pillActiveBg, selectedText = colors.pillActiveText) {
                            onIntent(MineIntent.Appearance(t, p.palette, p.icons, p.splash, settings.lightFrost))
                        }
                    }
                }
                Text("主题强调色（5 款）", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Palette.entries.forEach { pal ->
                        val palColor = pal.accentColor(colors.isDark)
                        SelectChip(pal.labelZh(), p.palette == pal, palColor) {
                            onIntent(MineIntent.Appearance(p.theme, pal, p.icons, p.splash, settings.lightFrost))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Sheet 2: Icon Style Visual Selector (3 styles)
    if (iconStyleSheetOpen && settings != null) {
        val p = settings.portable
        ModalBottomSheet(onDismissRequest = { iconStyleSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("设置图标风格", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Icons.entries.forEach { st ->
                    val selected = p.icons == st
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (selected) colors.accentSoft else colors.cardSolid)
                            .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else colors.cardBorder, RoundedCornerShape(15.dp))
                            .clickable {
                                onIntent(MineIntent.Appearance(p.theme, p.palette, st, p.splash, settings.lightFrost))
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RowIconBadge(ManbanIconKey.THEME, st)
                            RowIconBadge(ManbanIconKey.MOTION, st)
                            RowIconBadge(ManbanIconKey.SOURCES, st)
                            Text(st.labelZh(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        }
                        if (selected) ManbanGlyph(ManbanIconKey.CHECK, colors.accent, size = 18.dp)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Sheet 3: 5-Grid Columns & Page Limits
    if (gridSheetOpen && settings != null) {
        val p = settings.portable
        ModalBottomSheet(onDismissRequest = { gridSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("网格列数与每页数量", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Grid.entries.forEach { g ->
                    val gp = p.grids[g] ?: GridPrefs(0, if (g == Grid.EXPLORE || g == Grid.SEARCH) 40 else 24)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(g.labelZh(), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val colLabel = if (gp.columns == 0) "自适应" else "${gp.columns} 列"
                            SelectChip(colLabel, gp.columns > 0, colors.accent) {
                                val nextCol = (gp.columns + 1) % 7
                                onIntent(MineIntent.Layout(g, gp.copy(columns = nextCol)))
                            }
                            val limits = listOf(12, 24, 36, 40)
                            SelectChip("${gp.limit}/页", false, colors.accent) {
                                val nextLim = limits[(limits.indexOf(gp.limit) + 1) % limits.size]
                                onIntent(MineIntent.Layout(g, gp.copy(limit = nextLim)))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Sheet 4: 6+1 Loader Visual Preview Sheet (1:1 Match to 15_mine_motion_390.png; LazyColumn so offscreen loaders dispose!)
    if (motionSheetOpen && settings != null) {
        ModalBottomSheet(onDismissRequest = { motionSheetOpen = false }, containerColor = colors.glassStrong) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "motion_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("阅读器翻页加载动画", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.inputBg)
                                .clickable { motionSheetOpen = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 15.dp)
                        }
                    }
                }
                items(ConcreteReaderStyles.chunked(3), key = { row -> row.joinToString("_") { it.name } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        rowItems.forEach { st ->
                            val selected = settings.reader.style == st
                            val shape = RoundedCornerShape(16.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(if (selected) colors.accentSoft else colors.cardSolid)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.accent else colors.cardBorder,
                                        shape = shape,
                                    )
                                    .clickable {
                                        onIntent(MineIntent.Reading(settings.reader.copy(style = st)))
                                    }
                                    .padding(vertical = 14.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                ManbanLoader(
                                    scene = LoadScene.READER,
                                    readerStyle = st,
                                    active = motionSheetOpen,
                                    size = 34.dp,
                                    onDarkCanvas = colors.isDark,
                                )
                                Text(
                                    text = st.labelZh(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                item(key = "motion_random") {
                    val randomSelected = settings.reader.style == ReaderLoadStyle.RANDOM
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (randomSelected) colors.accentSoft else colors.cardSolid)
                            .border(
                                width = if (randomSelected) 1.5.dp else 1.dp,
                                color = if (randomSelected) colors.accent else colors.cardBorder,
                                shape = shape,
                            )
                            .clickable {
                                onIntent(MineIntent.Reading(settings.reader.copy(style = ReaderLoadStyle.RANDOM)))
                            }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RandomSwitchPreviewIcon(tint = colors.textPrimary, size = 28.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "随机切换",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (randomSelected) colors.accent else colors.textPrimary,
                        )
                    }
                }
                item(key = "motion_footnote") {
                    Text(
                        text = "开屏固定「漫瓣三叶旋」，搜索固定「液态融合水滴」，详情与列表固定「三源电平律动柱」；阅读器翻页支持以上 6 款自由切换或每次随机。",
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
                    )
                }
            }
        }
    }

    // Sheet 5: Tabbed Per-Source Network & Proxy Sheet (JM / Pica / EH isolated)
    if (networkSheetOpen && settings != null) {
        SourceNetworkTabbedSheet(
            settings = settings,
            onDismiss = { networkSheetOpen = false },
            onSaveSource = { src, nextPrefs, nextRealm ->
                onIntent(MineIntent.Network(src, nextPrefs))
                if (src == Source.EH && nextRealm != settings.realm) {
                    onIntent(MineIntent.EhRealm(nextRealm))
                }
            },
        )
    }

    // Sheet 6: Icon Disguise Sheet (1:1 Match to 22_woodfish_loaded.png — Default + Woodfish ONLY!)
    if (disguiseSheetOpen && settings != null) {
        var draftDisguise by remember(settings.disguise) { mutableStateOf(settings.disguise) }
        ModalBottomSheet(onDismissRequest = { disguiseSheetOpen = false }, containerColor = colors.glassStrong) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("应用图标与名称伪装", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.inputBg)
                            .clickable { disguiseSheetOpen = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = 15.dp)
                    }
                }

                // Dark frosted live Android launcher preview card (22_woodfish_loaded.png)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF1F2739), Color(0xFF131926))),
                        )
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Android 桌面实时效果预览", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) "木鱼" else "漫瓣三合",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = "切换系统 activity-alias 启动器图标与名称，并联动后台遮挡外观。",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = Color(0xFFCBD5E1),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (draftDisguise == Disguise.WOODFISH) {
                            WoodfishEmblem(size = 56.dp)
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_app_petal_art),
                                contentDescription = "漫瓣三合图标",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(15.dp)),
                            )
                        }
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) "木鱼" else "漫瓣三合",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                // 2-column selector cards (Default vs Woodfish ONLY)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DisguiseOptionCard(
                        title = "漫瓣三合",
                        subtitle = "三源聚合",
                        selected = draftDisguise == Disguise.DEFAULT,
                        accent = BrandColors.Eh,
                        icon = {
                            Image(
                                painter = painterResource(R.drawable.ic_app_petal_art),
                                contentDescription = "漫瓣三合",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(11.dp)),
                            )
                        },
                        onClick = { draftDisguise = Disguise.DEFAULT },
                        modifier = Modifier.weight(1f),
                    )
                    DisguiseOptionCard(
                        title = "木鱼",
                        subtitle = "静心木鱼",
                        selected = draftDisguise == Disguise.WOODFISH,
                        accent = BrandColors.Eh,
                        icon = { WoodfishEmblem(size = 42.dp) },
                        onClick = { draftDisguise = Disguise.WOODFISH },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Dark ink primary apply button (22_woodfish_loaded.png)
                Button(
                    onClick = {
                        onIntent(MineIntent.Icon(draftDisguise))
                        disguiseSheetOpen = false
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.pillActiveBg,
                        contentColor = colors.pillActiveText,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("完成并应用伪装", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Sheet 7: App Lock Configuration Sheet (all security fixes preserved!)
    if (lockSheetOpen) {
        AppLockConfigSheet(
            lockInfo = state.lock,
            onDismiss = { lockSheetOpen = false },
            onSubmit = { change ->
                lockSheetOpen = false
                onIntent(MineIntent.ConfigureLock(change))
            },
        )
    }

    // Backup Import Preview & Merge Dialog
    state.preview?.let { preview ->
        var applyPrefs by remember(preview.token) { mutableStateOf(preview.preferences != null) }
        AlertDialog(
            onDismissRequest = { onIntent(MineIntent.Discard) },
            containerColor = colors.cardSolid,
            title = { Text("备份导入预览（v${preview.version}）", fontWeight = FontWeight.Bold, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("新增收藏：${preview.addFavorites} 部", color = colors.textPrimary)
                    Text("更新较新进度：${preview.updateHistory} 条", color = colors.textPrimary)
                    Text("更新章节标记：${preview.updateMarks} 条", color = colors.textPrimary)
                    Text("本机较新保留：${preview.kept} 条", color = colors.textSecondary)
                    if (preview.skipped.isNotEmpty()) {
                        Text(
                            text = "跳过条目（${preview.skipped.size}）：${preview.skipped.take(3).joinToString("；")}",
                            color = BrandColors.Warning,
                            fontSize = 12.sp,
                        )
                    }
                    if (preview.preferences != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = applyPrefs, onCheckedChange = { applyPrefs = it })
                            Text("同时应用备份中的外观与布局偏好", fontSize = 12.sp, color = colors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onIntent(MineIntent.Merge(preview.token, applyPrefs)) }) {
                    Text("确认合并")
                }
            },
            dismissButton = {
                TextButton(onClick = { onIntent(MineIntent.Discard) }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun DisguiseOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = if (colors.isDark) 0.16f else 0.08f) else colors.cardSolid)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        icon()
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceNetworkTabbedSheet(
    settings: com.manbansanhe.app.contract.Settings,
    onDismiss: () -> Unit,
    onSaveSource: (Source, com.manbansanhe.app.contract.SourcePrefs, Realm) -> Unit,
) {
    val colors = LocalManbanColors.current
    var activeSource by remember { mutableStateOf(Source.JM) }
    val sp = settings.sources[activeSource] ?: com.manbansanhe.app.contract.SourcePrefs(
        included = true,
        apiRoute = "default",
        imageRoute = "default",
        quality = Quality.HIGH,
        original = false,
        parallel = if (activeSource == Source.EH) 1 else 2,
        proxy = ProxyPolicy.FollowSystem,
    )
    var included by remember(activeSource, sp) { mutableStateOf(sp.included) }
    var original by remember(activeSource, sp) { mutableStateOf(sp.original) }
    var parallel by remember(activeSource, sp) { mutableIntStateOf(sp.parallel) }
    var quality by remember(activeSource, sp) { mutableStateOf(sp.quality) }
    var realm by remember(activeSource, settings.realm) { mutableStateOf(settings.realm) }
    var proxyMode by remember(activeSource, sp) {
        mutableStateOf(
            when (sp.proxy) {
                is ProxyPolicy.Http -> "HTTP"
                ProxyPolicy.Direct -> "DIRECT"
                ProxyPolicy.FollowSystem -> "SYSTEM"
            },
        )
    }
    var proxyHost by remember(activeSource, sp) { mutableStateOf((sp.proxy as? ProxyPolicy.Http)?.host ?: "127.0.0.1") }
    var proxyPort by remember(activeSource, sp) { mutableStateOf(((sp.proxy as? ProxyPolicy.Http)?.port ?: 7890).toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("分源策略与独立网络通道", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)

            // Source switcher tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Source.entries.forEach { s ->
                    SelectChip(s.fullNameZh(realm == Realm.EX), activeSource == s, s.brandColor(realm == Realm.EX)) {
                        activeSource = s
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("参与首页三源聚合", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                ProtoSwitch(checked = included, onCheckedChange = { included = it })
            }

            if (activeSource == Source.EH) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("表站 E-Hentai", realm == Realm.STANDARD, BrandColors.Eh) { realm = Realm.STANDARD }
                    SelectChip("里站 ExHentai", realm == Realm.EX, BrandColors.Ex) { realm = Realm.EX }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("优先加载原图（强制低并发保护）", fontSize = 13.sp, color = colors.textPrimary)
                    ProtoSwitch(checked = original, onCheckedChange = { original = it })
                }
            }

            if (activeSource == Source.PICA) {
                Text("哔咔图片画质", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quality.entries.forEach { q ->
                        SelectChip(q.name, quality == q, BrandColors.Pica) { quality = q }
                    }
                }
            }

            if (activeSource != Source.EH) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("独立并发线程数", fontSize = 13.sp, color = colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 4).forEach { n ->
                            SelectChip("$n", parallel == n, activeSource.brandColor()) { parallel = n }
                        }
                    }
                }
            }

            Text("独立代理策略（绝不串源）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("跟随 VPN", proxyMode == "SYSTEM", activeSource.brandColor(realm == Realm.EX)) { proxyMode = "SYSTEM" }
                SelectChip("HTTP 代理", proxyMode == "HTTP", activeSource.brandColor(realm == Realm.EX)) { proxyMode = "HTTP" }
                SelectChip("直连", proxyMode == "DIRECT", activeSource.brandColor(realm == Realm.EX)) { proxyMode = "DIRECT" }
            }

            if (proxyMode == "HTTP") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proxyHost,
                        onValueChange = { proxyHost = it },
                        label = { Text("Host") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f),
                    )
                    OutlinedTextField(
                        value = proxyPort,
                        onValueChange = { proxyPort = it.filter(Char::isDigit) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f),
                    )
                }
            }

            Button(
                onClick = {
                    val policy = when (proxyMode) {
                        "HTTP" -> ProxyPolicy.Http(proxyHost.trim().ifBlank { "127.0.0.1" }, (proxyPort.toIntOrNull() ?: 7890).coerceIn(1, 65535))
                        "DIRECT" -> ProxyPolicy.Direct
                        else -> ProxyPolicy.FollowSystem
                    }
                    onSaveSource(
                        activeSource,
                        sp.copy(
                            included = included,
                            original = original,
                            quality = quality,
                            parallel = if (activeSource == Source.EH) 1 else parallel.coerceIn(1, 4),
                            proxy = policy,
                        ),
                        realm,
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = activeSource.brandColor(realm == Realm.EX), contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Text("保存 ${activeSource.shortNameZh()} 独立通道", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/* ============================================================================
   3. APP LOCK CONFIGURATION SHEET (All security fixes preserved 100%)
   ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppLockConfigSheet(
    lockInfo: com.manbansanhe.app.contract.LockInfo?,
    onDismiss: () -> Unit,
    onSubmit: (LockChange) -> Unit,
) {
    val colors = LocalManbanColors.current
    val currentlyEnabled = lockInfo?.method != null
    var method by remember(lockInfo) { mutableStateOf(lockInfo?.method ?: LockMethod.PIN) }
    var biometric by remember(lockInfo) { mutableStateOf(lockInfo?.biometric ?: false) }
    var step by remember { mutableIntStateOf(if (currentlyEnabled) 0 else 1) } // 0=verify current, 1=primary1, 2=primary2, 3=duress(opt)
    var currentSecret by remember { mutableStateOf<CharArray?>(null) }
    var firstPrimary by remember { mutableStateOf<CharArray?>(null) }
    var confirmedPrimary by remember { mutableStateOf<CharArray?>(null) }
    var statusTip by remember {
        mutableStateOf(if (currentlyEnabled) "请先输入当前主凭据以修改或关闭应用锁" else "设置新主凭据（第 1 次）")
    }

    DisposableEffect(Unit) {
        onDispose {
            currentSecret?.fill('\u0000')
            firstPrimary?.fill('\u0000')
            confirmedPrimary?.fill('\u0000')
        }
    }

    fun selectNewMethod(next: LockMethod) {
        if (method == next) return
        method = next
        firstPrimary?.fill('\u0000')
        firstPrimary = null
        confirmedPrimary?.fill('\u0000')
        confirmedPrimary = null
        if (step >= 1) {
            step = 1
            statusTip = "已切换锁定方式，请重新输入新主凭据（第 1 次）"
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.glassStrong) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("应用锁与胁迫木鱼设置", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
            if (step == 1 && firstPrimary == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("数字密码", method == LockMethod.PIN, colors.accent) { selectNewMethod(LockMethod.PIN) }
                    SelectChip("图案锁", method == LockMethod.PATTERN, colors.accent) { selectNewMethod(LockMethod.PATTERN) }
                }
            }
            if (!currentlyEnabled || step >= 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("同时启用强生物识别（BiometricPrompt）", fontSize = 13.sp, color = colors.textPrimary)
                    ProtoSwitch(checked = biometric, onCheckedChange = { biometric = it })
                }
            }
            Text(statusTip, fontSize = 13.sp, color = colors.textSecondary)

            val onSecretEntered: (CharArray) -> Unit = { input ->
                when (step) {
                    0 -> {
                        currentSecret = input
                        step = 1
                        statusTip = "已记录当前凭据；请输入新主凭据（第 1 次），或点击下方关闭应用锁"
                    }
                    1 -> {
                        firstPrimary = input
                        step = 2
                        statusTip = "请再次确认新主凭据（第 2 次）"
                    }
                    2 -> {
                        val first = firstPrimary
                        if (first != null && first.contentEquals(input)) {
                            confirmedPrimary = input
                            step = 3
                            statusTip = "主凭据已确认！可选：输入同类型的「胁迫密码」进入木鱼，或直接保存"
                        } else {
                            input.fill('\u0000')
                            firstPrimary?.fill('\u0000')
                            firstPrimary = null
                            step = 1
                            statusTip = "两次输入不一致，请重新输入新主凭据"
                        }
                    }
                    3 -> {
                        val primary = confirmedPrimary
                        if (primary != null && primary.contentEquals(input)) {
                            input.fill('\u0000')
                            statusTip = "胁迫凭据不能与主凭据相同，请重新输入"
                        } else {
                            onSubmit(LockChange(currentSecret, method, primary, input, biometric))
                        }
                    }
                }
            }

            if (method == LockMethod.PIN) {
                PinKeypadInput(enabled = true, onSubmit = onSecretEntered)
            } else {
                PatternLockPad(enabled = true, onComplete = onSecretEntered)
            }

            if (step == 3 && confirmedPrimary != null) {
                Button(
                    onClick = { onSubmit(LockChange(currentSecret, method, confirmedPrimary, null, biometric)) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("不设胁迫密码，直接保存")
                }
            }
            if (currentlyEnabled && currentSecret != null) {
                TextButton(
                    onClick = { onSubmit(LockChange(currentSecret, null, null, null, false)) },
                ) {
                    Text("关闭应用锁", color = BrandColors.Danger, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        SubPageTopBar(title = "我的评论", onBack = onBack)
        if (state.comments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无本地评论记录", color = colors.textMuted, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.comments, key = { it.id }) { comment ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenDetail(comment.editionId) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(comment.body, fontSize = 14.sp, lineHeight = 20.sp, color = colors.textPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("版本 #${comment.editionId}", fontSize = 11.sp, color = colors.textMuted)
                            Text("点击查看作品 ›", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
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
                .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 112.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_petal_art),
                contentDescription = "漫瓣三合",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp)),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("漫瓣三合 · A 探索版", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Text("v14 原生复刻 · Kotlin + Jetpack Compose", fontSize = 12.sp, color = colors.textMuted)
            }
            MineCardContainer {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("架构特点", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 三源（JM天堂 / 哔咔漫画 / E站）独立通道、独立代理与并发池隔离\n" +
                            "• 跨源换源映射预览不破坏原源历史，支持 Room 18 表离线持久化与 CBZ 导出\n" +
                            "• 独立 Keystore 加密锁仓、防截屏与静心木鱼胁迫伪装",
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = colors.textSecondary,
                    )
                }
            }
            MineCardContainer {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("设计参考与开源致谢", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 电平律动加载动效参考 UI Moments Level Bars（Copyright 2026 guanmo-ai，MIT License）\n" +
                            "• 交互与三源架构参考：jmcomic-next、PicaComic-Mod、PicaX、Venera、EhViewer、Mihon",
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
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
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
private fun SettingsSection(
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
private fun MineCardContainer(content: @Composable () -> Unit) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(18.dp)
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
private fun RowHairline() {
    val colors = LocalManbanColors.current
    HorizontalDivider(color = colors.divider, thickness = 0.75.dp, modifier = Modifier.padding(start = 60.dp))
}

@Composable
private fun ProtoRowItem(
    icon: ManbanIconKey,
    iconStyle: Icons,
    title: String,
    subtitle: String,
    tail: String,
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
        RowIconBadge(icon = icon, style = iconStyle, boxSize = 36.dp)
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
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (tail.isNotEmpty()) {
                Text(
                    text = tail,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                )
            }
            ManbanGlyph(ManbanIconKey.CHEVRON_RIGHT, colors.textMuted, size = 15.dp)
        }
    }
}

@Composable
private fun ProtoSwitchRow(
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
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RowIconBadge(icon = icon, style = iconStyle, boxSize = 36.dp)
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
private fun SelectChip(
    label: String,
    selected: Boolean,
    accent: Color,
    selectedText: Color = Color.White,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent else colors.inputBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) selectedText else colors.textPrimary,
        )
    }
}
