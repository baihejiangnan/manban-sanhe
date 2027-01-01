package com.manbansanhe.app.ui.screen.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.ExcludeRule
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.TagRef
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.data.prefs.ConcreteSplashStyles
import com.manbansanhe.app.data.prefs.MotionPrefsStore
import com.manbansanhe.app.data.prefs.RefreshMotionStyle
import com.manbansanhe.app.data.prefs.SearchMotionStyle
import com.manbansanhe.app.data.prefs.SplashMotionStyle
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.motion.PetaloMangaSplashPreview
import com.manbansanhe.app.ui.designsystem.motion.ThreePetalBrandLogo
import com.manbansanhe.app.ui.designsystem.motion.labelZh
import com.manbansanhe.app.ui.designsystem.motion.normalizeReaderLoadStyle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.manbansanhe.app.data.repository.CatalogFilters
import kotlinx.coroutines.delay
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh
import kotlinx.coroutines.launch
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteId
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.accentColor

@Composable
private fun VisualSubTopBar(title: String, onBack: () -> Unit) {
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
                .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(ManbanSize.Lg)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = ManbanSize.Sm)
            }
            Spacer(modifier = Modifier.width(ManbanSpace.Xxs))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.75.dp).background(colors.headerHairline))
    }
}

private fun Palette.labelZhShort(): String = when (this) {
    Palette.INK -> "海盐蓝"
    Palette.ROSE -> "极简墨白"
    Palette.PINE -> "冰川青"
    Palette.AMBER -> "鎏香金"
    Palette.WISTERIA -> "鸢尾紫"
}

private enum class InterfaceColorMode(val label: String) {
    MONO("极简墨白"),
    SINGLE("单色主题"),
    FLOW("三源流光"),
}

/**
 * 独立「调色板」二级页面（一屏极简精修版）：
 * - 顶栏右侧集成「浅 / 深 / 自动」胶囊；
 * - 1 条轻盈三原色液态渐变预览条；
 * - 1 张 Apple 式统一分组卡（发丝线隔开 3 栏，零废话、无需滚动）：
 *   1. 界面风格（极简墨白 / 单色主题 + 无框 4 颗零撞车色珠 / 三源流光）
 *   2. 三源釉色（4 列液态柔光小色卡 + 3 枚交叠釉彩珠，「夜璃」居最右带暗夜底与 ☾ 标识）
 *   3. 深色自动切换「夜璃」极简单行开关
 */
