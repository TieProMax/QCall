package com.upnp.fakeCall.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upnp.fakeCall.R
import com.upnp.fakeCall.sms.SmsMarker
import com.upnp.fakeCall.sms.SmsNotifier
import com.upnp.fakeCall.sms.SmsRestoreLauncher
import com.upnp.fakeCall.sms.SmsRoleHelper
import com.upnp.fakeCall.sms.SmsSettings
import com.upnp.fakeCall.sms.VirtualSms
import com.upnp.fakeCall.sms.VirtualSmsRepository
import com.upnp.fakeCall.sms.VirtualSmsThread
import com.upnp.fakeCall.sms.VirtualSmsWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VirtualSmsScreen(
    onBack: () -> Unit,
    initialAddress: String = ""
) {
    val context = LocalContext.current
    val threads by VirtualSmsRepository.threads.collectAsStateWithLifecycle()

    var roleHeld by remember { mutableStateOf(SmsRoleHelper.isDefaultSmsApp(context)) }
    var pendingCount by remember { mutableStateOf(VirtualSmsRepository.pending().size) }
    var notificationsGranted by remember { mutableStateOf(SmsNotifier.canPostNotifications(context)) }
    var openAddress by remember { mutableStateOf<String?>(null) }
    var composerOpen by remember { mutableStateOf(initialAddress.isNotBlank()) }
    var composerAddress by remember { mutableStateOf(initialAddress) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var restorePromptVisible by remember { mutableStateOf(false) }

    fun syncRoleState() {
        val held = SmsRoleHelper.isDefaultSmsApp(context)
        roleHeld = held
        if (held) {
            val written = VirtualSmsWriter.flushPending(context)
            if (written > 0) {
                Toast.makeText(
                    context,
                    context.getString(R.string.sms_written_count, written),
                    Toast.LENGTH_SHORT
                ).show()
                restorePromptVisible = true
            }
        }
        pendingCount = VirtualSmsRepository.pending().size
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        // 部分 ROM 用对话框而不是独立页面，ON_RESUME 不一定触发，这里也复查一次
        syncRoleState()
    }

    fun requestRole() {
        SmsRoleHelper.rememberCurrentAsPrevious(context)
        val intent = SmsRoleHelper.requestIntent(context)
        if (intent == null) {
            VirtualSmsRepository.pending().forEach {
                VirtualSmsRepository.upsert(it.copy(pendingWrite = false))
            }
            pendingCount = 0
            Toast.makeText(context, R.string.sms_role_unsupported, Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, R.string.sms_role_request_hint, Toast.LENGTH_LONG).show()
            roleLauncher.launch(intent)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) syncRoleState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun commit(address: String, body: String, incoming: Boolean, writeSystem: Boolean) {
        val target = address.trim()
        val text = body.trim()
        if (target.isEmpty() || text.isEmpty()) return

        val message = VirtualSms.create(target, text, incoming, writeSystem)
        VirtualSmsRepository.append(message)
        pendingCount = VirtualSmsRepository.pending().size

        if (!writeSystem) {
            Toast.makeText(context, R.string.sms_saved_local_only, Toast.LENGTH_SHORT).show()
            return
        }

        if (SmsRoleHelper.isDefaultSmsApp(context)) {
            val bodyForSystem = SmsMarker.decorate(context, text, SmsSettings.markerEnabled(context))
            val ok = VirtualSmsWriter.writeAndMark(context, message, bodyForSystem)
            pendingCount = VirtualSmsRepository.pending().size
            Toast.makeText(
                context,
                if (ok) R.string.sms_written_ok else R.string.sms_write_failed,
                Toast.LENGTH_SHORT
            ).show()
            if (ok) restorePromptVisible = true
        } else {
            requestRole()
        }
    }

    val selected = openAddress
    if (selected != null) {
        ThreadDetailScreen(
            address = selected,
            onBack = { openAddress = null },
            onSend = { body, incoming, writeSystem ->
                commit(selected, body, incoming, writeSystem)
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sms_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    composerAddress = ""
                    composerOpen = true
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.sms_action_new))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (roleHeld) {
                item { RoleBanner(onRestore = { SmsRestoreLauncher.launch(context) }) }
                if (!notificationsGranted) {
                    item {
                        NotificationWarningBanner(
                            onOpenSettings = { openNotificationSettings(context) }
                        )
                    }
                }
            } else if (pendingCount > 0) {
                item { PendingBanner(count = pendingCount, onRetry = { requestRole() }) }
            }

            if (threads.isEmpty()) {
                item { EmptyState() }
            } else {
                items(threads, key = { it.address }) { thread ->
                    ThreadRow(thread = thread, onClick = { openAddress = thread.address })
                }
            }
        }
    }

    if (composerOpen) {
        ComposerDialog(
            initialAddress = composerAddress,
            onDismiss = { composerOpen = false },
            onConfirm = { address, body, incoming, writeSystem ->
                composerOpen = false
                commit(address, body, incoming, writeSystem)
            }
        )
    }

    if (restorePromptVisible) {
        AlertDialog(
            onDismissRequest = { restorePromptVisible = false },
            title = { Text(stringResource(R.string.sms_restore_prompt_title)) },
            text = { Text(stringResource(R.string.sms_restore_prompt_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restorePromptVisible = false
                        SmsRestoreLauncher.launch(context)
                    }
                ) {
                    Text(stringResource(R.string.sms_banner_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { restorePromptVisible = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun RoleBanner(onRestore: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.sms_banner_active_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Text(
                text = stringResource(R.string.sms_banner_active_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(top = 8.dp)
            )
            TextButton(
                onClick = onRestore,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(stringResource(R.string.sms_banner_restore))
            }
        }
    }
}

@Composable
private fun PendingBanner(count: Int, onRetry: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.sms_banner_pending, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(onClick = onRetry, modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.sms_banner_pending_retry))
            }
        }
    }
}

@Composable
private fun NotificationWarningBanner(onOpenSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.sms_notif_warning_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = stringResource(R.string.sms_notif_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(top = 8.dp)
            )
            TextButton(
                onClick = onOpenSettings,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(stringResource(R.string.sms_notif_warning_action))
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Sms,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Text(
            text = stringResource(R.string.sms_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 20.dp)
        )
        Text(
            text = stringResource(R.string.sms_empty_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp)
        )
    }
}

@Composable
private fun ThreadRow(thread: VirtualSmsThread, onClick: () -> Unit) {
    val last = thread.last
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = avatarLetter(thread.address),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = thread.address,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (thread.messages.any { it.writtenToSystem }) {
                        Text(
                            text = stringResource(R.string.sms_synced_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = formatTime(last.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = last.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreadDetailScreen(
    address: String,
    onBack: () -> Unit,
    onSend: (String, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val threads by VirtualSmsRepository.threads.collectAsStateWithLifecycle()
    val messages = remember(threads, address) {
        threads.firstOrNull { it.address == address }?.messages.orEmpty()
    }
    var input by remember { mutableStateOf("") }
    var writeSystem by remember { mutableStateOf(SmsSettings.writeToSystemDefault(context)) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(address, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.sms_detail_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageBubble(message)
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.sms_toggle_write_system),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = writeSystem,
                            onCheckedChange = {
                                writeSystem = it
                                SmsSettings.setWriteToSystemDefault(context, it)
                            }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = { Text(stringResource(R.string.sms_field_body)) },
                            maxLines = 4,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (input.isNotBlank()) {
                                    onSend(input, false, writeSystem)
                                    input = ""
                                }
                            },
                            enabled = input.isNotBlank()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Sms,
                                contentDescription = stringResource(R.string.sms_action_send),
                                tint = if (input.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: VirtualSms) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.incoming) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (message.incoming) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.incoming) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.incoming) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (message.writtenToSystem) {
                        Text(
                            text = stringResource(R.string.sms_synced_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.incoming) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    } else if (message.pendingWrite) {
                        Text(
                            text = stringResource(R.string.sms_pending_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerDialog(
    initialAddress: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    var address by remember { mutableStateOf(initialAddress) }
    var body by remember { mutableStateOf("") }
    var incoming by remember { mutableStateOf(true) }
    var writeSystem by remember { mutableStateOf(SmsSettings.writeToSystemDefault(context)) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.sms_new_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.sms_field_address)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(stringResource(R.string.sms_field_body)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
                DirectionPicker(
                    incoming = incoming,
                    onSelect = { incoming = it },
                    modifier = Modifier.padding(top = 12.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sms_toggle_write_system),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.sms_toggle_write_system_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = writeSystem, onCheckedChange = { writeSystem = it })
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = { onConfirm(address, body, incoming, writeSystem) },
                        enabled = address.isNotBlank() && body.isNotBlank(),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(stringResource(R.string.sms_action_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectionPicker(
    incoming: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxWidth()) {
        DirectionChip(
            label = stringResource(R.string.sms_direction_incoming),
            selected = incoming,
            onClick = { onSelect(true) },
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        DirectionChip(
            label = stringResource(R.string.sms_direction_outgoing),
            selected = !incoming,
            onClick = { onSelect(false) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DirectionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

private fun avatarLetter(address: String): String {
    val trimmed = address.trim()
    if (trimmed.isEmpty()) return "#"
    return trimmed.take(1).uppercase(Locale.getDefault())
}

private fun formatTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val pattern = if (now - timestamp < 24 * 60 * 60 * 1000L) "HH:mm" else "MM-dd"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:${context.packageName}"))
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
