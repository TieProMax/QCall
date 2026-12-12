package com.upnp.fakeCall

import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 应用内来电的界面状态。活在进程里，Service 写、Activity 读，
 * 这样界面被销毁重建（旋转、返回后重新打开）也不会丢通话状态。
 */
data class InAppCallState(
    val active: Boolean = false,
    val callerName: String = "",
    val callerNumber: String = "",
    val anonymous: Boolean = false,
    val answered: Boolean = false,
    val muted: Boolean = false,
    val speakerOn: Boolean = false,
    val answeredAtMillis: Long = 0L,
    val nowMillis: Long = 0L
) {
    val displayName: String
        get() = when {
            anonymous -> ""
            callerName.isNotBlank() -> callerName
            else -> callerNumber
        }

    val elapsedMillis: Long
        get() = if (answered && answeredAtMillis > 0L) {
            (nowMillis - answeredAtMillis).coerceAtLeast(0L)
        } else {
            0L
        }
}

object InAppCallSession {
    private val _state = MutableStateFlow(InAppCallState())
    val state: StateFlow<InAppCallState> = _state.asStateFlow()

    /** 由 InAppCallService 注册，界面只负责发命令。 */
    internal var commandHandler: CommandHandler? = null

    fun current(): InAppCallState = _state.value

    internal fun publish(block: (InAppCallState) -> InAppCallState) {
        _state.update(block)
    }

    internal fun reset() {
        _state.value = InAppCallState()
    }

    fun answer() = commandHandler?.onAnswer()

    fun hangUp() = commandHandler?.onHangUp()

    fun toggleMute() = commandHandler?.onToggleMute()

    fun toggleSpeaker() = commandHandler?.onToggleSpeaker()

    internal interface CommandHandler {
        fun onAnswer()
        fun onHangUp()
        fun onToggleMute()
        fun onToggleSpeaker()
    }
}

/**
 * 闹钟模式/快捷开关在触发前会把"本次专用"的语音设置写进 SharedPreferences，
 * 由连接层读取后清空。应用内模式必须消费同一批 key，否则这些一次性设置会留到下次，
 * 甚至串到系统模式的来电里。
 */
