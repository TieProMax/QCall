package com.upnp.fakeCall.ui.components

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.upnp.fakeCall.QuickTriggerTile1Service
import com.upnp.fakeCall.R

/**
 * 「不用打开 App 也能触发」卡：通知栏磁贴 + 桌面快捷方式两条通路。
 *
 * 这里有一个必须说清楚的系统限制：**Android 没有查询「磁贴是否已被拖进通知栏」的接口**。
 * 唯一能做的是 Android 13+ 的 `requestAddTileService`，它会弹一个系统确认框，
 * 回调里告诉我们这一次有没有添加成功。所以：
 *  · 我们只把「回调说添加成功」这件事记到本地，之后显示「已添加」；
 *  · 没记录过就显示「去添加」，点一下弹系统确认框 —— 不编造状态。
 * 如果连「预设 1」都没配过，磁贴拖进通知栏也是灰的，这时整行改成引导去设置预设。
 */
@Composable
fun QuickTriggerCard(
    hasQuickPreset: Boolean,
    onOpenPresetSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var tileAdded by remember { mutableStateOf(prefs.getBoolean(KEY_TILE_ADDED, false)) }

    // hasQuickPreset 由外面按 uiState 传进来：磁贴 1 和桌面快捷方式都靠预设工作。
    // 之前是在这里 remember 里直接读 getPresetBySlot，用户去设置里配好预设再回来，
    // 组合没重建就会一直显示旧状态。

    SectionCard(
        title = stringResource(R.string.quick_card_title),
        hint = stringResource(R.string.quick_card_hint),
        modifier = modifier
    ) {
        TriggerRow(
            icon = Icons.Outlined.Notifications,
            title = stringResource(R.string.quick_tile_title),
            subtitle = stringResource(R.string.quick_tile_subtitle),
            action = when {
                !hasQuickPreset -> stringResource(R.string.quick_state_need_preset)
                tileAdded -> stringResource(R.string.quick_state_added)
                else -> stringResource(R.string.quick_action_add)
            },
            onClick = {
                if (!hasQuickPreset) {
                    onOpenPresetSettings()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestTile(context) { added ->
                        if (added) {
                            tileAdded = true
                            prefs.edit().putBoolean(KEY_TILE_ADDED, true).apply()
                        }
                    }
                } else {
                    // Android 12 及以下没有"请求添加磁贴"的公开接口，只能告诉用户路径
                    Toast.makeText(
                        context,
                        context.getString(R.string.quick_tile_toast_manual),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )

        TriggerRow(
            icon = Icons.Outlined.Add,
            title = stringResource(R.string.quick_shortcut_title),
            subtitle = stringResource(R.string.quick_shortcut_subtitle),
            action = if (hasQuickPreset) {
                stringResource(R.string.quick_state_ready)
            } else {
                stringResource(R.string.quick_state_need_preset)
            },
            onClick = {
                if (!hasQuickPreset) {
                    onOpenPresetSettings()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.quick_shortcut_toast),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }
}

@Composable
private fun TriggerRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    action: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedIcon(
            imageVector = icon,
            contentDescription = null,
            size = 40.dp,
            shape = CircleShape,
            backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = action,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

/**
 * Android 13+ 才会走到这里：系统会弹一个「添加 QCall 磁贴？」的确认框。
 * 用户点确认后回调 TILE_ADDED，点取消是 TILE_NOT_ADDED。
 */
private fun requestTile(context: Context, onResult: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val statusBar = context.getSystemService(StatusBarManager::class.java) ?: return
    val component = ComponentName(context, QuickTriggerTile1Service::class.java)
    runCatching {
        statusBar.requestAddTileService(
            component,
            context.getString(R.string.quick_tile_title),
            Icon.createWithResource(context, R.drawable.ic_quick_trigger_phone),
            context.mainExecutor
        ) { result ->
            // TILE_ADDED / TILE_ALREADY_ADDED 都算"现在确实在快捷面板里"
            onResult(
                result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                    result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
            )
        }
    }.onFailure {
        Toast.makeText(
            context,
            context.getString(R.string.quick_tile_toast_manual),
            Toast.LENGTH_LONG
        ).show()
    }
}

private const val PREFS_NAME = "qcall_quick_trigger"
private const val KEY_TILE_ADDED = "tile_added"