@Composable
fun PaletteSubScreen(
    state: MineState,
    onIntent: (MineIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val settings = state.settings
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val ctx = LocalContext.current
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh
    val ex = BrandColors.Ex

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        // 顶栏右侧集成 浅 / 深 / 自动 切换胶囊，省掉一整行冗余占位
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.headerStuckBg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(ManbanSize.Lg)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = ManbanSize.Sm)
                    }
                    Spacer(modifier = Modifier.width(ManbanSpace.Xxs))
                    Text("调色板", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                }

                if (settings != null) {
                    val p = settings.portable
                    Row(
                        modifier = Modifier
                            .padding(end = ManbanSpace.Xs)
                            .clip(RoundedCornerShape(ManbanRadius.Pill))
                            .background(colors.cardSolid)
                            .border(0.8.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Pill))
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Theme.entries.forEach { t ->
                            val active = p.theme == t
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Pill))
                                    .background(if (active) colors.accent else Color.Transparent)
                                    .clickable {
                                        onIntent(MineIntent.Appearance(t, p.palette, p.icons, p.splash, settings.lightFrost))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = when (t) {
                                        Theme.LIGHT -> "浅"
                                        Theme.DARK -> "深"
                                        Theme.SYSTEM -> "自动"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (active) colors.onAccent else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(0.75.dp).background(colors.headerHairline))
        }

        if (settings == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ManbanLoader(scene = LoadScene.DETAIL, size = 40.dp, label = "正在读取配置")
            }
        } else {
            val p = settings.portable
            val isDark = colors.isDark
            val effectiveGlaze = when {
                isDark && brandPrefs.autoNightPalette -> BrandPaletteId.NIGHT
                !isDark && brandPrefs.paletteId.darkOnly -> BrandPaletteId.APPLE
                else -> brandPrefs.paletteId
            }
            val effectivePalette = if (brandPrefs.monochromeDefaultActive) Palette.ROSE else p.palette
            val currentMode = when {
                brandPrefs.followPlatformAccent -> InterfaceColorMode.FLOW
                effectivePalette == Palette.ROSE -> InterfaceColorMode.MONO
                else -> InterfaceColorMode.SINGLE
            }
            val modeSummaryLabel = when (currentMode) {
                InterfaceColorMode.MONO -> "极简墨白"
                InterfaceColorMode.SINGLE -> effectivePalette.labelZhShort()
                InterfaceColorMode.FLOW -> "三源流光"
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = ManbanSpace.PageHorizontal,
                        end = ManbanSpace.PageHorizontal,
                        top = ManbanSpace.Md,
                        bottom = 112.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                // 1. 轻盈液态渐变预览条
                val stripShape = RoundedCornerShape(ManbanRadius.Xl)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(stripShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    jm.copy(alpha = if (isDark) 0.22f else 0.14f),
                                    pica.copy(alpha = if (isDark) 0.16f else 0.10f),
                                    eh.copy(alpha = if (isDark) 0.22f else 0.14f),
                                ),
                            ),
                        )
                        .border(0.85.dp, colors.cardBorder, stripShape)
                        .padding(horizontal = ManbanSpace.Md, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        ThreePetalBrandLogo(size = 26.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${effectiveGlaze.label} · $modeSummaryLabel",
                                color = colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf("JM" to jm, "哔咔" to pica, "E站" to eh, "Ex" to ex).forEach { (lbl, col) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(col))
                                        Text(lbl, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.cardSolid)
                            .border(1.dp, colors.cardBorder, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-2).dp)) {
                            listOf(jm, pica, eh).forEach { dot ->
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(dot),
                                )
                            }
                        }
                        Text(
                            text = when (currentMode) {
                                InterfaceColorMode.MONO -> "极简"
                                InterfaceColorMode.SINGLE -> effectivePalette.labelZhShort()
                                InterfaceColorMode.FLOW -> "流光"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                        )
                    }
                }

                // 2. 统一单张 Apple 式分组大卡（发丝线隔开 3 栏，零多卡堆叠）
                val groupShape = RoundedCornerShape(ManbanRadius.Xl)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(groupShape)
                        .background(colors.cardSolid)
                        .border(0.85.dp, colors.cardBorder, groupShape),
                ) {
                    // 栏 A：界面风格（3 段切钮 + 单色主题时无框展开 4 颗零撞车色珠）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(ManbanSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("界面风格", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                            Text(
                                text = when (currentMode) {
                                    InterfaceColorMode.MONO -> "纯净墨白"
                                    InterfaceColorMode.SINGLE -> effectivePalette.labelZhShort()
                                    InterfaceColorMode.FLOW -> "随站点流光"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted,
                            )
                        }

                        // 3 段风格胶囊
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.inputBg)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            InterfaceColorMode.entries.forEach { mode ->
                                val active = currentMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (active) colors.cardSolid else Color.Transparent)
                                        .border(
                                            width = if (active) 0.75.dp else 0.dp,
                                            color = if (active) colors.cardBorder else Color.Transparent,
                                            shape = RoundedCornerShape(11.dp),
                                        )
                                        .clickable {
                                            when (mode) {
                                                InterfaceColorMode.MONO -> {
                                                    BrandPaletteStore.setCustomAccentChosen(ctx)
                                                    BrandPaletteStore.setFollowPlatformAccent(ctx, false)
                                                    onIntent(MineIntent.Appearance(p.theme, Palette.ROSE, p.icons, p.splash, settings.lightFrost))
                                                }
                                                InterfaceColorMode.SINGLE -> {
                                                    BrandPaletteStore.setCustomAccentChosen(ctx)
                                                    BrandPaletteStore.setFollowPlatformAccent(ctx, false)
                                                    val targetPal = if (effectivePalette == Palette.ROSE) Palette.INK else effectivePalette
                                                    onIntent(MineIntent.Appearance(p.theme, targetPal, p.icons, p.splash, settings.lightFrost))
                                                }
                                                InterfaceColorMode.FLOW -> {
                                                    BrandPaletteStore.setFollowPlatformAccent(ctx, true)
                                                }
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) {
                                            if (currentMode == InterfaceColorMode.SINGLE) colors.accent else colors.textPrimary
                                        } else {
                                            colors.textSecondary
                                        },
                                    )
                                }
                            }
                        }

                        // 仅选中「单色主题」时轻盈展开 4 颗无框零撞车色珠（海盐蓝 / 冰川青 / 鸢尾紫 / 鎏香金）
                        if (currentMode == InterfaceColorMode.SINGLE) {
                            val singlePalettes = listOf(Palette.INK, Palette.PINE, Palette.WISTERIA, Palette.AMBER)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                singlePalettes.forEach { pal ->
                                    val selected = effectivePalette == pal
                                    val orbColor = pal.accentColor(isDark)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                BrandPaletteStore.setCustomAccentChosen(ctx)
                                                BrandPaletteStore.setFollowPlatformAccent(ctx, false)
                                                onIntent(MineIntent.Appearance(p.theme, pal, p.icons, p.splash, settings.lightFrost))
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    width = if (selected) 2.dp else 0.dp,
                                                    color = if (selected) orbColor else Color.Transparent,
                                                    shape = CircleShape,
                                                )
                                                .padding(3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                                    .background(orbColor),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = pal.labelZhShort(),
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (selected) orbColor else colors.textMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ManbanSpace.Md)
                            .height(0.75.dp)
                            .background(colors.divider),
                    )

                    // 栏 B：三源釉色（4 列液态柔光小色卡 + 3 枚交叠釉彩珠，夜璃居最右）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(ManbanSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("三源釉色", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                            Text(effectiveGlaze.label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                        }

                        val orderedGlazes = listOf(
                            BrandPaletteId.APPLE,
                            BrandPaletteId.APRICOT,
                            BrandPaletteId.DEFAULT,
                            BrandPaletteId.NIGHT,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            orderedGlazes.forEach { bp ->
                                val locked = bp.darkOnly && !isDark
                                val selected = bp == effectiveGlaze
                                val preview = BrandPaletteStore.resolve(bp, dark = bp.darkOnly || isDark, autoNight = false)
                                val ringColor = if (currentMode == InterfaceColorMode.MONO) colors.textPrimary else colors.accent
                                val tileShape = RoundedCornerShape(12.dp)
                                val tileBg = if (bp.darkOnly) {
                                    Brush.linearGradient(listOf(Color(0xFF161B29), Color(0xFF0D1018)))
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            preview.jm.copy(alpha = if (isDark) 0.16f else 0.12f),
                                            preview.pica.copy(alpha = if (isDark) 0.12f else 0.08f),
                                            preview.eh.copy(alpha = if (isDark) 0.16f else 0.12f),
                                        ),
                                    )
                                }
                                val beadRim = if (bp.darkOnly) Color(0xFF161B29) else if (isDark) Color(0xFF181C27) else Color.White

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .alpha(if (locked) 0.45f else 1f)
                                        .clickable {
                                            if (locked) {
                                                GlobalFeedbackBus.toast("「夜璃」为深色专属，切换深色后自动生效", FeedbackTone.INFO)
                                            } else {
                                                if (isDark && brandPrefs.autoNightPalette && bp != BrandPaletteId.NIGHT) {
                                                    BrandPaletteStore.setAutoNight(ctx, false)
                                                }
                                                BrandPaletteStore.setPalette(ctx, bp)
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 1.8.dp else 0.dp,
                                                color = if (selected) ringColor else Color.Transparent,
                                                shape = RoundedCornerShape(14.dp),
                                            )
                                            .padding(2.5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(40.dp)
                                                .clip(tileShape)
                                                .background(tileBg)
                                                .border(
                                                    0.75.dp,
                                                    if (bp.darkOnly) Color(0x26FFFFFF) else colors.cardBorder,
                                                    tileShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (bp.darkOnly) {
                                                Text(
                                                    text = "☾",
                                                    fontSize = 9.sp,
                                                    color = Color(0xCCCBD5E1),
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 2.dp, end = 5.dp),
                                                )
                                            }
                                            // 3 枚交叠釉彩圆珠
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy((-5).dp),
                                            ) {
                                                listOf(preview.jm, preview.pica, preview.eh).forEach { dot ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(dot)
                                                            .border(1.5.dp, beadRim, CircleShape),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = bp.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) colors.textPrimary else colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ManbanSpace.Md)
                            .height(0.75.dp)
                            .background(colors.divider),
                    )

                    // 栏 C：深色自动切换「夜璃」极简单行开关
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { BrandPaletteStore.setAutoNight(ctx, !brandPrefs.autoNightPalette) }
                            .padding(horizontal = ManbanSpace.Md, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "深色自动切换「夜璃」",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        ProtoSwitch(
                            checked = brandPrefs.autoNightPalette,
                            onCheckedChange = { BrandPaletteStore.setAutoNight(ctx, it) },
                        )
                    }
                }
            }
        }
    }
}

