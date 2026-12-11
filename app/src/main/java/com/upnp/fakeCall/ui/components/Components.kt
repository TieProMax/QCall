package com.upnp.fakeCall.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.upnp.fakeCall.CallContact
import com.upnp.fakeCall.CallerInputMode
import com.upnp.fakeCall.CustomPreset
import com.upnp.fakeCall.FakeCallViewModel
import com.upnp.fakeCall.R
import com.upnp.fakeCall.ScheduleKind

fun <T> expressiveSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessLow
)

/**
 * 同心圆角体系：外 28 / 内嵌 22 / 次级 18 / 小件 14。
 * 卡片一律 28dp，内嵌元素逐级收窄，避免"父子同级圆角"的脏边。
 */
val ExpressiveCardShape = RoundedCornerShape(28.dp)
val ExpressiveAsymmetricShape = RoundedCornerShape(topStart = 36.dp, topEnd = 22.dp, bottomEnd = 36.dp, bottomStart = 22.dp)
val ExpressiveSoftShape = RoundedCornerShape(18.dp)
val ExpressiveInnerShape = RoundedCornerShape(22.dp)
val ExpressiveChipShape = RoundedCornerShape(14.dp)

/**
 * 玻璃卡：一层白面 + 顶部 1dp 亮棱 + 一层很轻的同色投影。
 *
 * 注意：这里刻意不用 backdrop-filter 那种真实模糊 —— Compose 只有 Android 12+
 * 才有 RenderEffect，minSdk 23 上会直接没有效果。用「亮棱 + 轻影」模拟玻璃厚度，
 * 在所有版本观感一致。
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = ExpressiveCardShape,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(20.dp),
    verticalSpacing: Dp = 16.dp,
    /** 不传就是白玻璃卡；传了就用它当底色 */
    containerColor: Color? = null,
    /** 主视觉卡用：薄荷→白的斜向渐变底，比整块实色薄荷更像"光从左上打过来" */
    brush: Brush? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isNight = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val edgeTop = if (isNight) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.95f)
    val edgeBottom = if (isNight) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.35f)
    val halo = MaterialTheme.colorScheme.primary.copy(alpha = if (isNight) 0.30f else 0.16f)

    Column(
        modifier = modifier
            .shadow(
                elevation = 5.dp,
                shape = shape,
                clip = false,
                ambientColor = halo,
                spotColor = halo
            )
            .clip(shape)
            .then(
                // background(Color) 与 background(Brush) 是两个重载，
                // 用 ?: 混着给会推成 Any，编译不过
                if (brush != null) {
                    Modifier.background(brush)
                } else {
                    Modifier.background(containerColor ?: MaterialTheme.colorScheme.surfaceContainerHigh)
                }
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(edgeTop, edgeBottom)),
                shape = shape
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content
    )
}

fun Modifier.bounceClick(
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = expressiveSpring(),
        label = "bounceScale"
    )

    val semanticsModifier = if (onClick != null) {
        Modifier.semantics(mergeDescendants = true) {
            role = Role.Button
            this.onClick {
                if (enabled) {
                    onClick()
                }
                true
            }
        }
    } else {
        Modifier
    }

    // 用 rememberUpdatedState 持有最新回调：onClick 每次重组都是新 lambda，
    // 若直接作为 pointerInput 的 key，会在手指已按下但未抬起时重启手势协程，
    // 导致这一次点击被丢弃——表现就是"有时候要点两次、有时候点不动"。
    val currentOnClick by rememberUpdatedState(onClick)
    val pointerModifier = if (enabled) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    try {
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            currentOnClick?.invoke()
                        }
                    } finally {
                        // 协程被取消时也要复位，否则控件会永久停在缩小态
                        pressed = false
                    }
                }
            }
        }
    } else {
        Modifier
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(pointerModifier)
        .then(semanticsModifier)
}

