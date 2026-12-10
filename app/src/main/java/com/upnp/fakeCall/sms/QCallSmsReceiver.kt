package com.upnp.fakeCall.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.upnp.fakeCall.MainActivity
import com.upnp.fakeCall.R

/**
 * QCall 当默认短信应用期间的"代收"逻辑。
 *
 * 这是整条路线里最关键的安全阀：一旦 QCall 拿走 ROLE_SMS，系统就只把新短信投给 QCall，
 * 华为「信息」不再收到、也不再弹通知。如果这里不立刻转发一条通知，用户的验证码、
 * 银行短信会静默丢失。所以收到就弹，并且通知上直接挂"改回"的入口。
 *
 * 这里只读、只通知：不往系统库写，不回复，不上传任何内容。
 */
object SmsNotifier {
    private const val TAG = "QCallSmsNotifier"
    private const val CHANNEL_ID = "qcall_real_sms_relay"
    private const val NOTIFICATION_ID = 7401

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.sms_relay_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.sms_relay_channel_desc)
            enableVibration(true)
            enableLights(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notifyRealSms(context: Context, address: String, body: String) {
        if (!canPostNotifications(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS denied, relay notification skipped")
            return
        }
        ensureChannel(context)

        val openApp = Intent(context, MainActivity::class.java).apply {
            // 点真实短信的通知，应该直接进短信页；以前只拉起首页，用户看到的还是
            // 来电界面，得自己再切一次页签。
            action = MainActivity.ACTION_OPEN_SMS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val restoreIntent = SmsRestoreLauncher.buildIntent(context)
        restoreIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val restorePending = PendingIntent.getActivity(
            context,
            1,
            restoreIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sender = address.ifBlank { context.getString(R.string.sms_unknown_sender) }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_sms)
            .setContentTitle(sender)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(
                0,
                context.getString(R.string.sms_relay_action_restore),
                restorePending
            )
            .setSubText(context.getString(R.string.sms_relay_subtext))

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        }.onFailure { Log.w(TAG, "notify failed", it) }
    }
}

/**
 * 构造"改回原短信应用"的 intent。
 *
 * Android 10 起旧的 ACTION_CHANGE_DEFAULT 已经没有 Activity 处理，发出去不报错但也不弹框，
 * 用户会以为按钮坏了。所以新系统一律直接跳系统"默认应用"设置页——这是每个 ROM 都有的页面，
 * 虽然多两次点击，但一定有界面。Android 6~9 才用旧 intent 直达。
 */
object SmsRestoreLauncher {
    fun buildIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val previous = SmsRoleHelper.previousPackage(context)
            val legacy = SmsRoleHelper.restoreIntent(context, previous)
            if (legacy != null) return legacy
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
    }

    fun launch(context: Context): Boolean {
        val intent = buildIntent(context)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (t: Throwable) {
            Log.w("QCallSmsRestore", "launch failed", t)
            SmsRoleHelper.openDefaultAppsSettings(context)
        }
    }
}

/**
 * 默认短信应用的收信入口。
 *
 * 声明时带 android:permission="android.permission.BROADCAST_SMS"，保证只有系统能发这条广播，
 * 第三方应用伪造不了。这是 AOSP 对默认短信应用的强制要求，也是"不伪造来源"的底线。
 */
class QCallSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Telephony.Sms.Intents.SMS_DELIVER_ACTION -> handleSms(context, intent)
        }
    }

    private fun handleSms(context: Context, intent: Intent) {
        val parts = try {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        } catch (t: Throwable) {
            Log.w(TAG, "parse sms intent failed", t)
            null
        } ?: return
        if (parts.isEmpty()) return

        val first = parts.first()
        val address = first.displayOriginatingAddress ?: first.originatingAddress ?: ""
        val body = parts.joinToString(separator = "") { it.messageBody ?: "" }

        // 先落库，再通知。顺序不能反：系统只把短信投给默认应用，负责写进 inbox 的也是
        // 默认应用。如果这里不写，用户改回「信息」之后，接管期间收到的真实短信就彻底没了。
        persistRealSms(context, address, body)
        SmsNotifier.notifyRealSms(context, address, body)
    }

    private fun persistRealSms(context: Context, address: String, body: String) {
        if (address.isBlank() && body.isBlank()) return
        val values = ContentValues().apply {
            put("address", address)
            put("body", body)
            put("date", System.currentTimeMillis())
            put("read", 0)
            put("creator", context.packageName)
        }
        runCatching {
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        }.onFailure { Log.w(TAG, "persist real sms failed", it) }
    }

    companion object {
        private const val TAG = "QCallSmsReceiver"
    }
}

/**
 * 彩信投递入口。
 *
 * 单独一个类是因为 SMS_DELIVER 与 WAP_PUSH_DELIVER 需要的 android:permission 不同，
 * 同一个类挂两个 receiver 会让权限配置互相打架。彩信第一版不解析，只提示去原应用看，
 * 目的同样是"不让任何一条真实消息静默消失"。
 */
class QCallMmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        SmsNotifier.notifyRealSms(
            context,
            context.getString(R.string.sms_unknown_sender),
            context.getString(R.string.sms_mms_relay_hint)
        )
    }
}
