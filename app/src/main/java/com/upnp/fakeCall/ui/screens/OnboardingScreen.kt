package com.upnp.fakeCall.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upnp.fakeCall.CallUIMode
import com.upnp.fakeCall.CallUIModeSettings
import com.upnp.fakeCall.FakeCallViewModel
import com.upnp.fakeCall.BatterySetupNavigator
import com.upnp.fakeCall.RomFamily
import com.upnp.fakeCall.R
import com.upnp.fakeCall.SimProviderOption
import com.upnp.fakeCall.showAndroid6Dialog
import com.upnp.fakeCall.ui.components.AnimatedIcon
import com.upnp.fakeCall.ui.components.ExpressiveButton
import com.upnp.fakeCall.ui.components.ExpressiveCardShape
import com.upnp.fakeCall.ui.components.expressiveSpring
import com.upnp.fakeCall.ui.components.LanguagePickerDialog
import com.upnp.fakeCall.ui.components.currentLanguageLabel

@Composable
fun OnboardingScreen(
    viewModel: FakeCallViewModel,
    onRequestPermissions: () -> Unit,
    onFinish: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val permissionsReady = state.hasRequiredPermissions
    val callingAccountReady = state.isProviderEnabled
    val exactAlarmsReady = viewModel.canScheduleExactAlarms()
    val romFamily = BatterySetupNavigator.detectRomFamily()

    // 这两项只能在系统设置里改，用户点进设置关完再回来，界面必须重新读一遍；
    // 以前是每次组合只算一次，所以"关掉电池优化"回来三角还挂着。
    var batteryOptimizationReady by remember {
        mutableStateOf(BatterySetupNavigator.isBatteryOptimizationDisabled(context))
    }
    var exactAlarmsGranted by remember { mutableStateOf(exactAlarmsReady) }
    var callMode by remember { mutableStateOf(CallUIModeSettings.load(context)) }
    var fullScreenIntentAllowed by remember { mutableStateOf(CallUIModeSettings.canUseFullScreenIntent(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryOptimizationReady = BatterySetupNavigator.isBatteryOptimizationDisabled(context)
                exactAlarmsGranted = viewModel.canScheduleExactAlarms()
                callMode = CallUIModeSettings.load(context)
                fullScreenIntentAllowed = CallUIModeSettings.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val inAppMode = callMode == CallUIMode.IN_APP
    // 系统界面模式要求启用通话账户；应用内界面不注册账户，所以不要求那一步。
    val canFinish = permissionsReady && (inAppMode || callingAccountReady)
    var showSimProviderDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var simProviderOptions by remember { mutableStateOf<List<SimProviderOption>>(emptyList()) }
    val legacyAdbCommand = stringResource(R.string.onboarding_adb_command)
    val telecomUiAdbCommand = stringResource(R.string.onboarding_adb_command_telecomui)
    val enableAccountAdbCommand = stringResource(R.string.onboarding_adb_enable_command)
    val shareLabel = stringResource(R.string.onboarding_adb_share)
    val shareChooserTitle = stringResource(R.string.onboarding_adb_share_chooser)
    val callingAccountsAdbCommand = remember(context) {
        resolveCallingAccountsAdbCommand(context, legacyAdbCommand, telecomUiAdbCommand)
    }

    fun finishSetup() {
        viewModel.completeOnboarding()
        onFinish()
    }

    val heroScale by animateFloatAsState(
        targetValue = if (canFinish) 1.02f else 1f,
        animationSpec = expressiveSpring(),
        label = "heroScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // 交给外层 appBackdrop，别在这里铺死白底
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                top = 16.dp,
                bottom = 32.dp
            )
        ) {
            item {
                Column(
                    modifier = Modifier.graphicsLayer {
                        scaleX = heroScale
                        scaleY = heroScale
                    },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.onboarding_subtitle),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Surface(
                    onClick = { showLanguageDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AnimatedIcon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            shape = androidx.compose.foundation.shape.CircleShape,
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.onboarding_language_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = currentLanguageLabel(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                FeatureCard()
            }

            // 先选"来电怎么弹"，再要求对应的那一步。选了应用内界面就不该再逼用户去启用通话账户——
            // 系统不给启用账户（例如鸿蒙的安卓容器）的机器上，那条路本来就走不通。
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = ExpressiveCardShape,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnimatedIcon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = null,
                                shape = androidx.compose.foundation.shape.CircleShape,
                                backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_call_mode_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (inAppMode) {
                                        stringResource(R.string.settings_call_mode_in_app)
                                    } else {
                                        stringResource(R.string.settings_call_mode_system)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OnboardingCallModeOption(
                            selected = !inAppMode,
                            title = stringResource(R.string.settings_call_mode_system),
                            description = stringResource(R.string.settings_call_mode_system_desc),
                            onClick = {
                                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                viewModel.applyCallUiMode(CallUIMode.SYSTEM)
                                callMode = CallUIMode.SYSTEM
                                // 系统界面必须有系统通话账户，没有账户时"立即来电"会静默失败。
                                // 所以切过去的同时直接把人带到系统的通话账户页，让他当场启用。
                                if (!callingAccountReady) {
                                    runCatching { context.startActivity(viewModel.openCallingAccountsIntent()) }
                                }
                            }
                        )
                        OnboardingCallModeOption(
                            selected = inAppMode,
                            title = stringResource(R.string.settings_call_mode_in_app),
                            description = stringResource(R.string.settings_call_mode_in_app_desc),
                            onClick = {
                                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                viewModel.applyCallUiMode(CallUIMode.IN_APP)
                                callMode = CallUIMode.IN_APP
                            }
                        )
                    }
                }
            }

            // 应用内模式：安卓 14 起要单独允许"全屏通知"，否则锁屏只出横幅。
            if (inAppMode && !fullScreenIntentAllowed) {
                item {
                    PermissionCard(
                        title = stringResource(R.string.settings_call_mode_fullscreen_title),
                        subtitle = stringResource(R.string.settings_call_mode_fullscreen_subtitle),
                        icon = Icons.Outlined.Settings,
                        isReady = false,
                        actionLabel = stringResource(R.string.settings_call_mode_fullscreen_title),
                        onAction = {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            openFullScreenIntentSettings(context)
                        }
                    )
                }
            }

            if (!inAppMode) {
                item {
                    PermissionCard(
                        title = stringResource(R.string.permission_phone_title),
                        subtitle = stringResource(R.string.permission_phone_subtitle),
                        icon = Icons.Outlined.Phone,
                        isReady = callingAccountReady,
                        actionLabel = stringResource(R.string.permission_phone_action),
                        onAction = {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                                showAndroid6Dialog(context)
                            } else {
                                val intent = viewModel.openCallingAccountsIntent()
                                runCatching { context.startActivity(intent) }
                            }
                        }
                    )
                }
            }

            item {
                PermissionCard(
                    title = stringResource(R.string.permission_alarms_title),
                    subtitle = stringResource(R.string.permission_alarms_subtitle),
                    icon = Icons.Outlined.AccessTime,
                    isReady = exactAlarmsGranted,
                    actionLabel = stringResource(R.string.permission_alarms_action),
                    onAction = {
                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        val intent = viewModel.openExactAlarmSettingsIntent()
                        runCatching { context.startActivity(intent) }
                    }
                )
            }

            item {
                BatteryOptimizationCard(
                    isReady = batteryOptimizationReady,
                    romFamily = romFamily,
                    onOpenSystemSettings = {
                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        BatterySetupNavigator.openSystemBatteryOptimization(context)
                    },
                    onOpenRomSettings = {
                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        BatterySetupNavigator.openOemBackgroundSettings(context)
                    }
                )
            }

            // ADB 帮助只对"系统通话账户"这条路有意义，应用内模式用不上，直接不显示，免得误导。
            if (!inAppMode) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = ExpressiveCardShape,
                        tonalElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AnimatedIcon(
                                    imageVector = Icons.Outlined.AccountCircle,
                                    contentDescription = null,
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.onboarding_calling_accounts_help_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.onboarding_calling_accounts_help_subtitle),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = ExpressiveCardShape,
                                tonalElevation = 1.dp
                            ) {
                                Text(
                                    text = callingAccountsAdbCommand,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                            ExpressiveButton(
                                label = shareLabel,
                                onClick = {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    shareCommand(context, callingAccountsAdbCommand, shareChooserTitle)
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = ExpressiveCardShape,
                        tonalElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AnimatedIcon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.onboarding_adb_enable_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.onboarding_adb_enable_subtitle),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = ExpressiveCardShape,
                                tonalElevation = 1.dp
                            ) {
                                Text(
                                    text = enableAccountAdbCommand,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                            ExpressiveButton(
                                label = shareLabel,
                                onClick = {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    shareCommand(context, enableAccountAdbCommand, shareChooserTitle)
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(
                    visible = canFinish,
                    enter = expandVertically(animationSpec = expressiveSpring()) + fadeIn(animationSpec = expressiveSpring()),
                    exit = shrinkVertically(animationSpec = expressiveSpring()) + fadeOut(animationSpec = expressiveSpring())
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = ExpressiveCardShape,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnimatedIcon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                shape = androidx.compose.foundation.shape.CircleShape,
                                backgroundColor = MaterialTheme.colorScheme.primary,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = stringResource(R.string.onboarding_all_set),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                ExpressiveButton(
                    label = if (canFinish) stringResource(R.string.onboarding_finish_setup) else stringResource(R.string.onboarding_finish_setup_needs_permissions),
                    onClick = {
                        val options = viewModel.loadSimProviderOptions()
                        if (options.isNotEmpty()) {
                            simProviderOptions = options
                            showSimProviderDialog = true
                        } else {
                            finishSetup()
                        }
                    },
                    enabled = canFinish,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ExpressiveCardShape)
                )
            }

            item {
                ExpressiveButton(
                    label = stringResource(R.string.onboarding_skip_setup),
                    onClick = { finishSetup() },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ExpressiveCardShape)
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(onDismiss = { showLanguageDialog = false })
    }

    if (showSimProviderDialog) {
        SimProviderPickerDialog(
            options = simProviderOptions,
            onSelect = { option ->
                viewModel.applySimProviderName(option)
                showSimProviderDialog = false
                finishSetup()
            },
            onKeepCurrent = {
                showSimProviderDialog = false
                finishSetup()
            },
            onDismiss = { showSimProviderDialog = false }
        )
    }
}

@Composable
private fun BatteryOptimizationCard(
    isReady: Boolean,
    romFamily: RomFamily,
    onOpenSystemSettings: () -> Unit,
    onOpenRomSettings: () -> Unit
) {
    val statusColor = if (isReady) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }

    val romHint = when (romFamily) {
        RomFamily.HYPER_OS_XIAOMI -> stringResource(R.string.permission_battery_rom_hint_hyperos)
        RomFamily.OXYGEN_OS_ONEPLUS -> stringResource(R.string.permission_battery_rom_hint_oxygenos)
        RomFamily.COLOR_OS_OPPO_REALME -> stringResource(R.string.permission_battery_rom_hint_coloros)
        RomFamily.ONE_UI_SAMSUNG -> stringResource(R.string.permission_battery_rom_hint_oneui)
        RomFamily.GENERIC -> stringResource(R.string.permission_battery_rom_hint_generic)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = ExpressiveCardShape,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedIcon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.permission_battery_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.permission_battery_subtitle),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedIcon(
                    imageVector = if (isReady) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    backgroundColor = statusColor,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = romHint,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ExpressiveButton(
                label = stringResource(R.string.permission_battery_system_action),
                onClick = onOpenSystemSettings,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            ExpressiveButton(
                label = stringResource(R.string.permission_battery_oem_action),
                onClick = onOpenRomSettings,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun FeatureCard() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = ExpressiveCardShape,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_features_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FeatureRow(
                icon = Icons.Outlined.Phone,
                title = stringResource(R.string.feature_realistic_calls_title),
                subtitle = stringResource(R.string.feature_realistic_calls_subtitle)
            )
            FeatureRow(
                icon = Icons.Outlined.AccessTime,
                title = stringResource(R.string.feature_quick_presets_title),
                subtitle = stringResource(R.string.feature_quick_presets_subtitle)
            )
            FeatureRow(
                icon = Icons.Outlined.VolumeUp,
                title = stringResource(R.string.feature_audio_clip_title),
                subtitle = stringResource(R.string.feature_audio_clip_subtitle)
            )
        }
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedIcon(
            imageVector = icon,
            contentDescription = null,
            shape = androidx.compose.foundation.shape.CircleShape,
            backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
            tint = MaterialTheme.colorScheme.primary,
            isActive = true
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isReady: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val statusColor = if (isReady) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val statusIcon = if (isReady) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = ExpressiveCardShape,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedIcon(
                    imageVector = icon,
                    contentDescription = null,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedIcon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    backgroundColor = statusColor,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            ExpressiveButton(
                label = if (isReady) stringResource(R.string.permission_completed) else actionLabel,
                onClick = onAction,
                enabled = !isReady,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/**
 * Returns the ADB command that opens the Calling Accounts screen on this device.
 *
 * Android 17 moved the calling-account settings activity out of
 * `com.android.server.telecom` and into `com.google.android.telecomui`
 * (see DDOneApps/Phony#7). A plain ADB command can only target one component, so we
 * resolve which one actually exists on the device and show the matching command,
 * falling back to the legacy one when the new package is unavailable.
 */
private fun resolveCallingAccountsAdbCommand(
    context: Context,
    legacyCommand: String,
    telecomUiCommand: String
): String {
    val telecomUiComponent = ComponentName(
        "com.google.android.telecomui",
        "com.android.server.telecomui.settings.EnableAccountPreferenceActivity"
    )
    val intent = Intent(Intent.ACTION_MAIN).setComponent(telecomUiComponent)
    val resolved = runCatching {
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrNull()
    return if (resolved != null) telecomUiCommand else legacyCommand
}

@Composable
private fun OnboardingCallModeOption(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.material3.Icon(
            imageVector = if (selected) {
                Icons.Rounded.RadioButtonChecked
            } else {
                Icons.Rounded.RadioButtonUnchecked
            },
            contentDescription = null,
            tint = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun openFullScreenIntentSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val direct = Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
        }
        if (runCatching { context.startActivity(direct) }.isSuccess) return
    }
    runCatching {
        context.startActivity(
            Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}")
            )
        )
    }
}

private fun shareCommand(context: Context, command: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, command)
    }
    val chooser = Intent.createChooser(send, chooserTitle)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}
