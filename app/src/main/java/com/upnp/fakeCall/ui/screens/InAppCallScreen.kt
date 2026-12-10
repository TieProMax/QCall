package com.upnp.fakeCall.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import com.upnp.fakeCall.InAppCallState
import com.upnp.fakeCall.R

private val AnswerGreen = Color(0xFF2FBF71)
private val DeclineRed = Color(0xFFE5484D)
private val CallScreenSurface = Color(0x33FFFFFF)

/**
 * 全屏来电界面。
 *
 * 视觉上刻意不跟 QCall 的应用主题走：各家系统的来电界面都是"壁纸模糊 + 压暗 + 白字 +
 * 两个大圆按钮"，跟着这套共同规则走，在任何品牌手机上都不违和；反之照某一家复刻，
 * 换主题/升系统就错位。
 */
@Composable
fun InAppCallScreen(
    state: InAppCallState,
    wallpaper: ImageBitmap?,
    onAnswer: () -> Unit,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101214))
    ) {
        val width = maxWidth
        val height = maxHeight
        // 按屏宽算尺寸：小屏不显小、大屏不显小气，也不用给每个品牌写一套固定 dp。
        val avatarSize = (width * 0.30f).coerceIn(88.dp, 132.dp)
        val actionSize = (width * 0.215f).coerceIn(62.dp, 86.dp)
        val actionGap = (width * 0.26f).coerceIn(72.dp, 168.dp)
        val horizontalPadding = 24.dp
        // 系统字号被调到超大的时候压一压，否则名字会顶掉按钮；正常字号完全跟随系统。
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
        val nameSize = (36f / fontScale).sp
        val numberSize = (19f / fontScale).sp

        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(28.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xB3000000),
                        0.45f to Color(0x80000000),
                        1f to Color(0xD9000000)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = horizontalPadding, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 顶部：状态。留出足够空间，缩小屏也不会把头像挤到工具栏下面。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((height * 0.12f).coerceIn(56.dp, 120.dp)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = if (state.answered) {
                        formatCallDuration(state.elapsedMillis)
                    } else {
                        stringResource(R.string.inapp_call_incoming)
                    },
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 15.sp,
                    letterSpacing = 1.2.sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            CallerAvatar(
                state = state,
                size = avatarSize
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = state.displayName.ifBlank { stringResource(R.string.notification_unknown_caller) },
                color = Color.White,
                fontSize = nameSize,
                fontWeight = FontWeight.Light,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(lineHeight = nameSize * 1.15f)
            )
            if (!state.anonymous && state.callerNumber.isNotBlank() &&
                state.callerNumber != state.displayName
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.callerNumber,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = numberSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.answered) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.inapp_call_ongoing),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(1.25f))

            // 底部：来电时两颗大按钮，通话中三颗（静音/免提/挂断）。
            //
            // 三颗按钮必须用 weight 平分槽位、直径再按槽位压缩：以前每颗写死 1.5 倍直径的宽度，
            // 三颗加起来超过屏幕可用宽度，Compose 不会等比缩小，只会把最后那颗（挂断）
            // 压成一条竖线——这就是"挂断按钮太小"的真正原因。
            if (state.answered) {
                val gap = 6.dp
                val slotWidth = ((width - horizontalPadding * 2 - gap * 2) / 3).coerceAtLeast(0.dp)
                // 挂断是这一屏最该好按的按钮，给它更大的直径；另两颗按屏宽比例走。
                val hangUpSize = minOf(actionSize * 1.18f, slotWidth * 0.98f)
                val secondarySize = minOf(actionSize, slotWidth * 0.84f)
                val bandHeight = hangUpSize

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = (height * 0.04f).coerceIn(16.dp, 56.dp)),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.Top
                ) {
                    CallActionButton(
                        modifier = Modifier.weight(1f),
                        size = secondarySize,
                        bandHeight = bandHeight,
                        container = if (state.muted) Color.White else CallScreenSurface,
                        icon = if (state.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        iconTint = if (state.muted) Color(0xFF101214) else Color.White,
                        label = stringResource(R.string.inapp_call_mute),
                        onClick = onToggleMute
                    )
                    CallActionButton(
                        modifier = Modifier.weight(1f),
                        size = secondarySize,
                        bandHeight = bandHeight,
                        container = if (state.speakerOn) Color.White else CallScreenSurface,
                        icon = if (state.speakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        iconTint = if (state.speakerOn) Color(0xFF101214) else Color.White,
                        label = stringResource(R.string.inapp_call_speaker),
                        onClick = onToggleSpeaker
                    )
                    CallActionButton(
                        modifier = Modifier.weight(1f),
                        size = hangUpSize,
                        bandHeight = bandHeight,
                        container = DeclineRed,
                        icon = Icons.Rounded.CallEnd,
                        iconTint = Color.White,
                        label = stringResource(R.string.inapp_call_hang_up),
                        onClick = onHangUp
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = (height * 0.06f).coerceIn(24.dp, 88.dp)),
                    horizontalArrangement = Arrangement.spacedBy(actionGap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Top
                ) {
                    CallActionButton(
                        modifier = Modifier.weight(1f),
                        size = actionSize,
                        bandHeight = actionSize,
                        container = DeclineRed,
                        icon = Icons.Rounded.CallEnd,
                        iconTint = Color.White,
                        label = stringResource(R.string.inapp_call_decline),
                        onClick = onHangUp
                    )
                    CallActionButton(
                        modifier = Modifier.weight(1f),
                        size = actionSize,
                        bandHeight = actionSize,
                        container = AnswerGreen,
                        icon = Icons.Rounded.Call,
                        iconTint = Color.White,
                        label = stringResource(R.string.inapp_call_answer),
                        onClick = onAnswer
                    )
                }
            }
        }
    }
}

@Composable
private fun CallerAvatar(
    state: InAppCallState,
    size: Dp
) {
    val initial = remember(state.displayName) {
        val name = state.displayName.trim()
        if (name.isEmpty() || state.anonymous) "" else name.take(1).uppercase()
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0x59FFFFFF), Color(0x2EFFFFFF))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (initial.isNotEmpty()) {
            Text(
                text = initial,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Light
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(size * 0.46f)
            )
        }
    }
}

@Composable
private fun CallActionButton(
    modifier: Modifier = Modifier,
    size: Dp,
    bandHeight: Dp,
    container: Color,
    icon: ImageVector,
    iconTint: Color,
    label: String,
    onClick: () -> Unit
) {
    // 直径永远不超过分给自己的槽位宽度，屏幕再窄也只会一起变小，不会把按钮压成一条线。
    BoxWithConstraints(modifier = modifier) {
        val diameter = minOf(size, maxWidth)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // 用一个等高的"带子"包住圆按钮：三颗直径不同时，下面的文字标签也能对齐一行。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bandHeight),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(diameter)
                        .clip(CircleShape)
                        .background(container)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick
                        )
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(diameter * 0.42f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatCallDuration(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
