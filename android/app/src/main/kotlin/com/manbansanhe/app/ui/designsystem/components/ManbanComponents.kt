package com.manbansanhe.app.ui.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.manbansanhe.app.ui.designsystem.theme.GlassTier
import com.manbansanhe.app.ui.designsystem.theme.HarmonyOsSansFontFamily
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size as CoilSize
import com.manbansanhe.app.contract.Card
import com.manbansanhe.app.contract.PageAction
import com.manbansanhe.app.contract.Pager
import com.manbansanhe.app.presentation.resolveCardProgressRatio
import com.manbansanhe.app.presentation.resolveCoverProgressBadge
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
   1. UNIFIED TOP SEARCH PILL BAR (Uiverse Bloom Glass Pill — White/Dark Adapted)
   ============================================================================ */

@Composable
fun TopSearchPillBar(
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val colors = LocalManbanColors.current
    val shape = CircleShape
    val glassBg = Brush.verticalGradient(
        if (colors.isDark) {
            listOf(Color(0xD41E283D), Color(0xBA141B2B))
        } else {
            listOf(Color(0xEDFFFFFF), Color(0xCCFFFFFF))
        },
    )
    val rimBrush = Brush.verticalGradient(
        if (colors.isDark) {
            listOf(Color(0x2EFFFFFF), Color(0x12FFFFFF), Color(0x1AFFFFFF))
        } else {
            listOf(Color(0x88FFFFFF), Color(0x12000000), Color(0x16000000))
        },
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ManbanSize.Lg)
            .shadow(
                elevation = if (colors.isDark) 8.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.36f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.40f else 0.08f),
            )
            .clip(shape)
            .background(glassBg)
            .border(0.75.dp, rimBrush, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onOpenSearch)
                .padding(start = ManbanSpace.Md, end = ManbanSpace.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
        ) {
            ManbanGlyph(ManbanIconKey.SEARCH, colors.textSecondary, size = ManbanSize.Xs)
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
                    .height(ManbanSize.Xs)
                    .background(colors.divider),
            )
            trailingAction()
        }
    }
}

/* ============================================================================
   2. SOURCE DOCK BAR (Liquid Glass Capsule Segmented Control — kaan_4205 / chase2k25)
   ============================================================================ */

