package com.upnp.fakeCall

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 深浅色偏好：跟随系统 / 固定日光 / 固定夜色。
 *
 * 为什么在设置页里给手动开关：取色策略已经固定不跟随壁纸，深浅色如果再完全交给系统，
 * 用户想在夜里手动切一下就没入口。这里只做三选一，不引入自定义配色。
 *
 * 状态用 Compose 的 State，而不是让 Activity 读一次就不管：
 * 设置页改完立刻生效（MainActivity 里收集这个状态重算主题），不需要重启应用。
 */
enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

object ThemeModeSettings {
    private const val PREFS_NAME = "fake_call_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    /** 设置页写入、根主题读取；初值由 [init] 从磁盘载入 */
    var mode: ThemeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    fun init(context: Context) {
        mode = load(context)
    }

    fun set(context: Context, value: ThemeMode) {
        mode = value
        prefs(context).edit().putString(KEY_THEME_MODE, value.storageValue).apply()
    }

    fun load(context: Context): ThemeMode =
        ThemeMode.fromStorage(prefs(context).getString(KEY_THEME_MODE, null))

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
