package com.upnp.fakeCall.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * 亮色方案。
 *
 * 关键：surfaceTint 必须等于 surface 本身，否则 Material3 的 tonalElevation
 * 会把每张卡片往主色（薄荷绿）方向染色，一叠卡片就全泛绿了。
 */
private val DayColors = lightColorScheme(
    primary = Mint400,
    onPrimary = Color.White,
    primaryContainer = Mint100,
    onPrimaryContainer = Mint900,
    inversePrimary = MintNightDeep,

    secondary = Sky400,
    onSecondary = Color.White,
    secondaryContainer = Sky100,
    onSecondaryContainer = Sky900,

    tertiary = Amber400,
    onTertiary = Color.White,
    tertiaryContainer = Amber100,
    onTertiaryContainer = Amber900,

    background = DayBackdropTop,
    onBackground = Ink900,

    surface = Color(0xFFFCFDFE),
    onSurface = Ink900,
    surfaceVariant = Color(0xFFEAF1F6),
    onSurfaceVariant = Ink700,
    // 关掉 tonal 染色：卡片颜色完全由组件自己决定
    surfaceTint = Color(0xFFFCFDFE),

    inverseSurface = Color(0xFF222E3A),
    inverseOnSurface = Color(0xFFF2F7FA),

    error = Rose400,
    onError = Color.White,
    errorContainer = Rose100,
    onErrorContainer = Rose900,

    outline = Color(0xFFC9D6E0),
    outlineVariant = Color(0xFFE2EAF0),
    scrim = Color.Black,

    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE7EDF2),
    surfaceContainerLowest = Color(0xFFF3F7FA),
    surfaceContainerLow = Color(0xFFF8FBFC),
    surfaceContainer = Color(0xFFFAFCFE),
    // 卡片：纯白，靠底场光晕和阴影浮起来
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White
)

/**
 * 暗色方案。
 *
 * 卡片刻意用比底场亮一档的冷灰，不用纯黑 —— 纯黑卡片在深底上看不出边界。
 */
private val NightColors = darkColorScheme(
    primary = MintNight,
    onPrimary = Color(0xFF06281E),
    primaryContainer = Color(0xFF17392E),
    onPrimaryContainer = Color(0xFFA8E6CC),
    inversePrimary = Mint600,

    secondary = Sky400,
    onSecondary = Color(0xFF06263A),
    secondaryContainer = Color(0xFF17303F),
    onSecondaryContainer = Color(0xFFC3DFF0),

    tertiary = Amber400,
    onTertiary = Color(0xFF2F1D05),
    tertiaryContainer = Color(0xFF3A2A12),
    onTertiaryContainer = Color(0xFFF5D9B2),

    background = NightBackdropTop,
    onBackground = InkNight,

    surface = Color(0xFF131A21),
    onSurface = InkNight,
    surfaceVariant = Color(0xFF222D38),
    onSurfaceVariant = InkNightDim,
    surfaceTint = Color(0xFF131A21),

    inverseSurface = Color(0xFFEEF3F7),
    inverseOnSurface = Color(0xFF16202B),

    error = Color(0xFFEF6F6B),
    onError = Color(0xFF3A0908),
    errorContainer = Color(0xFF4A1614),
    onErrorContainer = Color(0xFFFBD5D3),

    outline = Color(0xFF3C4A58),
    outlineVariant = Color(0xFF2A3541),
    scrim = Color.Black,

    surfaceBright = Color(0xFF33404D),
    surfaceDim = Color(0xFF0D1319),
    surfaceContainerLowest = Color(0xFF0D1319),
    surfaceContainerLow = Color(0xFF172029),
    surfaceContainer = Color(0xFF1B242E),
    surfaceContainerHigh = Color(0xFF212C37),
    surfaceContainerHighest = Color(0xFF27333F)
)

/**
 * 同心圆角：外大内小，Android 上卡片与内嵌元素的圆角必须逐级收窄，
 * 同级圆角会显得"嵌套不干净"。28 / 22 / 18 / 14 是这套体系的固定档。
 */
private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FakecallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // 默认关闭取色跟随：否则 Android 12+ 会拿用户壁纸取色，
    // 同一版 App 在不同手机上主色完全不同，统一设计无从谈起。
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> NightColors
        else -> DayColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ExpressiveShapes,
        content = content
    )
}
