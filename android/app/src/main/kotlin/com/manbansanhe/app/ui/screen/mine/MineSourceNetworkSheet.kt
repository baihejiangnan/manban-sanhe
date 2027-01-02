package com.manbansanhe.app.ui.screen.mine

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import kotlinx.coroutines.launch
import com.manbansanhe.app.contract.ProxyPolicy
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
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
import com.manbansanhe.app.ui.designsystem.theme.accentColor
import com.manbansanhe.app.ui.designsystem.theme.brandColor
import com.manbansanhe.app.ui.designsystem.theme.contrastOnColor
import com.manbansanhe.app.ui.designsystem.theme.controlAccent
import com.manbansanhe.app.ui.designsystem.theme.shortNameZh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SourceNetworkTabbedSheet(
    settings: com.manbansanhe.app.contract.Settings,
    onDismiss: () -> Unit,
    onOpenRouteProbe: () -> Unit,
    onSaveSource: (Source, com.manbansanhe.app.contract.SourcePrefs, Realm) -> Unit,
) {
    val colors = LocalManbanColors.current
    var activeSource by remember { mutableStateOf(Source.JM) }
    val sp = settings.sources[activeSource] ?: com.manbansanhe.app.contract.SourcePrefs(
        included = activeSource == Source.JM,
        apiRoute = "default",
        imageRoute = "default",
        quality = Quality.HIGH,
        original = false,
        parallel = 2,
        proxy = ProxyPolicy.FollowSystem,
    )
    var included by remember(activeSource, sp) { mutableStateOf(sp.included) }
    var apiRoute by remember(activeSource, sp) { mutableStateOf(sp.apiRoute) }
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

    val netCtx = LocalContext.current
    val netScope = rememberCoroutineScope()
    val netGraph = remember(netCtx) { (netCtx.applicationContext as ManbanApp).graph }
    val realModesMap by netGraph.configStore.realSourceEnabled.collectAsState()
    val curRealMode = realModesMap[activeSource] ?: true

    var deviceOnline by remember { mutableStateOf(netGraph.isDeviceNetworkAvailable()) }
    var probingSources by remember { mutableStateOf<Set<Source>>(emptySet()) }
    var sourceProbeMap by remember {
        mutableStateOf<Map<Source, com.manbansanhe.app.data.config.RouteProbeResult>>(emptyMap())
    }

    fun runEnvCheckFor(targets: List<Source>) {
        val onlineNow = netGraph.isDeviceNetworkAvailable()
        deviceOnline = onlineNow
        if (!onlineNow) {
            sourceProbeMap = sourceProbeMap + targets.associateWith { s ->
                com.manbansanhe.app.data.config.RouteProbeResult(s, "", false, 0L, "无网络连接")
            }
            return
        }
        targets.forEach { s ->
            netScope.launch {
                probingSources = probingSources + s
                val r = netGraph.probeSourceNetwork(s, realm)
                sourceProbeMap = sourceProbeMap + (s to r)
                probingSources = probingSources - s
            }
        }
    }

    LaunchedEffect(Unit) {
        val enabledList = Source.entries.filter { s -> settings.sources[s]?.included != false }
        runEnvCheckFor(enabledList.ifEmpty { listOf(Source.JM) })
    }

    val isExRealm = realm == Realm.EX
    val ctrlAccent = activeSource.controlAccent(colors, isExRealm)
    val ctrlOnAccent = ctrlAccent.contrastOnColor()
    val cardShape = RoundedCornerShape(20.dp)

    ManbanBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrong,
        maxHeightFraction = 0.90f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // ① 固定页眉：标题 + 一键直达「测速与优选」
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "线路与独立通道",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onOpenRouteProbe)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ManbanGlyph(ManbanIconKey.HOTFIX, colors.accent, size = 12.dp)
                    Text("测速与优选", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                }
            }

            // ② 唯一顶部源分段胶囊（彻底消除旧版 3 源开关卡 + 3 源按钮的双重重复）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.inputBg)
                    .border(0.75.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Source.entries.forEach { s ->
                    val selected = activeSource == s
                    val srcIncluded = if (s == activeSource) included else (settings.sources[s]?.included ?: (s == Source.JM))
                    val srcDotColor = s.brandColor(isExRealm)
                    val probe = sourceProbeMap[s]
                    val isProbing = s in probingSources
                    val miniStatus = when {
                        !srcIncluded -> "未启用"
                        isProbing -> "检测中…"
                        !deviceOnline -> "离线"
                        probe != null && probe.reachable -> "${probe.latencyMs}ms"
                        probe != null -> "受限"
                        else -> "已启用"
                    }
                    val miniStatusColor = when {
                        !srcIncluded -> colors.textMuted
                        isProbing -> colors.textSecondary
                        !deviceOnline || (probe != null && !probe.reachable) -> BrandColors.Warning
                        probe != null && probe.reachable -> BrandColors.Success
                        else -> colors.textSecondary
                    }
                    val tabBg = if (selected) colors.cardSolid else Color.Transparent
                    val tabBorder = if (selected) ctrlAccent.copy(alpha = if (colors.isMonochrome) 0.28f else 0.42f) else Color.Transparent
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(tabBg)
                            .border(if (selected) 1.dp else 0.dp, tabBorder, RoundedCornerShape(13.dp))
                            .clickable { activeSource = s }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (srcIncluded) srcDotColor else Color.Transparent)
                                    .border(
                                        width = if (srcIncluded) 0.dp else 1.5.dp,
                                        color = if (srcIncluded) Color.Transparent else colors.textMuted.copy(alpha = 0.50f),
                                        shape = CircleShape,
                                    ),
                            )
                            Text(
                                text = s.shortNameZh(),
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = miniStatus,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = miniStatusColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            // ③ 主内容滚动体（Apple HIG Inset Grouped 3 张圆角分组卡）
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Dark Cockpit 暗舱提示：启停唯一归属三色花瓣，仅当前源未启用时显示轻提示
                if (!included) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(ManbanRadius.Md))
                            .background(BrandColors.Jm.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                            .border(0.75.dp, colors.cardBorder, RoundedCornerShape(ManbanRadius.Md))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${activeSource.shortNameZh()} 当前未参与探索与搜索聚合",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "请在「我的」三色花瓣开启",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.Jm,
                        )
                    }
                }

                // Card 1 · 真实站点与连通性
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("连接真实站点", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = if (curRealMode) "官方实时源" else "本地演示模式",
                                fontSize = 11.sp,
                                color = colors.textMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        ProtoSwitch(
                            checked = curRealMode,
                            onCheckedChange = { enabled -> netGraph.configStore.setRealMode(activeSource, enabled) },
                        )
                    }

                    val activeProbe = sourceProbeMap[activeSource]
                    val activeProbing = activeSource in probingSources
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                activeProbing -> "正在探测 ${activeSource.shortNameZh()} 连通性…"
                                !deviceOnline -> "当前设备未联网"
                                activeProbe != null && activeProbe.reachable -> "当前通道畅通（${activeProbe.latencyMs}ms）"
                                activeProbe != null -> "${activeSource.shortNameZh()} 直连受限，建议开启代理或测速"
                                else -> "网络状态待检测"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                !deviceOnline || (activeProbe != null && !activeProbe.reachable) -> BrandColors.Warning
                                activeProbe != null && activeProbe.reachable -> BrandColors.Success
                                else -> colors.textSecondary
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (activeProbing) "检测中" else "复检",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ctrlAccent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !activeProbing) { runEnvCheckFor(listOf(activeSource)) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Card 2 · 线路与画质
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "线路与画质",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                    )

                    if (activeSource == Source.EH) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val ehTabAccent = if (colors.isMonochrome) colors.accent else BrandColors.Eh
                            val exTabAccent = if (colors.isMonochrome) colors.accent else BrandColors.Ex
                            SelectChip("表站 E-Hentai", realm == Realm.STANDARD, ehTabAccent) { realm = Realm.STANDARD }
                            SelectChip("里站 ExHentai", realm == Realm.EX, exTabAccent) { realm = Realm.EX }
                        }
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("优先加载原图", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text("自动启用低并发保护，防止配额超限", fontSize = 11.sp, color = colors.textMuted)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            ProtoSwitch(checked = original, onCheckedChange = { original = it })
                        }
                    }

                    if (activeSource == Source.JM || activeSource == Source.PICA) {
                        val routeChoices = if (activeSource == Source.JM) {
                            listOf("自动优选" to "AUTO", "分流 1" to "route1", "分流 2" to "route2", "分流 3" to "route3")
                        } else {
                            listOf("分流 1" to "channel1", "分流 2" to "channel2", "分流 3" to "channel3")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            routeChoices.forEach { (label, code) ->
                                val selected = apiRoute.equals(code, ignoreCase = true) ||
                                    (code == "AUTO" && (apiRoute == "default" || apiRoute.isBlank())) ||
                                    (activeSource == Source.PICA && code == "channel1" && (apiRoute == "default" || apiRoute == "AUTO" || apiRoute.isBlank()))
                                SelectChip(
                                    label = label,
                                    selected = selected,
                                    accent = ctrlAccent,
                                    modifier = Modifier.weight(1f),
                                ) { apiRoute = code }
                            }
                        }
                    }

                    if (activeSource == Source.PICA) {
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("图片画质", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    Quality.LOW to "低",
                                    Quality.STANDARD to "标清",
                                    Quality.HIGH to "高",
                                    Quality.ORIGINAL to "原图",
                                ).forEach { (q, label) ->
                                    SelectChip(
                                        label = label,
                                        selected = quality == q,
                                        accent = ctrlAccent,
                                        modifier = Modifier.weight(1f),
                                    ) { quality = q }
                                }
                            }
                        }
                    }

                    if (activeSource != Source.EH) {
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("独立并发线程", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 3, 4).forEach { n ->
                                    SelectChip("$n", parallel == n, ctrlAccent) { parallel = n }
                                }
                            }
                        }
                    }
                }

                // Card 3 · 独立代理通道
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "独立代理策略（绝不串源）",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("跟随 VPN", proxyMode == "SYSTEM", ctrlAccent) { proxyMode = "SYSTEM" }
                        SelectChip("HTTP 代理", proxyMode == "HTTP", ctrlAccent) { proxyMode = "HTTP" }
                        SelectChip("直连", proxyMode == "DIRECT", ctrlAccent) { proxyMode = "DIRECT" }
                    }
                    AnimatedVisibility(visible = proxyMode == "HTTP") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(0.66f)) {
                                SoftAuthInputField(
                                    value = proxyHost,
                                    onValueChange = { proxyHost = it },
                                    placeholder = "Host（如 127.0.0.1）",
                                    accentColor = ctrlAccent,
                                )
                            }
                            Box(modifier = Modifier.weight(0.34f)) {
                                SoftAuthInputField(
                                    value = proxyPort,
                                    onValueChange = { proxyPort = it.filter(Char::isDigit) },
                                    placeholder = "端口",
                                    accentColor = ctrlAccent,
                                )
                            }
                        }
                    }
                }
            }
            // ④ 吸底保存主按钮（B2 底部彩线光轨）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                ManbanBeamButton(
                    text = "保存 ${activeSource.shortNameZh()} 独立通道",
                    accentColor = ctrlAccent,
                    height = 48.dp,
                    onClick = {
                        val policy = when (proxyMode) {
                            "HTTP" -> ProxyPolicy.Http(
                                proxyHost.trim().ifBlank { "127.0.0.1" },
                                (proxyPort.toIntOrNull() ?: 7890).coerceIn(1, 65535),
                            )
                            "DIRECT" -> ProxyPolicy.Direct
                            else -> ProxyPolicy.FollowSystem
                        }
                        onSaveSource(
                            activeSource,
                            sp.copy(
                                included = included,
                                apiRoute = apiRoute,
                                original = original,
                                quality = quality,
                                parallel = if (activeSource == Source.EH) parallel.coerceIn(1, 2) else parallel.coerceIn(1, 4),
                                proxy = policy,
                            ),
                            realm,
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun JmImageHostRow(
    host: String,
    msSuffix: String,
    optimized: Boolean,
) {
    val colors = LocalManbanColors.current
    val optTag = if (optimized) "已切换最快节点" else "当前优选"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ManbanRadius.Md))
            .background(BrandColors.Eh.copy(alpha = if (colors.isDark) 0.14f else 0.09f))
            .border(0.75.dp, BrandColors.Eh.copy(alpha = 0.26f), RoundedCornerShape(ManbanRadius.Md))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "JM 图床 · ${host.removePrefix("https://")}$msSuffix",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = optTag,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = BrandColors.Eh,
            maxLines = 1,
            softWrap = false,
        )
    }
}