@Composable
fun SourceDockBar(
    selected: Source?,
    isEx: Boolean,
    onSelect: (Source?) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    enabledSources: Set<Source> = Source.entries.toSet(),
) {
    val colors = LocalManbanColors.current
    val orderedEnabled = remember(enabledSources) {
        Source.entries.filter { it in enabledSources }.ifEmpty { Source.entries }
    }
    val options: List<Source?> = remember(orderedEnabled) {
        if (orderedEnabled.size <= 1) orderedEnabled else listOf(null) + orderedEnabled
    }
    val effectiveSelected: Source? = when {
        orderedEnabled.size == 1 -> orderedEnabled.single()
        selected != null && selected !in orderedEnabled -> null
        else -> selected
    }
    val activeIdx = options.indexOf(effectiveSelected).coerceAtLeast(0)
    val selectedBrand = effectiveSelected?.brandColor(isEx)
    val activeAccent = if (colors.isMonochrome) colors.accent else (selectedBrand ?: colors.accent)

    val barHeight = if (compact) ManbanSize.Lg else 44.dp
    val trackBg = if (colors.isDark) Color(0x1CFFFFFF) else Color(0xBDFFFFFF)
    val trackRim = if (colors.isDark) Color(0x22FFFFFF) else Color(0x14000000)
    val pillBg = Brush.verticalGradient(
        if (colors.isDark) {
            if (effectiveSelected == null || colors.isMonochrome) {
                listOf(Color(0xFF282D3B), Color(0xFF1D222E))
            } else {
                listOf(lerp(Color(0xFF28334C), activeAccent, 0.24f), lerp(Color(0xFF1E273B), activeAccent, 0.14f))
            }
        } else {
            if (effectiveSelected == null || colors.isMonochrome) {
                listOf(Color(0xFFFFFFFF), Color(0xFFF8F8FA))
            } else {
                listOf(Color(0xFFFFFFFF), lerp(Color(0xFFFFFFFF), activeAccent, 0.08f))
            }
        },
    )
    val pillRim = if (colors.isDark) {
        if (effectiveSelected == null || colors.isMonochrome) Color(0x2EFFFFFF) else activeAccent.copy(alpha = 0.42f)
    } else {
        if (effectiveSelected == null || colors.isMonochrome) Color(0x1618181B) else activeAccent.copy(alpha = 0.28f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(CircleShape)
            .background(trackBg)
            .border(0.75.dp, trackRim, CircleShape)
            .padding(ManbanSpace.Xxs),
    ) {
        val segW = maxWidth / options.size
        val pillOffset by animateDpAsState(
            targetValue = segW * activeIdx,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
            label = "sourcePillOffset",
        )

        // Sliding liquid glass capsule indicator
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segW)
                .fillMaxHeight()
                .shadow(
                    elevation = if (colors.isDark) 6.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = activeAccent.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.34f else 0.09f),
                )
                .clip(CircleShape)
                .background(pillBg)
                .border(0.75.dp, pillRim, CircleShape),
        ) {
            if (colors.isMonochrome && selectedBrand != null) {
                // 极简墨白微点法：纯净滑块底部仅留 16×2.2dp 精致来源细色条
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.5.dp)
                        .width(16.dp)
                        .height(2.2.dp)
                        .clip(CircleShape)
                        .background(selectedBrand),
                )
            } else if (effectiveSelected == null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.5.dp)
                        .width(18.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(
                            if (colors.isMonochrome) {
                                Brush.horizontalGradient(listOf(colors.textPrimary.copy(alpha = 0.72f), colors.textPrimary.copy(alpha = 0.72f)))
                            } else {
                                val gradColors = orderedEnabled.map { it.brandColor(isEx) }
                                if (gradColors.size >= 2) {
                                    Brush.horizontalGradient(gradColors)
                                } else {
                                    Brush.horizontalGradient(listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh))
                                }
                            },
                        ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { src ->
                val active = effectiveSelected == src
                val label = when (src) {
                    null -> "全部"
                    Source.EH -> if (isEx) "Ex站" else "E站"
                    else -> src.shortNameZh()
                }
                val kind = when (src) {
                    null -> "all"
                    Source.JM -> "jm"
                    Source.PICA -> "pica"
                    Source.EH -> "eh"
                }
                val textColor = when {
                    !active -> colors.textSecondary
                    colors.isMonochrome -> colors.accent
                    src == null -> colors.textPrimary
                    else -> src.brandColor(isEx)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(src) },
                        ),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else ManbanSpace.Xxs, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourceDockIcon(
                        kind = kind,
                        active = active,
                        tint = colors.textSecondary,
                        isEx = isEx,
                        size = if (compact) 15.dp else ManbanSize.Xs,
                    )
                    Text(
                        text = label,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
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
    onOpenSearch: (() -> Unit)? = null,
    hazeState: HazeState? = null,
) {
    val colors = LocalManbanColors.current
    val shape = CircleShape
    val activeIdx = when (activeTab) {
        Tab.EXPLORE -> 0
        Tab.BOOKSHELF -> 1
        Tab.MINE -> 2
    }
    val jm = BrandColors.Jm
    val pica = BrandColors.Pica
    val eh = BrandColors.Eh

    val colorSpec = tween<Color>(300)
    val cleanAccent = colors.accent
    val glowA by animateColorAsState(
        targetValue = if (colors.isMonochrome) cleanAccent else when (activeTab) {
            Tab.EXPLORE -> jm
            Tab.BOOKSHELF -> eh
            Tab.MINE -> pica
        },
        animationSpec = colorSpec,
        label = "bnav_glow_a",
    )
    val glowB by animateColorAsState(
        targetValue = if (colors.isMonochrome) cleanAccent else when (activeTab) {
            Tab.EXPLORE -> pica
            Tab.BOOKSHELF -> jm
            Tab.MINE -> jm
        },
        animationSpec = colorSpec,
        label = "bnav_glow_b",
    )
    val bar1 by animateColorAsState(
        targetValue = if (colors.isMonochrome) cleanAccent else when (activeTab) {
            Tab.EXPLORE -> jm
            Tab.BOOKSHELF -> jm
            Tab.MINE -> pica
        },
        animationSpec = colorSpec,
        label = "bnav_bar_1",
    )
    val bar2 by animateColorAsState(
        targetValue = if (colors.isMonochrome) cleanAccent else when (activeTab) {
            Tab.EXPLORE -> pica
            Tab.BOOKSHELF -> lerp(jm, eh, 0.5f)
            Tab.MINE -> lerp(pica, jm, 0.5f)
        },
        animationSpec = colorSpec,
        label = "bnav_bar_2",
    )
    val bar3 by animateColorAsState(
        targetValue = if (colors.isMonochrome) cleanAccent else when (activeTab) {
            Tab.EXPLORE -> eh
            Tab.BOOKSHELF -> eh
            Tab.MINE -> jm
        },
        animationSpec = colorSpec,
        label = "bnav_bar_3",
    )
    val glowSlot by animateFloatAsState(
        targetValue = activeIdx.toFloat(),
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "navGlowSlot",
    )
    val glowBoost = if (colors.isDark) 1.45f else 1f
    val innerShape = ManbanRadius.concentricShape(ManbanRadius.Dock, ManbanSpace.Xxs)
    var bounceTick by remember { mutableIntStateOf(0) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = ManbanSpace.PageHorizontal, vertical = ManbanSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tier = colors.glassTier
        val useLiveBlur = (tier == GlassTier.LIQUID_BLUR || tier == GlassTier.TRANSLUCENT) && hazeState != null
        val isDark = colors.isDark
        val screenBg = colors.screenBg
        val hazeBlurRadius = when (tier) {
            GlassTier.LIQUID_BLUR -> 12.dp
            GlassTier.TRANSLUCENT -> 18.dp
            GlassTier.SOLID -> 0.dp
        }
        val hazeTintColor = when (tier) {
            // Tier 1: Ultra Liquid (极低白/暗雾，封面色彩清晰透出)
            GlassTier.LIQUID_BLUR -> if (isDark) Color(0x330E1525) else Color(0x30FFFFFF)
            // Tier 2: Frosted Mist (50% 润雾柔霜，最平衡)
            GlassTier.TRANSLUCENT -> if (isDark) Color(0x88141C2E) else Color(0x88FFFFFF)
            GlassTier.SOLID -> Color.Transparent
        }
        val dockHazeStyle = remember(tier, isDark, screenBg) {
            HazeStyle(
                backgroundColor = screenBg,
                tint = HazeTint(hazeTintColor),
                blurRadius = hazeBlurRadius,
                noiseFactor = 0f,
            )
        }
        val searchHazeStyle = remember(tier, isDark) {
            HazeStyle(
                backgroundColor = Color.Transparent,
                tint = HazeTint(hazeTintColor),
                blurRadius = hazeBlurRadius,
                noiseFactor = 0f,
            )
        }
        val glassBorderBrush = remember(tier, isDark) {
            when (tier) {
                GlassTier.LIQUID_BLUR -> Brush.verticalGradient(
                    if (isDark) {
                        listOf(Color(0x38FFFFFF), Color(0x10FFFFFF), Color(0x22FFFFFF))
                    } else {
                        listOf(Color(0x52FFFFFF), Color(0x14000000), Color(0x2EFFFFFF))
                    },
                )
                GlassTier.TRANSLUCENT -> Brush.verticalGradient(
                    if (isDark) {
                        listOf(Color(0x2EFFFFFF), Color(0x0EFFFFFF), Color(0x1AFFFFFF))
                    } else {
                        listOf(Color(0x66FFFFFF), Color(0x14000000), Color(0x33FFFFFF))
                    },
                )
                GlassTier.SOLID -> Brush.verticalGradient(
                    if (isDark) {
                        listOf(Color(0x24FFFFFF), Color(0x0EFFFFFF), Color(0x0A000000))
                    } else {
                        listOf(Color(0x52FFFFFF), Color(0x14000000), Color(0x12000000))
                    },
                )
            }
        }
        val surfaceSheenBrush = remember(tier, isDark) {
            when (tier) {
                GlassTier.LIQUID_BLUR -> Brush.verticalGradient(
                    if (isDark) {
                        listOf(Color(0x1FFFFFFF), Color(0x05FFFFFF), Color(0x12FFFFFF))
                    } else {
                        listOf(Color(0x33FFFFFF), Color(0x12FFFFFF), Color(0x26FFFFFF))
                    },
                )
                GlassTier.TRANSLUCENT -> Brush.verticalGradient(
                    if (isDark) {
                        listOf(Color(0x1CFFFFFF), Color(0x08FFFFFF), Color(0x0EFFFFFF))
                    } else {
                        listOf(Color(0x54FFFFFF), Color(0x2EFFFFFF), Color(0x40FFFFFF))
                    },
                )
                // Tier 3: Satin Matte Ceramic (86% 细腻缎面微透陶瓷，无模糊 120Hz 省电)
                GlassTier.SOLID -> Brush.verticalGradient(
                    if (isDark) {
                        listOf(Color(0xE01B2336), Color(0xD6121826))
                    } else {
                        listOf(Color(0xE6FFFFFF), Color(0xD8F2F2F7))
                    },
                )
            }
        }
        val dockElevation = when (tier) {
            GlassTier.LIQUID_BLUR -> if (isDark) 20.dp else 14.dp
            GlassTier.TRANSLUCENT -> if (isDark) 18.dp else 12.dp
            GlassTier.SOLID -> if (isDark) 14.dp else 9.dp
        }
        val dockAmbient = Color.Black.copy(alpha = if (isDark) 0.55f else 0.12f)
        val dockSpot = Color.Black.copy(alpha = if (isDark) 0.58f else 0.14f)

        Box(
            modifier = Modifier
                .weight(1f)
                .height(ManbanSize.DockHeight)
                .shadow(
                    elevation = dockElevation,
                    shape = shape,
                    ambientColor = dockAmbient,
                    spotColor = dockSpot,
                )
                .clip(shape)
                .then(
                    if (useLiveBlur) {
                        Modifier.hazeEffect(
                            state = hazeState!!,
                            style = dockHazeStyle,
                        )
                    } else {
                        Modifier
                    },
                )
                .background(surfaceSheenBrush)
                .border(0.75.dp, glassBorderBrush, shape)
                .padding(ManbanSpace.Xxs),
        ) {
            // 对齐图标中心的椭圆花瓣氛围光晕 + 底部 28×3dp 弹簧三色光条
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tabW = size.width / 3f
                val cx = (glowSlot + 0.5f) * tabW
                // 图标 24dp + 间距 2dp + 文字 12dp = 38dp 垂直居中 -> 图标中心在 (h - 38)/2 + 12
                val cy = (size.height - 38.dp.toPx()) / 2f + 12.dp.toPx()
                val rx = 34.dp.toPx()
                val ry = 23.dp.toPx()
                scale(scaleX = 1f, scaleY = ry / rx, pivot = Offset(cx, cy)) {
                    val peakAlpha = if (colors.isMonochrome) {
                        if (colors.isDark) 0.14f else 0.08f
                    } else {
                        (0.30f * glowBoost).coerceAtMost(0.50f)
                    }
                    val midAlpha = if (colors.isMonochrome) {
                        if (colors.isDark) 0.06f else 0.03f
                    } else {
                        (0.15f * glowBoost).coerceAtMost(0.30f)
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to glowA.copy(alpha = peakAlpha),
                                0.45f to glowB.copy(alpha = midAlpha),
                                0.78f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = rx,
                        ),
                        radius = rx,
                        center = Offset(cx, cy),
                    )
                }

                // 底部弹簧三色指示光条 + 柔和同色投影
                val barW = 28.dp.toPx()
                val barH = 3.dp.toPx()
                val barTop = size.height - barH
                val barLeft = cx - barW / 2f
                for (i in 3 downTo 1) {
                    val spread = i * 2.dp.toPx()
                    drawRoundRect(
                        color = glowA.copy(alpha = 0.10f * glowBoost.coerceAtMost(1.2f)),
                        topLeft = Offset(barLeft - spread, barTop - spread * 0.3f + 1.dp.toPx()),
                        size = Size(barW + spread * 2f, barH + spread * 0.8f),
                        cornerRadius = CornerRadius((barH + spread) / 2f),
                    )
                }
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(bar1, bar2, bar3), startX = barLeft, endX = barLeft + barW),
                    topLeft = Offset(barLeft, barTop),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barH / 2f),
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomDockTab(
                    label = if (activeTab == Tab.EXPLORE && exploreScrolled) "回顶部" else "探索",
                    active = activeTab == Tab.EXPLORE,
                    activeColor = if (colors.isMonochrome) colors.accent else jm,
                    itemShape = innerShape,
                    onClick = { bounceTick++; onSelect(Tab.EXPLORE) },
                    modifier = Modifier.weight(1f),
                ) { active ->
                    BottomNavExploreIcon(
                        active = active,
                        showBackToTop = exploreScrolled,
                        tint = colors.textMuted,
                        size = ManbanSize.Sm,
                        bounceTick = bounceTick,
                    )
                }
                BottomDockTab(
                    label = "书架",
                    active = activeTab == Tab.BOOKSHELF,
                    activeColor = if (colors.isMonochrome) colors.accent else eh,
                    itemShape = innerShape,
                    onClick = { bounceTick++; onSelect(Tab.BOOKSHELF) },
                    modifier = Modifier.weight(1f),
                ) { active ->
                    BottomNavBookshelfIcon(
                        active = active,
                        tint = colors.textMuted,
                        size = ManbanSize.Sm,
                        bounceTick = bounceTick,
                    )
                }
                BottomDockTab(
                    label = "我的",
                    active = activeTab == Tab.MINE,
                    activeColor = if (colors.isMonochrome) colors.accent else pica,
                    itemShape = innerShape,
                    onClick = { bounceTick++; onSelect(Tab.MINE) },
                    modifier = Modifier.weight(1f),
                ) { active ->
                    BottomNavMineIcon(
                        active = active,
                        tint = colors.textMuted,
                        size = ManbanSize.Sm,
                        bounceTick = bounceTick,
                    )
                }
            }
        }

        // 右侧独立圆形液态玻璃搜索钮（iOS 26 3+1 分离式双岛，与左侧胶囊同高、同材质、同实时 Haze 折射）
        if (onOpenSearch != null) {
            val searchInteraction = remember { MutableInteractionSource() }
            val pressed by searchInteraction.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.91f else 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                label = "dockSearchScale",
            )
            Box(
                modifier = Modifier
                    .size(ManbanSize.DockHeight)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .shadow(
                        elevation = dockElevation,
                        shape = CircleShape,
                        ambientColor = dockAmbient,
                        spotColor = dockSpot,
                    )
                    .clip(CircleShape)
                    .then(
                        if (useLiveBlur) {
                            Modifier.hazeEffect(
                                state = hazeState!!,
                                style = searchHazeStyle,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .background(surfaceSheenBrush)
                    .border(0.75.dp, glassBorderBrush, CircleShape)
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null,
                        onClick = onOpenSearch,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // 柔和内部三色微光底蕴，与左侧胶囊的发光语言统一
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height * 0.56f),
                            radius = size.minDimension * 0.52f,
                        ),
                    )
                }
                ManbanGlyph(
                    icon = ManbanIconKey.SEARCH,
                    tint = colors.textPrimary,
                    size = 21.dp,
                )
            }
        }
    }
}

