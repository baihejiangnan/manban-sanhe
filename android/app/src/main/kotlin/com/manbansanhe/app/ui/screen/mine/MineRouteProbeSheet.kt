package com.manbansanhe.app.ui.screen.mine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import com.manbansanhe.app.ui.designsystem.components.ManbanSoftTextField
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import com.manbansanhe.app.data.network.SmartDnsPrefs
import com.manbansanhe.app.contract.ChannelKey
import kotlinx.coroutines.launch
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh

@Composable
internal fun RouteProbeModalSheet(
    settings: com.manbansanhe.app.contract.Settings,
    graph: com.manbansanhe.app.di.AppGraph,
    probeLoading: Boolean,
    probeResults: List<com.manbansanhe.app.data.config.RouteProbeResult>,
    probeSummary: com.manbansanhe.app.data.config.RouteOptimizationSummary?,
    onProbeLoadingChange: (Boolean) -> Unit,
    onProbeResultChange: (com.manbansanhe.app.data.config.RouteOptimizationSummary?, List<com.manbansanhe.app.data.config.RouteProbeResult>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val sheetScope = rememberCoroutineScope()
    val liveConfig by graph.configStore.config.collectAsState()
    var advancedExpanded by remember { mutableStateOf(false) }
    var remoteUrlInput by remember { mutableStateOf(graph.configStore.lastRemoteConfigUrl()) }
    var jsonInput by remember { mutableStateOf("") }
    var showJsonImport by remember { mutableStateOf(false) }
    var hotfixBusy by remember { mutableStateOf(false) }
    var hotfixTip by remember { mutableStateOf<String?>(null) }
    var hotfixOk by remember { mutableStateOf(false) }

    val runProbeNow: () -> Unit = {
        if (!probeLoading) {
            onProbeLoadingChange(true)
            sheetScope.launch {
                try {
                    val summary = graph.configStore.probeAndOptimizeAll(
                        realm = settings.realm,
                        clientFor = graph.networks::client,
                        onBeforeJmProbe = { graph.realJmSource.syncDynamicImageHostIfNeeded(force = true) },
                    )
                    onProbeResultChange(summary, summary.results)
                    graph.realJmSource.resetPreferredApiDomain()
                } catch (e: Throwable) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    onProbeResultChange(null, probeResults)
                } finally {
                    onProbeLoadingChange(false)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (probeResults.isEmpty() && !probeLoading) {
            runProbeNow()
        }
    }

    val probeScrollState = rememberScrollState()
    LaunchedEffect(advancedExpanded) {
        if (advancedExpanded) {
            delay(80L)
            probeScrollState.animateScrollTo(probeScrollState.maxValue)
        }
    }

    ManbanBottomSheet(
        onDismissRequest = onDismiss,
        maxHeightFraction = 0.88f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // 固定顶栏：滚动或展开高级区时始终可见
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "线路测速与优选",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    val subLabel = when {
                        probeLoading -> "正在并发探测三源 API 与图床节点…"
                        probeResults.isNotEmpty() -> {
                            val ok = probeResults.count { it.reachable }
                            "$ok/${probeResults.size} 站点在线 · 已按延迟排序优选"
                        }
                        else -> "点击右侧立即并发测速"
                    }
                    Text(subLabel, fontSize = 11.5.sp, color = colors.textMuted)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (probeLoading) colors.inputBg else colors.accent.copy(alpha = 0.14f))
                        .border(
                            1.dp,
                            if (probeLoading) colors.cardBorder else colors.accent.copy(alpha = 0.35f),
                            CircleShape,
                        )
                        .clickable(enabled = !probeLoading, onClick = runProbeNow)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ManbanGlyph(
                        ManbanIconKey.REFRESH,
                        if (probeLoading) colors.textMuted else colors.accent,
                        size = 12.dp,
                    )
                    Text(
                        text = if (probeLoading) "探测中" else "重新测速",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (probeLoading) colors.textMuted else colors.accent,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(probeScrollState)
                    .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs),
                verticalArrangement = Arrangement.spacedBy(ManbanSpace.Md),
            ) {

            val isEx = settings.realm == Realm.EX
            val displaySources = listOf(Source.JM, Source.PICA, Source.EH)
            val resultMap = probeResults.associateBy { it.source }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                displaySources.forEach { src ->
                    val r = resultMap[src]
                    val srcColor = src.brandColor(isEx)
                    val cardShape = RoundedCornerShape(18.dp)
                    val cardBg = Brush.verticalGradient(
                        if (colors.isDark) {
                            listOf(Color(0xE01F2A40), Color(0xBD131B2C))
                        } else {
                            listOf(Color(0xFCFFFFFF), Color(0xEDF4F7FB))
                        },
                    )
                    val rimBrush = Brush.verticalGradient(
                        if (colors.isDark) {
                            listOf(Color(0x38FFFFFF), Color(0x10FFFFFF), srcColor.copy(alpha = 0.25f))
                        } else {
                            listOf(Color(0xE6FFFFFF), Color(0x14000000), srcColor.copy(alpha = 0.18f))
                        },
                    )
                    val badgePair: Pair<String, Color> = when {
                        probeLoading -> "测速" to colors.accent
                        r == null -> "待测" to colors.textMuted
                        !r.reachable -> "不通" to BrandColors.Danger
                        r.latencyMs == 0L -> "演示" to colors.textSecondary
                        r.latencyMs <= 350L -> "极速" to BrandColors.Eh
                        r.latencyMs <= 800L -> "良好" to srcColor
                        else -> "偏慢" to BrandColors.Warning
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .shadow(
                                elevation = if (colors.isDark) 8.dp else 5.dp,
                                shape = cardShape,
                                ambientColor = srcColor.copy(alpha = if (colors.isDark) 0.20f else 0.08f),
                                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.36f else 0.06f),
                            )
                            .clip(cardShape)
                            .background(cardBg)
                            .border(1.dp, rimBrush, cardShape),
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(srcColor.copy(alpha = if (colors.isDark) 0.16f else 0.10f), Color.Transparent),
                                    center = Offset(size.width * 0.85f, 0f),
                                    radius = size.width * 0.85f,
                                ),
                                radius = size.width * 0.85f,
                                center = Offset(size.width * 0.85f, 0f),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (r != null && !r.reachable) BrandColors.Danger else srcColor),
                                    )
                                    Text(
                                        text = src.shortNameZh(),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgePair.second.copy(alpha = 0.14f))
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                                ) {
                                    Text(
                                        text = badgePair.first,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgePair.second,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                val valueStr = when {
                                    probeLoading -> "…"
                                    r == null -> "--"
                                    !r.reachable -> "--"
                                    r.latencyMs == 0L -> "本地"
                                    else -> r.latencyMs.toString()
                                }
                                val unitStr = when {
                                    probeLoading || r == null || !r.reachable || r.latencyMs == 0L -> ""
                                    else -> "ms"
                                }
                                Text(
                                    text = valueStr,
                                    fontSize = if (valueStr.length > 3) 20.sp else 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (r != null && !r.reachable) BrandColors.Danger else colors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (unitStr.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = unitStr,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textMuted,
                                        modifier = Modifier.padding(bottom = 3.dp),
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                            Text(
                                text = r?.host?.removePrefix("www.") ?: "等待检测",
                                fontSize = 9.5.sp,
                                color = if (r != null && !r.reachable) BrandColors.Danger else colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            val jmImgHost = probeSummary?.jmBestImage ?: liveConfig.jm.imageDomains.firstOrNull()
            if (!jmImgHost.isNullOrBlank()) {
                JmImageHostRow(
                    host = jmImgHost,
                    msSuffix = probeSummary?.jmBestImageMs?.let { " · ${it}ms" }.orEmpty(),
                    optimized = probeSummary?.optimizedApplied == true,
                )
            }

            // 智能 DNS 防污染（解决移动 IPv6 投毒地址 2001:c73b::/32 导致的 10s 连接超时）
            val dnsSettings by SmartDnsPrefs.state.collectAsState()
            val dnsCtx = LocalContext.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManbanRadius.Md))
                    .background(colors.cardSolid.copy(alpha = 0.82f))
                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Md))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "IPv4 优先（防 IPv6 污染）",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "自动屏蔽假 IPv6 黑洞，避免连接卡死超时",
                            fontSize = 10.5.sp,
                            color = colors.textMuted,
                        )
                    }
                    ProtoSwitch(
                        checked = dnsSettings.preferIpv4Only,
                        onCheckedChange = { SmartDnsPrefs.setPreferIpv4Only(dnsCtx, it) },
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DoH 加密解析兜底",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "系统 DNS 异常或被污染时自动切换 DoH 获取 IPv4",
                            fontSize = 10.5.sp,
                            color = colors.textMuted,
                        )
                    }
                    ProtoSwitch(
                        checked = dnsSettings.dohFallback,
                        onCheckedChange = { SmartDnsPrefs.setDohFallback(dnsCtx, it) },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ManbanRadius.Md))
                    .background(colors.cardSolid.copy(alpha = 0.72f))
                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Md)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { advancedExpanded = !advancedExpanded }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "高级：自定义线路热更新与重置",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = if (advancedExpanded) "收起 ▴" else (if (liveConfig.updatedAt > 0L) "已自定义 ▾" else "展开 ▾"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                    )
                }
                if (advancedExpanded) {
                    RowHairline()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "当域名失效时，可导入新配置 JSON（自动保留内置线路兜底），无需重装应用。",
                            fontSize = 11.sp,
                            color = colors.textMuted,
                        )
                        ManbanSoftTextField(
                            value = remoteUrlInput,
                            onValueChange = { remoteUrlInput = it; hotfixTip = null },
                            label = "配置 JSON 链接（可选）",
                            placeholder = "https://...",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(if (hotfixBusy) colors.accent.copy(alpha = 0.45f) else colors.accent)
                                    .clickable(enabled = !hotfixBusy) {
                                        val url = remoteUrlInput.trim()
                                        if (url.isEmpty()) {
                                            hotfixOk = false
                                            hotfixTip = "请先填入 http/https 配置链接"
                                        } else {
                                            hotfixBusy = true
                                            hotfixTip = null
                                            sheetScope.launch {
                                                val res = graph.configStore.updateFromUrl(
                                                    url = url,
                                                    client = graph.networks.client(ChannelKey(Source.JM, Realm.STANDARD)),
                                                )
                                                res.onSuccess {
                                                    graph.realJmSource.resetPreferredApiDomain()
                                                    hotfixOk = true
                                                    hotfixTip = "已拉取并混合生效"
                                                }.onFailure { e ->
                                                    hotfixOk = false
                                                    hotfixTip = "拉取失败：${e.message ?: "网络异常"}"
                                                }
                                                hotfixBusy = false
                                            }
                                        }
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (hotfixBusy) "拉取中…" else "拉取更新",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(colors.inputBg)
                                    .clickable { showJsonImport = !showJsonImport }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("粘贴 JSON", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(colors.inputBg)
                                    .clickable(enabled = !hotfixBusy) {
                                        graph.configStore.resetToBuiltIn()
                                        graph.realJmSource.resetPreferredApiDomain()
                                        hotfixOk = true
                                        hotfixTip = "已恢复内置默认线路"
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("恢复默认", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                            }
                        }
                        if (showJsonImport) {
                            ManbanSoftTextField(
                                value = jsonInput,
                                onValueChange = { jsonInput = it; hotfixTip = null },
                                label = "粘贴配置 JSON",
                                placeholder = "{ ... }",
                                singleLine = false,
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(ManbanRadius.Sm))
                                    .background(colors.accentSoft)
                                    .clickable(enabled = !hotfixBusy) {
                                        val raw = jsonInput.trim()
                                        if (raw.isEmpty()) {
                                            hotfixOk = false
                                            hotfixTip = "请先粘贴 JSON 内容"
                                        } else {
                                            hotfixBusy = true
                                            sheetScope.launch {
                                                val res = graph.configStore.updateFromJson(raw)
                                                res.onSuccess {
                                                    graph.realJmSource.resetPreferredApiDomain()
                                                    hotfixOk = true
                                                    hotfixTip = "JSON 导入成功并已混合生效"
                                                }.onFailure { e ->
                                                    hotfixOk = false
                                                    hotfixTip = "导入失败：${e.message ?: "格式错误"}"
                                                }
                                                hotfixBusy = false
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("导入并生效", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                            }
                        }
                        hotfixTip?.let { tip ->
                            Text(
                                text = tip,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (hotfixOk) BrandColors.Eh else BrandColors.Danger,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(ManbanSpace.Sm))
            }
        }
    }
}
