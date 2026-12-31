package com.manbansanhe.app.ui.screen.lock

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * 赛博木鱼本地轻存储：持久化累计功德、音效开关与飘字词条。
 */
object CyberWoodfishStore {
    private const val PREF_NAME = "petalo_cyber_woodfish_v1"
    private const val KEY_MERIT = "total_merit"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_PHRASE_IDX = "phrase_idx"

    val phrases = listOf(
        "功德 +1",
        "烦恼 -1",
        "福报 +1",
        "赛博禅意 +1",
        "心静 +1",
    )

    fun loadMerit(context: Context): Long =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_MERIT, 0L)

    fun saveMerit(context: Context, value: Long) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putLong(KEY_MERIT, value).apply()
    }

    fun isSoundEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SOUND, true)

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun loadPhraseIndex(context: Context): Int =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_PHRASE_IDX, 0).coerceIn(0, phrases.lastIndex)

    fun savePhraseIndex(context: Context, idx: Int) {
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_PHRASE_IDX, idx.coerceIn(0, phrases.lastIndex)).apply()
    }
}

/**
 * 零外部音频文件的实时木鱼腔共振声合成器（AudioTrack MODE_STATIC）：
 * 基频 540Hz + 空腔谐波 1160Hz + 轻木槌敲击瞬态，清脆真实且极低延迟。
 */
private class CyberWoodfishSoundEngine {
    private val sampleRate = 22050
    private val pcm: ShortArray by lazy { synthesizeWoodfishPcm() }

    private fun synthesizeWoodfishPcm(): ShortArray {
        val durationSec = 0.19
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            // 木鱼空腔双主峰 + 起音敲击点击声
            val attack = (1.0 - exp(-t * 950.0))
            val env1 = exp(-t * 24.0)
            val env2 = exp(-t * 46.0)
            val envClick = exp(-t * 210.0)
            val f1 = 540.0 + 36.0 * exp(-t * 70.0) // 轻微敲击音高下滑
            val f2 = 1165.0
            val f3 = 1880.0
            val sample = attack * (
                0.62 * sin(2.0 * PI * f1 * t) * env1 +
                    0.28 * sin(2.0 * PI * f2 * t) * env2 +
                    0.14 * sin(2.0 * PI * f3 * t) * envClick
                )
            out[i] = (sample.coerceIn(-1.0, 1.0) * 29000.0).toInt().toShort()
        }
        return out
    }

    fun playOnce() {
        runCatching {
            val data = pcm
            val byteSize = data.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()
            track.write(data, 0, data.size)
            track.play()
            Thread {
                try {
                    Thread.sleep(230L)
                } catch (_: InterruptedException) {
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }.start()
        }
    }
}

private data class FloatingMeritParticle(
    val id: Long,
    val text: String,
    val offsetX: Float,
    val color: Color,
)

private val CyberBgDeep = Color(0xFF070B14)
private val CyberBgMid = Color(0xFF0E1526)
private val CyberCyan = Color(0xFF22D3EE)
private val CyberAmber = Color(0xFFFFB800)
private val CyberPurple = Color(0xFF818CF8)
private val CyberText = Color(0xFFF1F5F9)
private val CyberMuted = Color(0xFF64748B)

/**
 * 赛博霓虹玻璃木鱼界面（复用于「胁迫模式 Gate.Woodfish」与「木鱼伪装前台 Disguise.WOODFISH」）：
 * - 立体赛博玻璃木鱼 + 可动荧光木槌 + 双层声波光环 + 并发飘字粒子 + 实时木鱼音效 + 轻震 + 自动敲击；
 * - 隐蔽切换暗门：持续长按顶部「赛博木鱼」标题 >= 1200ms 触发 [onHoldTitle] 返回验证或进入漫瓣，无任何外露入口。
 */
