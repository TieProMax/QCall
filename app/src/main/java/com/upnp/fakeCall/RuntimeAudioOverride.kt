package com.upnp.fakeCall

import android.content.Context

/**
 * 一次性的"运行时语音覆盖"设置。
 *
 * 定时触发/闹钟触发在真正拉起通话前，会把这次要用的音频写进 SharedPreferences，
 * 应用内模式（InAppCallSession）和系统通话模式（FakeConnection）读的是同一批 key，
 * 接完之后清掉，避免影响下一次普通来电。
 *
 * 早期版本这里还管理"快捷触发预设 / 通知栏磁贴 / 桌面快捷方式"，已在 3.3.0 整体移除。
 */
object RuntimeAudioOverride {
    private const val PREFS_NAME = "fake_call_prefs"
    private const val KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED = "runtime_audio_override_enabled"
    private const val KEY_RUNTIME_AUDIO_OVERRIDE_URI = "runtime_audio_override_uri"
    private const val KEY_RUNTIME_AUDIO_OVERRIDE_NAME = "runtime_audio_override_name"

    fun configureRuntimeAudioOverride(
        context: Context,
        runtimeAudioUri: String?,
        runtimeAudioName: String?
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (runtimeAudioUri.isNullOrBlank()) {
                putBoolean(KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED, false)
                remove(KEY_RUNTIME_AUDIO_OVERRIDE_URI)
                remove(KEY_RUNTIME_AUDIO_OVERRIDE_NAME)
            } else {
                putBoolean(KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED, true)
                putString(KEY_RUNTIME_AUDIO_OVERRIDE_URI, runtimeAudioUri)
                putString(KEY_RUNTIME_AUDIO_OVERRIDE_NAME, runtimeAudioName.orEmpty())
            }
        }.apply()
    }

    /**
     * 丢弃还没被消费的一次性设置。
     *
     * 用在“这次没能谈成”的路径上：触发失败，或触发时已有通话在进行（新的一通被忽略）。
     * 不清理的话，这批 key 会留到下一通普通来电，表现就是语音串了。
     * 清空逻辑统一走 [InAppRuntimeConfig.consume]，避免两处 key 列表走偏。
     */
    fun discardPending(context: Context) {
        InAppRuntimeConfig.consume(context.applicationContext)
    }
}
