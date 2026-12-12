package com.upnp.fakeCall.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.upnp.fakeCall.AnswerAudioMode
import com.upnp.fakeCall.R

/**
 * 「接通后音频」选择框：静音 / 音频文件 / 自定义按键(IVR) 三个选项。
 * 主页音频卡与设置页共用这一套，保证两处看到的内容和交互完全一致。
 *
 * 主页直接弹出这个框，不再先跳进设置页——用户点「选择音频」要的就是这一步。
 */
@Composable
fun AnswerAudioPickerDialog(
    currentMode: AnswerAudioMode,
    selectedAudioName: String,
    hasAudioFile: Boolean,
    onSelectSilent: () -> Unit,
    onSelectFileMode: () -> Unit,
    onPickFile: () -> Unit,
    onSelectCustomIvr: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_answer_audio_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PickerOption(
                    title = stringResource(R.string.settings_answer_audio_mode_silent_title),
                    subtitle = stringResource(R.string.settings_answer_audio_mode_silent_subtitle),
                    icon = Icons.AutoMirrored.Outlined.VolumeOff,
                    selected = currentMode == AnswerAudioMode.SILENT,
                    onClick = onSelectSilent
                )
                PickerOption(
                    title = stringResource(R.string.settings_answer_audio_mode_file_title),
                    subtitle = if (!hasAudioFile) {
                        stringResource(R.string.settings_answer_audio_mode_file_missing)
                    } else {
                        stringResource(R.string.settings_answer_audio_mode_file_subtitle, selectedAudioName)
                    },
                    icon = Icons.Outlined.MusicNote,
                    selected = currentMode == AnswerAudioMode.AUDIO_FILE,
                    onClick = onSelectFileMode
                )
                PickerOption(
                    title = stringResource(R.string.settings_answer_audio_mode_custom_ivr_title),
                    subtitle = stringResource(R.string.settings_answer_audio_mode_custom_ivr_subtitle),
                    icon = Icons.Outlined.Settings,
                    selected = currentMode == AnswerAudioMode.CUSTOM_IVR,
                    onClick = onSelectCustomIvr
                )
                if (currentMode == AnswerAudioMode.AUDIO_FILE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onPickFile, modifier = Modifier.bounceClick()) {
                            Text(stringResource(R.string.settings_answer_audio_choose_file))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.bounceClick()) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun PickerOption(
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
            Icon(imageVector = icon, contentDescription = null, tint = contentColor)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = contentColor)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.78f)
                )
            }
            if (selected) {
                Icon(imageVector = Icons.Outlined.CheckCircle, contentDescription = null, tint = contentColor)
            }
        }
    }
}