@Composable
private fun BottomDockTab(
    label: String,
    active: Boolean,
    activeColor: Color,
    itemShape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Boolean) -> Unit,
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(itemShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(active)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (active) activeColor else colors.textMuted,
            maxLines = 1,
        )
    }
}

/* ============================================================================
   4. COMIC POSTER CARD (1:1 Prototype: Real Cover + Source Chip + 2-Line Title + "186P · Author")
   ============================================================================ */

private val PosterCoverShape = RoundedCornerShape(ManbanRadius.Sm)
private val PosterBadgeShape = ManbanRadius.concentricShape(ManbanRadius.Sm, ManbanSpace.Xxs)
private val ShelfCoverScrimBrush = Brush.verticalGradient(listOf(Color.Transparent, Color(0xA60B101D)))
private val PosterDecodeSize = CoilSize(360, 506)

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
    updateBadgeCount: Int = 0,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val source = card.edition.key.source
    val coverUrl = card.edition.cover
    val coverRequest = remember(context, coverUrl) {
        ImageRequest.Builder(context)
            .data(coverUrl)
            .size(PosterDecodeSize)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .memoryCacheKey(coverUrl?.let { "$it@360x506" })
            .diskCacheKey(coverUrl)
            .build()
    }

    Column(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        val progressRatio = resolveCardProgressRatio(card)?.let { raw ->
            if (card.progress?.finished == true) 1f else raw.coerceIn(0.05f, 1f)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.71f)
                .clip(PosterCoverShape)
                .background(colors.inputBg)
                .border(
                    width = if (selected) 2.5.dp else if (shelfMode) 0.75.dp else 0.5.dp,
                    color = if (selected) colors.accent else if (shelfMode && !colors.isDark) Color(0x1E000000) else colors.divider,
                    shape = PosterCoverShape,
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
                    model = coverRequest,
                    imageLoader = imageLoader,
                    contentDescription = card.work.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 底部柔和阅读进度线：书架 3dp 暗幕款，探索/搜索 2.5dp 极细款
            if (progressRatio != null && shelfMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(ShelfCoverScrimBrush),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color(0x52FFFFFF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressRatio)
                            .clip(CircleShape)
                            .background(source.brandColor()),
                    )
                }
            } else if (progressRatio != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(Color(0x33FFFFFF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressRatio)
                            .background(source.brandColor().copy(alpha = 0.88f)),
                    )
                }
            }

            if (showSourceBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(ManbanSpace.Xxs)
                        .clip(PosterBadgeShape)
                        .background(source.brandColor())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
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

            // Bottom-right badge: 全站统一为实用进度/状态（✓ 已读 / P.X / 离线），彻底去掉易误解的「条漫/右翻/左翻」
            val modeBadge = remember(card) { resolveCoverProgressBadge(card) }
            if (modeBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = ManbanSpace.Xxs,
                            end = ManbanSpace.Xxs,
                            top = ManbanSpace.Xxs,
                            bottom = when {
                                shelfMode && progressRatio != null -> 11.dp
                                progressRatio != null -> 7.dp
                                else -> ManbanSpace.Xxs
                            },
                        )
                        .clip(PosterBadgeShape)
                        .background(Color(0xCC0F172A))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(modeBadge, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (managing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(ManbanSpace.Xxs)
                        .size(ManbanSize.Sm)
                        .clip(CircleShape)
                        .background(if (selected) colors.accent else Color(0x880F172A))
                        .border(1.8.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) ManbanGlyph(ManbanIconKey.CHECK, colors.onAccent, size = 13.dp)
                }
            } else if (updateBadgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(ManbanSpace.Xxs)
                        .clip(PosterBadgeShape)
                        .background(BrandColors.Danger)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "+${updateBadgeCount}话",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 11.sp,
                    )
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
        val sub = remember(card, shelfMode) {
            if (shelfMode) {
                val totalStr = card.totalPages?.toString() ?: "?"
                val chIdx = card.currentChapterIndex
                when {
                    card.progress != null && card.progress.finished && card.chapterCount > 1 -> "已读完 · ${card.chapterCount}话"
                    card.progress != null && card.progress.finished -> "已读完 · ${totalStr}P"
                    card.progress != null && card.chapterCount > 1 && chIdx != null -> "第 ${chIdx + 1}/${card.chapterCount} 话"
                    card.progress != null -> "P.${card.progress.anchor.pageIndex + 1}/${totalStr}"
                    card.chapterCount > 1 -> "${totalStr}P · ${card.chapterCount}话"
                    else -> "${totalStr}P"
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
   5. FLOATING LIQUID GLASS PILL PAGINATION (Inspired by uiverse.io/uiverse-astronaut/wicked-fox-39)
      - Auto-hides when total <= 1 (or cursor has neither prev nor next)
      - Centered 44dp CircleShape glass capsule with 36dp concentric circular ‹ / › buttons
      - Smart circular page chips (tap any page to jump; tap active page or ··· for numeric jump modal)
   ============================================================================ */

private sealed interface PageSlot {
    data class Number(val page: Int) : PageSlot
    data object Ellipsis : PageSlot
}

private fun buildCompactPageSlots(current: Int, total: Int): List<PageSlot> {
    if (total <= 5) return (1..total).map { PageSlot.Number(it) }
    return when {
        current <= 2 -> listOf(
            PageSlot.Number(1),
            PageSlot.Number(2),
            PageSlot.Number(3),
            PageSlot.Ellipsis,
            PageSlot.Number(total),
        )
        current >= total - 1 -> listOf(
            PageSlot.Number(1),
            PageSlot.Ellipsis,
            PageSlot.Number(total - 2),
            PageSlot.Number(total - 1),
            PageSlot.Number(total),
        )
        else -> listOf(
            PageSlot.Number(1),
            PageSlot.Ellipsis,
            PageSlot.Number(current),
            PageSlot.Ellipsis,
            PageSlot.Number(total),
        )
    }
}

@Composable
fun GridAlignedPagerBar(
    pager: Pager,
    onAction: (PageAction) -> Unit,
    modifier: Modifier = Modifier,
    sourceAccent: Source? = null,
) {
    val colors = LocalManbanColors.current
    var jumpOpen by remember { mutableStateOf(false) }

    val canPrev = when (pager) {
        is Pager.Indexed -> pager.page > 1
        is Pager.Cursor -> pager.canPrev
    }
    val canNext = when (pager) {
        is Pager.Indexed -> pager.page < pager.total
        is Pager.Cursor -> pager.canNext
    }

    // 单页或无前后页时自动隐藏，避免出现无意义的 1 / 1 占位条
    val shouldShow = when (pager) {
        is Pager.Indexed -> pager.total > 1
        is Pager.Cursor -> canPrev || canNext
    }
    if (!shouldShow) return

    LaunchedEffect(pager) {
        if (pager !is Pager.Indexed || pager.total <= 1) jumpOpen = false
    }

    val activeAccent = if (colors.isMonochrome) colors.accent else (sourceAccent?.brandColor() ?: colors.accent)
    val capsuleBg = Brush.verticalGradient(
        if (colors.isDark) {
            listOf(Color(0xD81E283D), Color(0xC2141B2B))
        } else {
            listOf(Color(0xF5FFFFFF), Color(0xDEFFFFFF))
        },
    )
    val capsuleRim = Brush.verticalGradient(
        if (colors.isDark) {
            listOf(Color(0x30FFFFFF), Color(0x14FFFFFF), Color(0x1EFFFFFF))
        } else {
            listOf(Color(0x99FFFFFF), Color(0x14000000), Color(0x18000000))
        },
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(44.dp)
                .shadow(
                    elevation = if (colors.isDark) 12.dp else 6.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.46f else 0.11f),
                )
                .clip(CircleShape)
                .background(capsuleBg)
                .border(0.75.dp, capsuleRim, CircleShape)
                .padding(horizontal = ManbanSpace.Xxs, vertical = ManbanSpace.Xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Left ‹ circular button (36dp concentric with 44dp outer - 4dp padding)
            PagerCircleArrow(
                icon = ManbanIconKey.CHEVRON_LEFT,
                enabled = canPrev,
                onClick = { onAction(PageAction.Prev) },
            )

            when (pager) {
                is Pager.Indexed -> {
                    val slots = remember(pager.page, pager.total) {
                        buildCompactPageSlots(pager.page, pager.total)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        slots.forEach { slot ->
                            when (slot) {
                                is PageSlot.Number -> {
                                    val isCur = slot.page == pager.page
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .then(
                                                if (isCur) {
                                                    Modifier.shadow(
                                                        elevation = 4.dp,
                                                        shape = CircleShape,
                                                        ambientColor = activeAccent.copy(alpha = 0.35f),
                                                        spotColor = activeAccent.copy(alpha = 0.40f),
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .clip(CircleShape)
                                            .background(if (isCur) activeAccent else Color.Transparent)
                                            .clickable {
                                                if (isCur) {
                                                    jumpOpen = true
                                                } else {
                                                    onAction(PageAction.Jump(slot.page))
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${slot.page}",
                                            fontSize = if (slot.page >= 100) 11.sp else 12.5.sp,
                                            fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isCur) Color.White else colors.textSecondary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                PageSlot.Ellipsis -> {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { jumpOpen = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "···",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is Pager.Cursor -> {
                    Row(
                        modifier = Modifier.padding(horizontal = ManbanSpace.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(activeAccent.copy(alpha = 0.45f)))
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(activeAccent))
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(activeAccent.copy(alpha = 0.45f)))
                    }
                }
            }

            // Right › circular button
            PagerCircleArrow(
                icon = ManbanIconKey.CHEVRON_RIGHT,
                enabled = canNext,
                onClick = { onAction(PageAction.Next) },
            )
        }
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
private fun PagerCircleArrow(
    icon: ManbanIconKey,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val tint = if (enabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.30f)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (enabled) colors.inputBg else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ManbanGlyph(icon = icon, tint = tint, size = ManbanSize.Xs)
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
        val cardOuter = ManbanRadius.Xl
        val cardShape = RoundedCornerShape(cardOuter)
        val innerFieldShape = ManbanRadius.concentricShape(cardOuter, ManbanSpace.Md)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.Xl)
                .widthIn(max = 336.dp)
                .shadow(20.dp, cardShape)
                .clip(cardShape)
                .background(colors.cardSolid)
                .border(1.dp, colors.cardBorder, cardShape)
                .padding(ManbanSpace.Md),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs)) {
                    Text("跳转页码", fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
                    Text("1 – $totalPages", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                }
                Box(
                    modifier = Modifier
                        .size(ManbanSize.Md)
                        .clip(CircleShape)
                        .background(colors.inputBg)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CLOSE, colors.textSecondary, size = ManbanSize.Xs)
                }
            }

            Spacer(modifier = Modifier.height(ManbanSpace.Md))

            // Input field + dark ink 前往 button (外圆角 24 - 内边距 16 = 同心 8dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(ManbanSize.Lg)
                        .clip(innerFieldShape)
                        .background(colors.cardSolid)
                        .border(1.5.dp, colors.divider, innerFieldShape)
                        .padding(horizontal = ManbanSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("第", fontSize = 13.sp, color = colors.textMuted, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.width(ManbanSpace.Xs))
                    BasicTextField(
                        value = text,
                        onValueChange = { if (it.length <= 16) text = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary,
                            fontFamily = HarmonyOsSansFontFamily,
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
                        .height(ManbanSize.Lg)
                        .clip(innerFieldShape)
                        .background(if (clamped != null) colors.pillActiveBg else colors.inputBg)
                        .clickable(enabled = clamped != null) { submit() }
                        .padding(horizontal = ManbanSpace.Lg),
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

            Spacer(modifier = Modifier.height(ManbanSpace.Sm))

            // Full-width gradient position meter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ManbanSpace.Xxs)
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

            Spacer(modifier = Modifier.height(ManbanSpace.Xs))
            Text(text = hintText, fontSize = 11.5.sp, color = colors.textMuted)
            Spacer(modifier = Modifier.height(ManbanSpace.Sm))

            // Segmented quick step bar (同心 8dp 圆角)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ManbanSize.Lg)
                    .clip(innerFieldShape)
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
   7. S1 NEON HAIRLINE TRACK SWITCH (Uiverse Line-Accent Control)
      Transparent capsule outline track; OFF = muted hairline + hollow ring thumb,
      ON = accent neon hairline + soft inner tint + solid accent thumb.
   ============================================================================ */

@Composable
fun ProtoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null,
) {
    val colors = LocalManbanColors.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "s1HairlineSwProg",
    )
    val accent = accentOverride ?: colors.accent
    val offStroke = colors.textMuted.copy(alpha = if (colors.isDark) 0.50f else 0.44f)
    val trackStroke = lerp(offStroke, accent, progress)
    val trackFill = lerp(
        Color.Transparent,
        accent.copy(alpha = if (colors.isDark) 0.15f else 0.09f),
        progress,
    )

    Box(
        modifier = modifier
            .width(46.dp)
            .height(25.dp)
            .clip(CircleShape)
            .background(trackFill)
            .border(1.75.dp, trackStroke, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val pad = 4.2.dp.toPx()
            val knobR = (h - pad * 2f) / 2f
            val cx = pad + knobR + (w - (pad + knobR) * 2f) * progress
            val cy = h / 2f

            // 开启态柔和内晕光
            if (progress > 0.04f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = (if (colors.isDark) 0.34f else 0.22f) * progress),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = knobR * 2.0f,
                    ),
                    radius = knobR * 2.0f,
                    center = Offset(cx, cy),
                )
            }

            // 滑块圆环：关闭态为空心细环，开启态平滑填充为强调色实心圆
            if (progress > 0.02f) {
                drawCircle(
                    color = accent.copy(alpha = progress),
                    radius = knobR,
                    center = Offset(cx, cy),
                )
            }
            val ringColor = lerp(offStroke, accent, progress)
            drawCircle(
                color = ringColor,
                radius = knobR,
                center = Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.75.dp.toPx()),
            )
        }
    }
}

/* ============================================================================
   7B. B2 BOTTOM BEAM PRIMARY BUTTON (Uiverse Bottom Light-Beam Line)
       Replaces heavy full-bleed solid accent buttons with a restrained elevated
       neutral pill + luminous bottom gradient accent light rail.
   ============================================================================ */

@Composable
fun ManbanBeamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    accentColor: Color? = null,
    height: androidx.compose.ui.unit.Dp = if (subtitle != null) 54.dp else 46.dp,
) {
    val colors = LocalManbanColors.current
    val useTriFlowBeam = accentColor == null && colors.isTriFlowNeutral
    val resolvedAccent = accentColor ?: colors.accent
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "beamBtnScale",
    )
    val beamSpread by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 0.72f,
        animationSpec = tween(180),
        label = "beamBtnSpread",
    )
    val shape = CircleShape
    val surfaceColor = if (colors.isDark) Color(0xFF1A202E) else colors.cardSolid
    val rimColor = if (enabled) {
        if (useTriFlowBeam) {
            lerp(
                colors.cardBorder,
                colors.textPrimary.copy(alpha = if (colors.isDark) 0.28f else 0.20f),
                if (pressed) 0.95f else 0.45f,
            )
        } else {
            lerp(
                colors.cardBorder,
                resolvedAccent.copy(alpha = if (colors.isDark) 0.54f else 0.42f),
                if (pressed) 0.9f else 0.5f,
            )
        }
    } else {
        colors.cardBorder
    }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .shadow(
                elevation = if (enabled) (if (colors.isDark) 8.dp else 4.dp) else 0.dp,
                shape = shape,
                ambientColor = if (useTriFlowBeam) {
                    BrandColors.Pica.copy(alpha = 0.12f)
                } else {
                    resolvedAccent.copy(alpha = 0.14f)
                },
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.36f else 0.08f),
            )
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, rimColor, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val halfBeam = (w * beamSpread) / 2f
            val left = (w / 2f) - halfBeam
            val right = (w / 2f) + halfBeam
            if (useTriFlowBeam) {
                // 方案 A · 中立页柔羽三色流光：底部三源釉色轻盈漫射 + 羽化细丝光轨
                val washAlpha = if (colors.isDark) 0.16f else 0.10f
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.18f to BrandColors.Jm.copy(alpha = washAlpha),
                        0.50f to BrandColors.Pica.copy(alpha = washAlpha),
                        0.82f to BrandColors.Eh.copy(alpha = washAlpha),
                        1.0f to Color.Transparent,
                    ),
                    topLeft = Offset(0f, h * 0.56f),
                    size = androidx.compose.ui.geometry.Size(w, h * 0.44f),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(surfaceColor, Color.Transparent),
                        startY = h * 0.52f,
                        endY = h * 0.94f,
                    ),
                    topLeft = Offset(0f, h * 0.52f),
                    size = androidx.compose.ui.geometry.Size(w, h * 0.48f),
                )
                val lineH = 2.4.dp.toPx()
                val beamAlpha = if (colors.isDark) 0.95f else 0.90f
                drawLine(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.22f to BrandColors.Jm.copy(alpha = beamAlpha),
                        0.50f to BrandColors.Pica.copy(alpha = beamAlpha),
                        0.78f to BrandColors.Eh.copy(alpha = beamAlpha),
                        1.0f to Color.Transparent,
                        startX = left,
                        endX = right,
                    ),
                    start = Offset(left, h - lineH / 2f),
                    end = Offset(right, h - lineH / 2f),
                    strokeWidth = lineH,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            } else {
                // 单源页或单色调色板：单色底部柔和上漫射光晕 + 居中羽化光轨
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            resolvedAccent.copy(alpha = if (colors.isDark) 0.18f else 0.11f),
                        ),
                        startY = h * 0.48f,
                        endY = h,
                    ),
                )
                val lineH = 2.6.dp.toPx()
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            resolvedAccent.copy(alpha = if (colors.isDark) 0.96f else 0.92f),
                            Color.Transparent,
                        ),
                        startX = left,
                        endX = right,
                    ),
                    start = Offset(left, h - lineH / 2f),
                    end = Offset(right, h - lineH / 2f),
                    strokeWidth = lineH,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
        }
        val compact = height <= 38.dp && subtitle.isNullOrBlank()
        Column(
            modifier = Modifier.padding(horizontal = if (compact) 12.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = text,
                fontSize = if (compact) 12.5.sp else 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/* ============================================================================
   8. AETHER LIGHT GLASS PILL SEGMENT RAIL & TABS
      (Inspired by uiverse.io/ui-kits/bad-dodo-83-64e996bc — Apple Light Glass)
      Strict DesignTokens: 40dp height, 4dp inset, CircleShape concentric pills,
      12/16dp spacing, delicate 0.75dp glass rim + soft ambient elevation.
   ============================================================================ */

/**
 * 二级「原版榜单 / 推荐」纯净文字下划线导航栏（面 → 线 → 点 中的「线」层级）：
 * - 无外框无底块，避免与上方液态玻璃胶囊及下方微药丸打架；
 * - 选中态为加粗主色 + 底部 16×3dp 品牌色胶囊微光指示条。
 */
@Composable
fun EditorialRankTabBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalManbanColors.current.accent,
) {
    if (labels.isEmpty()) return
    val colors = LocalManbanColors.current
    val safeIdx = selectedIndex.coerceIn(0, labels.lastIndex)
    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = ManbanSpace.PageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { idx, label ->
                val selected = idx == safeIdx
                val textColor by animateColorAsState(
                    targetValue = if (selected) colors.textPrimary else colors.textMuted,
                    animationSpec = tween(200),
                    label = "rankTabCol_$idx",
                )
                Column(
                    modifier = Modifier
                        .height(34.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(idx) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = if (selected) 13.5.sp else 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (selected) 16.dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                        label = "rankTabIndW_$idx",
                    )
                    Box(
                        modifier = Modifier
                            .width(indicatorWidth)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(if (selected) accentColor else Color.Transparent),
                    )
                }
            }
        }
    }
}

