package com.upnp.fakeCall

enum class AlarmMessageMode {
    APP_VOICE_TTS,
    CUSTOM_AUDIO
}

enum class AlarmSpeakerDefault {
    EARPIECE,
    SPEAKER
}

data class AlarmModeItem(
    val id: Long,
    val callerName: String,
    val callerNumber: String,
    val hour: Int,
    val minute: Int,
    val repeatDays: Set<Int> = emptySet(),
    /** 指定日期（ISO-8601，如 2026-12-20）。非空表示“只在这一天响一次”，与 repeatDays 互斥。 */
    val oneShotDate: String = "",
    val messageMode: AlarmMessageMode = AlarmMessageMode.APP_VOICE_TTS,
    val ttsMessage: String = "",
    val repeatTtsMessage: Boolean = false,
    val customAudioUri: String = "",
    val customAudioName: String = "",
    val snoozeEnabled: Boolean = false,
    val snoozeMinutes: Int = 5,
    val speakerDefault: AlarmSpeakerDefault = AlarmSpeakerDefault.EARPIECE,
    val enabled: Boolean = true,
    val nextTriggerAtMillis: Long = 0L
)

data class AlarmModeDraft(
    val callerName: String,
    val callerNumber: String,
    val hour: Int,
    val minute: Int,
    val repeatDays: Set<Int>,
    /** 指定日期（ISO-8601）。非空即“只响这一次”，保存时会清空 repeatDays。 */
    val oneShotDate: String = "",
    val messageMode: AlarmMessageMode,
    val ttsMessage: String,
    val repeatTtsMessage: Boolean,
    val customAudioUri: String,
    val customAudioName: String,
    val snoozeEnabled: Boolean,
    val snoozeMinutes: Int,
    val speakerDefault: AlarmSpeakerDefault
)
