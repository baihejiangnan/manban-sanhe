package com.manbansanhe.app.ui.screen.reader

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.data.prefs.PreloadAheadOptions
import com.manbansanhe.app.data.prefs.ReaderColorFilterMode
import com.manbansanhe.app.data.prefs.ReaderEnhancePrefs
import com.manbansanhe.app.data.prefs.ReaderPageTurnEffect
import com.manbansanhe.app.data.prefs.autoScrollSpeedLabel
import com.manbansanhe.app.data.prefs.preloadAheadLabel
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 原生 GPU ColorMatrix 滤镜（零额外离屏开销）：
 * - ORIGINAL: 无滤镜
 * - WARM_PAPER: 暖纸护眼（降低蓝光约 18%，纸张暖黄感）
 * - HIGH_CONTRAST: 轻度对比度增强（扫图黑线更利落）
 * - NIGHT_INVERT: 夜间反色（黑白日漫暗夜零刺眼）
 */
fun readerColorFilterFor(mode: ReaderColorFilterMode): ColorFilter? = when (mode) {
    ReaderColorFilterMode.ORIGINAL -> null
    ReaderColorFilterMode.WARM_PAPER -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                1.00f, 0f, 0f, 0f, 6f,
                0f, 0.94f, 0f, 0f, 2f,
                0f, 0f, 0.80f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    ReaderColorFilterMode.HIGH_CONTRAST -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                1.18f, 0f, 0f, 0f, -20f,
                0f, 1.18f, 0f, 0f, -20f,
                0f, 0f, 1.18f, 0f, -20f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    ReaderColorFilterMode.NIGHT_INVERT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

/**
 * 阅读器底部常驻迷你状态条（无需呼出 HUD 即可看页码 / 时间 / 电量）。
 */
@Composable
fun ReaderMiniStatusOverlay(
    currentPage1: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var timeText by remember { mutableStateOf(LocalTime.now().format(timeFormatter)) }
    var batteryPct by remember { mutableIntStateOf(-1) }

    LaunchedEffect(context) {
        while (true) {
            timeText = LocalTime.now().format(timeFormatter)
            runCatching {
                val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                if (level >= 0 && scale > 0) {
                    batteryPct = (level * 100) / scale
                }
            }
            delay(30_000L)
        }
    }

    val statusText = buildString {
        if (totalPages > 0) {
            append("P.${currentPage1.coerceAtLeast(1)}/$totalPages")
            append(" · ")
        }
        append(timeText)
        if (batteryPct in 0..100) {
            append(" · ")
            append("${batteryPct}%")
        }
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 12.dp, bottom = 6.dp)
            .clip(CircleShape)
            .background(Color(0x99090D16))
            .border(0.5.dp, Color(0x28FFFFFF), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(
            text = statusText,
            color = Color(0xD9FFFFFF),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * 条漫自动滚屏悬浮微控条（仅在开启自动滚屏时轻浮于左下角，轻触任意画面即自动暂停）。
 */
@Composable
fun ReaderAutoScrollFloatingBar(
    running: Boolean,
    speedLevel: Int,
    onToggle: () -> Unit,
    onSpeedChange: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 14.dp, bottom = 14.dp)
            .clip(CircleShape)
            .background(Color(0xD80F172A))
            .border(0.75.dp, Color(0x36FFFFFF), CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (running) Color(0xFF10B981) else Color(0x33FFFFFF))
                .clickable(onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (running) "暂停" else "继续",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x22FFFFFF))
                .clickable(enabled = speedLevel > 1) { onSpeedChange(speedLevel - 1) },
            contentAlignment = Alignment.Center,
        ) {
            Text("−", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            text = "${autoScrollSpeedLabel(speedLevel)} $speedLevel",
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x22FFFFFF))
                .clickable(enabled = speedLevel < 5) { onSpeedChange(speedLevel + 1) },
            contentAlignment = Alignment.Center,
        ) {
            Text("+", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text("关闭", color = Color(0xB3FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * 阅读器设置抽屉内的「进阶阅读体验」分区（滤镜 / 常亮 / 迷你状态条 / 切白边 / 横屏双页）。
 */
@Composable
fun ReaderEnhanceSettingsCard(
    prefs: ReaderEnhancePrefs,
    onKeepScreenOn: (Boolean) -> Unit,
    onMiniStatusBar: (Boolean) -> Unit,
    onColorFilter: (ReaderColorFilterMode) -> Unit,
    onPageTurnEffect: (ReaderPageTurnEffect) -> Unit = {},
    onCropBorders: (Boolean) -> Unit,
    onDoublePageLandscape: (Boolean) -> Unit,
    onDoublePageCoverSingle: (Boolean) -> Unit,
    onPreloadAheadPages: (Int) -> Unit = {},
) {
    val colors = LocalManbanColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.cardSolid)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "进阶阅读与护眼",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
        )

        // 5 档翻页特效（左翻 / 右翻实时生效，点击边缘与音量键同步播放）
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("翻页特效（左/右翻）", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                Text(
                    text = prefs.pageTurnEffect.label,
                    fontSize = 11.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ReaderPageTurnEffect.entries.forEach { effect ->
                    val selected = prefs.pageTurnEffect == effect
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.accent else colors.inputBg)
                            .clickable { onPageTurnEffect(effect) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = effect.label,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                text = prefs.pageTurnEffect.desc,
                fontSize = 11.sp,
                color = colors.textMuted,
            )
        }

        // 4 档护眼阅读滤镜
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("阅读滤镜", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReaderColorFilterMode.entries.forEach { mode ->
                    val selected = prefs.colorFilter == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.accent else colors.inputBg)
                            .clickable { onColorFilter(mode) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // 进入漫画预加载页数调节（关闭 / 3 / 5 / 8 / 12 页）
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("进入漫画预加载页数", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                Text(
                    text = if (prefs.preloadAheadPages <= 0) "已关闭" else "提前缓存后 ${prefs.preloadAheadPages} 页",
                    fontSize = 11.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PreloadAheadOptions.forEach { count ->
                    val selected = prefs.preloadAheadPages == count
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.accent else colors.inputBg)
                            .clickable { onPreloadAheadPages(count) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = preloadAheadLabel(count),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        EnhanceToggleRow(
            title = "阅读时保持屏幕常亮",
            subtitle = "自动滚屏或精读长篇时避免息屏",
            checked = prefs.keepScreenOn,
            onCheckedChange = onKeepScreenOn,
        )
        EnhanceToggleRow(
            title = "底部常驻迷你状态条",
            subtitle = "隐藏菜单时在右下角显示页码、时间与电量",
            checked = prefs.showMiniStatusBar,
            onCheckedChange = onMiniStatusBar,
        )
        EnhanceToggleRow(
            title = "自动裁切四边白边",
            subtitle = "后台智能裁去扫图多余留白，放大画面有效视野",
            checked = prefs.cropBorders,
            onCheckedChange = onCropBorders,
        )
        EnhanceToggleRow(
            title = "横屏自动双页拼合（日漫）",
            subtitle = "横屏翻页时自动识别跨页大图并双页并排展示",
            checked = prefs.doublePageLandscape,
            onCheckedChange = onDoublePageLandscape,
        )
        if (prefs.doublePageLandscape) {
            EnhanceToggleRow(
                title = "双页模式封面单页展示",
                subtitle = "修正左右双页错位，使跨页自然对齐",
                checked = prefs.doublePageCoverSingle,
                onCheckedChange = onDoublePageCoverSingle,
            )
        }
    }
}

@Composable
private fun EnhanceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalManbanColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.sp, color = colors.textMuted)
        }
        ProtoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
