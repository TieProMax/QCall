package com.upnp.fakeCall.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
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
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upnp.fakeCall.R
import com.upnp.fakeCall.sms.SmsNotifier
import com.upnp.fakeCall.sms.SmsRestoreLauncher
import com.upnp.fakeCall.sms.SmsRoleHelper
import com.upnp.fakeCall.sms.SmsSettings
import com.upnp.fakeCall.sms.VirtualSms
import com.upnp.fakeCall.sms.VirtualSmsRepository
import com.upnp.fakeCall.sms.VirtualSmsThread
import com.upnp.fakeCall.sms.VirtualSmsWriter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VirtualSmsScreen(
    onBack: () -> Unit,
    initialAddress: String = "",
    /** 从「拒接来电 → 快捷回复」进来的正文，原样填进输入框，不静默丢弃。 */
    initialBody: String = "",
    /** 底部「来电 / 闹钟 / 短信」切换条占掉的高度，FAB 和输入栏都要避开它。 */
    bottomBarInset: Dp = 0.dp
) {
    val context = LocalContext.current
    val threads by VirtualSmsRepository.threads.collectAsStateWithLifecycle()

    var roleHeld by remember { mutableStateOf(SmsRoleHelper.isDefaultSmsApp(context)) }
    var pendingCount by remember { mutableStateOf(VirtualSmsRepository.pending().size) }
    var notificationsGranted by remember { mutableStateOf(SmsNotifier.canPostNotifications(context)) }
    var openAddress by remember { mutableStateOf<String?>(null) }
    var composerOpen by remember { mutableStateOf(initialAddress.isNotBlank() || initialBody.isNotBlank()) }
    var composerAddress by remember { mutableStateOf(initialAddress) }
    var composerBody by remember { mutableStateOf(initialBody) }
    /** 待确认删除的整个会话；null 表示没有对话框。 */
    var deletingThread by remember { mutableStateOf<VirtualSmsThread?>(null) }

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
    var roleFailedVisible by remember { mutableStateOf(false) }
    var roleDiagnostics by remember { mutableStateOf<SmsRoleHelper.Diagnostics?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentLifecycle = lifecycleOwner.lifecycle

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

    fun performRoleRequest() {
        SmsRoleHelper.rememberCurrentAsPrevious(context)
        // 不再只走 RoleManager：定制 ROM 上它的请求页会被判定不合格后立刻关掉，
        // 用户看到的就是"什么都没弹"。这里按可用性依次尝试所有入口。
        val intents = SmsRoleHelper.requestIntents(context)
        if (intents.isEmpty()) {
            VirtualSmsRepository.pending().forEach {
                VirtualSmsRepository.upsert(it.copy(pendingWrite = false))
            }
            pendingCount = 0
            roleDiagnostics = SmsRoleHelper.diagnose(context)
            roleFailedVisible = true
            return
        }

        var launchedAny = false
        for (intent in intents) {
            val ok = runCatching { roleLauncher.launch(intent) }.isSuccess
            if (ok) {
                launchedAny = true
                break
            }
        }
        if (!launchedAny) {
            roleDiagnostics = SmsRoleHelper.diagnose(context)
            if (!SmsRoleHelper.openDefaultAppsSettings(context)) {
                roleFailedVisible = true
            }
            return
        }

        Toast.makeText(context, R.string.sms_role_request_hint, Toast.LENGTH_LONG).show()

        // 看门狗：900 毫秒后如果本界面依然处于前台（说明没有任何系统页面被拉起），
        // 而且角色还没拿到，就判定系统没响应，弹出带自检结果的兜底对话框。
        scope.launch {
            delay(900)
            val stillForeground = currentLifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)
            if (stillForeground &&
                !SmsRoleHelper.isDefaultSmsApp(context) &&
                !restorePromptVisible
            ) {
                roleDiagnostics = SmsRoleHelper.diagnose(context)
                roleFailedVisible = true
            }
        }
    }

    // 接管短信之前必须先拿到 RECEIVE_SMS / READ_SMS / SEND_SMS 这三个运行时权限。
    // 少了 RECEIVE_SMS，系统就不会把新短信投递给 QCall，用户在接管期间的验证码、
    // 银行通知会静默丢失——这比"写不进去"严重得多，所以宁可先拦住。
    var roleRequestApproved by remember { mutableStateOf(false) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.isNotEmpty() && result.values.all { it }) {
            roleRequestApproved = true
        } else {
            Toast.makeText(context, R.string.sms_permissions_denied, Toast.LENGTH_LONG).show()
        }
    }

    fun requestRole() {
        val missing = SmsRequiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            performRoleRequest()
        } else {
            smsPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(roleRequestApproved) {
        if (roleRequestApproved) {
            roleRequestApproved = false
            performRoleRequest()
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) syncRoleState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun commit(
        address: String,
        body: String,
        incoming: Boolean,
        writeSystem: Boolean,
        contactName: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) {
        val target = address.trim()
        val text = body.trim()
        if (target.isEmpty() || text.isEmpty()) return

        val message = VirtualSms.create(
            address = target,
            body = text,
            incoming = incoming,
            pendingWrite = writeSystem,
            contactName = contactName,
            timestamp = timestamp
        )
        VirtualSmsRepository.append(message)
        pendingCount = VirtualSmsRepository.pending().size

        if (!writeSystem) {
            Toast.makeText(context, R.string.sms_saved_local_only, Toast.LENGTH_SHORT).show()
            return
        }

        if (SmsRoleHelper.isDefaultSmsApp(context)) {
            val ok = VirtualSmsWriter.writeAndMark(context, message)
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

    /**
     * 修改一条已存在的虚拟短信：本地先改，系统库里能定位到就一起改。
     *
     * 收件还是发件在系统库里是由"存在哪张表"决定的（inbox / sent），update 改不了，
     * 所以一旦方向变了，必须删掉旧行再插一条新的，否则系统「信息」里的方向和 QCall
     * 里显示的对不上——用户会以为没改成功。
     */
    fun applyEdit(
        original: VirtualSms,
        body: String,
        incoming: Boolean,
        timestamp: Long
    ) {
        val text = body.trim()
        if (text.isEmpty()) return
        val updated = original.copy(
            body = text,
            incoming = incoming,
            timestamp = timestamp
        )

        if (!original.writtenToSystem) {
            VirtualSmsRepository.upsert(updated)
            Toast.makeText(context, R.string.sms_updated, Toast.LENGTH_SHORT).show()
            return
        }

        if (original.incoming != incoming) {
            val deleted = VirtualSmsWriter.deleteFromSystem(context, original)
            val newUri = if (deleted) VirtualSmsWriter.write(context, updated) else null
            if (newUri != null) {
                VirtualSmsRepository.markWritten(updated, newUri.toString())
                Toast.makeText(context, R.string.sms_updated, Toast.LENGTH_SHORT).show()
            } else {
                VirtualSmsRepository.upsert(updated)
                Toast.makeText(context, R.string.sms_system_untouched, Toast.LENGTH_LONG).show()
            }
            return
        }

        VirtualSmsRepository.upsert(updated)
        val synced = VirtualSmsWriter.updateInSystem(context, updated)
        Toast.makeText(
            context,
            if (synced) R.string.sms_updated else R.string.sms_system_untouched,
            Toast.LENGTH_LONG
        ).show()
    }

    /** 删除一条虚拟短信：系统库里那一条同步删掉（有 uri 且当前有权限才会成功）。 */
    fun applyDelete(message: VirtualSms) {
        VirtualSmsRepository.deleteMessage(message.id)
        pendingCount = VirtualSmsRepository.pending().size
        // 会话被删空了就退回列表，别让用户停在一个标题还在、内容全空的页面上
        if (VirtualSmsRepository.thread(message.address) == null) {
            openAddress = null
        }
        if (!message.writtenToSystem) {
            Toast.makeText(context, R.string.sms_deleted, Toast.LENGTH_SHORT).show()
            return
        }
        val removed = VirtualSmsWriter.deleteFromSystem(context, message)
        Toast.makeText(
            context,
            if (removed) R.string.sms_deleted else R.string.sms_system_untouched,
            Toast.LENGTH_LONG
        ).show()
    }

    /**
     * 删除整个会话：QCall 里这个号码的所有消息一起清掉，写进过系统的也逐条删。
     *
     * 逐条删而不是按地址批量删，是因为系统短信库里同一个号码可能有用户的真实短信——
     * 按 address 删会把真的也带走。这里只删"当初 insert 返回过 uri"的那些行。
     */
    fun applyDeleteThread(thread: VirtualSmsThread) {
        val systemRows = thread.messages.filter { it.writtenToSystem && it.systemUri != null }
        VirtualSmsRepository.deleteThread(thread.address)
        pendingCount = VirtualSmsRepository.pending().size
        if (openAddress == thread.address) openAddress = null

        if (systemRows.isEmpty()) {
            Toast.makeText(context, R.string.sms_deleted, Toast.LENGTH_SHORT).show()
            return
        }
        val removed = systemRows.count { VirtualSmsWriter.deleteFromSystem(context, it) }
        Toast.makeText(
            context,
            if (removed == systemRows.size) R.string.sms_deleted else R.string.sms_system_untouched,
            Toast.LENGTH_LONG
        ).show()
    }

    val selected = openAddress
    if (selected != null) {
        val selectedThread = threads.firstOrNull { it.address == selected }
        ThreadDetailScreen(
            address = selected,
            displayName = selectedThread?.displayName.orEmpty(),
            bottomBarInset = bottomBarInset,
            onBack = { openAddress = null },
            onSend = { body, incoming, writeSystem, timestamp ->
                commit(
                    address = selected,
                    body = body,
                    incoming = incoming,
                    writeSystem = writeSystem,
                    contactName = selectedThread?.displayName.orEmpty(),
                    timestamp = timestamp
                )
            },
            onEdit = { message, body, incoming, timestamp ->
                applyEdit(message, body, incoming, timestamp)
            },
            onDelete = { message -> applyDelete(message) }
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
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    // 96 是留给 FAB 的，额外再让出底部切换条的高度，最后一行才不会被压住
                    bottom = 96.dp + bottomBarInset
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
                    item {
                        PendingBanner(
                            count = pendingCount,
                            onRetry = { requestRole() },
                            onManual = {
                                roleDiagnostics = SmsRoleHelper.diagnose(context)
                                if (!SmsRoleHelper.openDefaultAppsSettings(context)) {
                                    roleFailedVisible = true
                                }
                            }
                        )
                    }
                }

                if (threads.isEmpty()) {
                    item { EmptyState() }
                } else {
                    items(threads, key = { it.address }) { thread ->
                        ThreadRow(
                            thread = thread,
                            onClick = { openAddress = thread.address },
                            onDelete = { deletingThread = thread }
                        )
                    }
                }
            }

            // FAB 自己定位，不交给 Scaffold：底部「来电 / 闹钟 / 短信」切换条是叠在
            // 本页之上的，交给 Scaffold 摆会贴到屏幕最底部被它盖住（v2.11 的问题）。
            FloatingActionButton(
                onClick = {
                    composerAddress = ""
                    composerBody = ""
                    composerOpen = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = bottomBarInset + 16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.sms_action_new))
            }
        }
    }

    if (composerOpen) {
        ComposerDialog(
            initialAddress = composerAddress,
            initialBody = composerBody,
            onDismiss = { composerOpen = false },
            onConfirm = { address, body, incoming, writeSystem, contactName, timestamp ->
                composerOpen = false
                commit(address, body, incoming, writeSystem, contactName, timestamp)
            }
        )
    }

    deletingThread?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingThread = null },
            title = { Text(stringResource(R.string.sms_delete_thread_title)) },
            text = {
                Text(
                    buildString {
                        append(
                            context.getString(
                                R.string.sms_delete_thread_body,
                                target.messages.size
                            )
                        )
                        if (target.messages.any { it.writtenToSystem }) {
                            append("\n\n")
                            append(stringResource(R.string.sms_delete_thread_body_system))
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val thread = target
                        deletingThread = null
                        applyDeleteThread(thread)
                    }
                ) {
                    Text(stringResource(R.string.sms_delete_thread_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingThread = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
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

    if (roleFailedVisible) {
        AlertDialog(
            onDismissRequest = { roleFailedVisible = false },
            title = { Text(stringResource(R.string.sms_role_failed_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.sms_role_failed_body))
                    val lines = buildDiagnosticLines(context, roleDiagnostics)
                    if (lines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.sms_diag_header),
                            style = MaterialTheme.typography.labelLarge
                        )
                        lines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        roleFailedVisible = false
                        SmsRoleHelper.openDefaultAppsSettings(context)
                    }
                ) {
                    Text(stringResource(R.string.sms_role_failed_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { roleFailedVisible = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

/**
 * 把资格自检结果拼成可读的几行。
 *
 * 显示这些是刻意的：当系统选择器里不列 QCall 时，只写"系统未响应"无法定位问题。
 * 逐项列出权限、短信入口、两个接收器和角色服务状态，用户截个图就能确定卡在哪。
 */
private fun buildDiagnosticLines(
    context: Context,
    diagnostics: SmsRoleHelper.Diagnostics?
): List<String> {
    if (diagnostics == null) return emptyList()
    val pass = context.getString(R.string.sms_diag_pass)
    val fail = context.getString(R.string.sms_diag_fail)
    val permissionValue = if (diagnostics.missingPermissions.isEmpty()) {
        pass
    } else {
        diagnostics.missingPermissions.joinToString(", ") { it.substringAfterLast('.') }
    }
    return listOf(
        context.getString(R.string.sms_diag_permissions, permissionValue),
        context.getString(R.string.sms_diag_entry, if (diagnostics.handlesSmsUri) pass else fail),
        context.getString(R.string.sms_diag_receiver, if (diagnostics.hasDeliverReceiver) pass else fail),
        context.getString(R.string.sms_diag_mms, if (diagnostics.hasWapPushReceiver) pass else fail),
        context.getString(R.string.sms_diag_respond, if (diagnostics.hasRespondService) pass else fail),
        context.getString(R.string.sms_diag_role, if (diagnostics.roleAvailable) pass else fail)
    )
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
private fun PendingBanner(count: Int, onRetry: () -> Unit, onManual: () -> Unit) {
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
            Row(modifier = Modifier.padding(top = 4.dp)) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.sms_banner_pending_retry))
                }
                TextButton(onClick = onManual) {
                    Text(stringResource(R.string.sms_banner_pending_manual))
                }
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
private fun ThreadRow(thread: VirtualSmsThread, onClick: () -> Unit, onDelete: () -> Unit) {
    val last = thread.last
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = avatarLetter(thread.displayName.ifBlank { thread.address }),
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
                    if (thread.displayName.isNotBlank()) {
                        Text(
                            text = thread.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = thread.address,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    } else {
                        Text(
                            text = thread.address,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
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
                    // 同样避开 IconButton 的 48dp 最小触控盒，否则列表行会被撑高、时间被挤
                    Box {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { menuOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.sms_action_more),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sms_delete_thread_action)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                }
                            )
                        }
                    }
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
    displayName: String,
    bottomBarInset: Dp,
    onBack: () -> Unit,
    onSend: (String, Boolean, Boolean, Long) -> Unit,
    onEdit: (VirtualSms, String, Boolean, Long) -> Unit,
    onDelete: (VirtualSms) -> Unit
) {
    val context = LocalContext.current
    val threads by VirtualSmsRepository.threads.collectAsStateWithLifecycle()
    val messages = remember(threads, address) {
        threads.firstOrNull { it.address == address }?.messages.orEmpty()
    }
    var input by remember { mutableStateOf("") }
    /** 0 表示用当前时间；大于 0 表示本次发送要用用户选的自定义时间。 */
    var draftTime by remember { mutableStateOf(0L) }
    var editing by remember { mutableStateOf<VirtualSms?>(null) }
    var deleting by remember { mutableStateOf<VirtualSms?>(null) }
    val listState = rememberLazyListState()
    // 键盘弹起时底部切换条被键盘挡住，这时候不需要再让出它的高度
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = displayName.ifBlank { address },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (displayName.isBlank()) {
                                stringResource(R.string.sms_detail_subtitle)
                            } else {
                                address
                            },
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
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(bottom = if (imeVisible) 0.dp else bottomBarInset)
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
                    MessageBubble(
                        message = message,
                        onEdit = { editing = message },
                        onDelete = { deleting = message }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (draftTime > 0L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Event,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.sms_draft_time_hint, formatDateTime(draftTime)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = { draftTime = 0L }) {
                                Text(stringResource(R.string.sms_time_now))
                            }
                        }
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
                                pickDateTime(
                                    context,
                                    if (draftTime > 0L) draftTime else System.currentTimeMillis()
                                ) { picked -> draftTime = picked }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Event,
                                contentDescription = stringResource(R.string.sms_time_pick),
                                tint = if (draftTime > 0L) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (input.isNotBlank()) {
                                    // 是否写进系统「信息」只看设置里的默认开关（在写短信对话框里改），
                                    // 这里不再额外摆一个重复的开关。
                                    onSend(
                                        input,
                                        false,
                                        SmsSettings.writeToSystemDefault(context),
                                        if (draftTime > 0L) draftTime else System.currentTimeMillis()
                                    )
                                    input = ""
                                    draftTime = 0L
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

    // 修改：复用新建对话框，号码只读（改号码等于把消息搬到另一个会话，容易误操作）
    editing?.let { target ->
        ComposerDialog(
            initialAddress = target.address,
            initialBody = target.body,
            initialIncoming = target.incoming,
            initialTime = target.timestamp,
            editing = true,
            onDismiss = { editing = null },
            onConfirm = { _, body, incoming, _, _, timestamp ->
                editing = null
                onEdit(target, body, incoming, timestamp)
            }
        )
    }

    // 删除：二次确认，避免长按菜单误触
    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.sms_delete_title)) },
            text = {
                Text(
                    if (target.writtenToSystem) {
                        stringResource(R.string.sms_delete_body_system)
                    } else {
                        stringResource(R.string.sms_delete_body)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleting = null
                        onDelete(target)
                    }
                ) {
                    Text(stringResource(R.string.sms_action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: VirtualSms,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.incoming) Arrangement.Start else Arrangement.End
    ) {
        Box {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (message.incoming) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menuOpen = true }
                    )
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
            // 长按气泡弹出的操作菜单。放在 Box 里是为了贴着气泡展开，不是屏幕底部那种
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sms_action_edit)) },
                    onClick = {
                        menuOpen = false
                        onEdit()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sms_action_delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun ComposerDialog(
    initialAddress: String,
    initialBody: String = "",
    initialIncoming: Boolean = true,
    initialTime: Long = System.currentTimeMillis(),
    editing: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean, Boolean, String, Long) -> Unit
) {
    val context = LocalContext.current
    var address by remember { mutableStateOf(initialAddress) }
    var body by remember { mutableStateOf(initialBody) }
    var incoming by remember { mutableStateOf(initialIncoming) }
    var time by remember { mutableStateOf(initialTime) }
    var writeSystem by remember { mutableStateOf(SmsSettings.writeToSystemDefault(context)) }
    var contactName by remember { mutableStateOf("") }
    var pickedNumber by remember { mutableStateOf("") }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (uri != null) {
            val picked = readContactOf(context, uri)
            if (picked != null) {
                address = picked.second
                pickedNumber = picked.second
                contactName = picked.first
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching {
                pickContactLauncher.launch(
                    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                )
            }.onFailure {
                Toast.makeText(context, R.string.sms_pick_contact_failed, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(
                context,
                R.string.sms_contact_permission_denied,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun openContactPicker() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching {
                pickContactLauncher.launch(
                    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                )
            }.onFailure {
                Toast.makeText(context, R.string.sms_pick_contact_failed, Toast.LENGTH_SHORT).show()
            }
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(
                        if (editing) R.string.sms_edit_title else R.string.sms_new_title
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { newValue ->
                        address = newValue
                        // 手改了号码就不再认为它还属于刚才选的那个人
                        if (newValue != pickedNumber) contactName = ""
                    },
                    label = { Text(stringResource(R.string.sms_field_address)) },
                    singleLine = true,
                    // 改号码等于把这条消息搬去另一个会话，编辑模式下锁住，避免误操作
                    enabled = !editing,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    trailingIcon = if (editing) {
                        null
                    } else {
                        {
                            IconButton(onClick = { openContactPicker() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Contacts,
                                    contentDescription = stringResource(R.string.sms_pick_contact)
                                )
                            }
                        }
                    },
                    supportingText = if (contactName.isNotBlank()) {
                        { Text(stringResource(R.string.sms_pick_contact_picked, contactName)) }
                    } else {
                        null
                    },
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
                TimeRow(
                    time = time,
                    onChange = { time = it },
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (!editing) {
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
                        Switch(
                            checked = writeSystem,
                            onCheckedChange = {
                                writeSystem = it
                                // 这是全应用里唯一能改"默认写入系统"的地方了，必须记住，
                                // 否则关掉会话页那个开关之后用户就再也改不回来。
                                SmsSettings.setWriteToSystemDefault(context, it)
                            }
                        )
                    }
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
                        onClick = {
                            onConfirm(address, body, incoming, writeSystem, contactName, time)
                        },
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
private fun TimeRow(
    time: Long,
    onChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sms_field_time),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onChange(System.currentTimeMillis()) }) {
                Text(stringResource(R.string.sms_time_now))
            }
        }
        OutlinedButton(
            onClick = { pickDateTime(context, time, onChange) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Event,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.sms_time_pick),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 8.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = formatDateTime(time),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * 选时间：先日期再时刻，两级系统对话框。
 *
 * 用系统自带的 DatePickerDialog / TimePickerDialog 而不是 Compose 的实验组件，
 * 一是这些对话框自带 35 种语言的本地化，二是低版本 ROM 上更稳。
 * 日期必须先 clear() 再设年月日，否则当前是 31 号而选了 2 月会溢出到 3 月。
 */
private fun pickDateTime(context: Context, current: Long, onPicked: (Long) -> Unit) {
    val base = Calendar.getInstance().apply { timeInMillis = current }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val picked = Calendar.getInstance().apply {
                clear()
                set(year, month, day, 0, 0, 0)
            }
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    picked.set(Calendar.HOUR_OF_DAY, hour)
                    picked.set(Calendar.MINUTE, minute)
                    onPicked(picked.timeInMillis)
                },
                base.get(Calendar.HOUR_OF_DAY),
                base.get(Calendar.MINUTE),
                true
            ).show()
        },
        base.get(Calendar.YEAR),
        base.get(Calendar.MONTH),
        base.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun formatDateTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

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

/**
 * 成为默认短信应用必须持有的运行时权限。
 *
 * 这五个是官方「成为默认短信应用」文档列出的完整集合，少一个都可能让系统判定
 * 应用不具备资格，从而在默认应用列表里不出现、或者请求框被直接跳过。
 * 缺 RECEIVE_SMS 更严重：系统不会把 SMS_DELIVER 投递给我们，接管期间的真实短信
 * 会被静默丢掉；缺 SEND_SMS 则无法在通知里直接回复。
 */
private val SmsRequiredPermissions = SmsRoleHelper.RequiredPermissions

/**
 * 从系统通讯录选择器返回的 uri 里取出「人名 + 号码」。
 *
 * 只读 Phone.NUMBER / DISPLAY_NAME 两列，不碰邮箱、头像、备注；查询失败
 * （比如用户在弹窗里取消了读通讯录权限）返回 null，调用方保持原号码不动。
 */
private fun readContactOf(context: Context, uri: Uri): Pair<String, String>? = runCatching {
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
    )
    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val number = if (numberIndex >= 0) cursor.getString(numberIndex).orEmpty() else ""
        val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
        if (number.isBlank()) null else name to number
    }
}.getOrNull()

private fun avatarLetter(address: String): String {

    val trimmed = address.trim()
    if (trimmed.isEmpty()) return "#"
    return trimmed.take(1).uppercase(Locale.getDefault())
}

private fun formatTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val sameDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        .format(Date(timestamp)) == SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(now))
    // 时间可以由用户自选，可能是几天前甚至几个月前，所以跨天时把日期一起显示出来，
    // 只写"07-12"会让用户以为不知道具体几点
    val pattern = if (sameDay) "HH:mm" else "MM-dd HH:mm"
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
