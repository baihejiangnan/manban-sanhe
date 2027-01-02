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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.engine.backup.WebDavConfig
import com.manbansanhe.app.engine.backup.WebDavPreset
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.ui.designsystem.components.ManbanBeamButton
import com.manbansanhe.app.ui.designsystem.components.ManbanBottomSheet
import com.manbansanhe.app.ui.designsystem.components.ManbanInsetFieldRow
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Jianguoyun / Standard WebDAV Cloud Sync Sheet.
 * Designed with iOS Inset Grouped cards, Progressive Disclosure (hiding server URL & advanced
 * encryption/throttle options until needed), and a single primary B2 Beam CTA.
 */
@Composable
fun WebDavSyncSheet(
    onDismiss: () -> Unit,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val syncManager = remember(context) {
        (context.applicationContext as ManbanApp).graph.webDavSync
    }
    val savedConfig by syncManager.config.collectAsState()
    val busy by syncManager.busy.collectAsState()
    val scope = rememberCoroutineScope()

    var serverUrl by remember(savedConfig.serverUrl) { mutableStateOf(savedConfig.serverUrl) }
    var remoteDir by remember(savedConfig.remoteDir) { mutableStateOf(savedConfig.remoteDir) }
    var username by remember(savedConfig.username) { mutableStateOf(savedConfig.username) }
    var appPassword by remember(savedConfig.appPassword) { mutableStateOf(savedConfig.appPassword) }
    var encryptPassphrase by remember(savedConfig.encryptPassphrase) { mutableStateOf(savedConfig.encryptPassphrase) }
    var autoSyncEnabled by remember(savedConfig.autoSyncEnabled) { mutableStateOf(savedConfig.autoSyncEnabled) }
    var applyPrefsOnRestore by remember(savedConfig.applyPrefsOnRestore) { mutableStateOf(savedConfig.applyPrefsOnRestore) }
    var showSecrets by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var guideExpanded by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val isJianguoyunPreset = serverUrl.contains("jianguoyun.com", ignoreCase = true)
    val groupShape = RoundedCornerShape(ManbanRadius.Lg)

    fun buildCandidate(): WebDavConfig = savedConfig.copy(
        serverUrl = serverUrl.trim(),
        remoteDir = remoteDir.trim().ifBlank { "Petalo" },
        username = username.trim(),
        appPassword = appPassword.trim(),
        encryptPassphrase = encryptPassphrase.trim(),
        autoSyncEnabled = autoSyncEnabled,
        applyPrefsOnRestore = applyPrefsOnRestore,
    )

    ManbanBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrong,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ManbanSpace.Lg, vertical = ManbanSpace.Xs)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = "坚果云 / WebDAV 云同步",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "同步收藏、阅读进度与章节记录，不含账号密码",
                        fontSize = 11.5.sp,
                        color = colors.textMuted,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(0.85.dp, colors.cardBorder, CircleShape)
                        .clickable { showSecrets = !showSecrets }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (showSecrets) "隐密" else "显密",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                }
            }

            // Segmented Preset Rail: 坚果云（推荐） / 自定义 WebDAV
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.inputBg)
                    .border(0.75.dp, colors.cardBorder, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WebDavPreset.entries.forEach { preset ->
                    val selected = (preset == WebDavPreset.JIANGUOYUN && isJianguoyunPreset) ||
                        (preset == WebDavPreset.CUSTOM && !isJianguoyunPreset)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) colors.cardSolid else colors.inputBg.copy(alpha = 0f))
                            .clickable {
                                if (preset == WebDavPreset.JIANGUOYUN) {
                                    serverUrl = WebDavPreset.JIANGUOYUN.defaultUrl
                                } else if (isJianguoyunPreset) {
                                    serverUrl = "https://"
                                }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (preset == WebDavPreset.JIANGUOYUN) "坚果云（推荐）" else preset.label,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) colors.textPrimary else colors.textMuted,
                        )
                    }
                }
            }

            // Primary Inset Grouped Card (Progressive Disclosure: only 2 fields for Jianguoyun!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(colors.cardSolid)
                    .border(0.85.dp, colors.cardBorder, groupShape),
            ) {
                if (!isJianguoyunPreset) {
                    ManbanInsetFieldRow(
                        label = "服务器",
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        placeholder = "https://your-nas/dav/",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                }
                ManbanInsetFieldRow(
                    label = "账号邮箱",
                    value = username,
                    onValueChange = { username = it },
                    placeholder = if (isJianguoyunPreset) "输入坚果云登录邮箱" else "WebDAV 用户名",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                ManbanInsetFieldRow(
                    label = "应用密码",
                    value = appPassword,
                    onValueChange = { appPassword = it },
                    placeholder = if (isJianguoyunPreset) "16 位第三方应用密码" else "WebDAV 密码",
                    isPassword = !showSecrets,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }

            // Collapsible Advanced & Privacy Options Card
            val advSummary = buildString {
                append("目录 ")
                append(remoteDir.trim().ifBlank { "Petalo" })
                append(" · ")
                append(if (encryptPassphrase.isNotBlank()) "AES 加密" else "明文")
                append(" · ")
                append(if (autoSyncEnabled) "静默同步" else "手动")
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(colors.cardSolid)
                    .border(0.85.dp, colors.cardBorder, groupShape),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { advancedExpanded = !advancedExpanded }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "高级与隐私选项",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = if (advancedExpanded) "收起" else advSummary,
                        fontSize = 11.5.sp,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AnimatedVisibility(visible = advancedExpanded) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        ManbanInsetFieldRow(
                            label = "同步目录",
                            value = remoteDir,
                            onValueChange = { remoteDir = it },
                            placeholder = "Petalo",
                        )
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        ManbanInsetFieldRow(
                            label = "加密口令",
                            value = encryptPassphrase,
                            onValueChange = { encryptPassphrase = it },
                            placeholder = "留空则明文，填写后 AES-256-GCM 加密",
                            isPassword = !showSecrets,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        )
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text("启动静默节流同步", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text("15 分钟冷却窗口，防坚果云触发 503 限流", fontSize = 11.sp, color = colors.textMuted)
                            }
                            ProtoSwitch(
                                checked = autoSyncEnabled,
                                onCheckedChange = { checked ->
                                    autoSyncEnabled = checked
                                    syncManager.vault.save(buildCandidate().copy(autoSyncEnabled = checked))
                                },
                            )
                        }
                        HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text("恢复时同步还原偏好设置", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text("含书单分类、漫迹统计、调色板与阅读器设置（兼容旧版备份）", fontSize = 11.sp, color = colors.textMuted)
                            }
                            ProtoSwitch(
                                checked = applyPrefsOnRestore,
                                onCheckedChange = { checked ->
                                    applyPrefsOnRestore = checked
                                    syncManager.vault.save(buildCandidate().copy(applyPrefsOnRestore = checked))
                                },
                            )
                        }
                        if (isJianguoyunPreset) {
                            HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { guideExpanded = !guideExpanded }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("如何获取坚果云应用密码？", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                                    Text(if (guideExpanded) "收起" else "查看", fontSize = 11.5.sp, color = colors.textMuted)
                                }
                                AnimatedVisibility(visible = guideExpanded) {
                                    Text(
                                        text = "1. 登录坚果云网页版 → 账户信息 → 安全选项\n" +
                                            "2. 在「第三方应用管理」添加应用（名称填 Petalo）\n" +
                                            "3. 复制生成的 16 位应用密码填到上方「应用密码」栏",
                                        fontSize = 11.5.sp,
                                        lineHeight = 17.sp,
                                        color = colors.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live status pill
            val bannerText = statusBanner?.first ?: when {
                !savedConfig.lastSyncError.isNullOrBlank() -> "上次失败：${savedConfig.lastSyncError}"
                savedConfig.lastSyncAt > 0L -> {
                    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
                    "上次同步 ${fmt.format(Date(savedConfig.lastSyncAt))} · ${savedConfig.lastSyncSummary}"
                }
                else -> null
            }
            val bannerIsError = statusBanner?.second == false ||
                (statusBanner == null && !savedConfig.lastSyncError.isNullOrBlank())

            if (!bannerText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ManbanRadius.Md))
                        .background(
                            if (bannerIsError) BrandColors.Danger.copy(alpha = 0.10f)
                            else BrandColors.Eh.copy(alpha = 0.10f),
                        )
                        .border(
                            width = 0.85.dp,
                            color = if (bannerIsError) BrandColors.Danger.copy(alpha = 0.28f)
                            else BrandColors.Eh.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(ManbanRadius.Md),
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = bannerText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (bannerIsError) BrandColors.Danger else colors.textPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Clear Visual Hierarchy: 1 Primary B2 Beam CTA + 2 Quiet Ghost Secondary Pills
            ManbanBeamButton(
                text = if (busy) "正在同步…" else "立即上传同步",
                onClick = {
                    val candidate = buildCandidate()
                    scope.launch {
                        statusBanner = "正在打包并上传…" to true
                        syncManager.uploadNow(overrideConfig = candidate)
                            .onSuccess { res ->
                                val msg = "上传成功（${if (res.encrypted) "AES 加密" else "明文"}）"
                                statusBanner = msg to true
                                GlobalFeedbackBus.toast(msg, FeedbackTone.SUCCESS)
                            }
                            .onFailure { err ->
                                val msg = err.message ?: "上传失败"
                                statusBanner = msg to false
                                GlobalFeedbackBus.toast(msg, FeedbackTone.DANGER)
                            }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                height = 46.dp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(0.85.dp, colors.cardBorder, CircleShape)
                        .clickable(enabled = !busy) {
                            val candidate = buildCandidate()
                            syncManager.vault.save(candidate)
                            scope.launch {
                                statusBanner = "正在测试连接…" to true
                                syncManager.testConnection(candidate)
                                    .onSuccess { msg ->
                                        statusBanner = msg to true
                                        GlobalFeedbackBus.toast(msg, FeedbackTone.SUCCESS)
                                    }
                                    .onFailure { err ->
                                        val msg = err.message ?: "连接失败"
                                        statusBanner = msg to false
                                        GlobalFeedbackBus.toast(msg, FeedbackTone.DANGER)
                                    }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "测试连接",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (busy) colors.textMuted else colors.textPrimary,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(colors.cardSolid)
                        .border(0.85.dp, colors.cardBorder, CircleShape)
                        .clickable(enabled = !busy) {
                            val candidate = buildCandidate()
                            scope.launch {
                                statusBanner = "正在拉取并合并…" to true
                                syncManager.downloadAndMerge(
                                    applyPreferences = applyPrefsOnRestore,
                                    overrideConfig = candidate,
                                )
                                    .onSuccess { res ->
                                        val msg = "恢复成功：+${res.addFavorites} 收藏，更新 ${res.updateHistory} 条进度"
                                        statusBanner = msg to true
                                        GlobalFeedbackBus.toast(msg, FeedbackTone.SUCCESS)
                                    }
                                    .onFailure { err ->
                                        val msg = err.message ?: "恢复失败"
                                        statusBanner = msg to false
                                        GlobalFeedbackBus.toast(msg, FeedbackTone.DANGER)
                                    }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "云端恢复合并",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (busy) colors.textMuted else colors.textPrimary,
                    )
                }
            }

            if (savedConfig.isConfigured) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "清除已保存的 WebDAV 凭据",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = BrandColors.Danger,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !busy) {
                                syncManager.vault.clearCredentials()
                                serverUrl = WebDavPreset.JIANGUOYUN.defaultUrl
                                remoteDir = "Petalo"
                                username = ""
                                appPassword = ""
                                encryptPassphrase = ""
                                autoSyncEnabled = false
                                applyPrefsOnRestore = false
                                statusBanner = "已清除本地 WebDAV 凭据" to true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ManbanSpace.Sm))
        }
    }
}