@Composable
fun CyberWoodfishScreen(
    externalMerit: Long? = null,
    onTapMerit: (() -> Unit)? = null,
    onHoldTitle: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val soundEngine = remember { CyberWoodfishSoundEngine() }

    var localMerit by remember { mutableLongStateOf(CyberWoodfishStore.loadMerit(context)) }
    var externalResetOffset by remember { mutableLongStateOf(0L) }
    val effectiveExternal = externalMerit?.let { (it - externalResetOffset).coerceAtLeast(0L) }
    val displayMerit = effectiveExternal?.let { maxOf(it, localMerit) } ?: localMerit

    var soundOn by remember { mutableStateOf(CyberWoodfishStore.isSoundEnabled(context)) }
    var autoKnock by remember { mutableStateOf(false) }
    var phraseIdx by remember { mutableIntStateOf(CyberWoodfishStore.loadPhraseIndex(context)) }
    var resetConfirmOpen by remember { mutableStateOf(false) }
    var holdingSecret by remember { mutableStateOf(false) }
    val holdProgress = remember { Animatable(0f) }

    val fishScale = remember { Animatable(1f) }
    val malletAngle = remember { Animatable(-24f) }
    val rippleProgress = remember { Animatable(1f) }
    val glowBoost = remember { Animatable(0f) }

    var particleSeq by remember { mutableLongStateOf(0L) }
    val particles = remember { mutableStateListOf<FloatingMeritParticle>() }

    // 呼吸背景微光
    val idleTransition = rememberInfiniteTransition(label = "cyber_woodfish_idle")
    val ambientPulse by idleTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ambient_pulse",
    )
    val circuitScan by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "circuit_scan",
    )

    fun triggerHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(18L, 120))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(18L)
                }
            }
        }
    }

    fun performKnock(playHaptic: Boolean = true) {
        localMerit += 1L
        CyberWoodfishStore.saveMerit(context, localMerit)
        onTapMerit?.invoke()

        if (soundOn) {
            scope.launch(Dispatchers.Default) { soundEngine.playOnce() }
        }
        if (playHaptic) {
            triggerHaptic()
        }

        // 木鱼回弹 + 木槌敲击 + 光环扩散
        scope.launch {
            fishScale.snapTo(0.89f)
            fishScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
        }
        scope.launch {
            malletAngle.snapTo(6f)
            malletAngle.animateTo(-24f, spring(dampingRatio = 0.50f, stiffness = 360f))
        }
        scope.launch {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        }
        scope.launch {
            glowBoost.snapTo(1f)
            glowBoost.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        }

        // 生成飘字粒子
        val pid = ++particleSeq
        val driftX = (Random.nextFloat() - 0.5f) * 96f
        val particleColor = if (pid % 2L == 0L) CyberCyan else CyberAmber
        particles.add(
            FloatingMeritParticle(
                id = pid,
                text = CyberWoodfishStore.phrases[phraseIdx],
                offsetX = driftX,
                color = particleColor,
            ),
        )
        if (particles.size > 10) {
            particles.removeAt(0)
        }
        scope.launch {
            delay(880L)
            particles.removeAll { it.id == pid }
        }
    }

    LaunchedEffect(autoKnock) {
        if (!autoKnock) return@LaunchedEffect
        while (isActive && autoKnock) {
            performKnock(playHaptic = false)
            delay(920L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { autoKnock = false }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CyberBgDeep, CyberBgMid, CyberBgDeep))),
    ) {
        // 赛博点阵网格 + 双色径向氛围光晕
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) {
                    drawCircle(
                        color = CyberCyan.copy(alpha = 0.045f),
                        radius = 1.dp.toPx(),
                        center = Offset(x, y),
                    )
                    x += step
                }
                y += step
            }

            val center = Offset(size.width * 0.5f, size.height * 0.50f)
            val baseRadius = size.width * 0.52f * ambientPulse
            val boost = glowBoost.value
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CyberCyan.copy(alpha = 0.14f + 0.14f * boost),
                        CyberPurple.copy(alpha = 0.06f + 0.05f * boost),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius,
                ),
                radius = baseRadius,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CyberAmber.copy(alpha = 0.10f + 0.12f * boost),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.54f, size.height * 0.46f),
                    radius = size.width * 0.34f,
                ),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.54f, size.height * 0.46f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶栏：音效开关 | 纯标题「赛博木鱼」 | 自动敲开关（隐蔽暗门已移至底部「心静」按钮）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .border(0.75.dp, Color(0x1FFFFFFF), CircleShape)
                        .clickable {
                            soundOn = !soundOn
                            CyberWoodfishStore.setSoundEnabled(context, soundOn)
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (soundOn) "音效 开" else "静音",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (soundOn) CyberCyan else CyberMuted,
                    )
                }

                Text(
                    text = "赛博木鱼",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CyberText,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (autoKnock) CyberAmber.copy(alpha = 0.18f) else Color(0x14FFFFFF))
                        .border(
                            0.75.dp,
                            if (autoKnock) CyberAmber.copy(alpha = 0.55f) else Color(0x1FFFFFFF),
                            CircleShape,
                        )
                        .clickable { autoKnock = !autoKnock }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (autoKnock) "自动 中" else "自动敲",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (autoKnock) CyberAmber else CyberMuted,
                    )
                }
            }

            // 中部：累计功德计数器（附轻巧清零按钮） + 赛博玻璃木鱼交互舞台 + 飘字粒子层
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "CYBER MERIT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberCyan.copy(alpha = 0.65f),
                        letterSpacing = 3.sp,
                    )
                    if (displayMerit > 0L) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x16FFFFFF))
                                .border(0.75.dp, Color(0x24FFFFFF), CircleShape)
                                .clickable { resetConfirmOpen = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "清零",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CyberMuted,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = displayMerit.toString(),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CyberText,
                )
                Spacer(modifier = Modifier.height(18.dp))

                Box(
                    modifier = Modifier
                        .size(270.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { performKnock(playHaptic = true) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // 双层声波光环
                    val rp = rippleProgress.value
                    if (rp < 0.99f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r1 = size.minDimension * (0.28f + 0.22f * rp)
                            val alpha1 = (1f - rp) * 0.72f
                            drawCircle(
                                color = CyberCyan.copy(alpha = alpha1),
                                radius = r1,
                                center = Offset(cx, cy),
                                style = Stroke(width = (2.5f * (1f - rp * 0.6f)).dp.toPx()),
                            )
                            val rp2 = (rp - 0.14f).coerceIn(0f, 1f)
                            if (rp2 > 0f && rp2 < 0.98f) {
                                val r2 = size.minDimension * (0.25f + 0.24f * rp2)
                                drawCircle(
                                    color = CyberAmber.copy(alpha = (1f - rp2) * 0.55f),
                                    radius = r2,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            }
                        }
                    }

                    // 赛博霓虹玻璃木鱼 + 摆动木槌
                    CyberNeonWoodfishArtwork(
                        scale = fishScale.value,
                        malletRotationDeg = malletAngle.value,
                        glowStrength = glowBoost.value,
                        scanPhase = circuitScan,
                        modifier = Modifier.size(220.dp),
                    )

                    // 漂浮上升消散粒子文案
                    particles.forEach { particle ->
                        FloatingMeritParticleItem(particle = particle)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (autoKnock) "自动积功德中 · 轻点也可加速" else "轻敲木鱼 · ${CyberWoodfishStore.phrases[phraseIdx]}",
                    fontSize = 12.5.sp,
                    color = CyberMuted,
                )
            }

            // 底栏：词条切换胶囊条（轻点切换飘字词条；长按「心静」>= 1200ms 触发隐蔽切换暗门）
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x12FFFFFF))
                    .border(0.75.dp, Color(0x1CFFFFFF), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CyberWoodfishStore.phrases.forEachIndexed { idx, label ->
                    val shortName = label.substringBefore(" ")
                    val selected = idx == phraseIdx
                    val isSecretTrigger = shortName == "心静"
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSecretTrigger && holdingSecret -> CyberCyan.copy(alpha = 0.28f)
                                    selected -> CyberCyan.copy(alpha = 0.20f)
                                    else -> Color.Transparent
                                },
                            )
                            .then(
                                if (isSecretTrigger) {
                                    Modifier.pointerInput(idx) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            holdingSecret = true
                                            var triggered = false
                                            var leftBounds = false
                                            val started = SystemClock.elapsedRealtime()
                                            val animJob = scope.launch {
                                                holdProgress.snapTo(0f)
                                                holdProgress.animateTo(1f, tween(1200, easing = LinearEasing))
                                            }
                                            val waitJob = scope.launch {
                                                delay(1200L)
                                                if (holdingSecret && !triggered) {
                                                    triggered = true
                                                    holdingSecret = false
                                                    triggerHaptic()
                                                    onHoldTitle(SystemClock.elapsedRealtime() - started)
                                                }
                                            }
                                            try {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!change.pressed || change.isConsumed) break
                                                    val pos = change.position
                                                    val inside = pos.x in -16f..(size.width + 16f) &&
                                                        pos.y in -16f..(size.height + 16f)
                                                    if (!inside) {
                                                        leftBounds = true
                                                        holdingSecret = false
                                                        waitJob.cancel()
                                                        animJob.cancel()
                                                        break
                                                    }
                                                }
                                            } finally {
                                                holdingSecret = false
                                                waitJob.cancel()
                                                animJob.cancel()
                                                scope.launch { holdProgress.snapTo(0f) }
                                                // 短按正常切换词条为「心静 +1」，外人绝看不出异样
                                                if (!triggered && !leftBounds) {
                                                    phraseIdx = idx
                                                    CyberWoodfishStore.savePhraseIndex(context, idx)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier.clickable {
                                        phraseIdx = idx
                                        CyberWoodfishStore.savePhraseIndex(context, idx)
                                    }
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = shortName,
                                fontSize = 11.sp,
                                fontWeight = if (selected || (isSecretTrigger && holdingSecret)) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected || (isSecretTrigger && holdingSecret)) CyberCyan else CyberMuted,
                            )
                            if (isSecretTrigger && holdingSecret && holdProgress.value > 0.2f) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .width((24f * holdProgress.value).dp)
                                        .height(1.5.dp)
                                        .clip(CircleShape)
                                        .background(CyberCyan.copy(alpha = 0.85f)),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (resetConfirmOpen) {
            Dialog(
                onDismissRequest = { resetConfirmOpen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                val cardShape = RoundedCornerShape(24.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 30.dp)
                        .widthIn(max = 336.dp)
                        .clip(cardShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xF5121B2E), Color(0xF50A1020)),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(CyberCyan.copy(alpha = 0.34f), Color(0x22FFFFFF)),
                            ),
                            shape = cardShape,
                        )
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CyberAmber.copy(alpha = 0.14f))
                            .border(1.dp, CyberAmber.copy(alpha = 0.34f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("清", color = CyberAmber, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "清零累计功德？",
                        color = CyberText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "将当前累计的 $displayMerit 次敲击归零并重新计数。",
                        color = CyberMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(Color(0x14FFFFFF))
                                .border(0.75.dp, Color(0x24FFFFFF), CircleShape)
                                .clickable { resetConfirmOpen = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("取消", color = CyberMuted, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(CyberAmber.copy(alpha = 0.22f))
                                .border(1.dp, CyberAmber.copy(alpha = 0.55f), CircleShape)
                                .clickable {
                                    localMerit = 0L
                                    if (externalMerit != null) externalResetOffset = externalMerit
                                    CyberWoodfishStore.saveMerit(context, 0L)
                                    resetConfirmOpen = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("确认清零", color = CyberAmber, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingMeritParticleItem(particle: FloatingMeritParticle) {
    val progress = remember(particle.id) { Animatable(0f) }
    LaunchedEffect(particle.id) {
        progress.animateTo(1f, tween(840, easing = FastOutSlowInEasing))
    }
    val p = progress.value
    val yOffset = (-36f - 96f * p).roundToInt()
    val xOffset = (particle.offsetX * (0.4f + 0.6f * p)).roundToInt()
    val alpha = if (p < 0.2f) p / 0.2f else (1f - (p - 0.2f) / 0.8f).coerceIn(0f, 1f)
    val scale = 0.92f + 0.16f * (1f - p)

    Text(
        text = particle.text,
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold,
        color = particle.color,
        modifier = Modifier
            .offset { IntOffset(xOffset, yOffset) }
            .scale(scale)
            .alpha(alpha),
    )
}

/**
 * 赛博霓虹玻璃木鱼矢量绘件：
 * - 半透明玻璃机身 + 顶部镜面高光 + 双色霓虹外描边（电光青 → 琥珀金）；
 * - 内部电路音槽 + 发光声眼 + 右侧可摆动赛博木槌。
 */
@Composable
private fun CyberNeonWoodfishArtwork(
    scale: Float,
    malletRotationDeg: Float,
    glowStrength: Float,
    scanPhase: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.scale(scale),
    ) {
        val w = size.width
        val h = size.height

        // 1. 底部虚拟投影盘
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(CyberCyan.copy(alpha = 0.24f + 0.16f * glowStrength), Color.Transparent),
                center = Offset(w * 0.48f, h * 0.82f),
                radius = w * 0.34f,
            ),
            topLeft = Offset(w * 0.16f, h * 0.74f),
            size = Size(w * 0.64f, h * 0.16f),
        )

        // 2. 木鱼主体廓形（圆润饱满的传统木鱼曲线 + 赛博几何感）
        val bodyPath = Path().apply {
            moveTo(w * 0.15f, h * 0.56f)
            cubicTo(w * 0.14f, h * 0.28f, w * 0.36f, h * 0.20f, w * 0.56f, h * 0.23f)
            cubicTo(w * 0.76f, h * 0.26f, w * 0.86f, h * 0.40f, w * 0.84f, h * 0.57f)
            cubicTo(w * 0.82f, h * 0.72f, w * 0.66f, h * 0.78f, w * 0.46f, h * 0.77f)
            cubicTo(w * 0.26f, h * 0.76f, w * 0.16f, h * 0.70f, w * 0.15f, h * 0.56f)
            close()
        }

        // 机身外柔光
        drawPath(
            path = bodyPath,
            color = CyberCyan.copy(alpha = 0.14f + 0.18f * glowStrength),
            style = Stroke(width = 10.dp.toPx(), join = StrokeJoin.Round),
        )

        // 半透明赛博玻璃底色填充
        drawPath(
            path = bodyPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xE6182438),
                    Color(0xD90E1729),
                    Color(0xE61B263B),
                ),
                start = Offset(w * 0.18f, h * 0.22f),
                end = Offset(w * 0.82f, h * 0.78f),
            ),
        )

        // 机身顶部镜面折射高光弧
        val specPath = Path().apply {
            moveTo(w * 0.24f, h * 0.40f)
            cubicTo(w * 0.32f, h * 0.27f, w * 0.52f, h * 0.25f, w * 0.68f, h * 0.31f)
        }
        drawPath(
            path = specPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.32f + 0.18f * glowStrength),
                    Color.White.copy(alpha = 0.04f),
                ),
            ),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
        )

        // 3. 赛博电路装饰纹（随 scanPhase 轻微呼吸）
        val circuitAlpha = 0.35f + 0.25f * sin(scanPhase * 2f * PI.toFloat()).coerceAtLeast(0f) + 0.3f * glowStrength
        val circuitPath = Path().apply {
            moveTo(w * 0.30f, h * 0.38f)
            lineTo(w * 0.42f, h * 0.38f)
            lineTo(w * 0.48f, h * 0.44f)
            lineTo(w * 0.62f, h * 0.44f)
        }
        drawPath(
            path = circuitPath,
            color = CyberCyan.copy(alpha = circuitAlpha.coerceIn(0f, 1f)),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = CyberCyan.copy(alpha = circuitAlpha.coerceIn(0f, 1f)),
            radius = 2.6.dp.toPx(),
            center = Offset(w * 0.30f, h * 0.38f),
        )
        drawCircle(
            color = CyberAmber.copy(alpha = (0.55f + 0.4f * glowStrength).coerceIn(0f, 1f)),
            radius = 2.8.dp.toPx(),
            center = Offset(w * 0.62f, h * 0.44f),
        )

        // 4. 木鱼共鸣音槽（发光赛博琥珀金裂缝 + 圆孔声眼）
        val groovePath = Path().apply {
            moveTo(w * 0.17f, h * 0.59f)
            cubicTo(w * 0.30f, h * 0.61f, w * 0.46f, h * 0.60f, w * 0.56f, h * 0.57f)
        }
        drawPath(
            path = groovePath,
            brush = Brush.horizontalGradient(listOf(CyberAmber, CyberCyan)),
            style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
        )
        // 发光声眼
        drawCircle(
            color = CyberBgDeep,
            radius = 9.5.dp.toPx(),
            center = Offset(w * 0.58f, h * 0.56f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyberAmber, CyberCyan.copy(alpha = 0.6f)),
                center = Offset(w * 0.58f, h * 0.56f),
                radius = 9.5.dp.toPx(),
            ),
            radius = 9.5.dp.toPx(),
            center = Offset(w * 0.58f, h * 0.56f),
            style = Stroke(width = 2.4.dp.toPx()),
        )
        drawCircle(
            color = CyberAmber.copy(alpha = 0.85f),
            radius = 3.2.dp.toPx(),
            center = Offset(w * 0.58f, h * 0.56f),
        )

        // 5. 主体双色霓虹玻璃描边（电光青 → 赛博紫 → 琥珀金）
        drawPath(
            path = bodyPath,
            brush = Brush.linearGradient(
                colors = listOf(CyberCyan, CyberPurple, CyberAmber),
                start = Offset(w * 0.14f, h * 0.24f),
                end = Offset(w * 0.84f, h * 0.76f),
            ),
            style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round),
        )

        // 6. 右上角可动赛博木槌（以柄尾为支点敲击鱼背）
        rotate(degrees = malletRotationDeg, pivot = Offset(w * 0.88f, h * 0.18f)) {
            // 槌柄
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(CyberAmber, CyberCyan),
                    start = Offset(w * 0.62f, h * 0.25f),
                    end = Offset(w * 0.88f, h * 0.18f),
                ),
                start = Offset(w * 0.62f, h * 0.25f),
                end = Offset(w * 0.88f, h * 0.18f),
                strokeWidth = 4.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // 发光槌头
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE599), CyberAmber),
                    center = Offset(w * 0.60f, h * 0.26f),
                    radius = 14.dp.toPx(),
                ),
                topLeft = Offset(w * 0.54f, h * 0.20f),
                size = Size(w * 0.12f, h * 0.12f),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.65f),
                topLeft = Offset(w * 0.54f, h * 0.20f),
                size = Size(w * 0.12f, h * 0.12f),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
    }
}