/**
 * 三级「原版分区 / 标签」极轻微药丸横滑条（面 → 线 → 点 中的「点」层级）：
 * - 28dp 轻巧高度，极淡半透明底，选中态为品牌淡染微描边，与上方二级文字榜单自然拉开权重。
 */
@Composable
fun LightPartitionChipRail(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalManbanColors.current.accent,
    onEditClick: (() -> Unit)? = null,
) {
    if (labels.isEmpty() && onEditClick == null) return
    val colors = LocalManbanColors.current
    val safeIdx = if (labels.isEmpty()) 0 else selectedIndex.coerceIn(0, labels.lastIndex)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ManbanSpace.PageHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ManbanSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { idx, label ->
                val selected = idx == safeIdx
                val chipBg = when {
                    selected -> accentColor.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
                    colors.isDark -> Color(0x10FFFFFF)
                    else -> Color(0x0A000000)
                }
                val chipBorder = if (selected) {
                    accentColor.copy(alpha = if (colors.isDark) 0.50f else 0.34f)
                } else {
                    Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(chipBg)
                        .border(0.75.dp, chipBorder, CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(idx) },
                        )
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) accentColor else colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (onEditClick != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (colors.isDark) Color(0x14FFFFFF) else Color(0x0D000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onEditClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(
                    icon = ManbanIconKey.SLIDERS,
                    tint = colors.textSecondary,
                    size = 13.dp,
                )
            }
        }
    }
}