private enum class MotionPreviewStage {
    SPLASH,
    REFRESH,
    SEARCH,
    READER,
}

private data class ReaderMotionChoice(
    val style: ReaderLoadStyle,
    val title: String,
    val enName: String,
    val desc: String,
)

private val ReaderMotionChoices = listOf(
    ReaderMotionChoice(
        style = ReaderLoadStyle.PANELS,
        title = "极简胶囊心跳",
        enName = "Capsule Pulse",
        desc = "5 条超细圆角胶囊高斯波呼吸",
    ),
    ReaderMotionChoice(
        style = ReaderLoadStyle.BOOK,
        title = "莫比乌斯流光",
        enName = "Infinity Ribbon",
        desc = "∞ 无限轨迹丝滑光带循环滑行",
    ),
    ReaderMotionChoice(
        style = ReaderLoadStyle.RANDOM,
        title = "随机切换",
        enName = "Random Mix",
        desc = "每次翻页与换话在以上两款间轮换",
    ),
)

/**
 * 独立「加载与开屏动效」二级页面（方案 A · Apple 一页全览 3×2 紧凑格 + 唯一实时大展台）：
 * - 启动开屏：统一分组卡（冷启动总开关 + 3×2 六宫格：5 款紧凑三瓣动效 + 随机切换，锁死跟随三源釉彩色组）；
 * - 下拉刷新与列表：三叶玫瑰形变 / 星尘追逐点阵（纯净裸特效，零胶囊/零文字）；
 * - 聚合搜索：棱镜呼吸光环 / 液态呼吸光弧；
 * - 阅读器加载：极简胶囊心跳 / 莫比乌斯流光 / 随机切换（单行三列紧凑卡）；
 * - 卡片次标题全部保留英文动效名（enName）。
 */
