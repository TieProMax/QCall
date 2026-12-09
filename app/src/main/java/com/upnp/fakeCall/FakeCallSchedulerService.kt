package com.upnp.fakeCall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * In-app countdown for short delays. AlarmManager's setExactAndAllowWhileIdle is rate limited
 * by the system (roughly once per minute), so alarms only a few seconds away can be dropped.
 * This service keeps the CPU awake and triggers the call itself for short delays.
 */
class FakeCallSchedulerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var scheduleJob: Job? = null

    @Suppress("DEPRECATION")
    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_CALL -> {
                scheduleJob?.cancel()
                runCatching { stopForegroundCompat() }
                stopSelf(startId)
                return START_NOT_STICKY
            }

            ACTION_SCHEDULE_CALL -> {
                val delaySeconds = intent.getIntExtra(EXTRA_DELAY_SECONDS, 10).coerceAtLeast(0)
                val callerName = intent.getStringExtra(EXTRA_CALLER_NAME).orEmpty()
                val callerNumber = intent.getStringExtra(EXTRA_CALLER_NUMBER).orEmpty()
                val providerName = intent.getStringExtra(EXTRA_PROVIDER_NAME).orEmpty()
                val runtimeAudioUri = intent.getStringExtra(EXTRA_RUNTIME_AUDIO_URI).orEmpty()
                val runtimeAudioName = intent.getStringExtra(EXTRA_RUNTIME_AUDIO_NAME).orEmpty()

                val notification = buildNotification(delaySeconds, callerName, callerNumber)
                val foregroundStarted = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                }.isSuccess
                if (!foregroundStarted) {
                    stopSelf(startId)
                    return START_NOT_STICKY
                }

                scheduleJob?.cancel()
                scheduleJob = serviceScope.launch {
                    val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
                    val wakeLock = powerManager.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK,
                        WAKE_LOCK_TAG
                    ).apply { acquire((delaySeconds + 10).coerceAtLeast(10) * 1_000L) }

                    try {
                        val telecomHelper = TelecomHelper(applicationContext)
                        telecomHelper.registerOrUpdatePhoneAccount(
                            providerName.ifBlank { getString(R.string.default_provider_name) }
                        )
                        delay(delaySeconds * 1_000L)
                        if (telecomHelper.isAccountEnabled()) {
                            QuickTriggerManager.configureRuntimeAudioOverride(
                                applicationContext,
                                runtimeAudioUri.ifBlank { null },
                                runtimeAudioName.takeIf { runtimeAudioUri.isNotBlank() }
                            )
                            val triggered = telecomHelper.triggerIncomingCall(callerName, callerNumber)
                            if (!triggered) {
                                QuickTriggerManager.configureRuntimeAudioOverride(
                                    applicationContext,
                                    null,
                                    null
                                )
                            }
                        }
                    } finally {
                        applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .remove(KEY_TIMER_ENDS_AT)
                            .putInt(KEY_ACTIVE_PRESET_SLOT, -1)
                            .apply()
                        QuickTriggerManager.refreshQuickSettingsTiles(applicationContext)
                        if (wakeLock.isHeld) {
                            runCatching { wakeLock.release() }
                        }
                        runCatching { stopForegroundCompat() }
                        stopSelf(startId)
                    }
                }

                return START_STICKY
            }

            else -> {
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        scheduleJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(delaySeconds: Int, callerName: String, callerNumber: String): Notification {
        createNotificationChannel()

        val contentTitle = if (callerName.isBlank()) {
            getString(R.string.notification_scheduled_title_no_name)
        } else {
            getString(R.string.notification_scheduled_title_with_name, callerName)
        }
        val contentText = getString(
            R.string.notification_scheduled_text,
            delaySeconds,
            callerNumber.ifBlank { getString(R.string.notification_unknown_caller) }
        )

        val launchIntent = Intent(this, MainActivity::class.java)
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_scheduler),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "fake_call_scheduler"
        private const val NOTIFICATION_ID = 101
        private const val WAKE_LOCK_TAG = "fakecall:scheduler-service"
        private const val PREFS_NAME = "fake_call_prefs"
        private const val KEY_TIMER_ENDS_AT = "timer_ends_at"
        private const val KEY_ACTIVE_PRESET_SLOT = "quick_trigger_active_preset_slot"

        private const val ACTION_SCHEDULE_CALL = "com.upnp.fakeCall.action.SCHEDULE"
        private const val ACTION_CANCEL_CALL = "com.upnp.fakeCall.action.CANCEL"
        private const val EXTRA_DELAY_SECONDS = "extra_delay_seconds"
        private const val EXTRA_CALLER_NAME = "extra_caller_name"
        private const val EXTRA_CALLER_NUMBER = "extra_caller_number"
        private const val EXTRA_PROVIDER_NAME = "extra_provider_name"
        private const val EXTRA_RUNTIME_AUDIO_URI = "extra_runtime_audio_uri"
        private const val EXTRA_RUNTIME_AUDIO_NAME = "extra_runtime_audio_name"

        /** Short-service foreground types are limited to about 60 seconds by Android. */
        const val MAX_SHORT_DELAY_SECONDS = 50

        fun start(
            context: Context,
            delaySeconds: Int,
            callerName: String,
            callerNumber: String,
            providerName: String,
            runtimeAudioUri: String? = null,
            runtimeAudioName: String? = null
        ): Boolean {
            val intent = Intent(context, FakeCallSchedulerService::class.java).apply {
                action = ACTION_SCHEDULE_CALL
                putExtra(EXTRA_DELAY_SECONDS, delaySeconds)
                putExtra(EXTRA_CALLER_NAME, callerName)
                putExtra(EXTRA_CALLER_NUMBER, callerNumber)
                putExtra(EXTRA_PROVIDER_NAME, providerName)
                putExtra(EXTRA_RUNTIME_AUDIO_URI, runtimeAudioUri.orEmpty())
                putExtra(EXTRA_RUNTIME_AUDIO_NAME, runtimeAudioName.orEmpty())
            }
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, FakeCallSchedulerService::class.java).apply {
                action = ACTION_CANCEL_CALL
            }
            runCatching { context.startService(intent) }
        }
    }
}
