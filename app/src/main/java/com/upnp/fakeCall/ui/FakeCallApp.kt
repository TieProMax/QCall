package com.upnp.fakeCall.ui

import android.Manifest
import android.os.Build
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.upnp.fakeCall.FakeCallViewModel
import com.upnp.fakeCall.R
import com.upnp.fakeCall.ReleaseInfo
import com.upnp.fakeCall.ui.components.UpdateDownloadDialog
import com.upnp.fakeCall.ui.screens.AlarmCreateScreen
import com.upnp.fakeCall.ui.screens.AlarmOverviewScreen
import com.upnp.fakeCall.ui.screens.DashboardScreen
import com.upnp.fakeCall.ui.screens.OnboardingScreen
import com.upnp.fakeCall.ui.screens.SettingsScreen
import com.upnp.fakeCall.ui.screens.VirtualSmsScreen
import com.upnp.fakeCall.ui.theme.appBackdrop

private const val ROUTE_ONBOARDING = "onboarding"
private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_ALARM = "alarm"
private const val ROUTE_SMS = "sms"
private const val ROUTE_ALARM_CREATE = "alarm_create"
private const val ROUTE_ALARM_EDIT = "alarm_edit/{alarmId}"
private const val ROUTE_SETTINGS = "settings"
// 音频卡点进来时带 focus=audio，设置页据此自动滚到「接通之后」音频区
private const val ARG_FOCUS = "focus"
private const val SETTINGS_FOCUS_AUDIO = "audio"
private fun settingsRoute(focus: String? = null): String =
    if (focus == null) ROUTE_SETTINGS else "$ROUTE_SETTINGS?$ARG_FOCUS=$focus"
private const val ARG_ALARM_ID = "alarmId"

private fun alarmEditRoute(alarmId: Long): String = "alarm_edit/$alarmId"

private fun modeRouteIndex(route: String?): Int? {
    return when (route) {
        ROUTE_DASHBOARD -> 0
        ROUTE_ALARM -> 1
        ROUTE_SMS -> 2
        else -> null
    }
}

private fun modeSlideDirection(fromRoute: String?, toRoute: String?): AnimatedContentTransitionScope.SlideDirection? {
    val fromIndex = modeRouteIndex(fromRoute) ?: return null
    val toIndex = modeRouteIndex(toRoute) ?: return null
    if (fromIndex == toIndex) return null
    return if (toIndex > fromIndex) {
        AnimatedContentTransitionScope.SlideDirection.Left
    } else {
        AnimatedContentTransitionScope.SlideDirection.Right
    }
}


private val RequiredPermissions: Array<String> = buildList {
    add(Manifest.permission.READ_PHONE_STATE)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        add(Manifest.permission.READ_PHONE_NUMBERS)
    }
}.toTypedArray()

