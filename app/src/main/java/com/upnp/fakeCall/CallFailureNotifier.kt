package com.upnp.fakeCall

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * “到点了，但来电没弹出来”的提示。
 *
 * 静默失败是最难排查的一种：用户以为设成功了，等到时间什么都没发生，也没有任何线索。
 * 这里只负责把“没弹出来”讲清楚，具体原因（通话账户没启用、后台启动被拦、通知权限被关）
 * 由用户点开 App 自查。
 */
object CallFailureNotifier {
    private const val CHANNEL_ID = "call_failed_v1"
    private const val NOTIFICATION_ID = 8802
    private const val PREFS_NAME = "fake_call_prefs"
    private const val KEY_PENDING_FAILURE_AT = "call_failure_pending_at"

    fun notifyFailure(context: Context) {
        val app = context.applicationContext
        // 先落一笔记录：Android 13+ 没给通知权限（主流程并不申请）时通知发不出去，
        // 至少用户下次打开 App 还能看到“上次没弹出来”。
        markPending(app)

        val manager = app.getSystemService(NotificationManager::class.java) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    app.getString(R.string.call_failed_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = app.getString(R.string.call_failed_channel_description)
                    setShowBadge(true)
                }
                manager.createNotificationChannel(channel)
            }
        }

        val contentIntent = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = app.getString(R.string.call_failed_text)
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle(app.getString(R.string.call_failed_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()

        // 通知权限被拒时 notify 会静默失败，这里也没有别的渠道可走，忽略即可。
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    /** 取出并清掉“上次没弹出来”的记录，返回触发时间戳（0 = 没有）。 */
    fun consumePendingFailure(context: Context): Long {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val at = prefs.getLong(KEY_PENDING_FAILURE_AT, 0L)
        if (at > 0L) {
            prefs.edit().remove(KEY_PENDING_FAILURE_AT).apply()
        }
        return at
    }

    private fun markPending(app: Context) {
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_PENDING_FAILURE_AT, System.currentTimeMillis())
            .apply()
    }
}