@Composable
fun LoaderMotionSubScreen(
    state: MineState,
    onIntent: (MineIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val settings = state.settings
    val motionPrefs by MotionPrefsStore.prefs.collectAsState()
    var darkStagePreview by remember(colors.isDark) { mutableStateOf(colors.isDark) }
    var stageScene by remember { mutableStateOf(MotionPreviewStage.SPLASH) }
    var randomCycleTick by remember { mutableLongStateOf(0L) }
    var splashRandomTick by remember { mutableIntStateOf(0) }
    var splashReplayNonce by remember { mutableIntStateOf(0) }

    val savedReaderStyle = remember(settings?.reader?.style) {
        normalizeReaderLoadStyle(settings?.reader?.style ?: ReaderLoadStyle.PANELS)
    }

    LaunchedEffect(stageScene, savedReaderStyle) {
        if (stageScene == MotionPreviewStage.READER && savedReaderStyle == ReaderLoadStyle.RANDOM) {
            while (true) {
                delay(2200L)
                randomCycleTick++
            }
        }
    }

    LaunchedEffect(stageScene, motionPrefs.splashStyle) {
        if (stageScene == MotionPreviewStage.SPLASH && motionPrefs.splashStyle == SplashMotionStyle.RANDOM) {
            while (true) {
                delay(2500L)
                splashRandomTick++
            }
        }
    }

    val previewConcreteSplash = remember(motionPrefs.splashStyle, splashRandomTick) {
        if (motionPrefs.splashStyle == SplashMotionStyle.RANDOM) {
            ConcreteSplashStyles[Math.floorMod(splashRandomTick, ConcreteSplashStyles.size)]
        } else {
            motionPrefs.splashStyle
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        VisualSubTopBar(title = "加载与开屏动效", onBack = onBack)

        if (settings == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ManbanLoader(scene = LoadScene.DETAIL, size = 40.dp)
            }
        } else {
            val portable = settings.portable
            val stageBg = if (darkStagePreview) Color(0xFF0E1320) else colors.cardSolid
            val stageTitleColor = if (darkStagePreview) Color(0xFFF8FAFC) else colors.textPrimary
            val stageSubColor = if (darkStagePreview) Color(0xFF94A3B8) else colors.textSecondary

            val (sceneBadge, stageTitle, stageSubtitle) = when (stageScene) {
                MotionPreviewStage.SPLASH -> {
                    if (motionPrefs.splashStyle == SplashMotionStyle.RANDOM) {
                        Triple(
                            "开屏 · 随机轮播",
                            "随机 · ${previewConcreteSplash.label}",
                            previewConcreteSplash.desc,
                        )
                    } else {
                        Triple(
                            "开屏 · 实时试看",
                            motionPrefs.splashStyle.label,
                            motionPrefs.splashStyle.desc,
                        )
                    }
                }
                MotionPreviewStage.REFRESH -> Triple(
                    "下拉刷新 · 纯净试看",
                    motionPrefs.refreshStyle.label,
                    motionPrefs.refreshStyle.desc,
                )
                MotionPreviewStage.SEARCH -> Triple(
                    "聚合搜索 · 实时试看",
                    motionPrefs.searchStyle.label,
                    motionPrefs.searchStyle.desc,
                )
                MotionPreviewStage.READER -> {
                    if (savedReaderStyle == ReaderLoadStyle.RANDOM) {
                        val showing = if (randomCycleTick % 2L == 0L) ReaderLoadStyle.PANELS else ReaderLoadStyle.BOOK
                        Triple("阅读器 · 随机轮播", "随机 · ${showing.labelZh()}", "在极简胶囊心跳与莫比乌斯流光间轮换")
                    } else {
                        val ch = ReaderMotionChoices.firstOrNull { it.style == savedReaderStyle } ?: ReaderMotionChoices.first()
                        Triple("阅读器 · 当前生效", ch.title, ch.desc)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = ManbanSpace.PageHorizontal,
                        end = ManbanSpace.PageHorizontal,
                        top = ManbanSpace.Md,
                        bottom = 112.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {
                // 1. 唯一实时预览大展台（防多实例同跑耗电；开屏模式支持点按重播）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ManbanRadius.Xl))
                        .background(stageBg)
                        .border(
                            1.dp,
                            if (darkStagePreview) Color(0x28FFFFFF) else colors.cardBorder,
                            RoundedCornerShape(ManbanRadius.Xl),
                        )
                        .padding(ManbanSpace.Md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(ManbanRadius.Pill))
                                .background(colors.accent.copy(alpha = 0.18f))
                                .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xxs),
                        ) {
                            Text(
                                text = sceneBadge,
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (stageScene == MotionPreviewStage.SPLASH) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(ManbanRadius.Pill))
                                        .background(if (darkStagePreview) Color(0x22FFFFFF) else colors.inputBg)
                                        .clickable { splashReplayNonce++ }
                                        .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xxs),
                                ) {
                                    Text(
                                        text = "↻ 重播",
                                        color = stageSubColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Pill))
                                    .background(if (darkStagePreview) Color(0x22FFFFFF) else colors.inputBg)
                                    .clickable { darkStagePreview = !darkStagePreview }
                                    .padding(horizontal = ManbanSpace.Sm, vertical = ManbanSpace.Xxs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xxs),
                            ) {
                                ManbanGlyph(
                                    icon = if (darkStagePreview) ManbanIconKey.SUN else ManbanIconKey.MOON,
                                    tint = stageSubColor,
                                    size = ManbanSize.Xs,
                                )
                                Text(
                                    text = if (darkStagePreview) "浅色底" else "深色底",
                                    color = stageSubColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(ManbanSpace.Sm))
                    if (stageScene == MotionPreviewStage.SPLASH) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(196.dp)
                                .clip(RoundedCornerShape(ManbanRadius.Lg))
                                .border(
                                    1.dp,
                                    if (darkStagePreview) Color(0x28FFFFFF) else colors.cardBorder,
                                    RoundedCornerShape(ManbanRadius.Lg),
                                )
                                .clickable { splashReplayNonce++ },
                            contentAlignment = Alignment.Center,
                        ) {
                            PetaloMangaSplashPreview(
                                style = previewConcreteSplash,
                                active = true,
                                onDarkCanvas = darkStagePreview,
                                replayKey = splashReplayNonce + splashRandomTick * 1000,
                                cycleSec = if (motionPrefs.splashStyle == SplashMotionStyle.RANDOM) 2.5f else 2.7f,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .height(104.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (stageScene) {
                                MotionPreviewStage.REFRESH -> ManbanLoader(
                                    scene = LoadScene.REFRESH,
                                    size = 50.dp,
                                    onDarkCanvas = darkStagePreview,
                                )
                                MotionPreviewStage.SEARCH -> ManbanLoader(
                                    scene = LoadScene.SEARCH,
                                    size = 56.dp,
                                    onDarkCanvas = darkStagePreview,
                                )
                                MotionPreviewStage.READER -> ManbanLoader(
                                    scene = LoadScene.READER,
                                    readerStyle = if (savedReaderStyle == ReaderLoadStyle.RANDOM) {
                                        if (randomCycleTick % 2L == 0L) ReaderLoadStyle.PANELS else ReaderLoadStyle.BOOK
                                    } else {
                                        savedReaderStyle
                                    },
                                    size = 54.dp,
                                    onDarkCanvas = darkStagePreview,
                                )
                                MotionPreviewStage.SPLASH -> Unit
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(ManbanSpace.Xxs))
                    Text(
                        text = stageTitle,
                        color = stageTitleColor,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = stageSubtitle,
                        color = stageSubColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(ManbanSpace.Xxs))
                }

                // 2. 启动开屏动画（Apple 统一大卡：总开关 + 发丝线 + 3×2 紧凑六宫格，保留英文副标题）
                val splashCardShape = RoundedCornerShape(ManbanRadius.Xl)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(splashCardShape)
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, splashCardShape),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ManbanSpace.Md, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("启动开屏动画", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                            Text("漫画剪影 + PETALO 漫瓣三釉 · 3 款编排与随机", fontSize = 11.sp, color = colors.textMuted)
                        }
                        ProtoSwitch(
                            checked = portable.splash,
                            onCheckedChange = { checked ->
                                onIntent(
                                    MineIntent.Appearance(
                                        portable.theme,
                                        portable.palette,
                                        portable.icons,
                                        checked,
                                        settings.lightFrost,
                                    ),
                                )
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ManbanSpace.Md)
                            .height(0.75.dp)
                            .background(colors.cardBorder),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (portable.splash) 1f else 0.42f)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        SplashMotionStyle.entries.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                rowItems.forEach { st ->
                                    MotionCompactTile(
                                        title = st.label,
                                        enSubtitle = st.enName,
                                        selected = motionPrefs.splashStyle == st,
                                        nestedInCard = true,
                                        onClick = {
                                            MotionPrefsStore.setSplashStyle(st)
                                            stageScene = MotionPreviewStage.SPLASH
                                            splashReplayNonce++
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 下拉刷新与列表（2 列紧凑卡，保留英文副标题）
                Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text(
                        text = "下拉刷新与列表",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = ManbanSpace.Xxs),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                    ) {
                        RefreshMotionStyle.entries.forEach { st ->
                            MotionChoiceCard(
                                title = st.label,
                                subtitle = st.enName,
                                selected = motionPrefs.refreshStyle == st,
                                previewActive = stageScene == MotionPreviewStage.REFRESH && motionPrefs.refreshStyle == st,
                                onClick = {
                                    MotionPrefsStore.setRefreshStyle(st)
                                    stageScene = MotionPreviewStage.REFRESH
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 4. 聚合搜索（2 列紧凑卡，保留英文副标题）
                Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text(
                        text = "聚合搜索",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = ManbanSpace.Xxs),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                    ) {
                        SearchMotionStyle.entries.forEach { st ->
                            MotionChoiceCard(
                                title = st.label,
                                subtitle = st.enName,
                                selected = motionPrefs.searchStyle == st,
                                previewActive = stageScene == MotionPreviewStage.SEARCH && motionPrefs.searchStyle == st,
                                onClick = {
                                    MotionPrefsStore.setSearchStyle(st)
                                    stageScene = MotionPreviewStage.SEARCH
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 5. 阅读器加载（3 列单行紧凑卡，保留英文副标题）
                Column(verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text(
                        text = "阅读器翻页加载",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = ManbanSpace.Xxs),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        ReaderMotionChoices.forEach { choice ->
                            MotionCompactTile(
                                title = choice.title,
                                enSubtitle = choice.enName,
                                selected = savedReaderStyle == choice.style,
                                onClick = {
                                    stageScene = MotionPreviewStage.READER
                                    onIntent(MineIntent.Reading(settings.reader.copy(style = choice.style)))
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionCompactTile(
    title: String,
    enSubtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nestedInCard: Boolean = false,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Md)
    val unselectedBg = if (nestedInCard) {
        colors.screenBg.copy(alpha = if (colors.isDark) 0.52f else 0.72f)
    } else {
        colors.cardSolid
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.accentSoft else unselectedBg)
            .border(
                width = if (selected) 1.35.dp else 0.85.dp,
                color = if (selected) colors.accent else colors.cardBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) colors.accent else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
        }
        Text(
            text = enSubtitle,
            fontSize = 9.5.sp,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MotionChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    previewActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Md)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.accentSoft else colors.cardSolid)
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) colors.accent else colors.cardBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) colors.accent else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .border(0.75.dp, colors.accent.copy(alpha = 0.42f), CircleShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (previewActive) "试看中" else "已选",
                        color = colors.accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Text(
            text = subtitle,
            fontSize = 10.5.sp,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 「标签排除」正式管理页（Phase 2 解锁）：
 * - 全部候选标签均来自 Room 动态缓存的三站真实标签（严禁写死固定标签列表）；
 * - 支持按源筛选、实时搜索、一键勾选/取消屏蔽与手动新增屏蔽词，严格不影响书架收藏。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsPlaceholderScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog = remember(ctx) { (ctx.applicationContext as ManbanApp).graph.catalog }
    val rules by catalog.observe().collectAsState(initial = emptyList())
    var selectedSource by remember { mutableStateOf<Source?>(null) }
    var searchText by remember { mutableStateOf("") }
    var customTag by remember { mutableStateOf("") }
    var cachedTags by remember { mutableStateOf<List<TagRef>>(emptyList()) }

    LaunchedEffect(selectedSource) {
        cachedTags = catalog.cachedTags(selectedSource)
    }

    val filteredRules = remember(rules, selectedSource) {
        rules.filter { selectedSource == null || it.source == null || it.source == selectedSource }
    }
    val filteredCandidates = remember(cachedTags, searchText) {
        val q = searchText.trim()
        if (q.isEmpty()) cachedTags.take(40)
        else cachedTags.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.rawName.contains(q, ignoreCase = true) ||
                (it.namespace?.contains(q, ignoreCase = true) == true)
        }.take(40)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        VisualSubTopBar(title = "标签排除", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = ManbanSpace.PageHorizontal,
                    end = ManbanSpace.PageHorizontal,
                    top = ManbanSpace.Sm,
                    bottom = 112.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
        ) {
            // 1. 来源切换轻药丸
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val options: List<Source?> = listOf(null, Source.JM, Source.PICA, Source.EH)
                options.forEach { src ->
                    val active = selectedSource == src
                    val accent = src?.brandColor() ?: colors.accent
                    Row(
                        modifier = Modifier
                            .height(ManbanSize.Md)
                            .clip(CircleShape)
                            .background(if (active) accent.copy(alpha = if (colors.isDark) 0.24f else 0.14f) else colors.cardSolid)
                            .border(if (active) 1.dp else 0.75.dp, if (active) accent else colors.cardBorder, CircleShape)
                            .clickable { selectedSource = src }
                            .padding(horizontal = ManbanSpace.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (src != null) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(src.brandColor()))
                        }
                        Text(
                            text = src?.shortNameZh() ?: "全部",
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (active) accent else colors.textSecondary,
                        )
                    }
                }
            }

            // 2. 手动添加屏蔽词（支持逗号/顿号/分号批量输入、键盘回车提交与中文命名空间自动映射）
            val submitCustomTags: () -> Unit = {
                val parsed = CatalogFilters.parseExcludeInputs(customTag)
                if (parsed.isNotEmpty()) {
                    val targetSource = selectedSource
                    val scopeLabel = targetSource?.shortNameZh() ?: "全站"
                    scope.launch {
                        for ((ns, name) in parsed) {
                            catalog.put(ExcludeRule(0L, targetSource, ns, name, true))
                        }
                        customTag = ""
                        val preview = parsed.take(3).joinToString("、") { (ns, name) ->
                            if (ns != null) "$ns:$name" else name
                        }
                        val suffix = if (parsed.size > 3) " 等 ${parsed.size} 项" else ""
                        GlobalFeedbackBus.toast(
                            "已添加 $scopeLabel 排除：$preview$suffix",
                            FeedbackTone.SUCCESS,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, CircleShape)
                        .padding(start = ManbanSpace.Md, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (customTag.isEmpty()) {
                            Text("输入屏蔽标签（逗号可批量，如 ntr, 重口）", fontSize = 12.5.sp, color = colors.textMuted)
                        }
                        BasicTextField(
                            value = customTag,
                            onValueChange = { customTag = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary, fontFamily = HarmonyOsSansFontFamily),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitCustomTags() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (customTag.isNotBlank()) colors.accent else colors.inputBg)
                            .clickable(enabled = customTag.isNotBlank(), onClick = submitCustomTags)
                            .padding(horizontal = ManbanSpace.Sm, vertical = 6.dp),
                    ) {
                        Text(
                            text = "添加",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (customTag.isNotBlank()) Color.White else colors.textMuted,
                        )
                    }
                }
                if (selectedSource != null) {
                    Text(
                        text = "当前添加仅对「${selectedSource!!.shortNameZh()}」生效，切回「全部」可添加全站通用规则。",
                        fontSize = 11.sp,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // 3. 已生效的屏蔽规则列表
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManbanRadius.Lg))
                    .background(colors.cardSolid)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg))
                    .padding(ManbanSpace.Md),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("已屏蔽标签", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text("${filteredRules.size} 项", fontSize = 11.5.sp, color = colors.textMuted, fontWeight = FontWeight.Bold)
                }
                if (filteredRules.isEmpty()) {
                    Text("暂未添加屏蔽标签，屏蔽作用于探索与搜索，番号直达命中时会弹窗确认，不影响书架。", fontSize = 12.sp, color = colors.textMuted)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                        verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                    ) {
                        filteredRules.forEach { rule ->
                            val dot = rule.source?.brandColor() ?: colors.accent
                            val label = buildString {
                                rule.source?.let { append("[${it.shortNameZh()}] ") }
                                rule.namespace?.let { append("$it:") }
                                append(rule.rawName)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(dot.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                    .border(0.75.dp, dot.copy(alpha = 0.45f), CircleShape)
                                    .clickable { scope.launch { catalog.remove(rule.id) } }
                                    .padding(horizontal = ManbanSpace.Sm, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dot))
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = dot)
                                ManbanGlyph(ManbanIconKey.CLOSE, dot, size = 11.dp)
                            }
                        }
                    }
                }
            }

            // 4. 从已浏览的动态缓存标签中一键勾选屏蔽
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManbanRadius.Lg))
                    .background(colors.cardSolid)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Lg))
                    .padding(ManbanSpace.Md),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Sm),
            ) {
                Text("已发现的站点标签", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .padding(horizontal = ManbanSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                ) {
                    ManbanGlyph(ManbanIconKey.SEARCH, colors.textMuted, size = 14.dp)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchText.isEmpty()) {
                            Text("筛选已缓存标签…", fontSize = 12.sp, color = colors.textMuted)
                        }
                        BasicTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.5.sp, color = colors.textPrimary, fontFamily = HarmonyOsSansFontFamily),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (filteredCandidates.isEmpty()) {
                    Text("浏览或搜索站点作品后，将自动收录该站真实标签供一键屏蔽。", fontSize = 12.sp, color = colors.textMuted)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                        verticalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                    ) {
                        filteredCandidates.forEach { tag ->
                            val matchedRule = rules.firstOrNull { r ->
                                (r.source == null || r.source == tag.source) &&
                                    (r.namespace == null || r.namespace.equals(tag.namespace, ignoreCase = true)) &&
                                    r.rawName.equals(tag.rawName, ignoreCase = true)
                            }
                            val excluded = matchedRule != null
                            val dot = tag.source.brandColor()
                            val cleanName = tag.displayName.substringAfter(':').ifBlank { tag.displayName }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (excluded) dot else colors.inputBg)
                                    .clickable {
                                        scope.launch {
                                            if (matchedRule != null) {
                                                catalog.remove(matchedRule.id)
                                            } else {
                                                // 在「全部」页签下点击发现的标签默认创建全站规则，单站页签下仅对该站生效
                                                catalog.put(ExcludeRule(0L, selectedSource, tag.namespace, tag.rawName, true))
                                            }
                                        }
                                    }
                                    .padding(horizontal = ManbanSpace.Sm, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (!excluded) {
                                    Box(modifier = Modifier.size(5.5.dp).clip(CircleShape).background(dot))
                                }
                                Text(
                                    text = cleanName,
                                    fontSize = 12.sp,
                                    fontWeight = if (excluded) FontWeight.Bold else FontWeight.Medium,
                                    color = if (excluded) Color.White else colors.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
