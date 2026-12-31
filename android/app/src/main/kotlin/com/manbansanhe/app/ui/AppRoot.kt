package com.manbansanhe.app.ui

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.manbansanhe.app.ui.screen.lock.CyberWoodfishScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.manbansanhe.app.ManbanApp
import com.manbansanhe.app.contract.AppHost
import com.manbansanhe.app.contract.BookshelfIntent
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Gate
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.ReadingAnchor
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Route
import com.manbansanhe.app.contract.ShellIntent
import com.manbansanhe.app.contract.Tab
import com.manbansanhe.app.contract.Theme
import com.manbansanhe.app.data.network.SmartDnsPrefs
import com.manbansanhe.app.data.prefs.BookshelfCollectionStore
import com.manbansanhe.app.data.prefs.DownloadPolicyStore
import com.manbansanhe.app.data.prefs.MotionPrefsStore
import com.manbansanhe.app.data.prefs.ReaderEnhanceStore
import com.manbansanhe.app.data.prefs.ReadingStatsStore
import com.manbansanhe.app.data.prefs.SourceToastSilenceStore
import com.manbansanhe.app.data.prefs.UpdateTrackerStore
import com.manbansanhe.app.data.update.AppUpdateDownloadState
import com.manbansanhe.app.security.disguise.DisguiseFastCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.manbansanhe.app.presentation.FeedbackTone
import com.manbansanhe.app.presentation.GlobalFeedbackBus
import com.manbansanhe.app.presentation.PendingSearchHandoff
import com.manbansanhe.app.ui.designsystem.components.BottomNavDock
import com.manbansanhe.app.ui.designsystem.components.GlobalFeedbackOverlay
import com.manbansanhe.app.ui.designsystem.icons.ManbanGlyph
import com.manbansanhe.app.ui.designsystem.icons.ManbanIconKey
import com.manbansanhe.app.ui.designsystem.motion.ManbanLaunchSplashOverlay
import com.manbansanhe.app.ui.designsystem.theme.BrandPaletteStore
import com.manbansanhe.app.ui.designsystem.theme.LocalManbanColors
import com.manbansanhe.app.ui.designsystem.theme.ManbanRadius
import com.manbansanhe.app.ui.designsystem.theme.ManbanSize
import com.manbansanhe.app.ui.designsystem.theme.ManbanSpace
import com.manbansanhe.app.ui.designsystem.theme.ManbanTheme
import com.manbansanhe.app.ui.designsystem.theme.SearchEntryPlacement
import com.manbansanhe.app.ui.screen.bookshelf.BookshelfScreen
import com.manbansanhe.app.ui.screen.detail.DetailScreen
import com.manbansanhe.app.ui.screen.explore.ExploreScreen
import com.manbansanhe.app.ui.screen.lock.LockGateScreen
import com.manbansanhe.app.ui.screen.mine.AboutScreen
import com.manbansanhe.app.ui.screen.mine.AppUpdateModalSheet
import com.manbansanhe.app.ui.screen.mine.AppUpdateSheetBus
import com.manbansanhe.app.ui.screen.mine.CommentsScreen
import com.manbansanhe.app.ui.screen.mine.LoaderMotionSubScreen
import com.manbansanhe.app.ui.screen.mine.LockDisguiseScreen
import com.manbansanhe.app.ui.screen.mine.MineHomeScreen
import com.manbansanhe.app.ui.screen.mine.PaletteSubScreen
import com.manbansanhe.app.ui.screen.mine.ReadingStatsScreen
import com.manbansanhe.app.ui.screen.mine.SettingsScreen
import com.manbansanhe.app.ui.screen.mine.TagsPlaceholderScreen
import com.manbansanhe.app.ui.screen.onboarding.PetaloLaunchOnboardingScreen
import com.manbansanhe.app.ui.screen.reader.ReaderScreen
import com.manbansanhe.app.ui.screen.search.SearchScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * 进程级开屏动画与木鱼伪装前台会话标记：
 * - 普通冷启动开屏动画播放一次，切后台返回不重播；
 * - 开启「木鱼伪装」时，冷启动第 0 帧即进入可敲击的赛博木鱼前台（不预先挂载漫画主页，零闪烁、零业务胶囊露馅）；
 * - 从木鱼长按底部「心静」1.2 秒进入漫瓣后，若开屏动画已开启则播放漫画剪影启动动画再进入主页。
 */
