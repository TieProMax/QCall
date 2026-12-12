package com.upnp.fakeCall.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.upnp.fakeCall.R
import com.upnp.fakeCall.ReleaseInfo
import com.upnp.fakeCall.UpdateChecker
import com.upnp.fakeCall.UpdateInstaller
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

/**
 * 更新弹窗：应用内直接下载，同时保留「去官网下载」这条路。
 *
 * 为什么两条路都要留：
 * 1. 应用内下载走 api.github.com 拿到的浏览器直链（objects.githubusercontent.com），
 *    国内部分网络会卡住；这时用户不该被困在一个转圈的进度条里；
 * 2. 有些版本只传了源码没传 APK，apkUrl 为空，那就只剩官网一条路，必须能点。
 *
 * 安装仍然要点系统安装器上的「安装」—— 这是 Android 8.0 起的安全边界，
 * 应用无权静默安装，这里只负责把下载、校验、跳转做到位。
 */
@Composable
fun UpdateDownloadDialog(
    release: ReleaseInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 全部按版本号 remember：换一版就重置，上一版的进度不会带过来
    var downloading by remember(release.tagName) { mutableStateOf(false) }
    var probing by remember(release.tagName) { mutableStateOf(false) }
    var sourceLabel by remember(release.tagName) { mutableStateOf<String?>(null) }
    var progress by remember(release.tagName) { mutableStateOf(0f) }
    var readyApk by remember(release.tagName) { mutableStateOf<File?>(null) }
    var failedNetwork by remember(release.tagName) { mutableStateOf(false) }
    var failedIntegrity by remember(release.tagName) { mutableStateOf(false) }
    var downloadJob by remember(release.tagName) { mutableStateOf<Job?>(null) }
    // 下载完成时还没授予「安装未知应用」权限：先跳授权页，回来后自动接着弹安装器
    var pendingAutoInstall by remember(release.tagName) { mutableStateOf(false) }

    val openSite: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // 拉起安装器。auto=true 表示由下载完成/授权返回自动触发，此时若还缺权限就先去授权页，
    // 并记下 pendingAutoInstall；用户从授权页返回时由下面的 LifecycleEventEffect 接力。
    // 手动点击（auto=false）也走同一逻辑，作为兜底。
    val tryInstall: (File, Boolean) -> Unit = { file, auto ->
        if (UpdateInstaller.canInstallPackages(context)) {
            pendingAutoInstall = false
            runCatching { UpdateInstaller.installApk(context, file) }
                .onFailure {
                    // 部分厂商 ROM 会拦安装器，退到授权页让用户先允许
                    pendingAutoInstall = auto
                    UpdateInstaller.openInstallPermissionSettings(context)
                }
        } else {
            pendingAutoInstall = auto
            UpdateInstaller.openInstallPermissionSettings(context)
        }
    }

    val beginDownload: () -> Unit = {
        val url = release.apkUrl
        if (url == null) {
            // 这一版没有安装包资产，直接去官网，不能假装能下
            openSite()
        } else {
            downloading = true
            probing = true
            progress = 0f
            sourceLabel = null
            failedNetwork = false
            failedIntegrity = false
            downloadJob = scope.launch {
                // 先测速再下：Gitee 和 GitHub 各下一小段，按实测吞吐排序。
                // 这一步只花几百 KB，比让用户卡在一条连不通的线路上强得多。
                val ordered = runCatching {
                    UpdateChecker().orderMirrorsBySpeed(release)
                }.getOrElse { emptyList() }
                probing = false

                if (ordered.isEmpty()) {
                    downloading = false
                    failedNetwork = true
                    return@launch
                }

                val target = UpdateInstaller.apkFileFor(context, release.tagName)
                var lastResult: Result<File>? = null
                var usedLabel: String? = null
                // 按速度从快到慢依次尝试：快的那条中途断了，就换另一条重来
                for (mirror in ordered) {
                    progress = 0f
                    sourceLabel = mirror.label
                    val result = UpdateInstaller.download(
                        url = mirror.apkUrl,
                        target = target,
                        expectedSize = release.apkSizeBytes
                    ) { done, total ->
                        progress = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f
                    }
                    lastResult = result
                    if (result.isSuccess) {
                        usedLabel = mirror.label
                        break
                    }
                }
                downloading = false
                sourceLabel = usedLabel

                val finalResult = lastResult
                if (finalResult == null) {
                    failedNetwork = true
                } else {
                    finalResult.onSuccess { file ->
                        // 包名 + 签名都对得上才允许装：来源被换过就到此为止
                        if (UpdateInstaller.isGenuineBuild(context, file)) {
                            UpdateInstaller.cleanOldApks(context, file)
                            readyApk = file
                            // 下载并校验通过后直接拉起系统安装器，省掉手动点「安装」那一步。
                            tryInstall(file, true)
                        } else {
                            runCatching { file.delete() }
                            failedIntegrity = true
                        }
                    }.onFailure {
                        failedNetwork = true
                    }
                }
            }
        }
    }

    val install: () -> Unit = {
        readyApk?.let { tryInstall(it, false) }
    }

    // 用户从「安装未知应用」授权页返回后，若还有待安装任务就自动接着弹安装器。
    // 系统安装器本身返回（用户取消或装完）不设这个标记，因此不会重复弹。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (pendingAutoInstall) {
            readyApk?.let { tryInstall(it, true) }
        }
    }

    val closing: () -> Unit = {
        downloadJob?.cancel()
        downloadJob = null
        downloading = false
        readyApk = null
        onDismiss()
    }

    Dialog(
        onDismissRequest = { if (!downloading) closing() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(44.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_update_available_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = release.tagName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val notes = summarizeNotes(release.notes)
                if (notes.isNotBlank() && readyApk == null) {
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 96.dp)
                            .verticalScroll(rememberScrollState())
                    )
                } else if (readyApk == null) {
                    Text(
                        text = stringResource(R.string.dialog_update_available_text, release.tagName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when {
                    // 测速阶段只有一两秒，但必须给个明确文案，否则用户看到转圈会以为卡住了
                    probing -> Text(
                        text = stringResource(R.string.update_probing_sources),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    downloading -> {
                        if (progress >= 0f) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                            Text(
                                // 百分比不需要翻译，省掉一条 36 语种的词条
                                text = "${(progress * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            // 服务端没给总长度时用不确定进度条，不显示假百分比
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                        }
                        // 告诉用户当前走的是哪条线路，出问题时可对照
                        val label = sourceLabel
                        if (!label.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.update_source_label, label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    failedIntegrity -> Text(
                        text = stringResource(R.string.update_package_invalid),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )

                    failedNetwork -> Text(
                        text = stringResource(R.string.update_download_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )

                    readyApk != null -> Text(
                        text = stringResource(R.string.update_ready_to_install),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 主按钮：下载 → 安装 → 重试；只传了源码的版本直接变「去官网下载」
                ExpressiveButton(
                    label = when {
                        downloading -> stringResource(R.string.action_cancel)
                        readyApk != null -> stringResource(R.string.action_install_update)
                        release.apkUrl == null -> stringResource(R.string.action_open_download_page)
                        else -> stringResource(R.string.action_update_now)
                    },
                    onClick = {
                        when {
                            downloading -> closing()
                            readyApk != null -> install()
                            release.apkUrl == null -> openSite()
                            else -> beginDownload()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = when {
                        readyApk != null -> Icons.Outlined.Download
                        downloading -> null
                        else -> Icons.Outlined.Download
                    }
                )

                // 备用通道：官网 / Releases 页。应用内下载卡住时这就是出口
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = openSite,
                        enabled = !downloading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.width(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_open_download_page),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = closing,
                        enabled = !downloading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.action_later))
                    }
                }
            }
        }
    }
}

/**
 * Release 正文是 Markdown，直接铺进弹窗会看到一堆 ### 和 -。
 * 这里只取前几行有信息量的，去掉标记符号，够用户判断"要不要升"就行。
 */
private fun summarizeNotes(body: String): String {
    if (body.isBlank()) return ""
    return body.lineSequence()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { line ->
            line.removePrefix("###").removePrefix("##").removePrefix("#")
                .removePrefix("-").removePrefix("*").trim()
        }
        .filter { it.isNotBlank() && !it.startsWith("![") && !it.startsWith("<") }
        .take(6)
        .joinToString("\n")
}
