package com.upnp.fakeCall.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upnp.fakeCall.AppLocale
import com.upnp.fakeCall.R
import java.util.Locale

/** 从任意 Context 向上找到宿主 Activity。 */
fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (true) {
        if (ctx is Activity) return ctx
        ctx = (ctx as? ContextWrapper)?.baseContext ?: return null
    }
}

/**
 * 应用语言选择弹窗。选中后立即应用：
 * Android 13+ 由系统重建界面，低版本手动 recreate。
 */
@Composable
fun LanguagePickerDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentTag = AppLocale.currentTag(context)
    val systemLanguage = Locale.getDefault().getDisplayName(Locale.getDefault())

    fun apply(tag: String) {
        AppLocale.setTag(context, tag)
        onDismiss()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            context.findActivity()?.recreate()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language_title)) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    LanguageRow(
                        title = stringResource(R.string.language_follow_system),
                        subtitle = systemLanguage,
                        selected = currentTag.isBlank(),
                        onClick = { apply(AppLocale.FOLLOW_SYSTEM) }
                    )
                }
                items(AppLocale.supportedTags) { tag ->
                    val selfName = AppLocale.displayName(tag)
                    val englishName = AppLocale.displayNameEnglish(tag)
                    LanguageRow(
                        title = selfName,
                        subtitle = if (englishName.equals(selfName, ignoreCase = true)) null else englishName,
                        selected = currentTag == tag,
                        onClick = { apply(tag) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun LanguageRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** 当前语言的可读标签，用于设置页/引导页展示。 */
@Composable
fun currentLanguageLabel(): String {
    val context = LocalContext.current
    val tag = AppLocale.currentTag(context)
    if (tag.isBlank()) {
        return stringResource(R.string.language_follow_system_suffix, Locale.getDefault().getDisplayName(Locale.getDefault()))
    }
    val self = AppLocale.displayName(tag)
    return self.ifBlank { tag }
}