internal data class InAppRuntimeConfig(
    val useTts: Boolean = false,
    val ttsMessage: String = "",
    val repeatTts: Boolean = false,
    val customAudioUri: String = "",
    val speakerDefault: AlarmSpeakerDefault = AlarmSpeakerDefault.EARPIECE
) {
    companion object {
        private const val PREFS_NAME = "fake_call_prefs"
        private const val KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED = "runtime_audio_override_enabled"
        private const val KEY_RUNTIME_AUDIO_OVERRIDE_URI = "runtime_audio_override_uri"
        private const val KEY_RUNTIME_AUDIO_OVERRIDE_NAME = "runtime_audio_override_name"
        private const val KEY_RUNTIME_MESSAGE_MODE = "runtime_message_mode"
        private const val KEY_RUNTIME_TTS_MESSAGE = "runtime_tts_message"
        private const val KEY_RUNTIME_REPEAT_TTS_MESSAGE = "runtime_repeat_tts_message"
        private const val KEY_RUNTIME_SPEAKER_DEFAULT = "runtime_speaker_default"
        private const val KEY_RUNTIME_SNOOZE_ENABLED = "runtime_snooze_enabled"
        private const val KEY_RUNTIME_SNOOZE_MINUTES = "runtime_snooze_minutes"
        private const val KEY_RUNTIME_SNOOZE_ALARM_ID = "runtime_snooze_alarm_id"
        private const val KEY_RUNTIME_SNOOZE_CALLER_NAME = "runtime_snooze_caller_name"
        private const val KEY_RUNTIME_SNOOZE_CALLER_NUMBER = "runtime_snooze_caller_number"
        private const val KEY_RUNTIME_SNOOZE_PROVIDER_NAME = "runtime_snooze_provider_name"
        private const val RUNTIME_MESSAGE_MODE_TTS = "tts"

        fun consume(context: Context): InAppRuntimeConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hasAudioOverride = prefs.getBoolean(KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED, false)
            val customAudioUri = if (hasAudioOverride) {
                prefs.getString(KEY_RUNTIME_AUDIO_OVERRIDE_URI, "").orEmpty()
            } else {
                ""
            }
            val useTts = prefs.getString(KEY_RUNTIME_MESSAGE_MODE, "").orEmpty() == RUNTIME_MESSAGE_MODE_TTS
            val ttsMessage = prefs.getString(KEY_RUNTIME_TTS_MESSAGE, "").orEmpty()
            val repeatTts = prefs.getBoolean(KEY_RUNTIME_REPEAT_TTS_MESSAGE, false)
            val speakerDefault = runCatching {
                AlarmSpeakerDefault.valueOf(
                    prefs.getString(KEY_RUNTIME_SPEAKER_DEFAULT, AlarmSpeakerDefault.EARPIECE.name).orEmpty()
                )
            }.getOrDefault(AlarmSpeakerDefault.EARPIECE)

            prefs.edit()
                .putBoolean(KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED, false)
                .remove(KEY_RUNTIME_AUDIO_OVERRIDE_URI)
                .remove(KEY_RUNTIME_AUDIO_OVERRIDE_NAME)
                .remove(KEY_RUNTIME_MESSAGE_MODE)
                .remove(KEY_RUNTIME_TTS_MESSAGE)
                .remove(KEY_RUNTIME_REPEAT_TTS_MESSAGE)
                .remove(KEY_RUNTIME_SPEAKER_DEFAULT)
                .remove(KEY_RUNTIME_SNOOZE_ENABLED)
                .remove(KEY_RUNTIME_SNOOZE_MINUTES)
                .remove(KEY_RUNTIME_SNOOZE_ALARM_ID)
                .remove(KEY_RUNTIME_SNOOZE_CALLER_NAME)
                .remove(KEY_RUNTIME_SNOOZE_CALLER_NUMBER)
                .remove(KEY_RUNTIME_SNOOZE_PROVIDER_NAME)
                .apply()

            return InAppRuntimeConfig(
                useTts = useTts,
                ttsMessage = ttsMessage,
                repeatTts = repeatTts,
                customAudioUri = customAudioUri,
                speakerDefault = speakerDefault
            )
        }
    }
}

/** 接听后播什么：设置里的"应答语音"档位，与系统模式共用同一份偏好。 */
internal sealed interface AnswerPlayback {
    data object Silent : AnswerPlayback

    data class Audio(val uri: Uri) : AnswerPlayback
}

internal object AnswerPlaybackResolver {
    private const val PREFS_NAME = "fake_call_prefs"
    private const val KEY_ANSWER_AUDIO_MODE = "answer_audio_mode"
    private const val KEY_AUDIO_URI = "audio_uri"

    fun resolve(context: Context): AnswerPlayback {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString(KEY_ANSWER_AUDIO_MODE, "").orEmpty()
        val uriString = prefs.getString(KEY_AUDIO_URI, "").orEmpty()

        // mode 为空只可能是旧版本残留（升级前没写过这个键），按“有没有选过文件”推断。
        // 只要已经是明确的静音档，就不能再因为还留着的 URI 播出声来——
        // 用户从「音频文件」切回「静音」时，URI 是有意保留的（方便切回去），不能当成“还在播”。
        val effectiveMode = if (mode.isBlank()) {
            if (uriString.isNotBlank()) AnswerAudioMode.AUDIO_FILE.name else AnswerAudioMode.SILENT.name
        } else {
            mode
        }
        return when (effectiveMode) {
            AnswerAudioMode.AUDIO_FILE.name -> {
                val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                if (uri != null && uriString.isNotBlank()) AnswerPlayback.Audio(uri) else AnswerPlayback.Silent
            }

            else -> AnswerPlayback.Silent
        }
    }

    fun voiceAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
}
