package com.upnp.fakeCall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * 应用内来电的"话务员"：负责响铃、震动、超时、接听后的语音，以及能在锁屏上弹出的全屏通知。
 * 界面（InAppCallActivity）只画 UI，所有状态都在这里，界面被关掉也不会漏挂电话。
 */
class InAppCallService : Service(), InAppCallSession.CommandHandler {

    private val handler = Handler(Looper.getMainLooper())
    // 用集合存所有响铃播放器：重复触发时旧实例如果只被覆盖、没被释放，就会一直响到底，
    // 而且再也停不掉（找不到引用）。
    private val ringPlayers = mutableListOf<MediaPlayer>()
    private var voicePlayer: MediaPlayer? = null
    private var ttsEngine: TextToSpeech? = null
    private var repeatingTts: String? = null
    private var runtimeConfig = InAppRuntimeConfig()
    private var callerName = ""
    private var callerNumber = ""
    private var ringTimeoutSeconds = 0
    private var anonymous = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!InAppCallSession.current().active) return
            InAppCallSession.publish { it.copy(nowMillis = System.currentTimeMillis()) }
            handler.postDelayed(this, 1_000L)
        }
    }

    private val timeoutRunnable = Runnable {
        if (!InAppCallSession.current().answered) {
            Log.i(TAG, "In-app call rang out without being answered")
            endCall()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        InAppCallSession.commandHandler = this
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                // 同一通来电被重复投递（锁屏全屏通知重入、通知被点、闹钟连点等）时，
                // 只把界面顶到最前，绝不能重启铃声或把接通状态打回来电态——
                // 以前这里会重建状态并再开一个铃声，表现出来就是"接了以后铃声一直在响"。
                if (InAppCallSession.current().active) {
                    // 这一通被正在进行的通话吞掉了，界面不会重新弹。
                    // 但它触发前已经写好了一次性语音设置（闹钟专用音频 / TTS），
                    // 必须在这里丢弃，否则会留到下一通普通来电——用户听到的就是两通的语音串了。
                    RuntimeAudioOverride.discardPending(this)
                    Log.i(TAG, "Duplicate start ignored; bringing the call screen forward")
                    openCallScreen()
                    return START_NOT_STICKY
                }
                callerName = intent.getStringExtra(EXTRA_CALLER_NAME).orEmpty()
                callerNumber = intent.getStringExtra(EXTRA_CALLER_NUMBER).orEmpty()
                anonymous = intent.getBooleanExtra(EXTRA_ANONYMOUS, false)
                ringTimeoutSeconds = intent.getIntExtra(EXTRA_RING_TIMEOUT_SECONDS, 0)
                runtimeConfig = InAppRuntimeConfig.consume(this)
                if (callerName.isBlank() && callerNumber.isBlank() && !anonymous) {
                    // 什么都没传（例如进程重建后系统重投通知），直接收摊，别弹一个空白来电。
                    stopSelf()
                    return START_NOT_STICKY
                }
                InAppCallSession.publish {
                    InAppCallState(
                        active = true,
                        callerName = callerName,
                        callerNumber = callerNumber,
                        anonymous = anonymous,
                        nowMillis = System.currentTimeMillis()
                    )
                }
                // 先抢占前台再放铃声：系统给的前台窗口只有几秒，别让 MediaPlayer 的准备耗时拖过头。
                startForegroundWithType(buildNotification(ringing = true))
                startRinging()
                val delivered = openCallScreen()
                if (!delivered) {
                    // 后台不允许直接弹 Activity 时，通知仍然挂着，用户点一下就能看到。
                    Log.w(TAG, "Could not launch the call screen directly; relying on the notification")
                }
                handler.removeCallbacks(tickRunnable)
                handler.post(tickRunnable)
                scheduleTimeout()
            }

            ACTION_ANSWER -> onAnswer()
            ACTION_HANG_UP -> onHangUp()
            ACTION_TOGGLE_MUTE -> onToggleMute()
            ACTION_TOGGLE_SPEAKER -> onToggleSpeaker()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (InAppCallSession.commandHandler === this) {
            InAppCallSession.commandHandler = null
        }
        releasePlayers()
        shutdownTts()
        InAppCallSession.reset()
        super.onDestroy()
    }

    // ---- 状态命令 ----

    override fun onAnswer() {
        val state = InAppCallSession.current()
        if (!state.active) return
        // 接听的第一优先级永远是"把铃声停掉"。锁屏全屏通知、通知栏快捷按钮、界面点击
        // 都会走到这里；任何一条漏停，用户听到的就是"接了还在响"。
        // 所以先无条件停铃，再判断要不要进入通话态。
        stopRinging()
        if (state.answered) return
        handler.removeCallbacks(timeoutRunnable)
        InAppCallSession.publish {
            it.copy(
                answered = true,
                answeredAtMillis = System.currentTimeMillis(),
                nowMillis = System.currentTimeMillis(),
                speakerOn = runtimeConfig.speakerDefault == AlarmSpeakerDefault.SPEAKER
            )
        }
        val audioManager = getSystemService(AudioManager::class.java)
        runCatching { audioManager.mode = AudioManager.MODE_IN_COMMUNICATION }
        runCatching {
            audioManager.isSpeakerphoneOn = runtimeConfig.speakerDefault == AlarmSpeakerDefault.SPEAKER
        }
        startAnswerPlayback()
        notify(buildNotification(ringing = false))
    }

    override fun onHangUp() {
        InAppCallSession.publish {
            it.copy(answered = false)
        }
        endCall()
    }

    override fun onToggleMute() {
        val muted = !InAppCallSession.current().muted
        InAppCallSession.publish { it.copy(muted = muted) }
        runCatching { getSystemService(AudioManager::class.java).isMicrophoneMute = muted }
        notify(buildNotification(ringing = false))
    }

    override fun onToggleSpeaker() {
        val speakerOn = !InAppCallSession.current().speakerOn
        InAppCallSession.publish { it.copy(speakerOn = speakerOn) }
        runCatching { getSystemService(AudioManager::class.java).isSpeakerphoneOn = speakerOn }
        notify(buildNotification(ringing = false))
    }

    // ---- 响铃与震动 ----

    private fun startRinging() {
        // 开铃之前先把上一轮残留的播放器清干净，避免两个铃声叠在一起响。
        stopRinging()
        val audioManager = getSystemService(AudioManager::class.java)
        val ringerMode = runCatching { audioManager.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
            Log.i(TAG, "Ringer is silent; in-app call stays quiet")
            return
        }
        playRingtone()
        if (ringerMode == AudioManager.RINGER_MODE_VIBRATE || ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            startVibration()
        }
    }

    private fun playRingtone() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: return
        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@InAppCallService, uri)
                isLooping = true
                prepare()
                start()
            }
            ringPlayers.add(player)
        }.onFailure { Log.w(TAG, "Unable to play the system ringtone", it) }
    }

    private fun startVibration() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        } ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(VIBRATION_PATTERN, 0)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(VIBRATION_PATTERN, 0)
            }
        }
    }

    private fun stopRinging() {
        ringPlayers.forEach { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        ringPlayers.clear()
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { getSystemService(VibratorManager::class.java)?.defaultVibrator }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        runCatching { vibrator?.cancel() }
    }

    // ---- 接听后的语音 ----

    private fun startAnswerPlayback() {
        if (runtimeConfig.useTts) {
            val message = runtimeConfig.ttsMessage.ifBlank {
                if (callerName.isNotBlank()) {
                    getString(R.string.alarm_tts_default_message_with_name, callerName)
                } else {
                    getString(R.string.alarm_tts_default_message)
                }
            }
            speak(message, repeat = runtimeConfig.repeatTts)
            return
        }
        if (runtimeConfig.customAudioUri.isNotBlank()) {
            val uri = runCatching { Uri.parse(runtimeConfig.customAudioUri) }.getOrNull()
            if (uri != null) playVoice(uri)
            return
        }
        when (val playback = AnswerPlaybackResolver.resolve(this)) {
            is AnswerPlayback.Silent -> Unit
            is AnswerPlayback.Audio -> playVoice(playback.uri)
        }
    }

    private fun playVoice(uri: Uri) {
        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(AnswerPlaybackResolver.voiceAttributes())
                setDataSource(this@InAppCallService, uri)
                isLooping = true
                prepare()
                start()
            }
            voicePlayer = player
        }.onFailure { Log.e(TAG, "Unable to play answer audio for $uri", it) }
    }

    private fun speak(message: String, repeat: Boolean) {
        if (message.isBlank()) return
        repeatingTts = if (repeat) message else null
        val existing = ttsEngine
        if (existing != null) {
            speakWith(existing, message, repeat)
            return
        }
        var engine: TextToSpeech? = null
        engine = TextToSpeech(applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                runCatching { engine?.shutdown() }
                return@TextToSpeech
            }
            ttsEngine = engine
            runCatching { engine?.language = Locale.getDefault() }
            runCatching { engine?.setAudioAttributes(AnswerPlaybackResolver.voiceAttributes()) }
            engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    if (utteranceId != TTS_REPEAT_ID) return
                    val text = repeatingTts ?: return
                    handler.postDelayed({
                        val active = ttsEngine
                        if (active != null && repeatingTts == text) {
                            speakWith(active, text, repeat = true)
                        }
                    }, TTS_REPEAT_DELAY_MILLIS)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = Unit
            })
            engine?.let { speakWith(it, message, repeat) }
        }
    }

    private fun speakWith(engine: TextToSpeech, message: String, repeat: Boolean) {
        repeatingTts = if (repeat) message else null
        runCatching {
            engine.stop()
            engine.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                if (repeat) TTS_REPEAT_ID else "in_app_tts_${System.currentTimeMillis()}"
            )
        }
    }

    private fun shutdownTts() {
        repeatingTts = null
        ttsEngine?.let { engine ->
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
        }
        ttsEngine = null
    }

    private fun releasePlayers() {
        stopRinging()
        voicePlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        voicePlayer = null
        runCatching {
            val audioManager = getSystemService(AudioManager::class.java)
            audioManager.isSpeakerphoneOn = false
            audioManager.isMicrophoneMute = false
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    // ---- 收尾 ----

    private fun scheduleTimeout() {
        handler.removeCallbacks(timeoutRunnable)
        if (ringTimeoutSeconds <= 0) return
        handler.postDelayed(timeoutRunnable, ringTimeoutSeconds * 1_000L)
    }

    private fun endCall() {
        handler.removeCallbacksAndMessages(null)
        stopRinging()
        releasePlayers()
        shutdownTts()
        InAppCallSession.reset()
        runCatching {
            stopForeground(true)
        }
        runCatching {
            getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        }
        stopSelf()
    }

    private fun openCallScreen(): Boolean {
        val intent = InAppCallActivity.intentFor(this)
        val launched = runCatching {
            startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return true
        // 后台启动 Activity 被系统拦下的情况，全屏通知会把它顶上来。
        return CallUIModeSettings.canUseFullScreenIntent(this)
    }

    // ---- 通知 ----

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.inapp_call_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.inapp_call_channel_description)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(ringing: Boolean): Notification {
        val state = InAppCallSession.current()
        val title = if (ringing) {
            getString(R.string.inapp_call_notification_incoming)
        } else {
            getString(R.string.inapp_call_notification_ongoing)
        }
        val displayName = state.displayName.ifBlank {
            getString(R.string.notification_unknown_caller)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            InAppCallActivity.intentFor(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle(displayName)
            .setContentText(title)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentIntent)
            .setFullScreenIntent(contentIntent, true)

        if (ringing) {
            builder.addAction(
                0,
                getString(R.string.inapp_call_decline),
                servicePendingIntent(ACTION_HANG_UP, 1)
            )
            builder.addAction(
                0,
                getString(R.string.inapp_call_answer),
                servicePendingIntent(ACTION_ANSWER, 2)
            )
        } else {
            builder.addAction(
                0,
                getString(R.string.inapp_call_hang_up),
                servicePendingIntent(ACTION_HANG_UP, 3)
            )
        }
        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, InAppCallService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notify(notification: Notification) {
        if (!InAppCallSession.current().active) return
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun startForegroundWithType(notification: Notification) {
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse {
            Log.e(TAG, "Unable to enter the foreground", it)
            false
        }
        if (!started) {
            runCatching { startForeground(NOTIFICATION_ID, notification) }
        }
    }

    companion object {
        private const val TAG = "InAppCallService"
        private const val CHANNEL_ID = "in_app_call_v1"
        private const val NOTIFICATION_ID = 8801
        private const val TTS_REPEAT_ID = "in_app_call_tts_repeat"
        private const val TTS_REPEAT_DELAY_MILLIS = 1_500L
        private val VIBRATION_PATTERN = longArrayOf(0L, 900L, 700L)

        const val ACTION_START = "com.upnp.fakeCall.action.IN_APP_START"
        const val ACTION_ANSWER = "com.upnp.fakeCall.action.IN_APP_ANSWER"
        const val ACTION_HANG_UP = "com.upnp.fakeCall.action.IN_APP_HANG_UP"
        const val ACTION_TOGGLE_MUTE = "com.upnp.fakeCall.action.IN_APP_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.upnp.fakeCall.action.IN_APP_TOGGLE_SPEAKER"

        const val EXTRA_CALLER_NAME = "extra_in_app_caller_name"
        const val EXTRA_CALLER_NUMBER = "extra_in_app_caller_number"
        const val EXTRA_ANONYMOUS = "extra_in_app_anonymous"
        const val EXTRA_RING_TIMEOUT_SECONDS = "extra_in_app_ring_timeout"

        fun start(
            context: Context,
            callerName: String,
            callerNumber: String,
            source: IncomingCallSource = IncomingCallSource.CALL
        ): Boolean {
            val anonymous = callerNumber.trim().isEmpty() && callerName.trim().isEmpty()
            val prefs = context.getSharedPreferences("fake_call_prefs", Context.MODE_PRIVATE)
            // 闹钟模式有自己的响铃时长（设置页「闹钟响铃时长」，0 = 不限时，与默认行为一致）。
            // 之前这里对闹钟固定传 0，导致设置里的时长在应用内模式下根本不生效，只能手动挂断。
            val timeout = if (source == IncomingCallSource.ALARM) {
                prefs.getInt("alarm_ring_timeout_seconds", 0)
            } else {
                prefs.getInt("call_ring_timeout_seconds", 45)
            }
            val intent = Intent(context, InAppCallService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CALLER_NAME, callerName)
                putExtra(EXTRA_CALLER_NUMBER, callerNumber)
                putExtra(EXTRA_ANONYMOUS, anonymous)
                putExtra(EXTRA_RING_TIMEOUT_SECONDS, timeout)
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrElse {
                Log.e(TAG, "Unable to start the in-app call service", it)
                false
            }
        }
    }
}