private object LaunchSplashSession {
    @Volatile
    var consumed: Boolean = false
    @Volatile
    var initialDisguiseCaptured: Boolean = false
    @Volatile
    var woodfishFrontActive: Boolean = false
    @Volatile
    var appContentMountedOnce: Boolean = false
}

/**
 * Single frontend entry point called by MainActivity.
 * Strictly enforces fail-closed gate: business NavHost & screens are ONLY mounted when Gate == Gate.Open.
 */
@Composable
fun AppRoot(host: AppHost) {
    val shellState by host.shell.state.collectAsStateWithLifecycle()
    val settings = shellState.settings
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    // 第 0 帧同步读取伪装快速缓存（微秒级），确保冷启动不会在 DataStore 异步读完前闪出漫画主页
    val fastWoodfish = remember(appCtx) { DisguiseFastCache.isWoodfishEnabled(appCtx) }
    LaunchedEffect(appCtx) {
        // 将全部偏好/统计 Store 的磁盘读取与 JSON 反序列化移至 IO 线程，避免阻塞首帧冷启动
        withContext(Dispatchers.IO) {
            SmartDnsPrefs.init(appCtx)
            MotionPrefsStore.init(appCtx)
            ReaderEnhanceStore.init(appCtx)
            DownloadPolicyStore.init(appCtx)
            BookshelfCollectionStore.init(appCtx)
            UpdateTrackerStore.init(appCtx)
            ReadingStatsStore.init(appCtx)
            SourceToastSilenceStore.init(appCtx)
        }
    }
    var splashShown by rememberSaveable { mutableStateOf(LaunchSplashSession.consumed) }

    ManbanTheme(
        theme = settings?.portable?.theme ?: Theme.LIGHT,
        palette = settings?.portable?.palette ?: Palette.INK,
        lightFrost = settings?.lightFrost ?: false,
    ) {
        if (shellState.gate != Gate.Open) {
            LockGateScreen(
                gate = shellState.gate,
                disguise = settings?.disguise ?: if (fastWoodfish) Disguise.WOODFISH else Disguise.DEFAULT,
                onIntent = host.shell::dispatch,
            )
            return@ManbanTheme
        }

        val colors = LocalManbanColors.current
        val woodfishDisguiseEnabled = settings?.disguise?.let { it == Disguise.WOODFISH } ?: fastWoodfish
        var woodfishFront by rememberSaveable {
            mutableStateOf(
                if (!LaunchSplashSession.initialDisguiseCaptured) {
                    fastWoodfish
                } else {
                    LaunchSplashSession.woodfishFrontActive
                },
            )
        }
        var appContentMounted by rememberSaveable {
            mutableStateOf(
                if (!LaunchSplashSession.initialDisguiseCaptured) {
                    !fastWoodfish
                } else {
                    LaunchSplashSession.appContentMountedOnce || !LaunchSplashSession.woodfishFrontActive
                },
            )
        }
        LaunchedEffect(settings?.disguise) {
            val d = settings?.disguise ?: return@LaunchedEffect
            DisguiseFastCache.write(appCtx, d)
            if (!LaunchSplashSession.initialDisguiseCaptured) {
                LaunchSplashSession.initialDisguiseCaptured = true
                if (d == Disguise.WOODFISH) {
                    LaunchSplashSession.woodfishFrontActive = true
                    woodfishFront = true
                    // 冷启动停留在木鱼前台期间，不消耗开屏动画，也不挂载漫画主页
                } else {
                    LaunchSplashSession.woodfishFrontActive = false
                    LaunchSplashSession.appContentMountedOnce = true
                    woodfishFront = false
                    appContentMounted = true
                }
            } else if (d != Disguise.WOODFISH) {
                LaunchSplashSession.woodfishFrontActive = false
                LaunchSplashSession.appContentMountedOnce = true
                woodfishFront = false
                appContentMounted = true
            }
        }

        val showSplash = !woodfishFront && appContentMounted && !splashShown && !LaunchSplashSession.consumed &&
            (settings?.portable?.splash != false)
        val autoVeilEnabled = settings?.privacy?.coverVeil == true
        val hideRecentsEnabled = settings?.privacy?.hideRecents == true
        var passiveVeilActive by rememberSaveable { mutableStateOf(false) }
        // 多任务后台瞬间自绘遮罩（仅在切走瞬间 ON_PAUSE 盖上，若未锁死则 ON_RESUME 自动还原，绝不出现系统死灰块）
        var recentsTransientShield by remember { mutableStateOf(false) }

        val showWoodfishNow = woodfishFront || (woodfishDisguiseEnabled && recentsTransientShield)

        // 同步 Activity 窗口底色与系统导航栏透明：
        // 极简线条木鱼自动跟随当前浅/深主题底色，避免强行切黑导致浅色模式下状态栏突兀
        val hostView = LocalView.current
        val isDarkScreen = colors.isDark
        val windowBgColor = when {
            showWoodfishNow -> colors.screenBg
            hideRecentsEnabled || settings?.privacy?.preventScreenshots == true -> Color(0xFF2B2B2B)
            else -> colors.screenBg
        }
        LaunchedEffect(hostView, windowBgColor, isDarkScreen) {
            val activity = hostView.context as? Activity ?: return@LaunchedEffect
            val win = activity.window
            win.setBackgroundDrawable(ColorDrawable(windowBgColor.toArgb()))
            @Suppress("DEPRECATION")
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isNavigationBarContrastEnforced = false
            }
            val insetsCtrl = WindowCompat.getInsetsController(win, hostView)
            insetsCtrl.isAppearanceLightStatusBars = !isDarkScreen
            insetsCtrl.isAppearanceLightNavigationBars = !isDarkScreen
        }

        // 关闭设置项时立即解除当前遮罩
        LaunchedEffect(autoVeilEnabled, hideRecentsEnabled) {
            if (!autoVeilEnabled) passiveVeilActive = false
            if (!hideRecentsEnabled) recentsTransientShield = false
        }

        // 被动触发状态机：
        // 1. 开启「木鱼伪装」时：
        //    - ON_PAUSE 且开着后台防窥：瞬时展示赛博木鱼作为多任务预览卡片（拉通知栏没走 ON_STOP 回来无缝还原）；
        //    - ON_STOP（真正退回桌面/切换应用）：锁回赛博木鱼前台，下次点桌面「木鱼」100% 进木鱼，需长按「心静」1.2 秒进入；
        // 2. 普通模式下：
        //    - ON_PAUSE 且开着「后台防窥」或「离屏模糊」：瞬时盖上全屏高斯模糊隐私幕；
        //    - ON_RESUME：若仅开了「后台防窥」未开「离屏模糊」，回到前台立即解除；若开了「离屏模糊」，则保留直到轻点恢复。
        val lifecycleOwner = LocalLifecycleOwner.current
        androidx.compose.runtime.DisposableEffect(lifecycleOwner, autoVeilEnabled, hideRecentsEnabled, woodfishDisguiseEnabled) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        if (woodfishDisguiseEnabled) {
                            if (hideRecentsEnabled) {
                                recentsTransientShield = true
                            }
                        } else {
                            if (autoVeilEnabled) passiveVeilActive = true
                            if (hideRecentsEnabled) recentsTransientShield = true
                        }
                    }
                    Lifecycle.Event.ON_STOP -> {
                        if (woodfishDisguiseEnabled) {
                            LaunchSplashSession.woodfishFrontActive = true
                            woodfishFront = true
                            passiveVeilActive = false
                            recentsTransientShield = false
                            GlobalFeedbackBus.dismissToast()
                        }
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        recentsTransientShield = false
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val privacyBlur = !showWoodfishNow && ((autoVeilEnabled && passiveVeilActive) || (hideRecentsEnabled && recentsTransientShield))
        // 触发隐私遮罩时零延迟瞬间拉满模糊（防止系统多任务截帧停留在动画第 1 帧 0dp），仅解除时平滑过渡
        val animatedBlurRadius by animateDpAsState(
            targetValue = if (privacyBlur) 28.dp else 0.dp,
            animationSpec = if (privacyBlur) tween(durationMillis = 0) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
            label = "privacy_screen_blur",
        )
        val blurRadius = if (privacyBlur) 28.dp else animatedBlurRadius

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.screenBg),
        ) {
            // 仅在真正进入漫瓣（非冷启动木鱼伪装前台）后才挂载业务 NavHost，
            // 彻底杜绝冷启动闪一帧漫画主页与后台偷偷发漫画源请求导致的弹窗露馅！
            if (appContentMounted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (blurRadius > 0.5.dp) Modifier.blur(blurRadius) else Modifier),
                ) {
                    UnlockedAppNavHost(
                        host = host,
                        activeTab = shellState.tab,
                        reselect = shellState.reselect,
                        navigation = shellState.navigation,
                        settings = settings,
                    )
                }
            }

            // 被动隐私保护幕：切屏/后台/熄屏回来自动全屏高斯模糊，轻点任意处或侧滑返回恢复
            if (privacyBlur) {
                BackHandler { passiveVeilActive = false }
                val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.screenBg.copy(alpha = if (blurSupported) 0.42f else 0.94f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { passiveVeilActive = false },
                    contentAlignment = Alignment.Center,
                ) {
                    val cardShape = RoundedCornerShape(ManbanRadius.Xl)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .shadow(
                                elevation = 12.dp,
                                shape = cardShape,
                                ambientColor = Color.Black.copy(alpha = 0.16f),
                                spotColor = Color.Black.copy(alpha = 0.20f),
                            )
                            .clip(cardShape)
                            .background(colors.glassStrong)
                            .border(1.dp, colors.glassBorder, cardShape)
                            .padding(horizontal = ManbanSpace.Xl, vertical = ManbanSpace.Md),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            ManbanGlyph(ManbanIconKey.EYE_OFF, colors.accent, size = 22.dp)
                        }
                        Spacer(modifier = Modifier.height(ManbanSpace.Sm))
                        Text("隐私保护中", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.height(ManbanSpace.Xxs))
                        Text("轻点任意处恢复", color = colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // 原版三叶花滚动开屏动画（仅冷启动播放一次，切后台返回绝不重复播）
            ManbanLaunchSplashOverlay(
                visible = showSplash,
                onFinish = {
                    LaunchSplashSession.consumed = true
                    splashShown = true
                },
            )

            // 木鱼伪装前台：开启木鱼伪装冷启动、退回桌面重进或后台多任务瞬间展示赛博木鱼；
            // 按返回键直接退回桌面（像真实独立木鱼 App，绝不穿透回漫瓣），长按底部「心静」1.2 秒进入漫瓣并触发启动动画
            AnimatedVisibility(
                visible = showWoodfishNow,
                enter = fadeIn(tween(0)),
                exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 1.03f),
            ) {
                BackHandler(enabled = showWoodfishNow) {
                    (hostView.context as? Activity)?.moveTaskToBack(true)
                }
                CyberWoodfishScreen(
                    onHoldTitle = {
                        GlobalFeedbackBus.dismissToast()
                        LaunchSplashSession.appContentMountedOnce = true
                        appContentMounted = true
                        if (settings?.portable?.splash != false) {
                            LaunchSplashSession.consumed = false
                            splashShown = false
                        }
                        LaunchSplashSession.woodfishFrontActive = false
                        woodfishFront = false
                        recentsTransientShield = false
                    },
                )
            }

            // 进入木鱼伪装态立即清空一切残留业务胶囊，彻底禁止漫瓣弹窗出现在木鱼界面上
            LaunchedEffect(showWoodfishNow) {
                if (showWoodfishNow) {
                    GlobalFeedbackBus.dismissToast()
                    GlobalFeedbackBus.setToastBottomLiftDp(24)
                }
            }

            // 解锁进入主界面且非木鱼伪装态时：后台静默检查更新，有新版本自动弹出轻提示
            val appUpdater = remember(appCtx) { (appCtx.applicationContext as ManbanApp).graph.appUpdater }
            val appUpdateState by appUpdater.uiState.collectAsStateWithLifecycle()
            val updateSheetVisible by AppUpdateSheetBus.visible.collectAsStateWithLifecycle()
            LaunchedEffect(showWoodfishNow, showSplash) {
                if (!showWoodfishNow && !showSplash) {
                    appUpdater.autoCheckIfDue()
                }
            }
            LaunchedEffect(
                appUpdateState.hasUnseenUpdatePrompt,
                appUpdateState.updateInfo?.latestVersionName,
                showWoodfishNow,
                showSplash,
            ) {
                val info = appUpdateState.updateInfo
                if (!showWoodfishNow && !showSplash && appUpdateState.hasUnseenUpdatePrompt && info?.hasUpdate == true) {
                    appUpdater.markPromptShown()
                    GlobalFeedbackBus.toast(
                        message = "发现新版本 v${info.latestVersionName}",
                        tone = FeedbackTone.SUCCESS,
                        durationMs = 5500L,
                        actionLabel = "去更新",
                        onAction = { AppUpdateSheetBus.open() },
                    )
                }
            }
            LaunchedEffect(appUpdateState.downloadState, updateSheetVisible, showWoodfishNow) {
                val ready = appUpdateState.downloadState as? AppUpdateDownloadState.ReadyToInstall ?: return@LaunchedEffect
                if (!updateSheetVisible && !showWoodfishNow) {
                    GlobalFeedbackBus.toast(
                        message = "更新包 ${ready.versionName} 已就绪",
                        tone = FeedbackTone.SUCCESS,
                        durationMs = 5000L,
                        actionLabel = "立即安装",
                        onAction = { AppUpdateSheetBus.open() },
                    )
                }
            }
            if (updateSheetVisible && !showWoodfishNow) {
                AppUpdateModalSheet(
                    updater = appUpdater,
                    onDismiss = { AppUpdateSheetBus.close() },
                )
            }

            if (!showWoodfishNow) {
                GlobalFeedbackOverlay()
            }
        }
    }
}

