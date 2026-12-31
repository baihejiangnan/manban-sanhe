package com.manbansanhe.app.ui.screen.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.RowIconBadge
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.IconVisualStyle
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.accentColor
import com.manbansanhe.app.ui.screen.lock.MinimalLineWoodfishArtwork
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SculptedPetalShape = GenericShape { size, _ ->
    addOval(Rect(0f, 0f, size.width, size.height))
}

/* ============================================================================
   4-ACT STREAMLINED LAUNCH ONBOARDING V2
   Act 1: 三源按需启停与琉璃三瓣花
   Act 2: 立体展册书架 + 漫迹双签 + 离线 CBZ 导出
   Act 3: 第一眼外观风格（含三源流光色珠 + 实用指引）
   Act 4: 极简线条木鱼伪装与 1.2s 长按隐蔽返回
   ============================================================================ */

@Composable
fun PetaloLaunchOnboardingScreen(
    settings: Settings?,
    onMineIntent: (MineIntent) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val isLastPage = pagerState.currentPage == 3

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 14.dp),
    ) {
        // 顶部 4 段进度轨道 + 跳过按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(4) { idx ->
                    val fillTarget = if (idx <= pagerState.currentPage) 1f else 0f
                    val animFill by animateFloatAsState(
                        targetValue = fillTarget,
                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                        label = "obSeg_$idx",
                    )
                    val segAlpha = if (idx < pagerState.currentPage) 0.42f else 1f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.divider),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animFill)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.accent.copy(alpha = segAlpha)),
                        )
                    }
                }
            }
            if (!isLastPage) {
                Text(
                    text = "跳过",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onFinish)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            } else {
                Spacer(modifier = Modifier.width(42.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4 幕横向滑动主舞台
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            when (page) {
                0 -> OnboardingActSources(settings = settings, onMineIntent = onMineIntent)
                1 -> OnboardingActShelfAndManji()
                2 -> OnboardingActCraft(settings = settings, onMineIntent = onMineIntent)
                else -> OnboardingActWoodfish()
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 底部导航：返回圆钮 + B2 光轨主按钮（移除冗余进阶指南链接）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (pagerState.currentPage > 0) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ManbanGlyph(ManbanIconKey.CHEVRON_LEFT, colors.textPrimary, size = 18.dp)
                }
            }
            ManbanBeamButton(
                text = if (isLastPage) "进入漫瓣" else "继续",
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                height = 46.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OnboardingActSources(
    settings: Settings?,
    onMineIntent: (MineIntent) -> Unit,
) {
    val colors = LocalManbanColors.current
    val jmOn = settings?.sources?.get(Source.JM)?.included ?: true
    val picaOn = settings?.sources?.get(Source.PICA)?.included ?: false
    val ehOn = settings?.sources?.get(Source.EH)?.included ?: false
    val enabledCount = listOf(jmOn, picaOn, ehOn).count { it }

    fun toggle(src: Source, current: Boolean, next: Boolean) {
        if (!next && current && enabledCount <= 1) {
            GlobalFeedbackBus.toast("至少保留 1 个启用站点", FeedbackTone.WARNING)
            return
        }
        val curPrefs = settings?.sources?.get(src) ?: return
        if (curPrefs.included != next) {
            onMineIntent(MineIntent.Network(src, curPrefs.copy(included = next)))
        }
    }

    val stageShape = RoundedCornerShape(26.dp)
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(stageShape)
                .background(if (colors.isDark) Color(0xFF141925) else Color(0xFFF0F2F7))
                .border(1.dp, colors.cardBorder, stageShape)
                .padding(18.dp),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(BrandColors.Jm.copy(alpha = if (jmOn) 0.16f else 0.04f), Color.Transparent),
                        center = Offset(size.width * 0.28f, size.height * 0.22f),
                        radius = size.width * 0.50f,
                    ),
                    radius = size.width * 0.50f,
                    center = Offset(size.width * 0.28f, size.height * 0.22f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(BrandColors.Pica.copy(alpha = if (picaOn) 0.16f else 0.04f), Color.Transparent),
                        center = Offset(size.width * 0.52f, size.height * 0.18f),
                        radius = size.width * 0.48f,
                    ),
                    radius = size.width * 0.48f,
                    center = Offset(size.width * 0.52f, size.height * 0.18f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(BrandColors.Eh.copy(alpha = if (ehOn) 0.16f else 0.04f), Color.Transparent),
                        center = Offset(size.width * 0.74f, size.height * 0.24f),
                        radius = size.width * 0.50f,
                    ),
                    radius = size.width * 0.50f,
                    center = Offset(size.width * 0.74f, size.height * 0.24f),
                )
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    SculptedPetal(
                        color = BrandColors.Jm,
                        active = jmOn,
                        activeAngle = -36f,
                        restAngle = -20f,
                        activeOffsetX = -16f,
                        restOffsetX = -8f,
                        onClick = { toggle(Source.JM, jmOn, !jmOn) },
                    )
                    SculptedPetal(
                        color = BrandColors.Eh,
                        active = ehOn,
                        activeAngle = 36f,
                        restAngle = 20f,
                        activeOffsetX = 16f,
                        restOffsetX = 8f,
                        onClick = { toggle(Source.EH, ehOn, !ehOn) },
                    )
                    SculptedPetal(
                        color = BrandColors.Pica,
                        active = picaOn,
                        activeAngle = 0f,
                        restAngle = 0f,
                        activeOffsetX = 0f,
                        restOffsetX = 0f,
                        activeLiftY = -12f,
                        onClick = { toggle(Source.PICA, picaOn, !picaOn) },
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                    OnboardingSourceRow(
                        name = "JM天堂",
                        hint = "免代理直连，游客即可浏览",
                        checked = jmOn,
                        onCheckedChange = { toggle(Source.JM, jmOn, it) },
                    )
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                    OnboardingSourceRow(
                        name = "哔咔漫画",
                        hint = "独立分流与画质，登录后开启",
                        checked = picaOn,
                        onCheckedChange = { toggle(Source.PICA, picaOn, it) },
                    )
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                    OnboardingSourceRow(
                        name = "E站",
                        hint = "网页一键登录，支持中文词库",
                        checked = ehOn,
                        onCheckedChange = { toggle(Source.EH, ehOn, it) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        ActEditorialCopy(
            title = "只开启你要用的站点",
            body = "未启用的源绝不发起请求，也不会拖慢探索与搜索；仅开单源时，全站排版会自动收敛得更克制。",
        )
    }
}

@Composable
private fun SculptedPetal(
    color: Color,
    active: Boolean,
    activeAngle: Float,
    restAngle: Float,
    activeOffsetX: Float,
    restOffsetX: Float,
    activeLiftY: Float = -4f,
    onClick: () -> Unit,
) {
    val angle by animateFloatAsState(
        targetValue = if (active) activeAngle else restAngle,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "petalAng",
    )
    val offsetX by animateFloatAsState(
        targetValue = if (active) activeOffsetX else restOffsetX,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "petalOx",
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1f else 0.84f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "petalScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0.30f,
        animationSpec = tween(220),
        label = "petalAlpha",
    )

    Box(
        modifier = Modifier
            .offset(x = offsetX.dp, y = (if (active) activeLiftY else 6f).dp)
            .size(width = 56.dp, height = 104.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.84f)
                rotationZ = angle
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(SculptedPetalShape)
            .background(
                Brush.linearGradient(
                    listOf(color.copy(alpha = 0.36f), color.copy(alpha = 0.16f)),
                ),
            )
            .border(1.4.dp, color, SculptedPetalShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}

@Composable
private fun OnboardingSourceRow(
    name: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Text(hint, fontSize = 11.5.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(modifier = Modifier.width(10.dp))
        ProtoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/* ============================================================================
   ACT 2: REDESIGNED 3D FANNED BOOKSHELF + MANJI DUAL CHECK-IN + CBZ EXPORT
   ============================================================================ */

private data class ShowcaseDemoVol(
    val title: String,
    val tag: String,
    val meta: String,
    val progress: Float,
    val accent: Color,
    val lightPaper: Color,
    val darkPaper: Color,
    val motifType: Int,
)

@Composable
private fun OnboardingActShelfAndManji() {
    val colors = LocalManbanColors.current
    val density = LocalDensity.current.density
    val volumes = remember {
        listOf(
            ShowcaseDemoVol(
                title = "午夜画册",
                tag = "JM",
                meta = "已读 68%",
                progress = 0.68f,
                accent = BrandColors.Jm,
                lightPaper = Color(0xFFFAF5F0),
                darkPaper = Color(0xFF231D1A),
                motifType = 0,
            ),
            ShowcaseDemoVol(
                title = "琉璃纪行",
                tag = "哔咔",
                meta = "已缓存 32 话",
                progress = 1f,
                accent = BrandColors.Pica,
                lightPaper = Color(0xFFFAF3F6),
                darkPaper = Color(0xFF231B20),
                motifType = 1,
            ),
            ShowcaseDemoVol(
                title = "翠影集",
                tag = "E站",
                meta = "第 14 页",
                progress = 0.42f,
                accent = BrandColors.Eh,
                lightPaper = Color(0xFFF2F8F6),
                darkPaper = Color(0xFF192320),
                motifType = 2,
            ),
        )
    }
    var focusIdx by remember { mutableIntStateOf(1) }
    var activeMode by remember { mutableIntStateOf(0) } // 0 = 立体展册, 1 = 漫迹双签, 2 = 离线导出
    var signedToday by remember { mutableStateOf(false) }
    var exportedIdx by remember { mutableStateOf(setOf<Int>()) }

    val focusedVol = volumes[focusIdx]
    val stageShape = RoundedCornerShape(26.dp)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(stageShape)
                .background(if (colors.isDark) Color(0xFF141925) else Color(0xFFF0F2F7))
                .border(1.dp, colors.cardBorder, stageShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶行状态
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (activeMode) {
                        0 -> "3D 立体展册"
                        1 -> "漫迹双源签到"
                        else -> "离线 CBZ 导出"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
                Text(
                    text = when (activeMode) {
                        0 -> "轻点封面切换聚焦"
                        1 -> if (signedToday) "今日已全签" else "JM 与哔咔就绪"
                        else -> "通用压缩包随时带走"
                    },
                    fontSize = 11.5.sp,
                    color = if (activeMode == 1 && signedToday) colors.accent else colors.textMuted,
                    fontWeight = FontWeight.Medium,
                )
            }

            // 3D 扇形立体画册互动舞台
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // 柔和强调光晕
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                focusedVol.accent.copy(alpha = if (colors.isDark) 0.18f else 0.12f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.46f),
                            radius = size.width * 0.46f,
                        ),
                        radius = size.width * 0.46f,
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                    )
                }

                volumes.forEachIndexed { idx, vol ->
                    val diff = (idx - focusIdx + 3) % 3
                    // diff == 0 -> center, diff == 1 -> right, diff == 2 -> left
                    val targetX = when (diff) {
                        0 -> 0f
                        1 -> 74f
                        else -> -74f
                    }
                    val targetY = if (diff == 0) -4f else 10f
                    val targetRotY = when (diff) {
                        0 -> 0f
                        1 -> -22f
                        else -> 22f
                    }
                    val targetRotZ = when (diff) {
                        0 -> 0f
                        1 -> 7f
                        else -> -7f
                    }
                    val targetScale = if (diff == 0) 1f else 0.84f
                    val targetAlpha = if (diff == 0) 1f else 0.72f
                    val isCenter = diff == 0

                    val animX by animateFloatAsState(targetX, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow), label = "volX_$idx")
                    val animY by animateFloatAsState(targetY, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow), label = "volY_$idx")
                    val animRotY by animateFloatAsState(targetRotY, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow), label = "volRY_$idx")
                    val animRotZ by animateFloatAsState(targetRotZ, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow), label = "volRZ_$idx")
                    val animScale by animateFloatAsState(targetScale, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow), label = "volS_$idx")
                    val animAlpha by animateFloatAsState(targetAlpha, tween(220), label = "volA_$idx")

                    val bookShape = RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 13.dp, bottomEnd = 13.dp)
                    Box(
                        modifier = Modifier
                            .zIndex(if (isCenter) 3f else 1f)
                            .size(width = 114.dp, height = 162.dp)
                            .graphicsLayer {
                                translationX = animX * density
                                translationY = animY * density
                                rotationY = animRotY
                                rotationZ = animRotZ
                                scaleX = animScale
                                scaleY = animScale
                                alpha = animAlpha
                                cameraDistance = 12f * density
                            }
                            .clip(bookShape)
                            .background(if (colors.isDark) vol.darkPaper else vol.lightPaper)
                            .border(
                                width = if (isCenter) 1.25.dp else 0.75.dp,
                                color = if (isCenter) colors.accent.copy(alpha = 0.55f) else colors.cardBorder,
                                shape = bookShape,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { focusIdx = idx },
                    ) {
                        // 精装书脊高光线
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(8.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.55f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .offset(x = 8.dp)
                                .width(0.75.dp)
                                .background(colors.divider),
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // 顶部源角标（右侧书右对齐避免被中书遮挡）
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (diff == 1) Alignment.CenterEnd else Alignment.CenterStart,
                            ) {
                                Text(
                                    text = vol.tag,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = vol.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(0.85.dp, vol.accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }

                            // 极简几何封面纹样
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                            ) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                val faint = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                                when (vol.motifType) {
                                    0 -> {
                                        drawCircle(colors.textPrimary.copy(alpha = 0.22f), 19.dp.toPx(), Offset(cx, cy), style = faint)
                                        drawCircle(vol.accent, 6.dp.toPx(), Offset(cx, cy - 5.dp.toPx()), style = stroke)
                                    }
                                    1 -> {
                                        drawRoundRect(
                                            color = colors.textPrimary.copy(alpha = 0.22f),
                                            topLeft = Offset(cx - 16.dp.toPx(), cy - 20.dp.toPx()),
                                            size = Size(32.dp.toPx(), 40.dp.toPx()),
                                            cornerRadius = CornerRadius(16.dp.toPx()),
                                            style = faint,
                                        )
                                        drawLine(vol.accent, Offset(cx, cy - 16.dp.toPx()), Offset(cx, cy + 16.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                                        drawCircle(colors.textPrimary.copy(alpha = 0.45f), 6.dp.toPx(), Offset(cx, cy), style = faint)
                                    }
                                    else -> {
                                        val tri = Path().apply {
                                            moveTo(cx, cy - 18.dp.toPx())
                                            lineTo(cx + 18.dp.toPx(), cy + 15.dp.toPx())
                                            lineTo(cx - 18.dp.toPx(), cy + 15.dp.toPx())
                                            close()
                                        }
                                        drawPath(tri, vol.accent, style = stroke)
                                    }
                                }
                            }

                            // 仅居中主书展示标题与阅读进度条，视觉干净零遮挡
                            if (isCenter) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = vol.title,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = vol.meta,
                                        fontSize = 10.sp,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.5.dp)
                                            .clip(CircleShape)
                                            .background(colors.divider),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(vol.progress)
                                                .clip(CircleShape)
                                                .background(colors.accent),
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        }
                    }
                }
            }

            // 底部交互状态条 + 3 胶囊体验切换
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)

                val isExported = focusIdx in exportedIdx
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = when (activeMode) {
                                0 -> "${focusedVol.title}（${focusedVol.tag}）"
                                1 -> if (signedToday) "JM 与哔咔今日已全签" else "漫迹双源待签到"
                                else -> if (isExported) "已导出 ${focusedVol.title}.cbz" else "打包 ${focusedVol.title}"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when (activeMode) {
                                0 -> "支持随缘一抽直接开看与滑动多选"
                                1 -> if (signedToday) "连签记录已更新，足迹自动累计" else "一键同步完成双源每日签到"
                                else -> if (isExported) "已生成通用漫画压缩包" else "离线缓存一键打包跨设备阅读"
                            },
                            fontSize = 11.sp,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(colors.accentSoft)
                            .border(1.dp, colors.accent, CircleShape)
                            .clickable {
                                when (activeMode) {
                                    0 -> focusIdx = (focusIdx + 1) % volumes.size
                                    1 -> signedToday = true
                                    else -> exportedIdx = exportedIdx + focusIdx
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when (activeMode) {
                                0 -> "换下一本"
                                1 -> if (signedToday) "已全签" else "一键双签"
                                else -> if (isExported) "已打包" else "打包导出"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("立体展册", "漫迹双签", "离线导出").forEachIndexed { idx, label ->
                        val active = activeMode == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(colors.cardSolid)
                                .border(
                                    width = if (active) 1.25.dp else 0.75.dp,
                                    color = if (active) colors.accent else colors.cardBorder,
                                    shape = CircleShape,
                                )
                                .clickable { activeMode = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) colors.accent else colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        ActEditorialCopy(
            title = "立体展册，一签即记",
            body = "支持 3D 立体展册、随缘开看与离线打包 CBZ；进入「漫迹」还能同步完成 JM 与哔咔每日签到。",
        )
    }
}

/* ============================================================================
   ACT 3: APPEARANCE CRAFT (WITH TRI-SOURCE STREAM BEAD + PRACTICAL COPY)
   ============================================================================ */

@Composable
private fun OnboardingActCraft(
    settings: Settings?,
    onMineIntent: (MineIntent) -> Unit,
) {
    val colors = LocalManbanColors.current
    val ctx = LocalContext.current
    val brandPrefs by BrandPaletteStore.prefs.collectAsState()
    val p = settings?.portable
    val activePalette = if (brandPrefs.monochromeDefaultActive) Palette.ROSE else (p?.palette ?: Palette.ROSE)
    val stageShape = RoundedCornerShape(26.dp)

    val activePaletteLabel = if (brandPrefs.followPlatformAccent) {
        "三源流光"
    } else {
        when (activePalette) {
            Palette.ROSE -> "素墨"
            Palette.INK -> "海盐蓝"
            Palette.PINE -> "冰川青"
            Palette.AMBER -> "鎏香金"
            Palette.WISTERIA -> "鸢尾紫"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(stageShape)
                .background(if (colors.isDark) Color(0xFF141925) else Color(0xFFF0F2F7))
                .border(1.dp, colors.cardBorder, stageShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("深色模式", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                ProtoSwitch(
                    checked = colors.isDark,
                    onCheckedChange = { dark ->
                        onMineIntent(MineIntent.QuickTheme(if (dark) Theme.DARK else Theme.LIGHT))
                    },
                )
            }

            // 4 枚实时形态变化图标展台
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    ManbanIconKey.STAR_FILLED to "漫迹",
                    ManbanIconKey.SOURCES to "线路",
                    ManbanIconKey.SEARCH to "搜索",
                    ManbanIconKey.LOCK to "锁仓",
                ).forEach { (key, label) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RowIconBadge(icon = key, style = Icons.FROST, boxSize = 42.dp)
                        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textMuted)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)

                // 4 套精选图标风格切换
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconVisualStyle.entries.forEach { st ->
                        val selected = brandPrefs.iconVisualStyle == st
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(colors.cardSolid)
                                .border(
                                    width = if (selected) 1.25.dp else 0.75.dp,
                                    color = if (selected) colors.accent else colors.cardBorder,
                                    shape = CircleShape,
                                )
                                .clickable { BrandPaletteStore.setIconVisualStyle(ctx, st) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = st.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) colors.accent else colors.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                // 三源流光 + 5 组单色强调色光轨色珠
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activePaletteLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 最左侧：三源流光三色珠
                        val triSelected = brandPrefs.followPlatformAccent
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (triSelected) 2.dp else 0.dp,
                                    color = if (triSelected) colors.textPrimary else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(BrandColors.Jm, BrandColors.Pica, BrandColors.Eh, BrandColors.Jm),
                                    ),
                                )
                                .clickable {
                                    BrandPaletteStore.setFollowPlatformAccent(ctx, true)
                                },
                        )
                        listOf(
                            Palette.ROSE,
                            Palette.INK,
                            Palette.PINE,
                            Palette.AMBER,
                            Palette.WISTERIA,
                        ).forEach { pal ->
                            val swatch = pal.accentColor(colors.isDark)
                            val sel = !brandPrefs.followPlatformAccent && activePalette == pal
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (sel) 2.dp else 0.dp,
                                        color = if (sel) colors.textPrimary else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .clickable {
                                        if (p != null) {
                                            BrandPaletteStore.setFollowPlatformAccent(ctx, false)
                                            BrandPaletteStore.setCustomAccentChosen(ctx)
                                            onMineIntent(
                                                MineIntent.Appearance(
                                                    p.theme,
                                                    pal,
                                                    p.icons,
                                                    p.splash,
                                                    settings.lightFrost,
                                                ),
                                            )
                                        }
                                    },
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        ActEditorialCopy(
            title = "先定下你的第一眼风格",
            body = "深浅、配色与图标即点即生效；进入「设置 → 外观」还可切换三源流光，并自选开屏与下拉加载动效。",
        )
    }
}

/* ============================================================================
   ACT 4: PURE MINIMALIST LINE-ART WOODFISH
   ============================================================================ */

@Composable
private fun OnboardingActWoodfish() {
    val colors = LocalManbanColors.current
    val scope = rememberCoroutineScope()
    var knocks by remember { mutableIntStateOf(0) }
    val fishScale = remember { Animatable(1f) }
    val malletAngle = remember { Animatable(0f) }
    val ripple = remember { Animatable(1f) }
    val holdProgress = remember { Animatable(0f) }
    var unlockedDemo by remember { mutableStateOf(false) }
    val stageShape = RoundedCornerShape(26.dp)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(stageShape)
                .background(colors.cardSolid)
                .border(1.dp, colors.cardBorder, stageShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        knocks += 1
                        scope.launch {
                            fishScale.snapTo(0.92f)
                            fishScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 480f))
                        }
                        scope.launch {
                            malletAngle.snapTo(-18f)
                            malletAngle.animateTo(0f, spring(dampingRatio = 0.54f, stiffness = 340f))
                        }
                        scope.launch {
                            ripple.snapTo(0f)
                            ripple.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val rp = ripple.value
                if (rp < 0.99f) {
                    Canvas(modifier = Modifier.size(190.dp)) {
                        val r = size.minDimension * (0.28f + 0.22f * rp)
                        drawCircle(
                            color = colors.accent.copy(alpha = (1f - rp) * 0.62f),
                            radius = r,
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MinimalLineWoodfishArtwork(
                        scale = fishScale.value,
                        malletRotationDeg = malletAngle.value,
                        inkColor = colors.textPrimary,
                        mutedColor = colors.textMuted,
                        accentColor = colors.accent,
                        modifier = Modifier.size(156.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (knocks == 0) "轻点试敲极简木鱼" else "功德 +$knocks",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (knocks == 0) colors.textMuted else colors.textPrimary,
                    )
                }
            }

            // 按住「心静」1.2 秒体验按钮
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.dp,
                        color = if (unlockedDemo) colors.accent else colors.cardBorder,
                        shape = CircleShape,
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var done = false
                            val animJob = scope.launch {
                                holdProgress.snapTo(0f)
                                holdProgress.animateTo(1f, tween(1200, easing = LinearEasing))
                            }
                            val doneJob = scope.launch {
                                delay(1200L)
                                done = true
                                unlockedDemo = true
                            }
                            try {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed || ch.isConsumed) break
                                }
                            } finally {
                                doneJob.cancel()
                                animJob.cancel()
                                if (!done) {
                                    scope.launch { holdProgress.animateTo(0f, tween(180)) }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .fillMaxWidth(holdProgress.value)
                        .background(colors.accentSoft),
                )
                Text(
                    text = if (unlockedDemo) "已体验完成，欢迎回到漫瓣" else "按住「心静」1.2 秒体验隐蔽返回",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (unlockedDemo) colors.accent else colors.textPrimary,
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        ActEditorialCopy(
            title = "极简线条，随时隐身",
            body = "木鱼伪装统一为纯净极简线条，自然融入浅深主题与强调色；长按「心静」即可从容返回漫瓣。",
        )
    }
}

@Composable
private fun ActEditorialCopy(title: String, body: String) {
    val colors = LocalManbanColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
            lineHeight = 28.sp,
        )
        Text(
            text = body,
            fontSize = 13.5.sp,
            color = colors.textSecondary,
            lineHeight = 21.sp,
        )
    }
}