@Composable
fun AnimatedIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = ExpressiveSoftShape,
    backgroundColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    tint: Color = MaterialTheme.colorScheme.onSurface,
    isRinging: Boolean = false,
    isActive: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val rotation = remember { Animatable(0f) }
    val animatedBackgroundColor by animateColorAsState(
        targetValue = backgroundColor,
        animationSpec = expressiveSpring(),
        label = "iconBackgroundColor"
    )
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = expressiveSpring(),
        label = "iconTint"
    )
    val pulse by animateFloatAsState(
        targetValue = if (isActive || isRinging) 1.05f else 1f,
        animationSpec = expressiveSpring(),
        label = "iconPulse"
    )

    LaunchedEffect(isRinging) {
        if (isRinging) {
            while (isActive) {
                rotation.animateTo(16f, animationSpec = expressiveSpring())
                rotation.animateTo(-12f, animationSpec = expressiveSpring())
                rotation.animateTo(0f, animationSpec = expressiveSpring())
            }
        } else {
            rotation.animateTo(0f, animationSpec = expressiveSpring())
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(animatedBackgroundColor)
            .graphicsLayer {
                rotationZ = rotation.value
                scaleX = pulse
                scaleY = pulse
            }
            .bounceClick(enabled = onClick != null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = animatedTint
        )
    }
}

/**
 * 药丸分段器：底下一块浅槽，上面一块会滑的白药丸。
 *
 * 不用 M3 的 SegmentedButton —— 那个默认带描边和勾选图标，两个并排像两个按钮；
 * 这里要的是"一个控件里的两个状态"，靠滑块位移表达，不用颜色对立。
 */
@Composable
fun SegmentSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = options.size.coerceAtLeast(1)
    val outerShape = RoundedCornerShape(14.dp)
    val innerShape = RoundedCornerShape(11.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(outerShape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.62f))
    ) {
        val itemWidth = maxWidth / count
        val offset by animateDpAsState(
            targetValue = itemWidth * selectedIndex.coerceIn(0, count - 1),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "segmentOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = offset)
                .width(itemWidth)
                .height(52.dp)
                .padding(4.dp)
                // 选中滑块原来是白色：底槽本来就接近白，白药丸只靠一圈淡影区分，
                // 浅色模式下一眼看不出哪个是选中的。改成实色主色 + 同色柔光，
                // 与未选中的灰字拉开最大差距。
                .shadow(
                    elevation = 10.dp,
                    shape = innerShape,
                    clip = false,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                )
                .clip(innerShape)
                .background(MaterialTheme.colorScheme.primary)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(innerShape)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (index == selectedIndex) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (index == selectedIndex) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 圆角胶囊：时间预设用。选中是实色主色 + 同色柔光，未选是浅玻璃面。
 * 刻意不用 FilterChip —— 它自带 32dp 最小高度和内边距，六个排开会比卡片还高。
 */
@Composable
fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(999.dp)
    val container = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ExpressiveTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        // 填充式输入框：描边款在玻璃卡上会多出一圈灰线，和"卡片里再贴一张卡"一样脏
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f),
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent
        ),
        keyboardOptions = KeyboardOptions.Default.copy(imeAction = imeAction)
    )
}

