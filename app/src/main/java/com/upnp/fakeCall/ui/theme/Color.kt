package com.upnp.fakeCall.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * QCall 品牌色板 —— App Craft Pro V3.0（液态光学）落地版。
 *
 * 设计原则：
 * 1. 墨色三级文字，不用纯黑，避免在浅色玻璃底上发灰；
 * 2. 一个主色（薄荷绿）+ 三个辅助点缀色，二八配色，主色只出现在「主行动」上；
 * 3. 深浅两套底场都带轻微冷调，卡片浮在上面才像玻璃而不是纸片。
 *
 * 这里的色值同时是 drawable / 通知图标 / 通话界面降级配色的唯一来源，
 * 不要在别处再写死十六进制颜色。
 */

// ---------- 墨色文字（深 → 浅） ----------
val Ink900 = Color(0xFF16202B)
val Ink700 = Color(0xFF46586A)
val Ink500 = Color(0xFF7E8F9E)

// ---------- 主色：薄荷绿 ----------
val Mint400 = Color(0xFF2FB98A)
val Mint600 = Color(0xFF1E8E69)
val Mint100 = Color(0xFFD9F2E7)
val Mint900 = Color(0xFF0E5A42)

// ---------- 辅助点缀 ----------
val Sky400 = Color(0xFF5FA8DB)
val Sky100 = Color(0xFFDCEBF7)
val Sky900 = Color(0xFF12496E)

val Amber400 = Color(0xFFD99A4E)
val Amber100 = Color(0xFFFAEDD9)
val Amber900 = Color(0xFF5C3708)

val Lilac400 = Color(0xFF9C97CE)
val Lilac100 = Color(0xFFEAE8F6)
val Lilac900 = Color(0xFF3B3663)

val Rose400 = Color(0xFFDE5B57)
val Rose100 = Color(0xFFFBE0DE)
val Rose900 = Color(0xFF7A2320)

// ---------- 亮色底场（柔光：顶部偏白、底部偏冷灰） ----------
val DayBackdropTop = Color(0xFFF7FAFC)
val DayBackdropBottom = Color(0xFFEDF2F6)

// ---------- 暗色底场 ----------
val NightBackdropTop = Color(0xFF131A21)
val NightBackdropBottom = Color(0xFF0D1319)

// ---------- 暗色下的墨色 ----------
val InkNight = Color(0xFFEEF3F7)
val InkNightDim = Color(0xFFAFBECB)
val InkNightFaint = Color(0xFF7C8C9A)

// ---------- 暗色主色（提亮，保证在深底上对比够） ----------
val MintNight = Color(0xFF38C894)
val MintNightDeep = Color(0xFF5BD8AB)