@Composable
fun FakeCallApp(
    viewModel: FakeCallViewModel = viewModel(),
    startInSettings: Boolean = false,
    startInSms: Boolean = false,
    initialSmsAddress: String = "",
    initialSmsBody: String = ""
) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // 启动横幅点「下载」后走同一个应用内更新弹窗（带官网备用入口），
    // 不再直接把用户甩到浏览器
    var bannerUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }

    val slideSpec = tween<IntOffset>(
        durationMillis = 380,
        easing = FastOutSlowInEasing
    )
    val fadeSpec = tween<Float>(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    )

    // 应用市场合规：不得在启动时主动弹权限，必须由用户主动点击对应入口；
    // 且系统权限弹窗前先展示用途说明（常驻，不自动消失）。
    var showPhonePermissionRationale by remember { mutableStateOf(false) }
    val requestPhonePermissionsWithRationale = {
        showPhonePermissionRationale = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionStateChanged(hasAllPermissions(navController.context))
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionStateChanged(hasAllPermissions(navController.context))
    }

    // 每次回到前台（含从系统设置、权限页返回）都重新读一遍系统侧状态。
    // 否则刚在系统里启用完通话账户、关掉电池优化，界面还显示着旧的"未完成"。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionStateChanged(hasAllPermissions(navController.context))
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        // 柔光底场挂在这里，各屏 Scaffold 必须保持透明才能真正透出来
        Box(modifier = Modifier.fillMaxSize().appBackdrop()) {
            NavHost(
                navController = navController,
                startDestination = when {
                    startInSettings && state.isOnboardingComplete -> ROUTE_SETTINGS
                    startInSms && state.isOnboardingComplete -> ROUTE_SMS
                    state.isOnboardingComplete -> ROUTE_DASHBOARD
                    else -> ROUTE_ONBOARDING
                },
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    val direction = modeSlideDirection(initialState.destination.route, targetState.destination.route)
                    when {
                        initialState.destination.route == targetState.destination.route -> EnterTransition.None
                        direction != null -> {
                            slideIntoContainer(
                                towards = direction,
                                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing))
                        }
                        else -> {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = slideSpec
                            ) + fadeIn(animationSpec = fadeSpec)
                        }
                    }
                },
                exitTransition = {
                    val direction = modeSlideDirection(initialState.destination.route, targetState.destination.route)
                    when {
                        initialState.destination.route == targetState.destination.route -> ExitTransition.None
                        direction != null -> {
                            slideOutOfContainer(
                                towards = direction,
                                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                            ) + fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing))
                        }
                        else -> {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = slideSpec
                            ) + fadeOut(animationSpec = fadeSpec)
                        }
                    }
                },
                popEnterTransition = {
                    val direction = modeSlideDirection(initialState.destination.route, targetState.destination.route)
                    when {
                        initialState.destination.route == targetState.destination.route -> EnterTransition.None
                        direction != null -> {
                            slideIntoContainer(
                                towards = direction,
                                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing))
                        }
                        else -> {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = slideSpec
                            ) + fadeIn(animationSpec = fadeSpec)
                        }
                    }
                },
                popExitTransition = {
                    val direction = modeSlideDirection(initialState.destination.route, targetState.destination.route)
                    when {
                        initialState.destination.route == targetState.destination.route -> ExitTransition.None
                        direction != null -> {
                            slideOutOfContainer(
                                towards = direction,
                                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                            ) + fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing))
                        }
                        else -> {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = slideSpec
                            ) + fadeOut(animationSpec = fadeSpec)
                        }
                    }
                }
            ) {
                composable(route = ROUTE_ONBOARDING) {
                    OnboardingScreen(
                        viewModel = viewModel,
                        onRequestPermissions = requestPhonePermissionsWithRationale,
                        onFinish = {
                            navController.navigate(ROUTE_DASHBOARD) {
                                popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(route = ROUTE_DASHBOARD) {
                    DashboardScreen(
                        viewModel = viewModel,
                        bottomFloatingInset = homeModeBarInset(),
                        modeNavigationBar = null
                    )
                }

                composable(route = ROUTE_ALARM) {
                    AlarmOverviewScreen(
                        viewModel = viewModel,
                        onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                        onOpenCreateAlarm = { navController.navigate(ROUTE_ALARM_CREATE) },
                        onEditAlarm = { alarmId ->
                            navController.navigate(alarmEditRoute(alarmId))
                        }
                    )
                }

                composable(route = ROUTE_SMS) {
                    VirtualSmsScreen(
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(ROUTE_DASHBOARD) { launchSingleTop = true }
                            }
                        },
                        initialAddress = initialSmsAddress,
                        initialBody = initialSmsBody,
                        bottomBarInset = homeModeBarInset()
                    )
                }

                composable(route = ROUTE_ALARM_CREATE) {
                    AlarmCreateScreen(
                        viewModel = viewModel,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(ROUTE_ALARM) { launchSingleTop = true }
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_ALARM_EDIT,
                    arguments = listOf(navArgument(ARG_ALARM_ID) { type = NavType.LongType })
                ) { entry ->
                    val alarmId = entry.arguments?.getLong(ARG_ALARM_ID) ?: return@composable
                    AlarmCreateScreen(
                        viewModel = viewModel,
                        editAlarmId = alarmId,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(ROUTE_ALARM) { launchSingleTop = true }
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_SETTINGS,
                    arguments = listOf(
                        navArgument(ARG_FOCUS) {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val focus = entry.arguments?.getString(ARG_FOCUS).orEmpty()
                    SettingsScreen(
                        viewModel = viewModel,
                        focusSection = focus,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(ROUTE_DASHBOARD) {
                                    popUpTo(ROUTE_SETTINGS) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        },
                        onRequestPermissions = requestPhonePermissionsWithRationale,
                        onOpenSetup = {
                            navController.navigate(ROUTE_ONBOARDING) {
                                popUpTo(ROUTE_SETTINGS) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            val showModeBar = currentRoute == ROUTE_DASHBOARD ||
                currentRoute == ROUTE_ALARM ||
                currentRoute == ROUTE_SMS
            AnimatedVisibility(
                visible = showModeBar,
                enter = fadeIn(animationSpec = tween(160, easing = FastOutSlowInEasing)),
                exit = fadeOut(animationSpec = tween(120, easing = FastOutSlowInEasing)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                HomeModeNavigationBar(
                    selectedRoute = when (currentRoute) {
                        ROUTE_ALARM -> ROUTE_ALARM
                        ROUTE_SMS -> ROUTE_SMS
                        else -> ROUTE_DASHBOARD
                    },
                    // 这里刻意不用 saveState/restoreState。原来的写法在「来电 <-> 闹钟」
                    // 两个顶层页面之间切换时，会把待恢复的 back stack 和刚保存的状态混在
                    // 一起，首次点击经常被恢复逻辑覆盖回原页面，表现为必须点两次才切过去。
                    // 两个页面的业务数据全部在 FakeCallViewModel 的 uiState 里，导航本身
                    // 不需要保存任何状态，因此改成最直接的一进一出。
                    onSelectDashboard = {
                        if (currentRoute != ROUTE_DASHBOARD) {
                            navController.navigate(ROUTE_DASHBOARD) {
                                popUpTo(ROUTE_ALARM) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
                    onSelectAlarm = {
                        if (currentRoute != ROUTE_ALARM) {
                            navController.navigate(ROUTE_ALARM) {
                                popUpTo(ROUTE_DASHBOARD)
                                launchSingleTop = true
                            }
                        }
                    },
                    onSelectSms = {
                        if (currentRoute != ROUTE_SMS) {
                            navController.navigate(ROUTE_SMS) {
                                popUpTo(ROUTE_DASHBOARD)
                                launchSingleTop = true
                            }
                        }
                    },
                    onSelectSettings = {
                        if (currentRoute != ROUTE_SETTINGS) {
                            navController.navigate(ROUTE_SETTINGS) {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }

            val startupUpdate = state.startupUpdate
            AnimatedVisibility(
                visible = startupUpdate != null,
                enter = expandVertically(animationSpec = tween(320, easing = FastOutSlowInEasing)) + fadeIn(animationSpec = fadeSpec),
                exit = shrinkVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeOut(animationSpec = fadeSpec),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val release = startupUpdate ?: return@AnimatedVisibility
                UpdateBanner(
                    release = release,
                    onDownload = { bannerUpdate = release },
                    onDismiss = viewModel::dismissStartupUpdate
                )
            }

            // 启动横幅与设置页共用同一个下载弹窗
            bannerUpdate?.let { release ->
                UpdateDownloadDialog(
                    release = release,
                    onDismiss = { bannerUpdate = null }
                )
            }

            // 系统权限弹窗前必须先展示用途说明，常驻直到用户明确选择
            if (showPhonePermissionRationale) {
                PhonePermissionRationaleDialog(
                    onDismiss = { showPhonePermissionRationale = false },
                    onContinue = {
                        showPhonePermissionRationale = false
                        permissionLauncher.launch(RequiredPermissions)
                    }
                )
            }
        }
    }
}

/** 申请「电话 / 电话信息」权限前的用途说明，常驻显示，不自动消失。 */
@Composable
private fun PhonePermissionRationaleDialog(
    onDismiss: () -> Unit,
    onContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.phone_permission_rationale_title)) },
        text = { Text(stringResource(R.string.phone_permission_rationale_body)) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(stringResource(R.string.phone_permission_rationale_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.phone_permission_rationale_cancel))
            }
        }
    )
}

@Composable
private fun UpdateBanner(
    release: ReleaseInfo,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Text(
                text = stringResource(R.string.update_available_banner, release.tagName),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onDownload,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Text(stringResource(R.string.action_download))
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_update),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

/**
 * 底部「来电 / 闹钟 / 短信」切换条实际占掉的高度。
 *
 * 它是叠在页面之上的独立元素（不在 Scaffold 的 bottomBar 里），页面自己算不出这块
 * 空间，所以统一从这里给出：外层上下 6dp + Surface 内上下 6dp + 条目 46dp，
 * 再加上系统手势条 / 导航栏的高度。
 */
@Composable
private fun homeModeBarInset(): Dp =
    12.dp + 12.dp + 56.dp +
        WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()

@Composable
private fun HomeModeNavigationBar(
    selectedRoute: String,
    onSelectDashboard: () -> Unit,
    onSelectAlarm: () -> Unit,
    onSelectSms: () -> Unit,
    onSelectSettings: () -> Unit
) {
    // 底部四档：来电 / 闹钟 / 信息 / 设置，跟设计预览一致。
    // 设置页本身不显示这条导航（它有返回箭头），所以第 4 档基本是"未选中"态。
    val selectedIndex = when (selectedRoute) {
        ROUTE_ALARM -> 1
        ROUTE_SMS -> 2
        ROUTE_SETTINGS -> 3
        else -> 0
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 264.dp, max = 360.dp)
                // 导航条是浮在内容上的一层，必须有影；原来只给 tonalElevation
                // 在同色底场上完全看不出边界
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(28.dp),
                    clip = false,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val selectorWidth = maxWidth / 4
                val selectorOffsetTarget = selectorWidth * selectedIndex
                val selectorOffset by animateDpAsState(
                    targetValue = selectorOffsetTarget,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "modeSelectorOffset"
                )

                Surface(
                    modifier = Modifier
                        .offset(x = selectorOffset)
                        .width(selectorWidth)
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {}

                Row(modifier = Modifier.fillMaxWidth()) {
                    ModeSwitchItem(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.nav_mode_call),
                        icon = Icons.Outlined.Phone,
                        selected = selectedIndex == 0,
                        onClick = onSelectDashboard
                    )
                    ModeSwitchItem(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.nav_mode_alarm),
                        icon = Icons.Outlined.Alarm,
                        selected = selectedIndex == 1,
                        onClick = onSelectAlarm
                    )
                    ModeSwitchItem(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.nav_mode_sms),
                        icon = Icons.Outlined.Sms,
                        selected = selectedIndex == 2,
                        onClick = onSelectSms
                    )
                    ModeSwitchItem(
                        modifier = Modifier.weight(1f),
                        // 复用设置页标题词条，35 个语种都已有，不用再补翻译
                        label = stringResource(R.string.settings_title),
                        icon = Icons.Outlined.Settings,
                        selected = selectedIndex == 3,
                        onClick = onSelectSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSwitchItem(
    modifier: Modifier,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "modeSwitchContent"
    )

    // 设计预览是「图标在上、文字在下」，四项并排时竖排才放得下，
    // 横排在窄屏上四项会被挤成一团。选中态整体高度 56dp。
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

private fun hasAllPermissions(context: Context): Boolean {
    val requiredPermissions = buildList {
        add(Manifest.permission.READ_PHONE_STATE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            add(Manifest.permission.READ_PHONE_NUMBERS)
        }
    }

    return requiredPermissions.all {
        ContextCompat.checkSelfPermission(
            context,
            it
        ) == PackageManager.PERMISSION_GRANTED
    }
}

