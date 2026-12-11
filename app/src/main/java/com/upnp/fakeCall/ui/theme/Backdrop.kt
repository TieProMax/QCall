package com.upnp.fakeCall.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * 应用底场：一层竖直渐变 + 四角彩色柔光。
 *
 * 为什么要它：原来整屏是单一纯色（surfaceContainerLowest），卡片浮不上去，
 * 只能靠描边区分层次，看起来像"一堆表格"。加一层极低对比的彩色光晕之后，
 * 白色卡片自然浮起来，观感才接近玻璃。
 *
 * 性能：全部是 drawRect / drawCircle 的基础绘制，没有模糊位图、
 * 不申请 RenderEffect，minSdk 23 上同样生效，滚动时不掉帧。
 */
@Composable
fun Modifier.appBackdrop(): Modifier {
    val backdrop = MaterialTheme.colorScheme.background
    val isNight = backdrop.luminance() < 0.5f

    val top = if (isNight) NightBackdropTop else DayBackdropTop
    val bottom = if (isNight) NightBackdropBottom else DayBackdropBottom

    // 光晕强度：暗色下压到一半，否则深底上会糊成一片
    val glow = if (isNight) 0.5f else 1f

    val sky = MaterialTheme.colorScheme.secondary
    val amber = MaterialTheme.colorScheme.tertiary
    val mint = MaterialTheme.colorScheme.primary
    val lilac = Lilac400

    return this.drawBehind {
        val w = size.width
        val h = size.height

        drawRect(brush = Brush.verticalGradient(listOf(top, bottom)))

        // 左上 · 蓝
        drawCircle(
            brush = Brush.radialGradient(
                listOf(sky.copy(alpha = 0.24f * glow), Color.Transparent)
            ),
            center = Offset(w * 0.10f, h * 0.05f),
            radius = w * 0.78f
        )
        // 右上 · 琥珀
        drawCircle(
            brush = Brush.radialGradient(
                listOf(amber.copy(alpha = 0.18f * glow), Color.Transparent)
            ),
            center = Offset(w * 0.94f, h * 0.13f),
            radius = w * 0.70f
        )
        // 左下 · 薄荷
        drawCircle(
            brush = Brush.radialGradient(
                listOf(mint.copy(alpha = 0.20f * glow), Color.Transparent)
            ),
            center = Offset(w * 0.06f, h * 0.92f),
            radius = w * 0.76f
        )
        // 右下 · 藕荷
        drawCircle(
            brush = Brush.radialGradient(
                listOf(lilac.copy(alpha = 0.18f * glow), Color.Transparent)
            ),
            center = Offset(w * 0.96f, h * 0.88f),
            radius = w * 0.68f
        )
    }
}
