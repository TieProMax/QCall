package com.upnp.fakeCall.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upnp.fakeCall.AnswerAudioMode
import com.upnp.fakeCall.BuildConfig
import com.upnp.fakeCall.CallUIMode
import com.upnp.fakeCall.CallUIModeSettings
import com.upnp.fakeCall.FakeCallViewModel
import com.upnp.fakeCall.IvrKeyPressBroadcastSettings
import com.upnp.fakeCall.QuickTriggerManager
import com.upnp.fakeCall.ReleaseInfo
import com.upnp.fakeCall.R
import com.upnp.fakeCall.SimProviderOption
import com.upnp.fakeCall.ThemeMode
import com.upnp.fakeCall.ThemeModeSettings
import com.upnp.fakeCall.UpdateCheckResult
import com.upnp.fakeCall.UpdateInstaller
import com.upnp.fakeCall.sms.SmsSettings
import com.upnp.fakeCall.ivr.IvrNode
import com.upnp.fakeCall.ui.components.AnimatedIcon
import com.upnp.fakeCall.ui.components.ExpressiveTextField
import com.upnp.fakeCall.ui.components.GlassCard
import com.upnp.fakeCall.ui.components.bounceClick
import com.upnp.fakeCall.ui.components.LanguagePickerDialog
import com.upnp.fakeCall.ui.components.UpdateDownloadDialog
import com.upnp.fakeCall.ui.components.currentLanguageLabel
import kotlinx.coroutines.CancellationException
import java.io.File
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: FakeCallViewModel,
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSetup: () -> Unit,
    // 从主页音频卡跳进来时传 "audio"，进入后自动滚到「接通之后」音频区；
    // 底部导航进设置页时是空串，停在最上面。
    focusSection: String = ""
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    // 主页音频卡跳进来时，进屏后滚到「接通之后」音频区。
    // 这个版本的 animateScrollToItem 只认 index：音频 header 前面固定是
    // 「权限提示（可能有）+ 通话服务 header + 通话服务 group」三项。
    val listState = rememberLazyListState()
    LaunchedEffect(focusSection) {
        if (focusSection == "audio") {
            val audioHeaderIndex = (if (state.hasRequiredPermissions) 0 else 1) + 3
            listState.animateScrollToItem(index = audioHeaderIndex)
        }
    }

    val ivrConfig = state.ivrConfig
    val ivrNodes = ivrConfig?.nodes?.values?.sortedBy { it.title } ?: emptyList()

    var showAddNodeDialog by rememberSaveable { mutableStateOf(false) }
    var mappingNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAudioNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingQuickPresetAudioSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    var isCheckingUpdates by rememberSaveable { mutableStateOf(false) }
    var quickTriggerDelayExpanded by rememberSaveable { mutableStateOf(false) }
    var updateDialogRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var showSimProviderDialog by remember { mutableStateOf(false) }
    var simProviderOptions by remember { mutableStateOf<List<SimProviderOption>>(emptyList()) }
    var activeSubmenu by rememberSaveable { mutableStateOf(SettingsSubmenu.MAIN) }
    // "通话服务"这一组（服务名/保存注册/SIM 运营商/在系统中启用）多数人一辈子不碰，
    // 默认折叠；但只要服务没启用，就强制展开，否则用户找不到"在系统中启用"这一步。
    var providerExpanded by rememberSaveable { mutableStateOf(false) }
    // 来电方式存在偏好里，不走 uiState：切换后立刻生效，不需要点保存。
    var callMode by remember { mutableStateOf(CallUIModeSettings.load(context)) }
    var showCallModeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showProviderDialog by remember { mutableStateOf(false) }
    var showAnswerAudioDialog by remember { mutableStateOf(false) }
    // 主页音频卡跳进来时，直接弹出「接通后音频」对话框，跟在设置页点那一行完全一样，
    // 不用用户再自己找音频那一行。用户关掉弹窗后仍停留在设置页。
    LaunchedEffect(focusSection) {
        if (focusSection == "audio") {
            showAnswerAudioDialog = true
        }
    }
    var showCallRingDialog by remember { mutableStateOf(false) }
    var showAlarmRingDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    // "检查更新"那一行右侧的状态：空 = 还没查过，不显示；查过之后显示结果
    var updateRowValue by remember { mutableStateOf("") }
    var backGestureProgress by remember { mutableStateOf(0f) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onAudioFileSelected(uri)
    }

    val ivrAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val nodeId = pendingAudioNodeId
        if (nodeId != null) {
            viewModel.onIvrNodeAudioSelected(nodeId, uri)
        }
        pendingAudioNodeId = null
    }

    val quickPresetAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = pendingQuickPresetAudioSlot
        if (slot != null) {
            viewModel.onQuickTriggerPresetAudioSelected(slot, uri)
        }
        pendingQuickPresetAudioSlot = null
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        PredictiveBackHandler(enabled = activeSubmenu != SettingsSubmenu.MAIN) { progress ->
            try {
                progress.collect { event ->
                    backGestureProgress = event.progress
                }
                activeSubmenu = SettingsSubmenu.MAIN
                backGestureProgress = 0f
            } catch (_: CancellationException) {
                backGestureProgress = 0f
            }
        }
    } else {
        BackHandler(enabled = activeSubmenu != SettingsSubmenu.MAIN) {
            backGestureProgress = 0f
            activeSubmenu = SettingsSubmenu.MAIN
        }
    }

    // LazyColumn 的 content lambda 不是 @Composable，stringResource/remember 不能在里面调，
    // 所以这些一次性算好的值放在列表外面
    val inAppMode = callMode == CallUIMode.IN_APP
    val audioShort = when (state.answerAudioMode) {
        AnswerAudioMode.SILENT -> stringResource(R.string.settings_answer_audio_mode_silent_title)
        AnswerAudioMode.AUDIO_FILE -> stringResource(R.string.settings_answer_audio_mode_file_title)
        AnswerAudioMode.CUSTOM_IVR -> stringResource(R.string.settings_answer_audio_mode_custom_ivr_title)
    }
    val fullScreenOk = CallUIModeSettings.canUseFullScreenIntent(context)
    // 短信开关：改了就写偏好，不经过 ViewModel
    val smsWriteSystem = remember { mutableStateOf(SmsSettings.writeToSystemDefault(context)) }
    val stateOn = stringResource(R.string.settings_state_on)
    val stateOff = stringResource(R.string.settings_state_off)

    val settingsTitle = when (activeSubmenu) {
        SettingsSubmenu.MAIN -> stringResource(R.string.settings_title)
        SettingsSubmenu.AUTOMATION -> stringResource(R.string.settings_automation_title)
        SettingsSubmenu.MAILBOX -> stringResource(R.string.settings_category_mailbox)
    }

    // 同样的坑：这层近白的不透明背景会把 appBackdrop 的柔光全盖掉
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedIcon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        shape = CircleShape,
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            if (activeSubmenu == SettingsSubmenu.MAIN) {
                                onBack()
                            } else {
                                activeSubmenu = SettingsSubmenu.MAIN
                            }
                        }
                    )
                    Text(
                        text = settingsTitle,
                        style = if (activeSubmenu == SettingsSubmenu.MAIN) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.headlineSmall
                        },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (activeSubmenu == SettingsSubmenu.MAIN) {
                        // 标题右边这颗月亮：直接切深浅色，不藏在二级页里。
                        // 当前是"跟随系统"时按系统实际明暗反向切，用户点一下就能看到变化。
                        AnimatedIcon(
                            imageVector = Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.settings_theme_title),
                            shape = CircleShape,
                            backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                val goingDark = ThemeModeSettings.mode != ThemeMode.DARK
                                ThemeModeSettings.set(
                                    context,
                                    if (goingDark) ThemeMode.DARK else ThemeMode.LIGHT
                                )
                            }
                        )
                    }
                }
                if (activeSubmenu == SettingsSubmenu.MAIN) {
                    Text(
                        text = stringResource(R.string.settings_column_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                }
            }
        ) { innerPadding ->
            AnimatedContent(
                targetState = activeSubmenu,
                transitionSpec = {
                    val slideSpec = tween<IntOffset>(durationMillis = 380, easing = FastOutSlowInEasing)
                    val fadeSpec = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
                    when {
                        initialState == SettingsSubmenu.MAIN && targetState != SettingsSubmenu.MAIN -> {
                            slideInHorizontally(animationSpec = slideSpec) { fullWidth -> fullWidth } + fadeIn(animationSpec = fadeSpec) togetherWith
                                slideOutHorizontally(animationSpec = slideSpec) { fullWidth -> -fullWidth } + fadeOut(animationSpec = fadeSpec)
                        }

                        initialState != SettingsSubmenu.MAIN && targetState == SettingsSubmenu.MAIN -> {
                            slideInHorizontally(animationSpec = slideSpec) { fullWidth -> -fullWidth } + fadeIn(animationSpec = fadeSpec) togetherWith
                                slideOutHorizontally(animationSpec = slideSpec) { fullWidth -> fullWidth } + fadeOut(animationSpec = fadeSpec)
                        }

                        else -> {
                            fadeIn(animationSpec = fadeSpec) togetherWith fadeOut(animationSpec = fadeSpec)
                        }
                    }
                },
                label = "settingsSubmenuTransition"
            ) { submenu ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                        .padding(horizontal = 20.dp)
                        .graphicsLayer {
                            if (submenu != SettingsSubmenu.MAIN) {
                                translationX = lerp(0f, 120f, backGestureProgress)
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = 8.dp,
                        bottom = 24.dp
                    )
                ) {
                if (submenu == SettingsSubmenu.MAIN) {

                    // 权限没齐时先在顶部给一块红色提示，不要藏在"通话服务"里
                    if (!state.hasRequiredPermissions) {
                        item {
                            PreferenceCard(
                                icon = Icons.Outlined.Phone,
                                title = stringResource(R.string.settings_phone_permissions_required_title),
                                subtitle = stringResource(R.string.settings_phone_permissions_required_subtitle),
                                onClick = onRequestPermissions,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    // ---------- 通话服务 ----------
                    item {
                        SettingsSectionHeader(
                            title = stringResource(R.string.settings_section_comm),
                            status = if (inAppMode) {
                                stringResource(R.string.settings_call_mode_in_app)
                            } else {
                                stringResource(R.string.settings_call_mode_system)
                            }
                        )
                    }
                    item {
                        SettingsGroup {
                            SettingsRow(
                                icon = Icons.Outlined.PhoneInTalk,
                                title = stringResource(R.string.settings_call_mode_title),
                                subtitle = if (inAppMode) {
                                    stringResource(R.string.settings_call_mode_in_app_desc)
                                } else {
                                    stringResource(R.string.settings_call_mode_system_desc)
                                },
                                value = if (inAppMode) {
                                    stringResource(R.string.settings_call_mode_in_app)
                                } else {
                                    stringResource(R.string.settings_call_mode_system)
                                },
                                onClick = { showCallModeDialog = true }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Phone,
                                title = stringResource(R.string.settings_provider_name_title),
                                subtitle = stringResource(R.string.settings_provider_name_subtitle),
                                value = state.providerName.ifBlank {
                                    stringResource(R.string.settings_operator_empty)
                                },
                                onClick = { showProviderDialog = true }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Settings,
                                title = stringResource(R.string.settings_enable_provider_title),
                                subtitle = if (inAppMode) {
                                    stringResource(R.string.settings_provider_not_needed_in_app)
                                } else {
                                    stringResource(R.string.settings_save_provider_subtitle)
                                },
                                value = if (inAppMode) {
                                    null
                                } else if (state.isProviderEnabled) {
                                    stateOn
                                } else {
                                    stateOff
                                },
                                // 应用内模式下这一项无用，点了直接让他切换来电方式更实在
                                onClick = {
                                    if (inAppMode) {
                                        showCallModeDialog = true
                                    } else {
                                        openCallingAccounts(context, viewModel)
                                    }
                                }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Fullscreen,
                                title = stringResource(R.string.settings_call_mode_fullscreen_title),
                                subtitle = stringResource(R.string.settings_call_mode_fullscreen_subtitle),
                                value = if (fullScreenOk) stateOn else stateOff,
                                onClick = { openFullScreenIntentSettings(context) }
                            )
                        }
                    }

                    // ---------- 接通之后 ----------
                    // key 供主页音频卡跳转后定位（animateScrollToItem(key=...)）
                    item(key = "audio_section_header") {
                        SettingsSectionHeader(
                            title = stringResource(R.string.settings_section_after_call),
                            status = audioShort
                        )
                    }
                    item {
                        SettingsGroup {
                            SettingsRow(
                                icon = Icons.AutoMirrored.Outlined.VolumeOff,
                                title = stringResource(R.string.settings_answer_audio_title),
                                subtitle = answerAudioModeSummary(state),
                                value = audioShort,
                                onClick = { showAnswerAudioDialog = true }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.AccessTime,
                                title = stringResource(R.string.settings_call_ring_timeout_title),
                                subtitle = stringResource(R.string.settings_call_ring_timeout_subtitle),
                                value = FakeCallViewModel.formatRingTimeout(context, state.callRingTimeoutSeconds),
                                onClick = { showCallRingDialog = true }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Alarm,
                                title = stringResource(R.string.settings_alarm_ring_timeout_title),
                                subtitle = stringResource(R.string.settings_alarm_ring_timeout_subtitle),
                                value = FakeCallViewModel.formatRingTimeout(context, state.alarmRingTimeoutSeconds),
                                onClick = { showAlarmRingDialog = true }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.MusicNote,
                                title = stringResource(R.string.settings_category_mailbox),
                                subtitle = stringResource(R.string.settings_answer_audio_mode_custom_ivr_subtitle),
                                value = if (ivrNodes.isEmpty()) {
                                    stringResource(R.string.settings_ivr_unconfigured)
                                } else {
                                    stringResource(R.string.settings_ivr_ready)
                                },
                                onClick = { activeSubmenu = SettingsSubmenu.MAILBOX }
                            )
                        }
                    }

                    // ---------- 短信 ----------
                    item {
                        SettingsSectionHeader(
                            title = stringResource(R.string.settings_section_sms),
                            status = stringResource(
                                R.string.settings_sms_status,
                                if (smsWriteSystem.value) stateOn else stateOff
                            )
                        )
                    }
                    item {
                        SettingsGroup {
                            // 卸载提醒：写成一条卡内横幅，比在每行副标题里塞一句话更显眼
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_sms_uninstall_warning),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                            SettingsRow(
                                icon = Icons.Outlined.Email,
                                title = stringResource(R.string.sms_toggle_write_system),
                                subtitle = stringResource(R.string.sms_toggle_write_system_hint),
                                onClick = {
                                    val next = !smsWriteSystem.value
                                    smsWriteSystem.value = next
                                    SmsSettings.setWriteToSystemDefault(context, next)
                                },
                                trailing = {
                                    Switch(
                                        checked = smsWriteSystem.value,
                                        onCheckedChange = { next ->
                                            smsWriteSystem.value = next
                                            SmsSettings.setWriteToSystemDefault(context, next)
                                        }
                                    )
                                }
                            )
                        }
                    }

                    // ---------- 语言与外观 ----------
                    item {
                        SettingsSectionHeader(
                            title = stringResource(R.string.settings_section_look),
                            status = currentLanguageLabel()
                        )
                    }
                    item {
                        SettingsGroup {
                            SettingsRow(
                                icon = Icons.Outlined.Language,
                                title = stringResource(R.string.settings_language_title),
                                subtitle = stringResource(R.string.settings_language_subtitle),
                                value = currentLanguageLabel(),
                                onClick = { showLanguageDialog = true }
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.DarkMode,
                                title = stringResource(R.string.settings_theme_title),
                                subtitle = stringResource(R.string.settings_theme_subtitle),
                                value = when (ThemeModeSettings.mode) {
                                    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                    ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                },
                                onClick = { showThemeDialog = true }
                            )
                        }
                    }

                    // ---------- 关于 ----------
                    item {
                        SettingsSectionHeader(
                            title = stringResource(R.string.settings_section_about),
                            status = BuildConfig.VERSION_NAME
                        )
                    }
                    item {
                        SettingsGroup {
                            SettingsRow(
                                icon = Icons.Outlined.CheckCircle,
                                title = stringResource(R.string.settings_version_row_title),
                                subtitle = stringResource(R.string.settings_version_row_subtitle),
                                value = BuildConfig.VERSION_NAME,
                                onClick = null
                            )
                            if (!com.upnp.fakeCall.IS_STORE_EDITION) {
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Refresh,
                                title = stringResource(R.string.settings_check_for_updates),
                                value = when {
                                    isCheckingUpdates -> stringResource(R.string.settings_checking_updates)
                                    else -> updateRowValue
                                },
                                onClick = {
                                    if (!isCheckingUpdates) {
                                        coroutineScope.launch {
                                            isCheckingUpdates = true
                                            when (val result = viewModel.checkForUpdatesManual()) {
                                                is UpdateCheckResult.UpdateAvailable -> {
                                                    updateDialogRelease = result.release
                                                    updateRowValue = ""
                                                }
                                                UpdateCheckResult.UpToDate -> {
                                                    updateRowValue = context.getString(R.string.settings_update_latest)
                                                    snackbarHostState.showSnackbar(context.getString(R.string.snackbar_up_to_date))
                                                }
                                                UpdateCheckResult.RateLimited -> {
                                                    updateRowValue = ""
                                                    snackbarHostState.showSnackbar(context.getString(R.string.snackbar_rate_limited))
                                                }
                                                UpdateCheckResult.Unavailable -> {
                                                    updateRowValue = ""
                                                    snackbarHostState.showSnackbar(context.getString(R.string.snackbar_update_unavailable))
                                                }
                                            }
                                            isCheckingUpdates = false
                                        }
                                    }
                                }
                            )
                            }
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Refresh,
                                title = stringResource(R.string.settings_restart_setup_title),
                                subtitle = stringResource(R.string.settings_restart_setup_subtitle),
                                onClick = onOpenSetup
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Star,
                                title = stringResource(R.string.settings_legal_title),
                                subtitle = stringResource(R.string.settings_legal_subtitle),
                                onClick = null
                            )
                            SettingsRowDivider()
                            // 原来这一整行点下去只跳 GitHub，右边的 "GitHub / Gitee" 只是个摆设。
                            // 拆成左右两个按钮，点哪个去哪个。
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_github_repo_name),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RepoButton(
                                        label = "GitHub",
                                        url = GITHUB_REPO_URL,
                                        modifier = Modifier.weight(1f)
                                    )
                                    RepoButton(
                                        label = "Gitee",
                                        url = GITEE_REPO_URL,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // ---------- 自动化 ----------
                    item {
                        SettingsSectionHeader(title = stringResource(R.string.settings_category_automation))
                    }
                    item {
                        SettingsGroup {
                            SettingsRow(
                                icon = Icons.Outlined.AccessTime,
                                title = stringResource(R.string.settings_automation_title),
                                subtitle = stringResource(R.string.settings_automation_hub_subtitle),
                                onClick = { activeSubmenu = SettingsSubmenu.AUTOMATION }
                            )
                        }
                    }
                }
                if (submenu == SettingsSubmenu.AUTOMATION) {
                    item {
                        PreferenceCategoryHeader(stringResource(R.string.settings_category_automation))
                    }
                    item {
                        PreferenceCard(
                            icon = Icons.Outlined.AccessTime,
                            title = stringResource(R.string.settings_automation_defaults_title),
                            subtitle = stringResource(R.string.settings_automation_subtitle),
                            onClick = null,
                            trailingContent = null
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ExpressiveTextField(
                                    value = state.quickTriggerCallerName,
                                    onValueChange = viewModel::onQuickTriggerCallerNameChange,
                                    label = stringResource(R.string.settings_default_caller_name_label),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                ExpressiveTextField(
                                    value = state.quickTriggerCallerNumber,
                                    onValueChange = viewModel::onQuickTriggerCallerNumberChange,
                                    label = stringResource(R.string.settings_default_caller_number_label),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    androidx.compose.material3.OutlinedTextField(
                                        value = FakeCallViewModel.formatDelay(context, state.quickTriggerDelaySeconds),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(stringResource(R.string.settings_default_delay_label)) },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = quickTriggerDelayExpanded)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(24.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                quickTriggerDelayExpanded = !quickTriggerDelayExpanded
                                            }
                                    )
                                    DropdownMenu(
                                        expanded = quickTriggerDelayExpanded,
                                        onDismissRequest = { quickTriggerDelayExpanded = false }
                                    ) {
                                        viewModel.delayOptionsSeconds.forEach { delaySeconds ->
                                            DropdownMenuItem(
                                                text = { Text(FakeCallViewModel.formatDelay(context, delaySeconds)) },
                                                onClick = {
                                                    viewModel.onQuickTriggerDelayChange(delaySeconds)
                                                    quickTriggerDelayExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.settings_quick_triggers_audio_note_with_preset),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item {
                        PreferenceCard(
                            icon = Icons.Outlined.Star,
                            title = stringResource(R.string.label_saved_presets),
                            subtitle = stringResource(R.string.settings_presets_note),
                            onClick = null,
                            trailingContent = null
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ExpressiveTextField(
                                    value = state.quickTriggerPresetName,
                                    onValueChange = viewModel::onQuickTriggerPresetNameChange,
                                    label = stringResource(R.string.settings_preset_name_label),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FilledTonalButton(
                                    onClick = viewModel::saveQuickTriggerPreset,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick(enabled = state.quickTriggerPresets.size < QuickTriggerManager.MAX_PRESETS),
                                    enabled = state.quickTriggerPresets.size < QuickTriggerManager.MAX_PRESETS
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.settings_save_preset_button,
                                            state.quickTriggerPresets.size,
                                            QuickTriggerManager.MAX_PRESETS
                                        )
                                    )
                                }
                                if (state.quickTriggerPresets.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.settings_no_quick_trigger_presets),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    state.quickTriggerPresets.forEachIndexed { index, preset ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            shape = RoundedCornerShape(22.dp),
                                            tonalElevation = 1.dp
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.settings_preset_entry_title,
                                                        index + 1,
                                                        preset.title
                                                    ),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (state.quickTriggerDefaultPresetSlot == index + 1) {
                                                    Text(
                                                        text = stringResource(R.string.settings_default_for_accessibility),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Text(
                                                    text = "${preset.callerName.ifBlank { stringResource(R.string.settings_preset_unknown_caller) }} • ${preset.callerNumber} • ${FakeCallViewModel.formatDelay(context, preset.delaySeconds)}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.settings_preset_custom_audio_toggle),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Switch(
                                                        checked = preset.useCustomAudio,
                                                        onCheckedChange = { enabled ->
                                                            viewModel.onQuickTriggerPresetUseCustomAudioChange(
                                                                index + 1,
                                                                enabled
                                                            )
                                                        }
                                                    )
                                                }
                                                if (preset.useCustomAudio) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.settings_preset_custom_audio_current,
                                                            preset.customAudioName.ifBlank { stringResource(R.string.settings_no_audio_selected) }
                                                        ),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        TextButton(
                                                            onClick = {
                                                                pendingQuickPresetAudioSlot = index + 1
                                                                quickPresetAudioPickerLauncher.launch(arrayOf("audio/*"))
                                                            },
                                                            modifier = Modifier.bounceClick()
                                                        ) {
                                                            Text(stringResource(R.string.settings_select_audio_title))
                                                        }
                                                        TextButton(
                                                            onClick = { viewModel.clearQuickTriggerPresetAudio(index + 1) },
                                                            enabled = preset.customAudioUri.isNotBlank(),
                                                            modifier = Modifier.bounceClick(enabled = preset.customAudioUri.isNotBlank())
                                                        ) {
                                                            Text(stringResource(R.string.action_clear_audio))
                                                        }
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        TextButton(
                                                            onClick = { viewModel.setQuickTriggerDefaultPreset(index + 1) },
                                                            modifier = Modifier.bounceClick(),
                                                            enabled = state.quickTriggerDefaultPresetSlot != index + 1
                                                        ) {
                                                            Text(
                                                                if (state.quickTriggerDefaultPresetSlot == index + 1) {
                                                                    stringResource(R.string.settings_default_preset_selected)
                                                                } else {
                                                                    stringResource(R.string.settings_set_as_default_for_accessibility)
                                                                }
                                                            )
                                                        }
                                                        TextButton(
                                                            onClick = { viewModel.applyQuickTriggerPreset(index + 1) },
                                                            modifier = Modifier.bounceClick()
                                                        ) {
                                                            Text(stringResource(R.string.settings_apply_to_defaults))
                                                        }
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        TextButton(
                                                            onClick = { viewModel.removeQuickTriggerPreset(index + 1) },
                                                            modifier = Modifier.bounceClick()
                                                        ) {
                                                            Text(stringResource(R.string.action_remove))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        PreferenceCard(
                            icon = Icons.Default.Code,
                            title = stringResource(R.string.settings_automation_api_title),
                            subtitle = stringResource(R.string.settings_automation_action_note),
                            onClick = null,
                            trailingContent = null
                        )
                    }
                    item {
                        PreferenceCard(
                            icon = Icons.Outlined.Settings,
                            title = stringResource(R.string.settings_open_accessibility_settings),
                            subtitle = stringResource(R.string.settings_accessibility_note),
                            onClick = { openAccessibilitySettings(context) }
                        )
                    }
                }

                if (submenu == SettingsSubmenu.MAILBOX) {
                    item {
                        PreferenceCategoryHeader(stringResource(R.string.settings_category_mailbox))
                    }
                        item {
                            PreferenceCard(
                                icon = Icons.Outlined.Add,
                                title = stringResource(R.string.settings_add_node_title),
                                subtitle = stringResource(R.string.settings_add_node_subtitle),
                                onClick = { showAddNodeDialog = true }
                            )
                        }

                        if (ivrNodes.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.settings_no_mailbox_nodes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        } else {
                            items(ivrNodes) { node ->
                                MailboxNodeCard(
                                    node = node,
                                    nodes = ivrNodes,
                                    isRoot = ivrConfig?.rootId == node.id,
                                    onSetRoot = { viewModel.setIvrRoot(node.id) },
                                    onSelectAudio = {
                                        pendingAudioNodeId = node.id
                                        ivrAudioPicker.launch(arrayOf("audio/*"))
                                    },
                                    onClearAudio = { viewModel.clearIvrNodeAudio(node.id) },
                                    onAddMapping = { mappingNodeId = node.id },
                                    onRemoveMapping = { digit -> viewModel.removeIvrRoute(node.id, digit) },
                                    onDelete = { viewModel.removeIvrNode(node.id) }
                                )
                            }
                        }

                    item {
                        IvrKeypressBroadcastCard(
                            enabledKeys = state.ivrKeyBroadcastKeys,
                            onKeyEnabledChange = viewModel::onIvrKeyBroadcastEnabledChange
                        )
                    }
                }

                item {
                    if (state.statusMessage.isNotBlank()) {
                        Surface(
                            tonalElevation = 1.dp,
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(onDismiss = { showLanguageDialog = false })
    }

    if (showAddNodeDialog) {
        AddNodeDialog(
            onDismiss = { showAddNodeDialog = false },
            onConfirm = { name ->
                viewModel.addIvrNode(name)
                showAddNodeDialog = false
            }
        )
    }

    val mappingNode = ivrNodes.firstOrNull { it.id == mappingNodeId }
    if (mappingNode != null) {
        MappingDialog(
            node = mappingNode,
            nodes = ivrNodes,
            onDismiss = { mappingNodeId = null },
            onConfirm = { digit, targetId ->
                viewModel.addIvrRoute(mappingNode.id, digit, targetId)
                mappingNodeId = null
            }
        )
    }

    // 弹窗逻辑已抽到 ui/components/UpdateDialog.kt：应用内下载 + 官网备用入口，
    // 启动横幅和设置页共用同一份实现，不再各写一套状态机。
    updateDialogRelease?.let { release ->
        UpdateDownloadDialog(
            release = release,
            onDismiss = { updateDialogRelease = null }
        )
    }


    // 运营商名称：输入 + 从 SIM 读取 + 保存注册，都收在一个弹窗里，
    // 主列表只留一行"运营商名称 · 当前值"
    if (showProviderDialog) {
        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text(stringResource(R.string.settings_provider_name_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExpressiveTextField(
                        value = state.providerName,
                        onValueChange = viewModel::onProviderNameChange,
                        label = stringResource(R.string.settings_provider_name_label),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = {
                            simProviderOptions = viewModel.loadSimProviderOptions()
                            showProviderDialog = false
                            showSimProviderDialog = true
                        },
                        modifier = Modifier.bounceClick()
                    ) {
                        Text(stringResource(R.string.settings_use_sim_provider_title))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveProvider()
                        showProviderDialog = false
                    },
                    modifier = Modifier.bounceClick()
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showProviderDialog = false }, modifier = Modifier.bounceClick()) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showAnswerAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAnswerAudioDialog = false },
            title = { Text(stringResource(R.string.settings_answer_audio_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnswerAudioModeOption(
                        title = stringResource(R.string.settings_answer_audio_mode_silent_title),
                        subtitle = stringResource(R.string.settings_answer_audio_mode_silent_subtitle),
                        icon = Icons.AutoMirrored.Outlined.VolumeOff,
                        selected = state.answerAudioMode == AnswerAudioMode.SILENT,
                        onClick = { viewModel.onAnswerAudioModeChange(AnswerAudioMode.SILENT) }
                    )
                    AnswerAudioModeOption(
                        title = stringResource(R.string.settings_answer_audio_mode_file_title),
                        subtitle = if (state.selectedAudioUri.isBlank()) {
                            stringResource(R.string.settings_answer_audio_mode_file_missing)
                        } else {
                            stringResource(R.string.settings_answer_audio_mode_file_subtitle, state.selectedAudioName)
                        },
                        icon = Icons.Outlined.MusicNote,
                        selected = state.answerAudioMode == AnswerAudioMode.AUDIO_FILE,
                        onClick = {
                            if (state.selectedAudioUri.isBlank()) {
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            } else {
                                viewModel.onAnswerAudioModeChange(AnswerAudioMode.AUDIO_FILE)
                            }
                        }
                    )
                    AnswerAudioModeOption(
                        title = stringResource(R.string.settings_answer_audio_mode_custom_ivr_title),
                        subtitle = stringResource(R.string.settings_answer_audio_mode_custom_ivr_subtitle),
                        icon = Icons.Outlined.Settings,
                        selected = state.answerAudioMode == AnswerAudioMode.CUSTOM_IVR,
                        onClick = {
                            viewModel.onAnswerAudioModeChange(AnswerAudioMode.CUSTOM_IVR)
                            showAnswerAudioDialog = false
                            activeSubmenu = SettingsSubmenu.MAILBOX
                        }
                    )
                    if (state.answerAudioMode == AnswerAudioMode.AUDIO_FILE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                modifier = Modifier.bounceClick()
                            ) {
                                Text(stringResource(R.string.settings_answer_audio_choose_file))
                            }
                            TextButton(
                                onClick = viewModel::clearAudioSelection,
                                enabled = state.selectedAudioUri.isNotBlank(),
                                modifier = Modifier.bounceClick(enabled = state.selectedAudioUri.isNotBlank())
                            ) {
                                Text(stringResource(R.string.action_clear_audio))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAnswerAudioDialog = false }, modifier = Modifier.bounceClick()) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // 响铃上限：直接列全部档位，不再点开下拉再点一次
    if (showCallRingDialog || showAlarmRingDialog) {
        val editingCall = showCallRingDialog
        val currentTimeout = if (editingCall) state.callRingTimeoutSeconds else state.alarmRingTimeoutSeconds
        AlertDialog(
            onDismissRequest = {
                showCallRingDialog = false
                showAlarmRingDialog = false
            },
            title = {
                Text(
                    stringResource(
                        if (editingCall) R.string.settings_call_ring_timeout_title
                        else R.string.settings_alarm_ring_timeout_title
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    viewModel.ringTimeoutOptionsSeconds.forEach { timeoutSeconds ->
                        val selected = timeoutSeconds == currentTimeout
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable {
                                    if (editingCall) {
                                        viewModel.onCallRingTimeoutChange(timeoutSeconds)
                                    } else {
                                        viewModel.onAlarmRingTimeoutChange(timeoutSeconds)
                                    }
                                    showCallRingDialog = false
                                    showAlarmRingDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = FakeCallViewModel.formatRingTimeout(context, timeoutSeconds),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCallRingDialog = false
                        showAlarmRingDialog = false
                    },
                    modifier = Modifier.bounceClick()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.settings_theme_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CallModeOption(
                        selected = ThemeModeSettings.mode == ThemeMode.SYSTEM,
                        title = stringResource(R.string.settings_theme_system),
                        description = "",
                        onClick = {
                            ThemeModeSettings.set(context, ThemeMode.SYSTEM)
                            showThemeDialog = false
                        }
                    )
                    CallModeOption(
                        selected = ThemeModeSettings.mode == ThemeMode.LIGHT,
                        title = stringResource(R.string.settings_theme_light),
                        description = "",
                        onClick = {
                            ThemeModeSettings.set(context, ThemeMode.LIGHT)
                            showThemeDialog = false
                        }
                    )
                    CallModeOption(
                        selected = ThemeModeSettings.mode == ThemeMode.DARK,
                        title = stringResource(R.string.settings_theme_dark),
                        description = "",
                        onClick = {
                            ThemeModeSettings.set(context, ThemeMode.DARK)
                            showThemeDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }, modifier = Modifier.bounceClick()) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showSimProviderDialog) {
        SimProviderPickerDialog(
            options = simProviderOptions,
            onSelect = { option ->
                viewModel.applySimProviderName(option)
                showSimProviderDialog = false
            },
            onKeepCurrent = { showSimProviderDialog = false },
            onDismiss = { showSimProviderDialog = false }
        )
    }

    if (showCallModeDialog) {
        AlertDialog(
            onDismissRequest = { showCallModeDialog = false },
            title = { Text(stringResource(R.string.settings_call_mode_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CallModeOption(
                        selected = callMode == CallUIMode.SYSTEM,
                        title = stringResource(R.string.settings_call_mode_system),
                        description = stringResource(R.string.settings_call_mode_system_desc),
                        onClick = {
                            viewModel.applyCallUiMode(CallUIMode.SYSTEM)
                            callMode = CallUIMode.SYSTEM
                            showCallModeDialog = false
                            // 系统界面依赖系统通话账户；没启用就直接跳到通话账户页，
                            // 不然用户切完回到主界面点"立即来电"是没有任何反应的。
                            if (!state.isProviderEnabled) {
                                openCallingAccounts(context, viewModel)
                            }
                        }
                    )
                    CallModeOption(
                        selected = callMode == CallUIMode.IN_APP,
                        title = stringResource(R.string.settings_call_mode_in_app),
                        description = stringResource(R.string.settings_call_mode_in_app_desc),
                        onClick = {
                            viewModel.applyCallUiMode(CallUIMode.IN_APP)
                            callMode = CallUIMode.IN_APP
                            showCallModeDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showCallModeDialog = false },
                    modifier = Modifier.bounceClick()
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun CallModeOption(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/** 跳到「允许全屏通知」的系统开关；部分机型没有这个页面，就退回应用详情页。 */
private fun openFullScreenIntentSettings(context: android.content.Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val directIntent = android.content.Intent(
            android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT
        ).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
        }
        val opened = runCatching { context.startActivity(directIntent) }.isSuccess
        if (opened) return
    }
    runCatching {
        context.startActivity(
            android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}")
            )
        )
    }
}

private enum class SettingsSubmenu {
    MAIN,
    AUTOMATION,
    MAILBOX
}

@Composable
private fun PreferenceCategoryHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onSurface
    )
}

/** 可以收起的分组标题：展开时右侧箭头朝上，收起时朝下；状态直接写在副标题上。 */
/** 分组标题：左边组名，右边这一组的当前状态（"应用内全屏""静音"这类） */
@Composable
private fun SettingsSectionHeader(title: String, status: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (!status.isNullOrBlank()) {
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 一张卡片装一整组：组内每行靠细分割线隔开，分割线从左内缩到图标之后。
 * 之前每项都单独一张卡，六个分组铺下来一眼看不出层级；合成一组后层级才对。
 */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        verticalSpacing = 0.dp
    ) {
        content()
    }
}

/** 行：图标 + 标题/副标题 + 右侧当前值（或自定义尾部，例如开关） */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 组内行用普通 ripple，不用 bounceClick：整行缩到 0.92 会把卡片的
            // 分割线露出来，看着像"这一行浮起来了"
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp)
            )
        }
    }
}

/**
 * 仓库按钮：GitHub / Gitee 是品牌名，不翻译，所以不走词条，
 * 省掉 36 个语种各加一条的功夫。
 */
@Composable
private fun RepoButton(label: String, url: String, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    FilledTonalButton(
        onClick = { openUrl(context, url) },
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Code,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp, end = 14.dp),
        thickness = 0.8.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

@Composable
private fun PreferenceCategoryHeaderExpandable(
    title: String,
    subtitle: String,
    expanded: Boolean,
    canToggle: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canToggle) Modifier.clickable(onClick = onToggle) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (canToggle) {
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun answerAudioModeSummary(state: com.upnp.fakeCall.FakeCallUiState): String {
    return when (state.answerAudioMode) {
        AnswerAudioMode.SILENT -> stringResource(R.string.settings_answer_audio_summary_silent)
        AnswerAudioMode.AUDIO_FILE -> stringResource(
            R.string.settings_answer_audio_summary_file,
            state.selectedAudioName.ifBlank { stringResource(R.string.default_audio_name) }
        )
        AnswerAudioMode.CUSTOM_IVR -> stringResource(R.string.settings_answer_audio_summary_custom_ivr)
    }
}

@Composable
private fun AnswerAudioModeOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = if (selected) 2.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.78f)
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = contentColor
                )
            }
        }
    }
}

@Composable
private fun PreferenceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingContent: (@Composable () -> Unit)? = {
        androidx.compose.material3.Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    },
    content: (@Composable () -> Unit)? = null
) {
    val cardModifier = if (onClick != null) {
        modifier.bounceClick(onClick = onClick)
    } else {
        modifier
    }

    ElevatedCard(
        modifier = cardModifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = containerColor),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedIcon(
                    imageVector = icon,
                    contentDescription = null,
                    shape = CircleShape,
                    backgroundColor = contentColor.copy(alpha = 0.12f),
                    tint = contentColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
                trailingContent?.invoke()
            }
            content?.invoke()
        }
    }
}

@Composable
private fun MailboxNodeCard(
    node: IvrNode,
    nodes: List<IvrNode>,
    isRoot: Boolean,
    onSetRoot: () -> Unit,
    onSelectAudio: () -> Unit,
    onClearAudio: () -> Unit,
    onAddMapping: () -> Unit,
    onRemoveMapping: (Char) -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isRoot) {
                        androidx.compose.material3.AssistChip(
                            onClick = {},
                            label = { Text(stringResource(R.string.settings_root_menu)) },
                            leadingIcon = { androidx.compose.material3.Icon(Icons.Outlined.Star, contentDescription = null) }
                        )
                    } else {
                        TextButton(onClick = onSetRoot, modifier = Modifier.bounceClick()) {
                            androidx.compose.material3.Icon(Icons.Outlined.StarBorder, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_set_as_root))
                        }
                    }
                }
                androidx.compose.material3.IconButton(onClick = onDelete, modifier = Modifier.bounceClick()) {
                    androidx.compose.material3.Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.cd_delete_node))
                }
            }

            PreferenceCard(
                icon = Icons.Outlined.MusicNote,
                title = stringResource(R.string.settings_node_audio_title),
                subtitle = node.audioLabel.ifBlank { stringResource(R.string.settings_no_audio_selected) },
                onClick = null,
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.IconButton(onClick = onSelectAudio, modifier = Modifier.bounceClick()) {
                            androidx.compose.material3.Icon(Icons.Outlined.Folder, contentDescription = stringResource(R.string.cd_select_audio))
                        }
                        androidx.compose.material3.IconButton(onClick = onClearAudio, modifier = Modifier.bounceClick()) {
                            androidx.compose.material3.Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_clear_audio))
                        }
                    }
                }
            )

            Text(
                text = stringResource(R.string.settings_digit_mappings),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (node.routes.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_no_mappings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val unknownLabel = stringResource(R.string.label_unknown)
                    node.routes.toSortedMap().forEach { (digit, target) ->
                        val title = nodes.firstOrNull { it.id == target }?.title ?: unknownLabel
                        androidx.compose.material3.InputChip(
                            selected = false,
                            onClick = {},
                            label = { Text(stringResource(R.string.settings_mapping_chip_label, digit.toString(), title)) },
                            trailingIcon = {
                                androidx.compose.material3.IconButton(
                                    onClick = { onRemoveMapping(digit) },
                                    modifier = Modifier.bounceClick()
                                ) {
                                    androidx.compose.material3.Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_remove_mapping))
                                }
                            },
                            shape = RoundedCornerShape(999.dp)
                        )
                    }
                }
            }

            Button(onClick = onAddMapping, modifier = Modifier.bounceClick()) {
                androidx.compose.material3.Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_add_mapping))
            }
        }
    }
}