/**
 * 等宽 Aether 轻玻璃药丸分段（用于搜索页「热门标签 | 全部分类」，与首页完全统一）：
 */
@Composable
fun ElasticGlassSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalManbanColors.current.accent,
) {
    if (labels.isEmpty()) return
    val colors = LocalManbanColors.current
    val safeIdx = selectedIndex.coerceIn(0, labels.lastIndex)

    val trackBg = if (colors.isDark) Color(0x18FFFFFF) else colors.inputBg
    val trackRim = if (colors.isDark) Color(0x1AFFFFFF) else Color(0x0E000000)
    val pillBg = Brush.verticalGradient(
        if (colors.isDark) {
            listOf(lerp(Color(0xFF28334C), accentColor, 0.20f), lerp(Color(0xFF1F283D), accentColor, 0.12f))
        } else {
            listOf(Color(0xFFFFFFFF), lerp(Color(0xFFFFFFFF), accentColor, 0.06f))
        },
    )
    val pillRim = if (colors.isDark) Color(0x30FFFFFF) else accentColor.copy(alpha = 0.20f)

    BoxWithConstraints(
        modifier = modifier
            .height(ManbanSize.Lg)
            .clip(CircleShape)
            .background(trackBg)
            .border(0.75.dp, trackRim, CircleShape)
            .padding(ManbanSpace.Xxs),
    ) {
        val segW = maxWidth / labels.size
        val animX by animateDpAsState(
            targetValue = segW * safeIdx,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
            label = "aetherTabsX",
        )
        Box(
            modifier = Modifier
                .offset(x = animX)
                .width(segW)
                .fillMaxHeight()
                .shadow(
                    elevation = if (colors.isDark) 5.dp else 3.dp,
                    shape = CircleShape,
                    ambientColor = accentColor.copy(alpha = 0.12f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.30f else 0.08f),
                )
                .clip(CircleShape)
                .background(pillBg)
                .border(0.75.dp, pillRim, CircleShape),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            labels.forEachIndexed { idx, label ->
                val selected = idx == safeIdx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(idx) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (selected) accentColor else colors.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/* ============================================================================
   UNIFIED ANTI-COLLAPSE BOTTOM SHEET (Apple / WeChat / Xiaohongshu Pattern)
   ============================================================================ */

/**
 * 统一防折叠底部抽屉：
 * 1. 始终启用 `skipPartiallyExpanded = true`，彻底杜绝内部展开折叠面板、切换内容高度或弹起键盘时
 *    Material 3 自动回弹到半屏（PartiallyExpanded）的顽疾；
 * 2. 统一限制最大高度（默认 90% 屏高），并附带 `imePadding()`，确保输入表单不被软键盘遮挡；
 * 3. 统一 28dp 顶部大圆角与液态磨砂底色，保持全 App 抽屉手感一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManbanBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalManbanColors.current.glassStrong,
    maxHeightFraction: Float = 0.90f,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * maxHeightFraction.coerceIn(0.45f, 0.95f)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = containerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = dragHandle,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .imePadding(),
            content = content,
        )
    }
}