private object NavDestinations {
    const val HOME = "home"
    const val SEARCH = "search"
    const val DETAIL = "detail/{editionId}"
    const val READER = "reader/{editionId}?fromEdition={fromEdition}&fromChapter={fromChapter}&fromPage={fromPage}"
    const val SETTINGS = "settings"
    const val PALETTE = "palette"
    const val MOTION = "motion"
    const val LOCK_DISGUISE = "lock_disguise"
    const val TAGS = "tags"
    const val COMMENTS = "comments"
    const val ABOUT = "about"
    const val READING_STATS = "reading_stats"
    const val ONBOARDING_REPLAY = "onboarding_replay"

    fun detail(editionId: Long) = "detail/$editionId"
    fun reader(editionId: Long, from: ReadingAnchor?): String {
        val base = "reader/$editionId"
        if (from == null) return base
        val ch = Uri.encode(from.chapterId.orEmpty())
        return "$base?fromEdition=${from.editionId}&fromChapter=$ch&fromPage=${from.pageIndex}"
    }
}

@Composable
private fun UnlockedAppNavHost(
    host: AppHost,
    activeTab: Tab,
    reselect: Long,
    navigation: com.manbansanhe.app.contract.Navigation?,
    settings: com.manbansanhe.app.contract.Settings?,
) {
    val navController = rememberNavController()
    val stateHolder = rememberSaveableStateHolder()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        val noBottomDock = currentRoute == NavDestinations.SEARCH ||
            currentRoute?.startsWith("reader/") == true
        GlobalFeedbackBus.setToastBottomLiftDp(if (noBottomDock) 24 else 86)
    }

    // Activity-scoped 3 top-level screens & independent scroll states
    val exploreScreen = remember(host) { host.explore() }
    val bookshelfScreen = remember(host) { host.bookshelf() }
    val mineScreen = remember(host) { host.mine() }

    val exploreGridState = rememberLazyGridState()
    val bookshelfGridState = rememberLazyGridState()
    val mineGridState = rememberLazyGridState()

    // Consume shell FIFO navigation events ONLY while unlocked
    LaunchedEffect(navigation?.id) {
        val nav = navigation ?: return@LaunchedEffect
        when (val r = nav.route) {
            is Route.Home -> {
                host.shell.dispatch(ShellIntent.Select(r.tab))
                navController.popBackStack(NavDestinations.HOME, inclusive = false)
            }
            Route.Search -> navController.navigate(NavDestinations.SEARCH) { launchSingleTop = true }
            is Route.Detail -> navController.navigate(NavDestinations.detail(r.editionId))
            is Route.Reader -> navController.navigate(NavDestinations.reader(r.editionId, r.from))
            Route.Settings -> navController.navigate(NavDestinations.SETTINGS) { launchSingleTop = true }
            Route.Comments -> navController.navigate(NavDestinations.COMMENTS) { launchSingleTop = true }
            Route.About -> navController.navigate(NavDestinations.ABOUT) { launchSingleTop = true }
        }
        host.shell.dispatch(ShellIntent.Navigated(nav.id))
    }

    fun selectTabFromSubPage(tab: Tab) {
        host.shell.dispatch(ShellIntent.Select(tab))
        navController.popBackStack(NavDestinations.HOME, inclusive = false)
    }

    // 四类空间方向动效：二级下钻类 iOS 实底右进左出 + 底层 22% 视差（取消半透明镂空，彻底消除切换黑闪）
    val pushEnter = slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it }
    val pushExit = slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -(it * 0.22f).toInt() }
    val popEnter = slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -(it * 0.22f).toInt() }
    val popExit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it }

    val navColors = LocalManbanColors.current
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val brandPrefsRoot by BrandPaletteStore.prefs.collectAsStateWithLifecycle()
    val showFirstLaunchOnboarding = !brandPrefsRoot.onboardingDone && settings != null

    Box(modifier = Modifier.fillMaxSize()) {
    NavHost(
        navController = navController,
        startDestination = NavDestinations.HOME,
        modifier = Modifier
            .fillMaxSize()
            .background(navColors.screenBg),
        enterTransition = { pushEnter },
        exitTransition = { pushExit },
        popEnterTransition = { popEnter },
        popExitTransition = { popExit },
    ) {
        composable(NavDestinations.HOME) {
            val exploreState by exploreScreen.state.collectAsStateWithLifecycle()
            val bookshelfState by bookshelfScreen.state.collectAsStateWithLifecycle()
            val mineState by mineScreen.state.collectAsStateWithLifecycle()

            // 同步当前激活平台源，驱动「跟随平台色」全局强调色
            val activeCtxSource = when (activeTab) {
                Tab.EXPLORE -> exploreState.source
                Tab.BOOKSHELF -> bookshelfState.source
                Tab.MINE -> null
            }
            val isExRealm = settings?.realm == Realm.EX
            LaunchedEffect(activeCtxSource, isExRealm) {
                BrandPaletteStore.updateActiveContext(activeCtxSource, isExRealm)
            }

            // 一级页返回手势：书架管理态先退出管理；书架/我的先回探索首页；仅在探索首页按返回退出 App
            BackHandler(enabled = activeTab != Tab.EXPLORE) {
                if (activeTab == Tab.BOOKSHELF && bookshelfState.managing) {
                    bookshelfScreen.dispatch(BookshelfIntent.Manage(false))
                } else {
                    host.shell.dispatch(ShellIntent.Select(Tab.EXPLORE))
                }
            }

            val brandPrefs by BrandPaletteStore.prefs.collectAsStateWithLifecycle()
            DockOverlayHost(
                activeTab = activeTab,
                scrollGridState = if (activeTab == Tab.EXPLORE) exploreGridState else null,
                onSelect = { host.shell.dispatch(ShellIntent.Select(it)) },
                onOpenSearch = if (brandPrefs.searchPlacement == SearchEntryPlacement.BOTTOM_DOCK) {
                    { host.shell.dispatch(ShellIntent.Go(Route.Search)) }
                } else {
                    null
                },
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(navColors.screenBg),
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val enter = slideInHorizontally(tween(190, easing = FastOutSlowInEasing)) { w ->
                            if (forward) (w * 0.06f).toInt() else -(w * 0.06f).toInt()
                        } + fadeIn(tween(170, easing = FastOutSlowInEasing))
                        // 退场页保持不透明直到入场页完全覆盖，杜绝透明度叠加空洞导致的暗闪
                        val exit = slideOutHorizontally(tween(190, easing = FastOutSlowInEasing)) { w ->
                            if (forward) -(w * 0.04f).toInt() else (w * 0.04f).toInt()
                        } + fadeOut(tween(durationMillis = 80, delayMillis = 120))
                        (enter togetherWith exit).apply {
                            targetContentZIndex = 1f
                        }
                    },
                    label = "primary_tab_transition",
                ) { tab ->
                    stateHolder.SaveableStateProvider(key = tab) {
                        when (tab) {
                            Tab.EXPLORE -> ExploreScreen(
                                state = exploreState,
                                settings = settings,
                                gridState = exploreGridState,
                                reselectToken = reselect,
                                onIntent = exploreScreen::dispatch,
                                onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                                onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                                imageLoaderFor = host::images,
                            )
                            Tab.BOOKSHELF -> BookshelfScreen(
                                state = bookshelfState,
                                settings = settings,
                                gridState = bookshelfGridState,
                                reselectToken = reselect,
                                onIntent = bookshelfScreen::dispatch,
                                onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                                onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                                onOpenReader = { id -> host.shell.dispatch(ShellIntent.Go(Route.Reader(id, null))) },
                                imageLoaderFor = host::images,
                            )
                            Tab.MINE -> MineHomeScreen(
                                state = mineState,
                                gridState = mineGridState,
                                reselectToken = reselect,
                                onIntent = mineScreen::dispatch,
                                onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                                onOpenPalette = { navController.navigate(NavDestinations.PALETTE) { launchSingleTop = true } },
                                onOpenTags = { navController.navigate(NavDestinations.TAGS) { launchSingleTop = true } },
                                onOpenSettings = { host.shell.dispatch(ShellIntent.Go(Route.Settings)) },
                                onOpenReadingStats = { navController.navigate(NavDestinations.READING_STATS) { launchSingleTop = true } },
                            )
                        }
                    }
                }
            }
        }

        composable(
            route = NavDestinations.SEARCH,
            enterTransition = {
                fadeIn(tween(190)) +
                    scaleIn(tween(210, easing = FastOutSlowInEasing), initialScale = 0.96f) +
                    slideInVertically(tween(210, easing = FastOutSlowInEasing)) { -it / 16 }
            },
            popExitTransition = {
                fadeOut(tween(150)) +
                    scaleOut(tween(160, easing = FastOutSlowInEasing), targetScale = 0.96f) +
                    slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -it / 20 }
            },
        ) { entry ->
            val screen = remember(entry, host) { host.search(entry) }
            val state by screen.state.collectAsStateWithLifecycle()
            SearchScreen(
                state = state,
                settings = settings,
                onIntent = screen::dispatch,
                onBack = { navController.popBackStack() },
                onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                imageLoaderFor = host::images,
            )
        }

        composable(
            route = NavDestinations.DETAIL,
            arguments = listOf(navArgument("editionId") { type = NavType.LongType }),
        ) { entry ->
            val editionId = entry.arguments?.getLong("editionId") ?: return@composable
            val screen = remember(entry, host, editionId) { host.detail(entry, editionId) }
            val state by screen.state.collectAsStateWithLifecycle()
            DetailScreen(
                state = state,
                settings = settings,
                onIntent = screen::dispatch,
                onBack = { navController.popBackStack() },
                onOpenSearch = { host.shell.dispatch(ShellIntent.Go(Route.Search)) },
                onSearchAuthor = { author ->
                    PendingSearchHandoff.post(author)
                    host.shell.dispatch(ShellIntent.Go(Route.Search))
                },
                onSearchTag = { query, targetSource, label ->
                    PendingSearchHandoff.postRequest(query = query, source = targetSource, label = label)
                    host.shell.dispatch(ShellIntent.Go(Route.Search))
                },
                imageLoaderFor = host::images,
            )
        }

        composable(
            route = NavDestinations.READER,
            arguments = listOf(
                navArgument("editionId") { type = NavType.LongType },
                navArgument("fromEdition") { type = NavType.LongType; defaultValue = -1L },
                navArgument("fromChapter") { type = NavType.StringType; defaultValue = "" },
                navArgument("fromPage") { type = NavType.IntType; defaultValue = -1 },
            ),
            enterTransition = {
                fadeIn(tween(220)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.94f)
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = {
                fadeOut(tween(180)) + scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 0.95f)
            },
        ) { entry ->
            val args = entry.arguments ?: return@composable
            val editionId = args.getLong("editionId")
            val fromEdition = args.getLong("fromEdition")
            val fromChapter = Uri.decode(args.getString("fromChapter").orEmpty()).ifEmpty { null }
            val fromPage = args.getInt("fromPage")
            val fromAnchor = if (fromEdition > 0L && fromPage >= 0) {
                ReadingAnchor(fromEdition, fromChapter, fromPage, 0.0)
            } else {
                null
            }
            val route = remember(editionId, fromAnchor) { Route.Reader(editionId, fromAnchor) }
            val screen = remember(entry, host, route) { host.reader(entry, route) }
            val state by screen.state.collectAsStateWithLifecycle()
            ReaderScreen(
                state = state,
                onIntent = screen::dispatch,
                onBindVolume = host::bindVolume,
                onBack = { navController.popBackStack() },
                imageLoaderFor = host::images,
            )
        }

        composable(NavDestinations.SETTINGS) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                SettingsScreen(
                    state = mineState,
                    onIntent = mineScreen::dispatch,
                    onOpenPalette = { navController.navigate(NavDestinations.PALETTE) { launchSingleTop = true } },
                    onOpenMotion = { navController.navigate(NavDestinations.MOTION) { launchSingleTop = true } },
                    onOpenLockDisguise = { navController.navigate(NavDestinations.LOCK_DISGUISE) { launchSingleTop = true } },
                    onOpenComments = { host.shell.dispatch(ShellIntent.Go(Route.Comments)) },
                    onOpenAbout = { host.shell.dispatch(ShellIntent.Go(Route.About)) },
                    onOpenGuide = { navController.navigate(NavDestinations.ONBOARDING_REPLAY) { launchSingleTop = true } },
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable(NavDestinations.ONBOARDING_REPLAY) {
            PetaloLaunchOnboardingScreen(
                settings = settings,
                onMineIntent = mineScreen::dispatch,
                onFinish = { navController.popBackStack() },
            )
        }

        composable(NavDestinations.LOCK_DISGUISE) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            LockDisguiseScreen(
                state = mineState,
                onIntent = mineScreen::dispatch,
                onBack = { navController.popBackStack() },
            )
        }

        composable(NavDestinations.PALETTE) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                PaletteSubScreen(
                    state = mineState,
                    onIntent = mineScreen::dispatch,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable(NavDestinations.MOTION) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                LoaderMotionSubScreen(
                    state = mineState,
                    onIntent = mineScreen::dispatch,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable(NavDestinations.TAGS) {
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                TagsPlaceholderScreen(onBack = { navController.popBackStack() })
            }
        }

        composable(NavDestinations.COMMENTS) {
            val mineState by mineScreen.state.collectAsStateWithLifecycle()
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                CommentsScreen(
                    state = mineState,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id -> host.shell.dispatch(ShellIntent.Go(Route.Detail(id))) },
                )
            }
        }

        composable(NavDestinations.ABOUT) {
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                AboutScreen(onBack = { navController.popBackStack() })
            }
        }

        composable(NavDestinations.READING_STATS) {
            DockOverlayHost(activeTab = Tab.MINE, exploreScrolled = false, onSelect = ::selectTabFromSubPage) {
                ReadingStatsScreen(
                    onBack = { navController.popBackStack() },
                    onSearchTag = { tag ->
                        PendingSearchHandoff.post(tag)
                        host.shell.dispatch(ShellIntent.Go(Route.Search))
                    },
                )
            }
        }
    }

    // 首次启动 4 幕大舞台引导（可一键跳过，完成或跳过后永久不再弹出，随时可在 设置 → 新手引导 重看）
    AnimatedVisibility(
        visible = showFirstLaunchOnboarding,
        enter = fadeIn(tween(240)),
        exit = fadeOut(tween(220)),
    ) {
        PetaloLaunchOnboardingScreen(
            settings = settings,
            onMineIntent = mineScreen::dispatch,
            onFinish = { BrandPaletteStore.setOnboardingDone(appCtx, true) },
        )
    }
    }
}

