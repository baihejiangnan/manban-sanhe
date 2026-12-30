package com.manbansanhe.app.ui.screen.mine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.R
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.LockChange
import com.manbansanhe.app.contract.LockMethod
import com.manbansanhe.app.contract.MineIntent
import com.manbansanhe.app.contract.MineState
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.security.lock.DefaultAppLockManager
import com.manbansanhe.app.ui.designsystem.components.ProtoSwitch
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.icons.WoodfishEmblem
import com.manbansanhe.app.ui.designsystem.theme.BrandColors
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.screen.lock.CyberWoodfishScreen
import com.manbansanhe.app.ui.screen.lock.PatternLockPad
import com.manbansanhe.app.ui.screen.lock.PinKeypadInput
import kotlinx.coroutines.launch

private enum class LockWizardGoal {
    ENABLE_NEW,
    CHANGE_SECRET,
    EDIT_OPTIONS,
    DISABLE_LOCK,
}

private enum class LockWizardStep {
    VERIFY_CURRENT,
    ENTER_NEW_PRIMARY,
    CONFIRM_NEW_PRIMARY,
    FINISH_OPTIONS,
    ENTER_DURESS,
}

/**
 * 独立全屏「应用锁与伪装」设置页面（彻底取代原先容易被手势误收合的 ModalBottomSheet 抽屉）：
 * - 全屏无抽屉下拉拦截，点击数字、删除键、滑动九宫格图案锁均稳如磐石；
 * - 清晰拆分「总览态」与「全屏专注向导态」；
 * - 验证原凭据支持即时就地核验，输错仅原地抖动提示，绝不意外把用户踢回锁屏。
 */
