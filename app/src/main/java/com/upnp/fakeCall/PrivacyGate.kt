package com.upnp.fakeCall

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * 首次启动的隐私政策同意弹窗。
 * 应用市场审核要求：在用户明确同意隐私政策之前，应用不得执行任何联网或敏感行为。
 * 同意状态只存本地；两个版本（direct/store）都启用，行为一致。
 * 「不同意」= 直接退出应用，不提供"仅浏览"模式（审核硬性要求二选一）。
 */
private const val PRIVACY_PREFS = "privacy_consent"
private const val PRIVACY_KEY_AGREED = "agreed_v1"
/** 完整隐私政策页（GitHub Pages，浏览器打开，不消耗应用自身网络权限） */
const val PRIVACY_POLICY_URL = "https://tiepromax.github.io/QCall/"

@Composable
fun PrivacyGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE) }
    var agreed by remember { mutableStateOf(prefs.getBoolean(PRIVACY_KEY_AGREED, false)) }

    if (agreed) {
        content()
        return
    }

    AlertDialog(
        onDismissRequest = { /* 强制二选一，不允许点外部或返回键关闭 */ },
        title = { Text(stringResource(R.string.privacy_dialog_title)) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(stringResource(R.string.privacy_dialog_body))
                Text(
                    stringResource(R.string.privacy_dialog_link),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    modifier = androidx.compose.ui.Modifier
                        .padding(top = 8.dp)
                        .clickable {
                            // 打开完整隐私政策供阅读（浏览器，不需要应用自身 INTERNET 权限）
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                            )
                        }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.edit().putBoolean(PRIVACY_KEY_AGREED, true).apply()
                agreed = true
            }) {
                Text(stringResource(R.string.privacy_dialog_agree))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                (context as? Activity)?.exitWithoutConsent()
            }) {
                Text(stringResource(R.string.privacy_dialog_disagree))
            }
        }
    )
}

/** 「不同意」退出的辅助（放在扩展里避免 PrivacyGate 顶部到处引用 Activity） */
fun Activity.exitWithoutConsent() {
    finishAffinity()
}
