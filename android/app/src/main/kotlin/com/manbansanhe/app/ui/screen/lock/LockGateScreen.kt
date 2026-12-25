package com.manbansanhe.app.ui.screen.lock

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.R
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.LoadScene
import com.manbansanhe.app.contract.LockMethod
import com.manbansanhe.app.contract.ShellIntent
import com.manbansanhe.app.ui.designsystem.icons.TrefoilEmblem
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
                    contentDescription = "漫瓣三合",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .shadow(8.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (disguise == Disguise.WOODFISH) "木鱼" else "漫瓣三合",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            val statusText = when {
                throttled -> "错误次数过多，请 ${(retryRemainMs + 999) / 1000} 秒后重试"
                gate.failed -> "验证未通过，请重试"
                gate.method == LockMethod.PIN -> "请输入 4 – 8 位数字密码"
                else -> "请绘制至少 4 个点的解锁图案"
            }
            Text(
                text = statusText,
                fontSize = 13.sp,
                color = if (gate.failed || throttled) BrandColors.Danger else colors.textSecondary,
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
                onComplete = onVerify,
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (gate.biometric && !throttled) {
                OutlinedButton(
                    onClick = onBiometric,
                    shape = RoundedCornerShape(14.dp),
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
) {
    val colors = LocalManbanColors.current
    val digits = remember { mutableStateListOf<Char>() }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(8) { idx ->
                val filled = idx < digits.size
                Box(
                    modifier = Modifier
                        .size(if (filled) 13.dp else 10.dp)
                        .clip(CircleShape)
                        .background(if (filled) colors.accent else colors.divider),
                )
            }
        }
        Spacer(modifier = Modifier.height(26.dp))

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
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(if (isAction) Color.Transparent else colors.cardBg)
                                .border(
                                    width = if (isAction) 0.dp else 1.dp,
                                    color = if (isAction) Color.Transparent else colors.cardBorder,
                                    shape = CircleShape,
                                )
                                .clickable(enabled = enabled) {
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
                                color = if (enabled) colors.textPrimary else colors.textMuted,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = {
                val arr = CharArray(digits.size) { digits[it] }
                digits.clear()
                onSubmit(arr)
            },
            enabled = enabled && digits.size >= 4,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .height(46.dp),
        ) {
            Text("确认解锁", fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * 3x3 Pattern pad (row-major 0..8) with automatic midpoint bridging as required by §4.3.
 */
@Composable
fun PatternLockPad(
    enabled: Boolean,
    onComplete: (CharArray) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val selected = remember { mutableStateListOf<Int>() }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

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
    }

    fun hitTest(pos: Offset) {
        if (boxSize.width <= 0 || boxSize.height <= 0) return
        val cellW = boxSize.width / 3f
        val cellH = boxSize.height / 3f
        val c = (pos.x / cellW).toInt().coerceIn(0, 2)
        val r = (pos.y / cellH).toInt().coerceIn(0, 2)
        val cx = (c + 0.5f) * cellW
        val cy = (r + 0.5f) * cellH
        if (hypot(pos.x - cx, pos.y - cy) <= minOf(cellW, cellH) * 0.38f) {
            addNode(r * 3 + c)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.cardBg)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(22.dp))
                .onSizeChanged { boxSize = it }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { start ->
                            selected.clear()
                            dragPos = start
                            hitTest(start)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragPos = change.position
                            hitTest(change.position)
                        },
                        onDragEnd = {
                            dragPos = null
                            if (selected.size >= 4) {
                                val arr = CharArray(selected.size) { ('0'.code + selected[it]).toChar() }
                                selected.clear()
                                onComplete(arr)
                            } else {
                                selected.clear()
                            }
                        },
                        onDragCancel = {
                            dragPos = null
                            selected.clear()
                        },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                fun centerOf(i: Int) = Offset((i % 3 + 0.5f) * cellW, (i / 3 + 0.5f) * cellH)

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
                        color = colors.accent.copy(alpha = 0.72f),
                        style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                for (i in 0 until 9) {
                    val c = centerOf(i)
                    val hit = i in selected
                    drawCircle(
                        color = if (hit) colors.accent.copy(alpha = 0.2f) else colors.divider,
                        radius = if (hit) 36f else 24f,
                        center = c,
                    )
                    drawCircle(
                        color = if (hit) colors.accent else colors.textMuted,
                        radius = if (hit) 14f else 9f,
                        center = c,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(onClick = { selected.clear() }) {
            Text("重绘图案", color = colors.textSecondary, fontSize = 13.sp)
        }
    }
}

/**
 * Duress Woodfish Decoy Overlay (§3.5):
 * - Tap wooden fish to add merit (+1) with tactile bounce;
 * - Continuous press >= 1200ms on top title returns to Gate.Locked (cancel on release/leave).
 */
@Composable
private fun WoodfishDecoyView(
    merit: Long,
    onTap: () -> Unit,
    onHoldTitle: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    var holdingTitle by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1F1713))
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top title bar: hold >= 1200ms returns to lock screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (holdingTitle) Color(0xFF3A2A22) else Color.Transparent)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        holdingTitle = true
                        var triggered = false
                        val started = SystemClock.elapsedRealtime()
                        val waitJob = scope.launch {
                            delay(1200L)
                            if (holdingTitle && !triggered) {
                                triggered = true
                                holdingTitle = false
                                onHoldTitle(SystemClock.elapsedRealtime() - started)
                            }
                        }
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed || change.isConsumed) break
                                val pos = change.position
                                val inside = pos.x in 0f..size.width.toFloat() && pos.y in 0f..size.height.toFloat()
                                if (!inside) {
                                    holdingTitle = false
                                    waitJob.cancel()
                                    break
                                }
                            }
                        } finally {
                            holdingTitle = false
                            waitJob.cancel()
                        }
                    }
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "静心木鱼",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = BrandColors.WoodfishMallet,
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "当前功德",
                fontSize = 13.sp,
                color = BrandColors.WoodfishBody.copy(alpha = 0.72f),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = merit.toString(),
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrandColors.WoodfishMallet,
            )
            Spacer(modifier = Modifier.height(34.dp))
            Box(
                modifier = Modifier
                    .scale(scale.value)
                    .size(164.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) {
                        onTap()
                        scope.launch {
                            scale.snapTo(0.90f)
                            scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 480f))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                WoodfishEmblem(size = 156.dp)
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "轻敲木鱼 · 功德 +1",
                fontSize = 13.sp,
                color = BrandColors.WoodfishBody.copy(alpha = 0.78f),
            )
        }

        Text(
            text = "心静自然宁",
            fontSize = 12.sp,
            color = BrandColors.WoodfishBody.copy(alpha = 0.45f),
        )
    }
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
            contentDescription = "漫瓣三合",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(62.dp)
                .shadow(8.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "应用锁存档异常",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(10.dp))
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
            shape = RoundedCornerShape(14.dp),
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
