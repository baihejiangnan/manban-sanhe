package com.manbansanhe.app.ui.screen.lock

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.manbansanhe.app.R
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.LockMethod
import com.manbansanhe.app.contract.ShellIntent
import com.manbansanhe.app.ui.designsystem.icons.WoodfishEmblem
import com.manbansanhe.app.ui.designsystem.motion.ManbanLoader
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root fail-closed gate UI (ARCHITECTURE_CONTRACT §3.5).
 * Only renders business content when Gate.Open; otherwise intercepts back button and protects screen.
 */
@Composable
fun LockGateScreen(
    gate: Gate,
    disguise: Disguise,
    onIntent: (ShellIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = gate != Gate.Open) {
        // Never allow back press to bypass Lock, Woodfish, or Recovery.
    }
    when (gate) {
        Gate.Checking -> CheckingView(modifier)
        is Gate.Locked -> LockedView(
            gate = gate,
            disguise = disguise,
            onVerify = { onIntent(ShellIntent.Verify(it)) },
            onBiometric = { onIntent(ShellIntent.Biometric) },
            modifier = modifier,
        )
        is Gate.Woodfish -> WoodfishDecoyView(
            merit = gate.merit,
            onTap = { onIntent(ShellIntent.Tap) },
            onHoldTitle = { heldMs -> onIntent(ShellIntent.HoldTitle(heldMs)) },
            modifier = modifier,
        )
        is Gate.Recovery -> RecoveryView(
            gate = gate,
            onStart = { onIntent(ShellIntent.Recover) },
            onConfirm = { onIntent(ShellIntent.ConfirmRecovery) },
            modifier = modifier,
        )
        Gate.Open -> Unit
    }
}

@Composable
private fun CheckingView(modifier: Modifier = Modifier) {
    val colors = LocalManbanColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg),
        contentAlignment = Alignment.Center,
    ) {
        ManbanLoader(scene = LoadScene.SPLASH, size = 56.dp, label = "正在核验安全状态")
    }
}