@Composable
fun LockDisguiseScreen(
    state: MineState,
    onIntent: (MineIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graph = remember(context) { (context.applicationContext as? ManbanApp)?.graph }
    val lockInfo = state.lock
    val currentDisguise = state.settings?.disguise ?: Disguise.DEFAULT
    val lockEnabled = lockInfo?.method != null

    var activeTab by remember { mutableIntStateOf(0) } // 0 = 应用锁, 1 = 桌面伪装
    var draftDisguise by remember(currentDisguise) { mutableStateOf(currentDisguise) }
    var previewCyberWoodfish by remember { mutableStateOf(false) }

    // 应用锁向导状态
    var wizardGoal by remember { mutableStateOf<LockWizardGoal?>(null) }
    var wizardStep by remember { mutableStateOf(LockWizardStep.ENTER_NEW_PRIMARY) }
    var targetMethod by remember { mutableStateOf(lockInfo?.method ?: LockMethod.PIN) }
    var biometricEnabled by remember(lockInfo) { mutableStateOf(lockInfo?.biometric ?: false) }

    var verifiedCurrent by remember { mutableStateOf<CharArray?>(null) }
    var firstPrimary by remember { mutableStateOf<CharArray?>(null) }
    var confirmedPrimary by remember { mutableStateOf<CharArray?>(null) }
    var duressSecret by remember { mutableStateOf<CharArray?>(null) }

    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var clearSignal by remember { mutableIntStateOf(0) }
    var errorSignal by remember { mutableIntStateOf(0) }
    var verifying by remember { mutableStateOf(false) }

    fun wipeAllSecrets() {
        verifiedCurrent?.fill('\u0000')
        verifiedCurrent = null
        firstPrimary?.fill('\u0000')
        firstPrimary = null
        confirmedPrimary?.fill('\u0000')
        confirmedPrimary = null
        duressSecret?.fill('\u0000')
        duressSecret = null
    }

    fun exitWizard() {
        wipeAllSecrets()
        wizardGoal = null
        feedbackText = null
        feedbackIsError = false
        verifying = false
        clearSignal++
    }

    fun startEnableNew(method: LockMethod) {
        wipeAllSecrets()
        targetMethod = method
        biometricEnabled = false
        wizardGoal = LockWizardGoal.ENABLE_NEW
        wizardStep = LockWizardStep.ENTER_NEW_PRIMARY
        feedbackText = null
        feedbackIsError = false
        clearSignal++
    }

    fun startExistingFlow(goal: LockWizardGoal) {
        wipeAllSecrets()
        targetMethod = lockInfo?.method ?: LockMethod.PIN
        biometricEnabled = lockInfo?.biometric ?: false
        wizardGoal = goal
        wizardStep = LockWizardStep.VERIFY_CURRENT
        feedbackText = null
        feedbackIsError = false
        clearSignal++
    }

    fun handleWizardBack() {
        when (wizardStep) {
            LockWizardStep.ENTER_DURESS -> {
                wizardStep = LockWizardStep.FINISH_OPTIONS
                feedbackText = null
                feedbackIsError = false
                clearSignal++
            }
            LockWizardStep.CONFIRM_NEW_PRIMARY -> {
                firstPrimary?.fill('\u0000')
                firstPrimary = null
                wizardStep = LockWizardStep.ENTER_NEW_PRIMARY
                feedbackText = null
                feedbackIsError = false
                clearSignal++
            }
            LockWizardStep.FINISH_OPTIONS -> {
                if (wizardGoal == LockWizardGoal.EDIT_OPTIONS) {
                    exitWizard()
                } else {
                    confirmedPrimary?.fill('\u0000')
                    confirmedPrimary = null
                    firstPrimary?.fill('\u0000')
                    firstPrimary = null
                    duressSecret?.fill('\u0000')
                    duressSecret = null
                    wizardStep = LockWizardStep.ENTER_NEW_PRIMARY
                    feedbackText = null
                    feedbackIsError = false
                    clearSignal++
                }
            }
            else -> exitWizard()
        }
    }

    DisposableEffect(Unit) {
        onDispose { wipeAllSecrets() }
    }

    // 拦截操作结果和错误提示，确保在独立页面内清晰反馈
    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        GlobalFeedbackBus.toast(msg, FeedbackTone.SUCCESS, durationMs = 2800L)
        onIntent(MineIntent.DismissMessage)
    }
    LaunchedEffect(state.error?.message) {
        val err = state.error ?: return@LaunchedEffect
        GlobalFeedbackBus.toast(err.message, FeedbackTone.DANGER, durationMs = 3400L)
        onIntent(MineIntent.DismissMessage)
    }

    BackHandler(enabled = wizardGoal != null) {
        handleWizardBack()
    }

    val topTitle = when (wizardGoal) {
        null -> "应用锁与伪装"
        LockWizardGoal.ENABLE_NEW -> if (targetMethod == LockMethod.PIN) "开启数字密码锁" else "开启图案锁"
        LockWizardGoal.CHANGE_SECRET -> "修改应用锁"
        LockWizardGoal.EDIT_OPTIONS -> "生物识别与胁迫设置"
        LockWizardGoal.DISABLE_LOCK -> "关闭应用锁"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.screenBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // 顶部固定导航栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.PageHorizontal, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.cardSolid)
                    .border(0.75.dp, colors.cardBorder, CircleShape)
                    .clickable {
                        if (wizardGoal != null) handleWizardBack() else onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                ManbanGlyph(ManbanIconKey.BACK, colors.textPrimary, size = 18.dp)
            }
            Text(
                text = topTitle,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (wizardGoal != null) {
                Text(
                    text = "取消",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { exitWizard() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // 向导态：全屏专注模式（绝不套滚动和抽屉，杜绝手势冲突与收合）
        if (wizardGoal != null) {
            val goal = wizardGoal!!
            val currentMethodForStep = when (wizardStep) {
                LockWizardStep.VERIFY_CURRENT -> lockInfo?.method ?: LockMethod.PIN
                else -> targetMethod
            }

            fun submitFinalConfig() {
                val primaryCopy = confirmedPrimary?.copyOf() ?: return
                val currentCopy = verifiedCurrent?.copyOf()
                val duressCopy = duressSecret?.copyOf()
                val change = LockChange(
                    current = currentCopy,
                    method = targetMethod,
                    primary = primaryCopy,
                    duress = duressCopy,
                    biometric = biometricEnabled,
                )
                exitWizard()
                onIntent(MineIntent.ConfigureLock(change))
            }

            fun handleSecretInput(rawInput: CharArray) {
                if (verifying) {
                    rawInput.fill('\u0000')
                    return
                }
                when (wizardStep) {
                    LockWizardStep.VERIFY_CURRENT -> {
                        val mgr = graph?.lockManager as? DefaultAppLockManager
                        if (mgr == null) {
                            verifiedCurrent?.fill('\u0000')
                            verifiedCurrent = rawInput
                            when (goal) {
                                LockWizardGoal.DISABLE_LOCK -> {
                                    val c = verifiedCurrent?.copyOf()
                                    exitWizard()
                                    onIntent(MineIntent.ConfigureLock(LockChange(c, null, null, null, false)))
                                }
                                LockWizardGoal.EDIT_OPTIONS -> {
                                    confirmedPrimary = verifiedCurrent?.copyOf()
                                    wizardStep = LockWizardStep.FINISH_OPTIONS
                                }
                                else -> {
                                    wizardStep = LockWizardStep.ENTER_NEW_PRIMARY
                                }
                            }
                            return
                        }
                        verifying = true
                        val copyForCheck = rawInput.copyOf()
                        scope.launch {
                            val ok = mgr.verifyCurrentForConfig(copyForCheck)
                            verifying = false
                            if (!ok) {
                                rawInput.fill('\u0000')
                                feedbackIsError = true
                                feedbackText = if (currentMethodForStep == LockMethod.PIN) {
                                    "当前数字密码不正确，请重试"
                                } else {
                                    "当前解锁图案不正确，请重试"
                                }
                                errorSignal++
                            } else {
                                verifiedCurrent?.fill('\u0000')
                                verifiedCurrent = rawInput
                                feedbackIsError = false
                                feedbackText = null
                                clearSignal++
                                when (goal) {
                                    LockWizardGoal.DISABLE_LOCK -> {
                                        val c = verifiedCurrent?.copyOf()
                                        exitWizard()
                                        onIntent(MineIntent.ConfigureLock(LockChange(c, null, null, null, false)))
                                    }
                                    LockWizardGoal.EDIT_OPTIONS -> {
                                        confirmedPrimary?.fill('\u0000')
                                        confirmedPrimary = rawInput.copyOf()
                                        wizardStep = LockWizardStep.FINISH_OPTIONS
                                    }
                                    else -> {
                                        wizardStep = LockWizardStep.ENTER_NEW_PRIMARY
                                    }
                                }
                            }
                        }
                    }

                    LockWizardStep.ENTER_NEW_PRIMARY -> {
                        firstPrimary?.fill('\u0000')
                        firstPrimary = rawInput
                        feedbackIsError = false
                        feedbackText = null
                        clearSignal++
                        wizardStep = LockWizardStep.CONFIRM_NEW_PRIMARY
                    }

                    LockWizardStep.CONFIRM_NEW_PRIMARY -> {
                        val first = firstPrimary
                        if (first != null && first.contentEquals(rawInput)) {
                            confirmedPrimary?.fill('\u0000')
                            confirmedPrimary = rawInput
                            feedbackIsError = false
                            feedbackText = null
                            clearSignal++
                            wizardStep = LockWizardStep.FINISH_OPTIONS
                        } else {
                            rawInput.fill('\u0000')
                            feedbackIsError = true
                            feedbackText = "两次输入不一致，请再次输入确认"
                            errorSignal++
                        }
                    }

                    LockWizardStep.ENTER_DURESS -> {
                        val primary = confirmedPrimary
                        if (primary != null && primary.contentEquals(rawInput)) {
                            rawInput.fill('\u0000')
                            feedbackIsError = true
                            feedbackText = "胁迫凭据不能与主凭据相同，请换一组"
                            errorSignal++
                        } else {
                            duressSecret?.fill('\u0000')
                            duressSecret = rawInput
                            feedbackIsError = false
                            feedbackText = "已录入胁迫木鱼凭据，点击下方保存生效"
                            clearSignal++
                            wizardStep = LockWizardStep.FINISH_OPTIONS
                        }
                    }

                    LockWizardStep.FINISH_OPTIONS -> {
                        rawInput.fill('\u0000')
                    }
                }
            }

            if (wizardStep == LockWizardStep.FINISH_OPTIONS) {
                LockWizardFinishOptionsView(
                    goal = goal,
                    targetMethod = targetMethod,
                    biometricEnabled = biometricEnabled,
                    hasNewDuress = duressSecret != null,
                    hadOldDuress = lockInfo?.duress == true && goal == LockWizardGoal.EDIT_OPTIONS,
                    statusBanner = feedbackText,
                    onBiometricChange = { biometricEnabled = it },
                    onConfigureDuress = {
                        feedbackText = null
                        feedbackIsError = false
                        clearSignal++
                        wizardStep = LockWizardStep.ENTER_DURESS
                    },
                    onClearDuress = {
                        duressSecret?.fill('\u0000')
                        duressSecret = null
                        feedbackText = "已清除待保存的胁迫凭据"
                        feedbackIsError = false
                    },
                    onSave = ::submitFinalConfig,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                val stepBadge = when (wizardStep) {
                    LockWizardStep.VERIFY_CURRENT -> if (goal == LockWizardGoal.DISABLE_LOCK) "身份验证" else "步骤 1 · 验证原凭据"
                    LockWizardStep.ENTER_NEW_PRIMARY -> if (goal == LockWizardGoal.CHANGE_SECRET) "步骤 2/4 · 设置新凭据" else "步骤 1/3 · 设置主凭据"
                    LockWizardStep.CONFIRM_NEW_PRIMARY -> if (goal == LockWizardGoal.CHANGE_SECRET) "步骤 3/4 · 确认新凭据" else "步骤 2/3 · 确认主凭据"
                    LockWizardStep.ENTER_DURESS -> "选填 · 设置胁迫木鱼凭据"
                    else -> ""
                }
                val heading = when (wizardStep) {
                    LockWizardStep.VERIFY_CURRENT ->
                        if (currentMethodForStep == LockMethod.PIN) "请输入当前数字密码" else "请绘制当前解锁图案"
                    LockWizardStep.ENTER_NEW_PRIMARY ->
                        if (targetMethod == LockMethod.PIN) "设置新数字密码" else "绘制新解锁图案"
                    LockWizardStep.CONFIRM_NEW_PRIMARY ->
                        if (targetMethod == LockMethod.PIN) "请再次输入以确认" else "请再次绘制同一图案"
                    LockWizardStep.ENTER_DURESS ->
                        if (targetMethod == LockMethod.PIN) "输入胁迫木鱼密码" else "绘制胁迫木鱼图案"
                    else -> ""
                }
                val defaultSub = when (wizardStep) {
                    LockWizardStep.VERIFY_CURRENT ->
                        if (goal == LockWizardGoal.DISABLE_LOCK) "验证通过后立即关闭应用锁" else "验证通过后即可继续修改"
                    LockWizardStep.ENTER_NEW_PRIMARY ->
                        if (targetMethod == LockMethod.PIN) "建议使用 4 – 8 位容易记住的数字" else "滑动连接九宫格中至少 4 个点"
                    LockWizardStep.CONFIRM_NEW_PRIMARY -> "确保与上一步输入完全一致"
                    LockWizardStep.ENTER_DURESS -> "在锁屏输入此凭据时将自动进入赛博木鱼界面，且不能与主凭据相同"
                    else -> ""
                }
                val pinButtonLabel = when (wizardStep) {
                    LockWizardStep.VERIFY_CURRENT -> if (verifying) "正在验证…" else if (goal == LockWizardGoal.DISABLE_LOCK) "验证并关闭应用锁" else "验证并继续"
                    LockWizardStep.ENTER_NEW_PRIMARY -> "下一步"
                    LockWizardStep.CONFIRM_NEW_PRIMARY -> "确认凭据"
                    LockWizardStep.ENTER_DURESS -> "确认胁迫密码"
                    else -> "继续"
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 步骤标识胶囊
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.10f))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = stepBadge,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = heading,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = feedbackText ?: defaultSub,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = if (feedbackIsError) BrandColors.Danger else colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )

                    // 仅在设置新主凭据第一步允许自由切换数字密码 / 图案锁
                    if (wizardStep == LockWizardStep.ENTER_NEW_PRIMARY) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.inputBg)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(LockMethod.PIN to "数字密码", LockMethod.PATTERN to "图案锁").forEach { (m, label) ->
                                val selected = targetMethod == m
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) colors.cardSolid else Color.Transparent)
                                        .clickable {
                                            if (targetMethod != m) {
                                                targetMethod = m
                                                feedbackText = null
                                                feedbackIsError = false
                                                clearSignal++
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) colors.textPrimary else colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (currentMethodForStep == LockMethod.PIN) {
                        PinKeypadInput(
                            enabled = !verifying,
                            onSubmit = ::handleSecretInput,
                            submitLabel = pinButtonLabel,
                            clearSignal = clearSignal,
                            errorSignal = errorSignal,
                        )
                    } else {
                        PatternLockPad(
                            enabled = !verifying,
                            onComplete = ::handleSecretInput,
                            onTooShort = {
                                feedbackIsError = true
                                feedbackText = "图案过短，请至少连接 4 个点"
                            },
                            clearSignal = clearSignal,
                            errorSignal = errorSignal,
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (wizardStep == LockWizardStep.CONFIRM_NEW_PRIMARY) {
                        TextButton(
                            onClick = { handleWizardBack() },
                        ) {
                            Text("返回重新设置上一步", fontSize = 13.sp, color = colors.textSecondary)
                        }
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
            return@Column
        }

        // 总览态：顶部双分段胶囊（应用锁 | 桌面伪装）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ManbanSpace.PageHorizontal, vertical = 4.dp)
                .clip(CircleShape)
                .background(colors.inputBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("应用锁", "桌面伪装").forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (selected) colors.cardSolid else Color.Transparent)
                        .clickable { activeTab = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ManbanSpace.PageHorizontal, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (activeTab == 0) {
                // Tab 0：应用锁总览
                val statusShape = RoundedCornerShape(ManbanRadius.Lg)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(statusShape)
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, statusShape)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (lockEnabled) {
                                        BrandColors.Eh.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
                                    } else {
                                        colors.inputBg
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(
                                icon = ManbanIconKey.LOCK,
                                tint = if (lockEnabled) BrandColors.Eh else colors.textSecondary,
                                size = 21.dp,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (lockEnabled) "应用锁已开启" else "应用锁未开启",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = if (lockEnabled) {
                                    "每次冷启动或切回前台都将验证您的身份"
                                } else {
                                    "保护书架与阅读记录，支持数字密码、图案与生物识别"
                                },
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    if (lockEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LockStatusTag(
                                text = if (lockInfo?.method == LockMethod.PIN) "数字密码" else "九宫格图案",
                                active = true,
                            )
                            LockStatusTag(
                                text = if (lockInfo?.biometric == true) "生物识别已开" else "未开生物识别",
                                active = lockInfo?.biometric == true,
                            )
                            LockStatusTag(
                                text = if (lockInfo?.duress == true) "胁迫木鱼已设" else "未设胁迫密码",
                                active = lockInfo?.duress == true,
                            )
                        }
                    }
                }

                if (!lockEnabled) {
                    Text(
                        text = "选择锁定方式",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    LockActionCard(
                        title = "开启数字密码锁",
                        subtitle = "设置 4 – 8 位数字密码，可选配强生物识别与胁迫木鱼",
                        badge = "推荐",
                        onClick = { startEnableNew(LockMethod.PIN) },
                    )
                    LockActionCard(
                        title = "开启九宫格图案锁",
                        subtitle = "单手连线至少 4 个点快速解锁，同样支持胁迫木鱼",
                        onClick = { startEnableNew(LockMethod.PATTERN) },
                    )
                } else {
                    Text(
                        text = "管理应用锁",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMuted,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    LockActionCard(
                        title = "修改密码 / 切换锁定方式",
                        subtitle = "验证当前凭据后，可更换密码或在数字与图案锁之间切换",
                        onClick = { startExistingFlow(LockWizardGoal.CHANGE_SECRET) },
                    )
                    LockActionCard(
                        title = "生物识别与胁迫木鱼设置",
                        subtitle = "保持当前主密码不变，单独调整指纹/面容开关或重设胁迫密码",
                        onClick = { startExistingFlow(LockWizardGoal.EDIT_OPTIONS) },
                    )
                    LockActionCard(
                        title = "关闭应用锁",
                        subtitle = "验证当前凭据后停用应用锁，不再拦截启动",
                        dangerous = true,
                        onClick = { startExistingFlow(LockWizardGoal.DISABLE_LOCK) },
                    )
                }

                Text(
                    text = "安全提示：所有锁凭据均采用加盐哈希独立存放在本机安全锁仓中，不会随备份导出，也不会上传至任何服务器。",
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                // Tab 1：桌面图标与多任务卡片伪装
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1F2739), Color(0xFF131926))))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("桌面与多任务实时预览", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) "木鱼" else "Petalo",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) {
                                "桌面图标、名称与后台多任务卡片同步伪装为「木鱼」"
                            } else {
                                "恢复默认漫瓣三叶花桌面图标与 Petalo 名称"
                            },
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp,
                            color = Color(0xFFCBD5E1),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (draftDisguise == Disguise.WOODFISH) {
                            WoodfishEmblem(size = 56.dp)
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_app_petal_art),
                                contentDescription = "漫瓣 Petalo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(16.dp)),
                            )
                        }
                        Text(
                            text = if (draftDisguise == Disguise.WOODFISH) "木鱼" else "Petalo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DisguiseOptionCard(
                        title = "漫瓣 · Petalo",
                        subtitle = "默认图标与名称",
                        selected = draftDisguise == Disguise.DEFAULT,
                        accent = BrandColors.Eh,
                        icon = {
                            Image(
                                painter = painterResource(R.drawable.ic_app_petal_art),
                                contentDescription = "漫瓣 Petalo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        },
                        onClick = { draftDisguise = Disguise.DEFAULT },
                        modifier = Modifier.weight(1f),
                    )
                    DisguiseOptionCard(
                        title = "木鱼",
                        subtitle = "静心木鱼前台",
                        selected = draftDisguise == Disguise.WOODFISH,
                        accent = BrandColors.Eh,
                        icon = { WoodfishEmblem(size = 42.dp) },
                        onClick = { draftDisguise = Disguise.WOODFISH },
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardSolid)
                        .border(0.75.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("生效说明", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = "• 开启木鱼伪装后，下次从桌面点「木鱼」或退回桌面重进时将直接展示赛博木鱼；\n• 长按木鱼页面底部词条「心静」1.2 秒可隐蔽切回漫瓣；\n• 部分国产桌面（OriginOS / HyperOS / ColorOS）返回桌面后约 3–10 秒自动刷新图标。",
                        fontSize = 11.5.sp,
                        lineHeight = 17.5.sp,
                        color = colors.textSecondary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { previewCyberWoodfish = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp),
                    ) {
                        Text("试敲木鱼", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                    }
                    Button(
                        onClick = { onIntent(MineIntent.Icon(draftDisguise)) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.pillActiveBg,
                            contentColor = colors.pillActiveText,
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(48.dp),
                    ) {
                        Text(
                            text = if (draftDisguise == currentDisguise) "重新应用当前样式" else "应用伪装",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (previewCyberWoodfish) {
        Dialog(
            onDismissRequest = { previewCyberWoodfish = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            CyberWoodfishScreen(
                onHoldTitle = { previewCyberWoodfish = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LockWizardFinishOptionsView(
    goal: LockWizardGoal,
    targetMethod: LockMethod,
    biometricEnabled: Boolean,
    hasNewDuress: Boolean,
    hadOldDuress: Boolean,
    statusBanner: String?,
    onBiometricChange: (Boolean) -> Unit,
    onConfigureDuress: () -> Unit,
    onClearDuress: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalManbanColors.current
    val cardShape = RoundedCornerShape(ManbanRadius.Lg)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ManbanSpace.PageHorizontal, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(BrandColors.Eh.copy(alpha = if (colors.isDark) 0.18f else 0.12f))
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                text = if (goal == LockWizardGoal.EDIT_OPTIONS) "调整安全选项" else "最后一步 · 附加安全选项",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = BrandColors.Eh,
            )
        }

        Text(
            text = if (goal == LockWizardGoal.EDIT_OPTIONS) "确认生物识别与胁迫配置" else "主凭据已就绪",
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
        )

        Text(
            text = statusBanner ?: "当前锁定方式：${if (targetMethod == LockMethod.PIN) "数字密码" else "九宫格图案"}。以下选项均可在保存后随时调整。",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = colors.textSecondary,
        )

        // 1. 强生物识别开关
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.cardSolid)
                .border(0.75.dp, colors.cardBorder, cardShape)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("启用强生物识别", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("锁屏时支持指纹或面容快速解锁", fontSize = 12.sp, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            ProtoSwitch(checked = biometricEnabled, onCheckedChange = onBiometricChange)
        }

        // 2. 胁迫木鱼凭据（选填）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.cardSolid)
                .border(0.75.dp, colors.cardBorder, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("胁迫木鱼密码（选填）", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                LockStatusTag(
                    text = when {
                        hasNewDuress -> "已录入新凭据"
                        hadOldDuress -> "本次将清除旧胁迫"
                        else -> "未设置"
                    },
                    active = hasNewDuress,
                )
            }
            Text(
                text = "被旁人要求解锁时输入这组独立凭据，会直接进入可敲击的赛博木鱼界面，保护真实书架不暴露。",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onConfigureDuress,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (hasNewDuress) "重设胁迫凭据" else "设置胁迫凭据",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    )
                }
                if (hasNewDuress) {
                    OutlinedButton(
                        onClick = onClearDuress,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("清除", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BrandColors.Danger)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onSave,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(
                text = if (goal == LockWizardGoal.ENABLE_NEW) "完成并开启应用锁" else "保存应用锁设置",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun LockStatusTag(text: String, active: Boolean) {
    val colors = LocalManbanColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (active) {
                    BrandColors.Eh.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
                } else {
                    colors.inputBg
                },
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) BrandColors.Eh else colors.textMuted,
        )
    }
}

@Composable
private fun LockActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: String? = null,
    dangerous: Boolean = false,
) {
    val colors = LocalManbanColors.current
    val shape = RoundedCornerShape(ManbanRadius.Lg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardSolid)
            .border(
                width = 0.75.dp,
                color = if (dangerous) BrandColors.Danger.copy(alpha = 0.28f) else colors.cardBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (dangerous) BrandColors.Danger else colors.textPrimary,
                )
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.12f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = badge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 16.5.sp,
                color = colors.textSecondary,
            )
        }
        ManbanGlyph(
            icon = ManbanIconKey.CHEVRON_RIGHT,
            tint = if (dangerous) BrandColors.Danger.copy(alpha = 0.75f) else colors.textMuted,
            size = 15.dp,
        )
    }
}
