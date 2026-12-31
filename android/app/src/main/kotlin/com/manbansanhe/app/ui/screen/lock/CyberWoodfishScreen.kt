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
import androidx.compose.ui.geometry.Offset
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
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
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
 * 静心木鱼本地轻存储：持久化累计功德、音效开关与飘字词条。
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
        "静念 +1",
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
            val attack = (1.0 - exp(-t * 950.0))
            val env1 = exp(-t * 24.0)
            val env2 = exp(-t * 46.0)
            val envClick = exp(-t * 210.0)
            val f1 = 540.0 + 36.0 * exp(-t * 70.0)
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

/**
 * 极简线条静心木鱼界面（复用于「胁迫模式 Gate.Woodfish」与「木鱼伪装前台 Disguise.WOODFISH」）：
 * - 纯净单线木鱼轮廓 + 轻盈摆动木槌 + 强调色细环声波涟漪，自动跟随全站浅深模式与调色板强调色；
 * - 隐蔽返回暗门：长按底部词条「心静」>= 1200ms 触发 [onHoldTitle] 返回漫瓣，短按正常切词条无破绽。
 */
@Composable
fun CyberWoodfishScreen(
    externalMerit: Long? = null,
    onTapMerit: (() -> Unit)? = null,
    onHoldTitle: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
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
    val malletAngle = remember { Animatable(0f) }
    val rippleProgress = remember { Animatable(1f) }

    var particleSeq by remember { mutableLongStateOf(0L) }
    val particles = remember { mutableStateListOf<FloatingMeritParticle>() }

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
                    vibrator.vibrate(VibrationEffect.createOneShot(16L, 110))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(16L)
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

        scope.launch {
            fishScale.snapTo(0.92f)
            fishScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 480f))
        }
        scope.launch {
            malletAngle.snapTo(-18f)
            malletAngle.animateTo(0f, spring(dampingRatio = 0.54f, stiffness = 340f))
        }
        scope.launch {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, tween(640, easing = FastOutSlowInEasing))
        }

        val pid = ++particleSeq
        val driftX = (Random.nextFloat() - 0.5f) * 80f
        particles.add(
            FloatingMeritParticle(
                id = pid,
                text = CyberWoodfishStore.phrases[phraseIdx],
                offsetX = driftX,
                color = if (pid % 2L == 0L) colors.accent else colors.textPrimary,
            ),
        )
        if (particles.size > 10) {
            particles.removeAt(0)
        }
        scope.launch {
            delay(840L)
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
            .background(colors.screenBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶栏：极简细框工具胶囊
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(
                            width = 1.dp,
                            color = if (soundOn) colors.accent.copy(alpha = 0.65f) else colors.cardBorder,
                            shape = CircleShape,
                        )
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
                        color = if (soundOn) colors.accent else colors.textMuted,
                    )
                }

                Text(
                    text = "木鱼",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    letterSpacing = 2.sp,
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(
                            width = 1.dp,
                            color = if (autoKnock) colors.accent else colors.cardBorder,
                            shape = CircleShape,
                        )
                        .clickable { autoKnock = !autoKnock }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (autoKnock) "自动中" else "自动敲",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (autoKnock) colors.accent else colors.textMuted,
                    )
                }
            }

            // 中部：极简数字计数 + 纯线条木鱼交互舞台
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "累计功德",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textMuted,
                    )
                    if (displayMerit > 0L) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.75.dp, colors.cardBorder, CircleShape)
                                .clickable { resetConfirmOpen = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "清零",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayMerit.toString(),
                    fontSize = 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .size(264.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { performKnock(playHaptic = true) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // 单层克制强调色细环声波涟漪
                    val rp = rippleProgress.value
                    if (rp < 0.99f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r1 = size.minDimension * (0.26f + 0.23f * rp)
                            drawCircle(
                                color = colors.accent.copy(alpha = (1f - rp) * 0.62f),
                                radius = r1,
                                center = Offset(cx, cy),
                                style = Stroke(width = (1.5f * (1f - rp * 0.45f)).dp.toPx()),
                            )
                        }
                    }

                    MinimalLineWoodfishArtwork(
                        scale = fishScale.value,
                        malletRotationDeg = malletAngle.value,
                        inkColor = colors.textPrimary,
                        mutedColor = colors.textMuted,
                        accentColor = colors.accent,
                        modifier = Modifier.size(216.dp),
                    )

                    particles.forEach { particle ->
                        FloatingMeritParticleItem(particle = particle)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (autoKnock) "自动静心中" else CyberWoodfishStore.phrases[phraseIdx],
                    fontSize = 12.5.sp,
                    color = colors.textMuted,
                )
            }

            // 底栏：极简词条切换条（长按「心静」1.2 秒静默触发返回）
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.cardSolid)
                    .border(0.85.dp, colors.cardBorder, CircleShape)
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
                            .border(
                                width = if (selected || (isSecretTrigger && holdingSecret)) 1.1.dp else 0.dp,
                                color = if (selected || (isSecretTrigger && holdingSecret)) colors.accent else Color.Transparent,
                                shape = CircleShape,
                            )
                            .background(
                                if (isSecretTrigger && holdingSecret) colors.accentSoft else Color.Transparent,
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
                                fontSize = 11.5.sp,
                                fontWeight = if (selected || (isSecretTrigger && holdingSecret)) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected || (isSecretTrigger && holdingSecret)) colors.accent else colors.textSecondary,
                            )
                            if (isSecretTrigger && holdingSecret && holdProgress.value > 0.15f) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .width((24f * holdProgress.value).dp)
                                        .height(1.5.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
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
                        .background(colors.cardSolid)
                        .border(1.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "清零累计功德？",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "将当前 $displayMerit 次敲击归零并重新计数。",
                        color = colors.textSecondary,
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
                                .border(1.dp, colors.cardBorder, CircleShape)
                                .clickable { resetConfirmOpen = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("取消", color = colors.textSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                        ManbanBeamButton(
                            text = "确认清零",
                            onClick = {
                                localMerit = 0L
                                if (externalMerit != null) externalResetOffset = externalMerit
                                CyberWoodfishStore.saveMerit(context, 0L)
                                resetConfirmOpen = false
                            },
                            height = 42.dp,
                            modifier = Modifier.weight(1f),
                        )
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
        progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    val p = progress.value
    val yOffset = (-36f - 90f * p).roundToInt()
    val xOffset = (particle.offsetX * (0.4f + 0.6f * p)).roundToInt()
    val alpha = if (p < 0.2f) p / 0.2f else (1f - (p - 0.2f) / 0.8f).coerceIn(0f, 1f)

    Text(
        text = particle.text,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Bold,
        color = particle.color,
        modifier = Modifier
            .offset { IntOffset(xOffset, yOffset) }
            .alpha(alpha),
    )
}

/**
 * 纯极简线条木鱼矢量绘件（与 HTML 预览 1:1 保持一致）：
 * 零重色渐变填充，仅保留纯净细线廓形、共鸣音槽、强调色声眼圆环与轻盈可摆动木槌。
 */
@Composable
fun MinimalLineWoodfishArtwork(
    scale: Float,
    malletRotationDeg: Float,
    inkColor: Color,
    mutedColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.scale(scale)) {
        val sx = size.width / 144f
        val sy = size.height / 112f
        val mainStroke = Stroke(width = 1.85f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val fineStroke = Stroke(width = 1.25f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 1. 主体极简轮廓
        val body = Path().apply {
            moveTo(26f * sx, 72f * sy)
            cubicTo(26f * sx, 46f * sy, 52f * sx, 36f * sy, 78f * sx, 38f * sy)
            cubicTo(105f * sx, 40f * sy, 118f * sx, 55f * sy, 116f * sx, 76f * sy)
            cubicTo(114f * sx, 93f * sy, 95f * sx, 99f * sy, 72f * sx, 99f * sy)
            cubicTo(45f * sx, 99f * sy, 26f * sx, 91f * sy, 26f * sx, 72f * sy)
            close()
        }
        drawPath(body, inkColor, style = mainStroke)

        // 2. 共鸣音槽细线
        val groove = Path().apply {
            moveTo(34f * sx, 74f * sy)
            cubicTo(54f * sx, 68f * sy, 76f * sx, 68f * sy, 94f * sx, 74f * sy)
        }
        drawPath(groove, inkColor, style = Stroke(width = 1.75f * sx, cap = StrokeCap.Round))

        // 3. 强调色细框声眼
        drawCircle(
            color = accentColor,
            radius = 4.8f * sx,
            center = Offset(98f * sx, 75f * sy),
            style = Stroke(width = 1.75f * sx),
        )

        // 4. 背部极轻柔高光弧线
        val rib = Path().apply {
            moveTo(44f * sx, 53f * sy)
            cubicTo(56f * sx, 47f * sy, 70f * sx, 46f * sy, 82f * sx, 48f * sy)
        }
        drawPath(rib, mutedColor.copy(alpha = 0.60f), style = fineStroke)

        // 5. 右上轻盈木槌（随敲击旋转下压）
        rotate(degrees = malletRotationDeg, pivot = Offset(124f * sx, 26f * sy)) {
            drawLine(
                color = inkColor,
                start = Offset(124f * sx, 26f * sy),
                end = Offset(86f * sx, 42f * sy),
                strokeWidth = 1.7f * sx,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = inkColor,
                radius = 5.5f * sx,
                center = Offset(81f * sx, 44f * sy),
                style = Stroke(width = 1.7f * sx),
            )
            drawCircle(
                color = accentColor,
                radius = 1.9f * sx,
                center = Offset(81f * sx, 44f * sy),
            )
        }
    }
}