@Composable
private fun LockedView(
    gate: Gate.Locked,
    disguise: Disguise,
    onVerify: (CharArray) -> Unit,
    onBiometric: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    var retryRemainMs by remember(gate) { mutableLongStateOf(gate.retryAfterMs) }
    var patternTooShort by remember(gate) { mutableStateOf(false) }
    LaunchedEffect(gate) {
        if (gate.retryAfterMs <= 0L) {
            retryRemainMs = 0L
            return@LaunchedEffect
        }
        val deadline = SystemClock.elapsedRealtime() + gate.retryAfterMs
        while (true) {
            val left = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            retryRemainMs = left
            if (left <= 0L) break
            delay(minOf(250L, left))
        }
    }
    val throttled = retryRemainMs > 0L

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (disguise == Disguise.WOODFISH) {
                WoodfishEmblem(size = 66.dp)
            } else {
                Image(
                    painter = painterResource(R.drawable.ic_app_petal_art),
                    contentDescription = "漫瓣 Petalo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .shadow(8.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (disguise == Disguise.WOODFISH) "木鱼" else "漫瓣 · Petalo",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            val statusText = when {
                throttled -> "错误次数过多，请 ${(retryRemainMs + 999) / 1000} 秒后重试"
                patternTooShort -> "图案过短，请至少连接 4 个点"
                gate.failed -> "验证未通过，请重试"
                gate.method == LockMethod.PIN -> "请输入 4 – 8 位数字密码"
                else -> "请绘制至少 4 个点的解锁图案"
            }
            Text(
                text = statusText,
                fontSize = 13.sp,
                color = if (gate.failed || throttled || patternTooShort) BrandColors.Danger else colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        if (gate.method == LockMethod.PIN) {
            PinKeypadInput(
                enabled = !throttled,
                onSubmit = onVerify,
            )
        } else {
            PatternLockPad(
                enabled = !throttled,
                onComplete = {
                    patternTooShort = false
                    onVerify(it)
                },
                onTooShort = { patternTooShort = true },
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (gate.biometric && !throttled) {
                OutlinedButton(
                    onClick = onBiometric,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("使用生物识别解锁", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun PinKeypadInput(
    enabled: Boolean,
    onSubmit: (CharArray) -> Unit,
    modifier: Modifier = Modifier,
    submitLabel: String = "确认解锁",
    clearSignal: Int = 0,
    errorSignal: Int = 0,
) {
    val colors = LocalManbanColors.current
    val haptics = LocalHapticFeedback.current
    val digits = remember { mutableStateListOf<Char>() }
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(clearSignal) {
        if (clearSignal > 0) digits.clear()
    }
    LaunchedEffect(errorSignal) {
        if (errorSignal > 0) {
            digits.clear()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                shakeX.animateTo(target, tween(45))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 固定槽位高度（20.dp），彻底避免输入/删除数字时圆点缩放引发外层容器重排抖动
        Row(
            modifier = Modifier
                .height(20.dp)
                .offset { IntOffset(shakeX.value.roundToInt(), 0) },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(8) { idx ->
                val filled = idx < digits.size
                Box(
                    modifier = Modifier.size(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (filled) 12.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (filled) colors.accent else colors.divider),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (digits.isEmpty()) "4 – 8 位数字" else "已输入 ${digits.size} 位",
            fontSize = 11.5.sp,
            color = colors.textMuted,
        )
        Spacer(modifier = Modifier.height(20.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("清空", "0", "删"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.forEach { key ->
                        val isAction = key == "清空" || key == "删"
                        val keyEnabled = enabled && when (key) {
                            "清空", "删" -> digits.isNotEmpty()
                            else -> digits.size < 8
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val keyBg = when {
                            isAction -> if (pressed && keyEnabled) colors.inputBg else Color.Transparent
                            pressed -> colors.accent.copy(alpha = 0.14f)
                            else -> colors.cardSolid
                        }
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(keyBg)
                                .border(
                                    width = if (isAction) 0.dp else 1.dp,
                                    color = if (isAction) Color.Transparent else if (pressed) colors.accent.copy(alpha = 0.45f) else colors.cardBorder,
                                    shape = CircleShape,
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    enabled = keyEnabled,
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when (key) {
                                        "清空" -> digits.clear()
                                        "删" -> if (digits.isNotEmpty()) digits.removeAt(digits.lastIndex)
                                        else -> if (digits.size < 8) digits.add(key[0])
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = key,
                                fontSize = if (isAction) 14.sp else 24.sp,
                                fontWeight = if (isAction) FontWeight.SemiBold else FontWeight.Bold,
                                color = if (keyEnabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.48f),
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val arr = CharArray(digits.size) { digits[it] }
                digits.clear()
                onSubmit(arr)
            },
            enabled = enabled && digits.size >= 4,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(48.dp),
        ) {
            Text(submitLabel, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        }
    }
}

/**
 * 3x3 Pattern pad (row-major 0..8) with automatic midpoint bridging as required by §4.3.
 * Uses raw awaitEachGesture + immediate pointer consumption so touches never get hijacked by parent scrolls.
 */
@Composable
fun PatternLockPad(
    enabled: Boolean,
    onComplete: (CharArray) -> Unit,
    modifier: Modifier = Modifier,
    onTooShort: () -> Unit = {},
    clearSignal: Int = 0,
    errorSignal: Int = 0,
) {
    val colors = LocalManbanColors.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val selected = remember { mutableStateListOf<Int>() }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var errorFlash by remember { mutableStateOf(false) }
    var clearToken by remember { mutableIntStateOf(0) }
    val latestOnComplete by rememberUpdatedState(onComplete)
    val latestOnTooShort by rememberUpdatedState(onTooShort)

    LaunchedEffect(clearSignal) {
        if (clearSignal > 0) {
            selected.clear()
            dragPos = null
            errorFlash = false
        }
    }
    LaunchedEffect(errorSignal) {
        if (errorSignal > 0) {
            errorFlash = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(460L)
            selected.clear()
            dragPos = null
            errorFlash = false
        }
    }

    fun addNode(idx: Int) {
        if (idx in selected) return
        val last = selected.lastOrNull()
        if (last != null) {
            val r1 = last / 3
            val c1 = last % 3
            val r2 = idx / 3
            val c2 = idx % 3
            if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
                val mid = ((r1 + r2) / 2) * 3 + ((c1 + c2) / 2)
                if (mid !in selected) selected.add(mid)
            }
        }
        selected.add(idx)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun hitTest(pos: Offset) {
        if (boxSize.width <= 0 || boxSize.height <= 0) return
        val cellW = boxSize.width / 3f
        val cellH = boxSize.height / 3f
        val c = (pos.x / cellW).toInt().coerceIn(0, 2)
        val r = (pos.y / cellH).toInt().coerceIn(0, 2)
        val cx = (c + 0.5f) * cellW
        val cy = (r + 0.5f) * cellH
        if (hypot(pos.x - cx, pos.y - cy) <= minOf(cellW, cellH) * 0.40f) {
            addNode(r * 3 + c)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.cardSolid)
                .border(
                    width = 1.dp,
                    color = if (errorFlash) BrandColors.Danger.copy(alpha = 0.55f) else colors.cardBorder,
                    shape = RoundedCornerShape(22.dp),
                )
                .onSizeChanged { boxSize = it }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        clearToken++
                        errorFlash = false
                        selected.clear()
                        dragPos = down.position
                        hitTest(down.position)

                        var pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            dragPos = change.position
                            hitTest(change.position)
                            pointerId = change.id
                        }

                        dragPos = null
                        if (selected.size >= 4) {
                            val arr = CharArray(selected.size) { ('0'.code + selected[it]).toChar() }
                            selected.clear()
                            latestOnComplete(arr)
                        } else if (selected.isNotEmpty()) {
                            errorFlash = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnTooShort()
                            val snapToken = ++clearToken
                            scope.launch {
                                delay(460L)
                                if (clearToken == snapToken) {
                                    selected.clear()
                                    errorFlash = false
                                }
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                fun centerOf(i: Int) = Offset((i % 3 + 0.5f) * cellW, (i / 3 + 0.5f) * cellH)
                val activeColor = if (errorFlash) BrandColors.Danger else colors.accent

                if (selected.isNotEmpty()) {
                    val path = Path().apply {
                        val first = centerOf(selected.first())
                        moveTo(first.x, first.y)
                        for (k in 1 until selected.size) {
                            val pt = centerOf(selected[k])
                            lineTo(pt.x, pt.y)
                        }
                        dragPos?.let { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = path,
                        color = activeColor.copy(alpha = 0.78f),
                        style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                for (i in 0 until 9) {
                    val c = centerOf(i)
                    val hit = i in selected
                    drawCircle(
                        color = if (hit) activeColor.copy(alpha = 0.18f) else colors.inputBg,
                        radius = if (hit) 38f else 26f,
                        center = c,
                    )
                    if (hit) {
                        drawCircle(
                            color = activeColor.copy(alpha = 0.42f),
                            radius = 38f,
                            center = c,
                            style = Stroke(width = 2.5f),
                        )
                    }
                    drawCircle(
                        color = if (hit) activeColor else colors.textMuted.copy(alpha = 0.55f),
                        radius = if (hit) 14f else 8.5f,
                        center = c,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (selected.isNotEmpty()) "已连接 ${selected.size} 个点" else "滑动连接至少 4 个点",
            color = if (errorFlash) BrandColors.Danger else colors.textMuted,
            fontSize = 12.sp,
        )
    }
}

/**
 * Duress Woodfish Decoy Overlay (§3.5):
 * 升级为赛博霓虹玻璃木鱼：支持立体敲击回弹、实时合成木鱼声、飘字粒子、自动敲击；
 * 持续长按顶部「赛博木鱼」标题 >= 1200ms 返回 Gate.Locked。
 */
@Composable
private fun WoodfishDecoyView(
    merit: Long,
    onTap: () -> Unit,
    onHoldTitle: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    CyberWoodfishScreen(
        externalMerit = merit,
        onTapMerit = onTap,
        onHoldTitle = onHoldTitle,
        modifier = modifier,
    )
}

@Composable
private fun RecoveryView(
    gate: Gate.Recovery,
    onStart: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_app_petal_art),
            contentDescription = "漫瓣 Petalo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(62.dp)
                .shadow(8.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp)),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "应用锁存档异常",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = gate.reason.ifBlank { "检测到独立安全锁仓损坏或密钥失效，受保护内容保持隐藏。" },
            fontSize = 13.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (gate.step == 0) {
                "重置仅清空独立锁凭据，不自动删除书架业务库；需通过系统设备凭据验证。"
            } else {
                "二次确认：即将调用系统设备锁屏凭据，验证通过后重置应用锁。"
            },
            fontSize = 12.sp,
            color = BrandColors.Warning,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = { if (gate.step == 0) onStart() else onConfirm() },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (gate.step == 0) colors.accent else BrandColors.Danger,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(
                text = if (gate.step == 0) "开始重置应用锁" else "验证设备凭据并重置",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