@Composable
private fun IvrKeypressBroadcastCard(
    enabledKeys: Set<Char>,
    onKeyEnabledChange: (Char, Boolean) -> Unit
) {
    PreferenceCard(
        icon = Icons.Outlined.Phone,
        title = stringResource(R.string.settings_ivr_keypress_broadcast_title),
        subtitle = stringResource(R.string.settings_ivr_keypress_broadcast_subtitle),
        onClick = null,
        trailingContent = null
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IvrKeyPressBroadcastSettings.supportedKeys.forEach { key ->
                androidx.compose.material3.FilterChip(
                    selected = key in enabledKeys,
                    onClick = { onKeyEnabledChange(key, key !in enabledKeys) },
                    label = { Text(key.toString()) }
                )
            }
        }
    }
}

@Composable
private fun AddNodeDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_node_title)) },
        text = {
            ExpressiveTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.dialog_node_title_label),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, modifier = Modifier.bounceClick()) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.bounceClick()) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MappingDialog(
    node: IvrNode,
    nodes: List<IvrNode>,
    onDismiss: () -> Unit,
    onConfirm: (Char, String) -> Unit
) {
    val availableTargets = nodes.filter { it.id != node.id }
    var selectedDigit by rememberSaveable { mutableStateOf('1') }
    var selectedTargetId by rememberSaveable { mutableStateOf(availableTargets.firstOrNull()?.id.orEmpty()) }
    var digitExpanded by remember { mutableStateOf(false) }
    var targetExpanded by remember { mutableStateOf(false) }
    val digitClickSource = remember { MutableInteractionSource() }
    val targetClickSource = remember { MutableInteractionSource() }
    val canConfirm = availableTargets.isNotEmpty() && selectedTargetId.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_add_mapping_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.OutlinedTextField(
                        value = selectedDigit.toString(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.dialog_digit_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = digitExpanded) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = digitClickSource,
                                indication = null
                            ) { digitExpanded = !digitExpanded }
                    )
                    DropdownMenu(
                        expanded = digitExpanded,
                        onDismissRequest = { digitExpanded = false }
                    ) {
                        listOf('1','2','3','4','5','6','7','8','9','*','#').forEach { digit ->
                            DropdownMenuItem(
                                text = { Text(digit.toString()) },
                                onClick = {
                                    selectedDigit = digit
                                    digitExpanded = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.OutlinedTextField(
                        value = availableTargets.firstOrNull { it.id == selectedTargetId }?.title.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.dialog_target_node_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = targetExpanded) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = availableTargets.isNotEmpty()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = targetClickSource,
                                indication = null,
                                enabled = availableTargets.isNotEmpty()
                            ) { targetExpanded = !targetExpanded }
                    )
                    DropdownMenu(
                        expanded = targetExpanded,
                        onDismissRequest = { targetExpanded = false }
                    ) {
                        availableTargets.forEach { target ->
                            DropdownMenuItem(
                                text = { Text(target.title) },
                                onClick = {
                                    selectedTargetId = target.id
                                    targetExpanded = false
                                }
                            )
                        }
                    }
                }

                if (availableTargets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.dialog_add_another_node),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedDigit, selectedTargetId) },
                enabled = canConfirm,
                modifier = Modifier.bounceClick(enabled = canConfirm)
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.bounceClick()) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun openCallingAccounts(context: Context, viewModel: FakeCallViewModel) {
    val intent = viewModel.openCallingAccountsIntent()
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        if (it is ActivityNotFoundException) {
            // Ignore silently on unsupported devices.
        }
    }
}

private fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        if (it is ActivityNotFoundException) {
            // Ignore silently on unsupported devices.
        }
    }
}

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        if (it is ActivityNotFoundException) {
            // Ignore silently if no browser is available.
        }
    }
}

private const val GITHUB_REPO_URL = "https://github.com/TieProMax/QCall"
private const val GITEE_REPO_URL = "https://gitee.com/TieProMax/qcall"