@Composable
private fun DockOverlayHost(
    activeTab: Tab,
    scrollGridState: androidx.compose.foundation.lazy.grid.LazyGridState? = null,
    exploreScrolled: Boolean = false,
    onSelect: (Tab) -> Unit,
    onOpenSearch: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalManbanColors.current
    val needLiveHaze = colors.glassTier != com.manbansanhe.app.ui.designsystem.theme.GlassTier.SOLID
    val hazeState = if (needLiveHaze) rememberHazeState() else null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBg),
    ) {
        Box(
            modifier = if (hazeState != null) {
                Modifier
                    .fillMaxSize()
                    .background(colors.screenBg)
                    .hazeSource(state = hazeState)
            } else {
                Modifier
                    .fillMaxSize()
                    .background(colors.screenBg)
            },
        ) {
            content()
        }
        val isScrolled by remember(scrollGridState, exploreScrolled) {
            derivedStateOf {
                if (scrollGridState != null) {
                    scrollGridState.firstVisibleItemIndex > 0 || scrollGridState.firstVisibleItemScrollOffset > 40
                } else {
                    exploreScrolled
                }
            }
        }
        BottomNavDock(
            activeTab = activeTab,
            exploreScrolled = isScrolled,
            onSelect = onSelect,
            onOpenSearch = onOpenSearch,
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
