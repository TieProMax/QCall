package com.upnp.fakeCall

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.media.ToneGenerator
import android.telecom.CallAudioState
import android.telecom.Connection
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.TelecomManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telephony.PhoneNumberUtils
import android.util.Log
import com.upnp.fakeCall.ivr.IvrConfigStore
import com.upnp.fakeCall.ivr.IvrStateMachine
import java.util.Locale

class FakeConnection(
    private val context: Context,
    private val callerName: String,
    private val callerNumber: String,
    private val ringTimeoutSeconds: Int
) : Connection() {

    private var mediaPlayer: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val audioManager: AudioManager = context.getSystemService(AudioManager::class.java)
    private val ivrStore = IvrConfigStore()
    private var ivrStateMachine: IvrStateMachine? = null
    private var ivrAudioAttributes: AudioAttributes? = null
    private var ttsEngine: TextToSpeech? = null
    private var pendingTtsRequest: TtsRequest? = null
    private var repeatingTtsMessage: String? = null
    private val runtimeOverrides: RuntimeOverrides = consumeRuntimeOverrides()
    private val ringTimeoutHandler = Handler(Looper.getMainLooper())
    private val ringTimeoutRunnable = Runnable {
        if (!wasAnswered) {
            disconnectWithCause(DisconnectCause.MISSED)
        }
    }
    private var wasAnswered = false
    private var snoozeTriggered = false
    private val isEmergencyNumber = PhoneNumberUtils.isEmergencyNumber(callerNumber)
    private val callAddress = Uri.fromParts(PhoneAccount.SCHEME_TEL, callerNumber, null)

    init {
        val displayName = callerName.ifBlank { callerNumber }
        val isPrivateNumber = context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PRIVATE_NUMBER, false)
        if (isPrivateNumber) {
            setAddress(Uri.EMPTY, TelecomManager.PRESENTATION_RESTRICTED)
            setCallerDisplayName("", TelecomManager.PRESENTATION_RESTRICTED)
        } else {
            setAddress(callAddress, TelecomManager.PRESENTATION_ALLOWED)
            setCallerDisplayName(displayName, TelecomManager.PRESENTATION_ALLOWED)
        }
        setConnectionCapabilities(CAPABILITY_MUTE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setAudioModeIsVoip(true)
        }
        setInitializing()
        setRinging()
        scheduleRingTimeoutIfNeeded()
    }

    override fun onAnswer() {
        cancelRingTimeout()
        wasAnswered = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            setAudioModeIsVoip(true)
        }
        setActive()
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        }
        runCatching {
            val defaultRoute = if (runtimeOverrides.speakerDefault == AlarmSpeakerDefault.SPEAKER) {
                CallAudioState.ROUTE_SPEAKER
            } else {
                CallAudioState.ROUTE_EARPIECE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setAudioRoute(defaultRoute)
            }
            applyAudioRoute(defaultRoute)
        }
        startVoicePlayback()
    }

    override fun onReject() {
        cancelRingTimeout()
        disconnectWithCause(DisconnectCause.REJECTED)
    }

    override fun onDisconnect() {
        cancelRingTimeout()
        disconnectWithCause(DisconnectCause.LOCAL)
    }

    override fun onAbort() {
        cancelRingTimeout()
        disconnectWithCause(DisconnectCause.CANCELED)
    }

    override fun onCallAudioStateChanged(state: CallAudioState) {
        super.onCallAudioStateChanged(state)
        if (!wasAnswered) return   // Faster ringtone
        runCatching {
            // Respect the system mute toggle so the phone app's mic button behaves as expected.
            audioManager.isMicrophoneMute = state.isMuted
        }
        runCatching {
            // Respect the system route (earpiece vs. speaker) so the phone app toggle works.
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            applyAudioRoute(state.route)
        }
    }

    private fun applyAudioRoute(route: Int) {
        when {
            route and CallAudioState.ROUTE_BLUETOOTH != 0 -> {
                audioManager.isSpeakerphoneOn = false
                runCatching { audioManager.startBluetoothSco() }
                runCatching { audioManager.isBluetoothScoOn = true }
            }
            route and CallAudioState.ROUTE_WIRED_HEADSET != 0 -> {
                audioManager.isSpeakerphoneOn = false
                runCatching { audioManager.stopBluetoothSco() }
                runCatching { audioManager.isBluetoothScoOn = false }
            }
            route and CallAudioState.ROUTE_SPEAKER != 0 -> {
                runCatching { audioManager.stopBluetoothSco() }
                runCatching { audioManager.isBluetoothScoOn = false }
                audioManager.isSpeakerphoneOn = true
            }
            else -> {
                // Default to earpiece.
                runCatching { audioManager.stopBluetoothSco() }
                runCatching { audioManager.isBluetoothScoOn = false }
                audioManager.isSpeakerphoneOn = false
            }
        }
    }

    override fun onPlayDtmfTone(c: Char) {
        super.onPlayDtmfTone(c)
        val isKeyBroadcastEnabled = c in IvrKeyPressBroadcastSettings.load(context)
        Log.d(TAG, "DTMF key '$c' received; keypress broadcast enabled=$isKeyBroadcastEnabled")
        if (isKeyBroadcastEnabled) {
            broadcastIvrKeyPress(c)
        }
        if (c == '1' && runtimeOverrides.snoozeEnabled) {
            triggerSnooze()
            disconnectWithCause(DisconnectCause.LOCAL)
            return
        }
        val machine = ivrStateMachine ?: return
        val next = machine.handleDtmf(c) ?: return
        val uriString = next.audioUri
        if (uriString.isBlank()) {
            stopAndReleasePlayer()
            return
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val attrs = ivrAudioAttributes ?: buildVoiceAudioAttributes()
        switchToAudio(uri, attrs)
    }

    private fun broadcastIvrKeyPress(key: Char) {
        runCatching {
            Log.i(TAG, "Sending keypress broadcast for '$key': $ACTION_IVR_KEY_PRESSED")
            context.sendBroadcast(
                Intent(ACTION_IVR_KEY_PRESSED)
                    .putExtra(EXTRA_IVR_KEY_VALUE, key.toString())
            )
            context.sendBroadcast(
                Intent(ACTION_IVR_KEY_PRESSED_LEGACY)
                    .putExtra(EXTRA_IVR_KEY_VALUE, key.toString())
            )
            Log.i(TAG, "Keypress broadcasts sent for '$key'")
        }.onFailure {
            Log.w(TAG, "Unable to broadcast IVR key press", it)
        }
    }

    private fun disconnectWithCause(code: Int) {
        cancelRingTimeout()
        if (!wasAnswered && runtimeOverrides.snoozeEnabled) {
            triggerSnooze()
        }
        stopAndReleasePlayer()
        shutdownTts()
        runCatching {
            audioManager.mode = AudioManager.MODE_NORMAL
        }
        if (isEmergencyNumber) {
            setAddress(Uri.EMPTY, TelecomManager.PRESENTATION_UNKNOWN)
            setCallerDisplayName("", TelecomManager.PRESENTATION_UNKNOWN)
        }

        val cause = DisconnectCause(
            code,
            null,
            null,
            "fake_call_ended",
            ToneGenerator.TONE_PROP_PROMPT
        )
        setDisconnected(cause)
        destroy()
    }

    private fun scheduleRingTimeoutIfNeeded() {
        val timeoutMillis = ringTimeoutSeconds.coerceAtLeast(0) * 1_000L
        if (timeoutMillis <= 0L) return
        ringTimeoutHandler.removeCallbacks(ringTimeoutRunnable)
        ringTimeoutHandler.postDelayed(ringTimeoutRunnable, timeoutMillis)
    }

    private fun cancelRingTimeout() {
        ringTimeoutHandler.removeCallbacks(ringTimeoutRunnable)
    }

    private fun startVoicePlayback() {
        stopAndReleasePlayer()

        requestAudioFocus()

        val audioAttributes = buildVoiceAudioAttributes()
        ivrAudioAttributes = audioAttributes
        if (runtimeOverrides.messageMode == RuntimeMessageMode.TTS) {
            val message = runtimeOverrides.ttsMessage.ifBlank {
                if (callerName.isNotBlank()) {
                    context.getString(R.string.alarm_tts_default_message_with_name, callerName)
                } else {
                    context.getString(R.string.alarm_tts_default_message)
                }
            }
            speakPrompt(message, repeat = runtimeOverrides.repeatTtsMessage)
            return
        }
        if (runtimeOverrides.customAudioUri.isNotBlank()) {
            val runtimeUri = runCatching { Uri.parse(runtimeOverrides.customAudioUri) }.getOrNull()
            if (runtimeUri == null) {
                Log.i(TAG, "Runtime audio override was invalid; skipping call playback.")
                return
            }
            val started = startPlayerFromUri(runtimeUri, audioAttributes)
            if (!started) {
                Log.e(TAG, "Failed to start runtime call playback for uri=$runtimeUri")
            }
            return
        }

        when (loadAnswerAudioMode()) {
            AnswerAudioMode.SILENT -> {
                Log.i(TAG, "Answer audio mode is silent; skipping call playback.")
            }
            AnswerAudioMode.AUDIO_FILE -> {
                val selectedUri = loadSelectedAudioUri()
                if (selectedUri == null) {
                    Log.i(TAG, "Answer audio mode is audio file, but no audio file is selected.")
                    return
                }
                val started = startPlayerFromUri(selectedUri, audioAttributes)
                if (!started) {
                    Log.e(TAG, "Failed to start call playback for uri=$selectedUri")
                }
            }
            AnswerAudioMode.CUSTOM_IVR -> {
                startCustomIvrMode(audioAttributes)
            }
        }
    }

    private fun startCustomIvrMode(audioAttributes: AudioAttributes) {
        val ivrConfig = ivrStore.load(context)
        ivrStateMachine = ivrConfig?.let { IvrStateMachine(it) }

        val ivrAudio = ivrStateMachine
            ?.currentNode()
            ?.audioUri
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }

        if (ivrAudio == null) {
            Log.i(TAG, "Custom IVR mode is selected, but the root node has no audio.")
            return
        }

        val started = startPlayerFromUri(ivrAudio, audioAttributes)
        if (!started) {
            Log.e(TAG, "Failed to start custom IVR root audio for uri=$ivrAudio")
        }
    }

    private fun speakPrompt(message: String, repeat: Boolean) {
        if (message.isBlank()) return
        val existing = ttsEngine
        if (existing != null) {
            speakWithTts(existing, message, repeat)
            return
        }
        pendingTtsRequest = TtsRequest(message = message, repeat = repeat)
        initializeTtsIfNeeded()
    }

    private fun speakWithTts(tts: TextToSpeech, message: String, repeat: Boolean) {
        repeatingTtsMessage = if (repeat) message else null
        runCatching {
            tts.stop()
            tts.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                if (repeat) TTS_REPEAT_UTTERANCE_ID else "tts_${System.currentTimeMillis()}"
            )
        }
    }

    private fun initializeTtsIfNeeded() {
        if (ttsEngine != null) return
        var newEngine: TextToSpeech? = null
        newEngine = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                runCatching { newEngine?.shutdown() }
                return@TextToSpeech
            }
            ttsEngine = newEngine
            runCatching {
                newEngine?.language = Locale.getDefault()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                runCatching {
                    newEngine?.setAudioAttributes(buildVoiceAudioAttributes())
                }
            }
            newEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    if (utteranceId != TTS_REPEAT_UTTERANCE_ID) return
                    val message = repeatingTtsMessage ?: return
                    ringTimeoutHandler.postDelayed({
                        val activeEngine = ttsEngine ?: return@postDelayed
                        if (activeEngine === newEngine && repeatingTtsMessage == message) {
                            speakWithTts(activeEngine, message, repeat = true)
                        }
                    }, TTS_REPEAT_DELAY_MILLIS)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = Unit
            })
            pendingTtsRequest?.let { request ->
                newEngine?.let { engine -> speakWithTts(engine, request.message, request.repeat) }
            }
            pendingTtsRequest = null
        }
    }

    private fun shutdownTts() {
        pendingTtsRequest = null
        repeatingTtsMessage = null
        ttsEngine?.let { tts ->
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
        ttsEngine = null
    }

    private fun startPlayerFromUri(
        uri: Uri,
        audioAttributes: AudioAttributes,
        loop: Boolean = true,
        onCompletion: (() -> Unit)? = null
    ): Boolean {
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(context, uri)
                isLooping = loop
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra for uri=$uri")
                    stopAndReleasePlayer()
                    true
                }
                if (onCompletion != null) {
                    setOnCompletionListener { onCompletion() }
                }
                prepare()
                start()
            }
            mediaPlayer = player
            true
        }.getOrElse {
            Log.e(TAG, "MediaPlayer setup failed for uri=$uri", it)
            false
        }
    }

    private fun switchToAudio(uri: Uri, audioAttributes: AudioAttributes) {
        stopAndReleasePlayer()
        startPlayerFromUri(uri, audioAttributes)
    }

    private fun buildVoiceAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private fun loadSelectedAudioUri(): Uri? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getString(KEY_AUDIO_URI, "").orEmpty()
        if (value.isBlank()) return null
        return runCatching { Uri.parse(value) }.getOrNull()
    }

    private fun loadAnswerAudioMode(): AnswerAudioMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_ANSWER_AUDIO_MODE, "").orEmpty()
        val selectedAudioUri = prefs.getString(KEY_AUDIO_URI, "").orEmpty()
        val parsed = runCatching { AnswerAudioMode.valueOf(stored) }.getOrNull()
        val legacyMode = if (parsed == null) {
            if (selectedAudioUri.isNotBlank()) AnswerAudioMode.AUDIO_FILE else AnswerAudioMode.SILENT
        } else {
            parsed
        }
        return when (legacyMode) {
            AnswerAudioMode.AUDIO_FILE -> if (selectedAudioUri.isNotBlank()) legacyMode else AnswerAudioMode.SILENT
            else -> legacyMode
        }
    }

    private fun consumeRuntimeOverrides(): RuntimeOverrides {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasRuntimeAudioOverride = prefs.getBoolean(KEY_RUNTIME_AUDIO_OVERRIDE_ENABLED, false)
        val customAudioUri = if (hasRuntimeAudioOverride) {
            prefs.getString(KEY_RUNTIME_AUDIO_OVERRIDE_URI, "").orEmpty()
        } else {
            ""
        }
        val messageMode = when (prefs.getString(KEY_RUNTIME_MESSAGE_MODE, "").orEmpty()) {
            RUNTIME_MESSAGE_MODE_TTS -> RuntimeMessageMode.TTS
            RUNTIME_MESSAGE_MODE_CUSTOM -> RuntimeMessageMode.CUSTOM_AUDIO
            else -> RuntimeMessageMode.DEFAULT
        }
        val ttsMessage = prefs.getString(KEY_RUNTIME_TTS_MESSAGE, "").orEmpty()
        val repeatTtsMessage = prefs.getBoolean(KEY_RUNTIME_REPEAT_TTS_MESSAGE, false)
        val speakerDefault = runCatching {
            AlarmSpeakerDefault.valueOf(
                prefs.getString(KEY_RUNTIME_SPEAKER_DEFAULT, AlarmSpeakerDefault.EARPIECE.name).orEmpty()
            )
        }.getOrDefault(AlarmSpeakerDefault.EARPIECE)
        val snoozeEnabled = prefs.getBoolean(KEY_RUNTIME_SNOOZE_ENABLED, false)
        val snoozeMinutes = prefs.getInt(KEY_RUNTIME_SNOOZE_MINUTES, 5).coerceIn(1, 30)
        val snoozeAlarmId = prefs.getLong(KEY_RUNTIME_SNOOZE_ALARM_ID, 0L)
        val snoozeCallerName = prefs.getString(KEY_RUNTIME_SNOOZE_CALLER_NAME, callerName).orEmpty()
        val snoozeCallerNumber = prefs.getString(KEY_RUNTIME_SNOOZE_CALLER_NUMBER, callerNumber).orEmpty()
        val snoozeProviderName = prefs.getString(
            KEY_RUNTIME_SNOOZE_PROVIDER_NAME,
            context.getString(R.string.default_provider_name)
        ).orEmpty()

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

        return RuntimeOverrides(
            messageMode = messageMode,
            customAudioUri = customAudioUri,
            ttsMessage = ttsMessage,
            repeatTtsMessage = repeatTtsMessage,
            speakerDefault = speakerDefault,
            snoozeEnabled = snoozeEnabled,
            snoozeMinutes = snoozeMinutes,
            snoozeAlarmId = snoozeAlarmId,
            snoozeCallerName = snoozeCallerName,
            snoozeCallerNumber = snoozeCallerNumber,
            snoozeProviderName = snoozeProviderName
        )
    }

    private fun triggerSnooze() {
        if (snoozeTriggered) return
        if (!runtimeOverrides.snoozeEnabled) return
        val number = runtimeOverrides.snoozeCallerNumber.trim()
        if (number.isBlank()) return
        val baseAlarm = if (runtimeOverrides.snoozeAlarmId != 0L) {
            AlarmModeRepository.find(context, runtimeOverrides.snoozeAlarmId)
        } else {
            null
        }
        val snoozeId = System.currentTimeMillis()
        val alarm = baseAlarm ?: AlarmModeItem(
            id = snoozeId,
            callerName = runtimeOverrides.snoozeCallerName,
            callerNumber = number,
            hour = 0,
            minute = 0,
            repeatDays = emptySet(),
            messageMode = if (runtimeOverrides.messageMode == RuntimeMessageMode.TTS) {
                AlarmMessageMode.APP_VOICE_TTS
            } else {
                AlarmMessageMode.CUSTOM_AUDIO
            },
            ttsMessage = runtimeOverrides.ttsMessage,
            repeatTtsMessage = runtimeOverrides.repeatTtsMessage,
            customAudioUri = runtimeOverrides.customAudioUri,
            customAudioName = "",
            snoozeEnabled = runtimeOverrides.snoozeEnabled,
            snoozeMinutes = runtimeOverrides.snoozeMinutes,
            speakerDefault = runtimeOverrides.speakerDefault,
            enabled = true
        )
        val snoozeAlarm = alarm.copy(id = snoozeId, repeatDays = emptySet(), enabled = true)
        val triggerAtMillis = System.currentTimeMillis() + runtimeOverrides.snoozeMinutes * 60_000L
        val scheduled = AlarmModeScheduler.scheduleSnooze(context, snoozeAlarm, triggerAtMillis)
        if (scheduled) {
            snoozeTriggered = true
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener { }
                .build()
            audioFocusRequest = request
            runCatching { audioManager.requestAudioFocus(request) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    private fun stopAndReleasePlayer() {
        mediaPlayer?.run {
            runCatching {
                if (isPlaying) {
                    stop()
                }
            }
            reset()
            release()
        }
        mediaPlayer = null
        abandonAudioFocus()
    }

    companion object {
        const val ACTION_IVR_KEY_PRESSED = "com.upnp.fakeCall.KEY_PRESSED"
        const val ACTION_IVR_KEY_PRESSED_LEGACY = "com.ddone.phony.KEY_PRESSED"
        const val EXTRA_IVR_KEY_VALUE = "key_value"

        private const val TAG = "FakeConnection"
        private const val PREFS_NAME = "fake_call_prefs"
        private const val KEY_ANSWER_AUDIO_MODE = "answer_audio_mode"
        private const val KEY_AUDIO_URI = "audio_uri"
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
        private const val RUNTIME_MESSAGE_MODE_CUSTOM = "custom_audio"
        private const val RUNTIME_MESSAGE_MODE_TTS = "tts"
        private const val TTS_REPEAT_UTTERANCE_ID = "alarm_tts_repeat"
        private const val TTS_REPEAT_DELAY_MILLIS = 750L
        private const val KEY_PRIVATE_NUMBER = "private_number"
    }

}


private data class TtsRequest(
    val message: String,
    val repeat: Boolean
)

private enum class RuntimeMessageMode {
    DEFAULT,
    CUSTOM_AUDIO,
    TTS
}

private data class RuntimeOverrides(
    val messageMode: RuntimeMessageMode = RuntimeMessageMode.DEFAULT,
    val customAudioUri: String = "",
    val ttsMessage: String = "",
    val repeatTtsMessage: Boolean = false,
    val speakerDefault: AlarmSpeakerDefault = AlarmSpeakerDefault.EARPIECE,
    val snoozeEnabled: Boolean = false,
    val snoozeMinutes: Int = 5,
    val snoozeAlarmId: Long = 0L,
    val snoozeCallerName: String = "",
    val snoozeCallerNumber: String = "",
    val snoozeProviderName: String = ""
)