@Composable
fun ExpressiveButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    maxLines: Int = 2,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    shape: Shape = RoundedCornerShape(22.dp)
) {
    val background by animateColorAsState(
        targetValue = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = expressiveSpring(),
        label = "expressiveButtonBackground"
    )
    val foreground by animateColorAsState(
        targetValue = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = expressiveSpring(),
        label = "expressiveButtonForeground"
    )
    // 主按钮自带同色柔光投影，按下时收回去 —— 这是"能按"的唯一视觉线索，
    // 不靠加深描边。禁用态不给影，避免看起来还能点。
    val halo = background.copy(alpha = 0.45f)

    Surface(
        modifier = modifier
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                clip = false,
                ambientColor = halo,
                spotColor = halo
            )
            .bounceClick(enabled = enabled, onClick = onClick),
        color = background,
        contentColor = foreground,
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .animateContentSize(animationSpec = expressiveSpring())
                .padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                AnimatedContent(
                    targetState = leadingIcon,
                    transitionSpec = {
                        fadeIn(animationSpec = expressiveSpring()) togetherWith fadeOut(animationSpec = expressiveSpring())
                    },
                    label = "expressiveButtonIcon"
                ) { icon ->
                    androidx.compose.material3.Icon(
                        imageVector = icon,
                        contentDescription = null
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    fadeIn(animationSpec = expressiveSpring()) togetherWith fadeOut(animationSpec = expressiveSpring())
                },
                label = "expressiveButtonLabel"
            ) { animatedLabel ->
                Text(
                    text = animatedLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = maxLines,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = ExpressiveCardShape,
    /** 右上角的当前状态（「立刻」「两种都行」这类），不传就不显示 */
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(modifier = modifier.fillMaxWidth(), shape = shape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                // 卡片标题不再用 displaySmall(30sp)：比页面大标题还大，
                // 一屏里出现两个"标题大件"会让层级失效
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }
        content()
    }
}

@Composable
fun CallerInputCard(
    callerInputMode: CallerInputMode,
    onCallerInputModeChange: (CallerInputMode) -> Unit,
    callerName: String,
    callerNumber: String,
    onCallerNameChange: (String) -> Unit,
    onCallerNumberChange: (String) -> Unit,
    selectedContact: CallContact?,
    pinnedContacts: List<CallContact>,
    recentContacts: List<CallContact>,
    onPickContact: () -> Unit,
    onSelectContact: (CallContact) -> Unit,
    onTogglePinned: (CallContact) -> Unit,
    onRemoveContact: (CallContact) -> Unit,
    isPrivateNumber: Boolean,
    onPrivateNumberChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // 删除前的二次确认。删的是 QCall 里这一格快捷方式，不是手机通讯录里的人，
    // 这件事必须在对话框里讲明白，否则用户会以为联系人被真删了。
    var pendingRemoval by remember { mutableStateOf<CallContact?>(null) }

    // 卡顶那一块是「这通电话打进来时会显示什么」的实时预览：
    // 手动模式跟两个输入框走，联系人模式跟选中的联系人走，私密号码定成「未知来电」。
    val heroName = when {
        callerInputMode == CallerInputMode.CONTACT ->
            selectedContact?.displayName.orEmpty().ifBlank { "\u2014" }

        isPrivateNumber -> stringResource(R.string.settings_preset_unknown_caller)
        else -> callerName.trim().ifBlank { "\u2014" }
    }
    val heroNumber = when {
        callerInputMode == CallerInputMode.CONTACT -> selectedContact?.phoneNumber.orEmpty()
        isPrivateNumber -> "\u00B7\u00B7\u00B7"
        else -> callerNumber.trim()
    }

    GlassCard(
        modifier = modifier,
        shape = ExpressiveCardShape,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalSpacing = 14.dp,
        // 主卡是全屏唯一一块带颜色倾向的卡片：白 → 薄荷，把"这是主角"讲清楚
        brush = Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.primaryContainer
            )
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val avatarShape = RoundedCornerShape(22.dp)
            val avatarHalo = Color(0xFF1E8E69)
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = avatarShape,
                        clip = false,
                        ambientColor = avatarHalo,
                        spotColor = avatarHalo
                    )
                    .clip(avatarShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF4FC79B), Color(0xFF1E8E69)))),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.Phone,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heroName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (heroNumber.isNotBlank()) {
                    Text(
                        text = heroNumber,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        SegmentSwitch(
            options = listOf(
                stringResource(R.string.caller_mode_manual),
                stringResource(R.string.caller_mode_contact)
            ),
            selectedIndex = if (callerInputMode == CallerInputMode.MANUAL) 0 else 1,
            onSelect = { index ->
                onCallerInputModeChange(
                    if (index == 0) CallerInputMode.MANUAL else CallerInputMode.CONTACT
                )
            }
        )

        if (callerInputMode == CallerInputMode.MANUAL) {
            ExpressiveTextField(
                value = if (isPrivateNumber) "" else callerName,
                onValueChange = onCallerNameChange,
                label = stringResource(R.string.label_caller_name),
                modifier = Modifier.fillMaxWidth(),
                imeAction = ImeAction.Next,
                enabled = !isPrivateNumber
            )
            ExpressiveTextField(
                value = if (isPrivateNumber) "" else callerNumber,
                onValueChange = onCallerNumberChange,
                label = stringResource(R.string.label_caller_number),
                modifier = Modifier.fillMaxWidth(),
                imeAction = ImeAction.Done,
                enabled = !isPrivateNumber
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = isPrivateNumber,
                        role = Role.Checkbox,
                        onValueChange = onPrivateNumberChange
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = isPrivateNumber, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.label_private_number),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = stringResource(R.string.hint_shown_on_incoming_call),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            ExpressiveButton(
                label = stringResource(R.string.action_select_contact),
                onClick = onPickContact,
                leadingIcon = Icons.Outlined.Person,
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )

            val availableRecent = recentContacts
                .filterNot { recent -> pinnedContacts.any { sameContact(it, recent) } }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val minCardWidth = 108.dp
                val spacing = 8.dp
                val columns = ((maxWidth + spacing) / (minCardWidth + spacing))
                    .toInt()
                    .coerceIn(1, 3)
                val recentLimit = if (pinnedContacts.isNotEmpty()) 1 else 3
                val recentLimited = availableRecent.takeLast(recentLimit)
                ContactSelectionGrid(
                    columns = columns,
                    selectedContact = selectedContact,
                    pinnedContacts = pinnedContacts,
                    recentContacts = recentLimited,
                    onSelect = onSelectContact,
                    onTogglePinned = onTogglePinned,
                    onRequestRemove = { pendingRemoval = it },
                    modifier = Modifier.animateContentSize(animationSpec = expressiveSpring())
                )
            }
        }

        pendingRemoval?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingRemoval = null },
                title = { Text(stringResource(R.string.contact_remove_title)) },
                text = {
                    Text(
                        stringResource(R.string.contact_remove_body, target.displayName)
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onRemoveContact(target)
                            pendingRemoval = null
                        }
                    ) {
                        Text(stringResource(R.string.action_remove))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRemoval = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun ContactSelectionGrid(
    columns: Int,
    selectedContact: CallContact?,
    pinnedContacts: List<CallContact>,
    recentContacts: List<CallContact>,
    onSelect: (CallContact) -> Unit,
    onTogglePinned: (CallContact) -> Unit,
    onRequestRemove: (CallContact) -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedContact == null && pinnedContacts.isEmpty() && recentContacts.isEmpty()) {
        return
    }

    val selectedHandledInGroups = selectedContact?.let { selected ->
        pinnedContacts.any { sameContact(it, selected) } ||
            recentContacts.any { sameContact(it, selected) }
    } ?: true
    val orphanSelectedContact = if (!selectedHandledInGroups) selectedContact else null

    val displayContacts = buildList {
        addAll(pinnedContacts)
        addAll(recentContacts)
        if (orphanSelectedContact != null) add(orphanSelectedContact)
    }
    val rows = displayContacts.chunked(columns)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowContacts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowContacts.forEach { contact ->
                    ContactChip(
                        contact = contact,
                        isSelected = selectedContact?.let { sameContact(it, contact) } == true,
                        isPinned = pinnedContacts.any { sameContact(it, contact) },
                        modifier = Modifier.weight(1f),
                        onSelect = onSelect,
                        onTogglePinned = onTogglePinned,
                        onRequestRemove = onRequestRemove
                    )
                }
                repeat(columns - rowContacts.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ContactChip(
    contact: CallContact,
    isSelected: Boolean,
    isPinned: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (CallContact) -> Unit,
    onTogglePinned: (CallContact) -> Unit,
    onRequestRemove: (CallContact) -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = expressiveSpring(),
        label = "contactCardColor"
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.98f,
        animationSpec = expressiveSpring(),
        label = "contactCardScale"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = if (isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        tonalElevation = if (isSelected) 2.dp else 1.dp,
        modifier = modifier
            .height(162.dp)
            .clip(RoundedCornerShape(22.dp))
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable { onSelect(contact) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 这里用 Box + clickable 而不是 IconButton：M3 的 IconButton 会强制把
                // 触控盒撑到 48dp，两个并排就是 96dp，比卡片内容区还宽，图标会被挤歪。
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onRequestRemove(contact) },
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_remove_contact),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onTogglePinned(contact) },
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = if (isPinned) {
                            Icons.Outlined.Star
                        } else {
                            Icons.Outlined.StarBorder
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (isPinned) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val avatarSize = when {
                    maxWidth < 90.dp -> 42.dp
                    maxWidth < 104.dp -> 48.dp
                    else -> if (isSelected) 58.dp else 52.dp
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ContactAvatar(
                        name = contact.displayName,
                        photoUri = contact.photoUri,
                        avatarBase64 = contact.avatarBase64,
                        size = avatarSize
                    )
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSelected) {
                        Text(
                            text = stringResource(R.string.selected_short),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    } else {
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactAvatar(
    name: String,
    photoUri: String,
    avatarBase64: String,
    size: Dp
) {
    val context = LocalContext.current
    val imageBitmap: ImageBitmap? = remember(avatarBase64, photoUri) {
        val fromBase64 = runCatching {
            if (avatarBase64.isBlank()) return@runCatching null
            val bytes = android.util.Base64.decode(avatarBase64, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
        if (fromBase64 != null) {
            fromBase64
        } else if (photoUri.isBlank()) {
            null
        } else {
            runCatching {
                val uri = Uri.parse(photoUri)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(size)
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initialsForName(name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

private fun initialsForName(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts.first().take(1).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

private fun sameContact(a: CallContact, b: CallContact): Boolean {
    return if (a.id > 0 && b.id > 0) a.id == b.id else a.phoneNumber == b.phoneNumber
}

/**
 * 时间卡：三档切换 —— 现在 / 等一会 / 指定时间。
 *
 * 之前是「一行大数字 + 六个胶囊铺成三列网格」：真机上六个胶囊换成两排，
 * 最容易误读的是「立刻」跟「1 分钟」并排放在一起，用户以为还得选一个才算数。
 * 现在把语义拆开：
 *  · 现在   = 立刻，点了就响，不需要选任何时长；
 *  · 等一会 = 一排可左右拖动的时间，默认落在最近的常用值；
 *  · 指定时间 = 进自定义面板（倒计时或指定几点）。
 */
@Composable
fun TimingSelectionCard(
    scheduleKind: ScheduleKind,
    selectedDelaySeconds: Int,
    currentHint: String,
    delayOptions: List<Int>,
    onDelaySelected: (Int) -> Unit,
    customTimeLabel: String,
    customTimeHelper: String,
    onOpenCustom: () -> Unit,
    customPresets: List<CustomPreset>,
    onCustomPresetSelected: (CustomPreset) -> Unit,
    onRemovePreset: (CustomPreset) -> Unit,
    formatPreset: (CustomPreset) -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    // 当前生效的是哪一档：自定义优先，其次看延时是不是 0
    val mode = when {
        scheduleKind != ScheduleKind.PRESET -> 2
        selectedDelaySeconds <= 0 -> 0
        else -> 1
    }

    SectionCard(
        title = stringResource(R.string.timing_title),
        hint = currentHint,
        modifier = modifier
    ) {
        SegmentSwitch(
            options = listOf(
                stringResource(R.string.timing_mode_now),
                stringResource(R.string.timing_mode_wait),
                stringResource(R.string.timing_mode_exact)
            ),
            selectedIndex = mode,
            onSelect = { index ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                when (index) {
                    0 -> onDelaySelected(0)
                    // 切到「等一会」时给一个非零的默认值，否则选中状态会立刻弹回「现在」，
                    // 看起来像点了没反应
                    1 -> if (mode != 1) onDelaySelected(delayOptions.firstOrNull { it > 0 } ?: 60)
                    else -> onOpenCustom()
                }
            }
        )

        when (mode) {
            0 -> Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = ExpressiveInnerShape
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedIcon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        shape = CircleShape,
                        backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.timing_now_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.timing_now_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 一排横向滚动：装不下就往左拖，不再折成两排
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    delayOptions.forEach { option ->
                        PillChip(
                            label = FakeCallViewModel.formatDelay(context, option),
                            selected = selectedDelaySeconds == option,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDelaySelected(option)
                            }
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.timing_swipe_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(onClick = onOpenCustom),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = ExpressiveInnerShape
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedIcon(
                        imageVector = Icons.Outlined.AccessTime,
                        contentDescription = null,
                        shape = CircleShape,
                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customTimeLabel,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = customTimeHelper,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedIcon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        size = 36.dp,
                        shape = ExpressiveSoftShape,
                        backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 保存过的预设跟「等一会」是同一类东西，只在那一档出现
        if (mode == 1 && customPresets.isNotEmpty()) {
            Text(
                text = stringResource(R.string.label_saved_presets),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                customPresets.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .bounceClick(onClick = { onCustomPresetSelected(preset) })
                            .padding(horizontal = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(formatPreset(preset), style = MaterialTheme.typography.labelLarge)
                            AnimatedIcon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_remove_preset),
                                size = 28.dp,
                                shape = CircleShape,
                                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = { onRemovePreset(preset) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioPreviewCard(
    modeLabel: String,
    audioLabel: String,
    helperText: String,
    previewUri: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val hasPreview = previewUri.isNotBlank()
    val hasSecondary = secondaryActionLabel != null && onSecondaryAction != null
    val accentContainerTarget = when {
        isPlaying -> MaterialTheme.colorScheme.primaryContainer
        hasPreview -> MaterialTheme.colorScheme.tertiaryContainer
        hasSecondary -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val accentContentTarget = when {
        isPlaying -> MaterialTheme.colorScheme.onPrimaryContainer
        hasPreview -> MaterialTheme.colorScheme.onTertiaryContainer
        hasSecondary -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val accentContainer by animateColorAsState(
        targetValue = accentContainerTarget,
        animationSpec = expressiveSpring(),
        label = "audioPreviewAccentContainer"
    )
    val accentContent by animateColorAsState(
        targetValue = accentContentTarget,
        animationSpec = expressiveSpring(),
        label = "audioPreviewAccentContent"
    )

    val stopPlayback: () -> Unit = {
        player?.run {
            runCatching { stop() }
            runCatching { release() }
        }
        player = null
        isPlaying = false
    }

    val startPlayback: () -> Unit = {
        if (previewUri.isNotBlank()) {
            val uri = runCatching { Uri.parse(previewUri) }.getOrNull()
            if (uri != null) {
                stopPlayback()
                val newPlayer = MediaPlayer()
                val started = runCatching {
                    newPlayer.setDataSource(context, uri)
                    newPlayer.prepare()
                    newPlayer.setOnCompletionListener {
                        isPlaying = false
                        runCatching { it.release() }
                        if (player === it) {
                            player = null
                        }
                    }
                    newPlayer.start()
                }.onFailure {
                    runCatching { newPlayer.release() }
                }.isSuccess
                if (started) {
                    player = newPlayer
                    isPlaying = true
                }
            }
        }
    }

    DisposableEffect(previewUri) {
        onDispose {
            stopPlayback()
        }
    }

    SectionCard(
        title = stringResource(R.string.audio_preview_title),
        modifier = modifier.animateContentSize(animationSpec = expressiveSpring())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = expressiveSpring()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedIcon(
                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = null,
                shape = CircleShape,
                backgroundColor = accentContainer,
                tint = accentContent,
                isActive = isPlaying
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(animationSpec = expressiveSpring())
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentContainer,
                    contentColor = accentContent,
                    tonalElevation = 1.dp
                ) {
                    AnimatedContent(
                        targetState = modeLabel,
                        transitionSpec = {
                            fadeIn(animationSpec = expressiveSpring()) togetherWith fadeOut(animationSpec = expressiveSpring())
                        },
                        label = "audioPreviewMode"
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                AnimatedContent(
                    targetState = audioLabel,
                    transitionSpec = {
                        fadeIn(animationSpec = expressiveSpring()) togetherWith fadeOut(animationSpec = expressiveSpring())
                    },
                    label = "audioPreviewLabel"
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                AnimatedContent(
                    targetState = helperText,
                    transitionSpec = {
                        fadeIn(animationSpec = expressiveSpring()) togetherWith fadeOut(animationSpec = expressiveSpring())
                    },
                    label = "audioPreviewHelper"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useVerticalButtons = maxWidth < 460.dp
            if (useVerticalButtons) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = expressiveSpring()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(
                        visible = hasPreview,
                        enter = fadeIn(animationSpec = expressiveSpring()) + expandVertically(animationSpec = expressiveSpring()),
                        exit = fadeOut(animationSpec = expressiveSpring()) + shrinkVertically(animationSpec = expressiveSpring())
                    ) {
                        ExpressiveButton(
                            label = if (isPlaying) stringResource(R.string.action_stop) else stringResource(R.string.action_play),
                            onClick = {
                                if (isPlaying) {
                                    stopPlayback()
                                } else {
                                    startPlayback()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = if (isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    ExpressiveButton(
                        label = primaryActionLabel,
                        onClick = {
                            stopPlayback()
                            onPrimaryAction()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = Icons.Outlined.Tune,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    AnimatedVisibility(
                        visible = hasSecondary,
                        enter = fadeIn(animationSpec = expressiveSpring()) + expandVertically(animationSpec = expressiveSpring()),
                        exit = fadeOut(animationSpec = expressiveSpring()) + shrinkVertically(animationSpec = expressiveSpring())
                    ) {
                        ExpressiveButton(
                            label = secondaryActionLabel.orEmpty(),
                            onClick = {
                                stopPlayback()
                                onSecondaryAction?.invoke()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = Icons.Outlined.Close,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = expressiveSpring()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(
                        modifier = Modifier.weight(1f),
                        visible = hasPreview,
                        enter = fadeIn(animationSpec = expressiveSpring()) + expandHorizontally(animationSpec = expressiveSpring()),
                        exit = fadeOut(animationSpec = expressiveSpring()) + shrinkHorizontally(animationSpec = expressiveSpring())
                    ) {
                        ExpressiveButton(
                            label = if (isPlaying) stringResource(R.string.action_stop) else stringResource(R.string.action_play),
                            onClick = {
                                if (isPlaying) {
                                    stopPlayback()
                                } else {
                                    startPlayback()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = if (isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    ExpressiveButton(
                        label = primaryActionLabel,
                        onClick = {
                            stopPlayback()
                            onPrimaryAction()
                        },
                        modifier = Modifier.weight(1f),
                        leadingIcon = Icons.Outlined.Tune,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    AnimatedVisibility(
                        modifier = Modifier.weight(1f),
                        visible = hasSecondary,
                        enter = fadeIn(animationSpec = expressiveSpring()) + expandHorizontally(animationSpec = expressiveSpring()),
                        exit = fadeOut(animationSpec = expressiveSpring()) + shrinkHorizontally(animationSpec = expressiveSpring())
                    ) {
                        ExpressiveButton(
                            label = secondaryActionLabel.orEmpty(),
                            onClick = {
                                stopPlayback()
                                onSecondaryAction?.invoke()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = Icons.Outlined.Close,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
