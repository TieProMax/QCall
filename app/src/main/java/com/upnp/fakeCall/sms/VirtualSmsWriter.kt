package com.upnp.fakeCall.sms

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import android.util.Log

/**
 * 把虚拟短信镜像进系统短信库。
 *
 * 只做一件事：insert。thread_id / date / type 全部由 SmsProvider 自己补
 * （AOSP L795 会调 Threads.getOrCreateThreadId），所以我们不要自己塞 thread_id，
 * 塞了反而可能把不同号码的消息并进同一个会话。
 *
 * creator 列写入本包名，是给"事后核对哪些是 QCall 写的"留的依据。系统短信应用
 * 不显示这一列，所以"与真实短信区分"还得靠正文尾注，见 [SmsMarker]。
 */
object VirtualSmsWriter {
    private const val TAG = "QCallSmsWriter"

    private const val COL_ADDRESS = "address"
    private const val COL_BODY = "body"
    private const val COL_DATE = "date"
    private const val COL_READ = "read"
    private const val COL_CREATOR = "creator"
    private const val COL_STATUS = "status"

    fun canWrite(context: Context): Boolean = SmsRoleHelper.isDefaultSmsApp(context)

    /** 写入一条；[bodyForSystem] 可以带标记，而本地仍保存原文。成功返回系统返回的 uri。 */
    fun write(
        context: Context,
        message: VirtualSms,
        bodyForSystem: String = message.body
    ): Uri? {
        val values = ContentValues().apply {
            put(COL_ADDRESS, message.address)
            put(COL_BODY, bodyForSystem)
            put(COL_DATE, message.timestamp)
            put(COL_READ, 1)
            put(COL_CREATOR, context.packageName)
            if (!message.incoming) {
                put(COL_STATUS, -1)
            }
        }
        val target = if (message.incoming) {
            Telephony.Sms.Inbox.CONTENT_URI
        } else {
            Telephony.Sms.Sent.CONTENT_URI
        }
        return try {
            context.contentResolver.insert(target, values)
        } catch (t: Throwable) {
            Log.w(TAG, "insert into $target failed", t)
            null
        }
    }

    /** 写入并同步本地状态；返回是否成功。 */
    fun writeAndMark(
        context: Context,
        message: VirtualSms,
        bodyForSystem: String = message.body
    ): Boolean {
        val uri = write(context, message, bodyForSystem)
        if (uri != null) {
            VirtualSmsRepository.markWritten(message)
            return true
        }
        // 写失败就把待写标记清掉，避免每次回前台都重试一遍已经注定失败的消息
        VirtualSmsRepository.upsert(message.copy(pendingWrite = false))
        return false
    }

    /**
     * 拿到默认短信应用角色后，把之前排队等待的消息补写进系统库。
     * 返回成功写入的条数，调用方据此提示用户。
     */
    fun flushPending(context: Context): Int {
        if (!canWrite(context)) return 0
        val marked = SmsSettings.markerEnabled(context)
        var done = 0
        VirtualSmsRepository.pending().forEach { message ->
            val body = SmsMarker.decorate(context, message.body, marked)
            if (writeAndMark(context, message, body)) done++
        }
        return done
    }
}

/** 虚拟短信相关的用户开关。默认：给正文加标记（安全优先）、默认尝试写入系统库。 */
object SmsSettings {
    private const val PREFS_NAME = "qcall_sms_settings"
    private const val KEY_MARKER = "marker_enabled"
    private const val KEY_WRITE_SYSTEM = "write_system_default"

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun markerEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MARKER, true)

    fun setMarkerEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MARKER, enabled).apply()
    }

    fun writeToSystemDefault(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WRITE_SYSTEM, true)

    fun setWriteToSystemDefault(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WRITE_SYSTEM, enabled).apply()
    }
}

/**
 * 正文标记：让系统短信应用里的收件人一眼看出这不是真实短信。
 *
 * 由用户在设置里决定是否附加，默认附加。写入系统库时用的是带标记的正文，
 * QCall 自己界面里显示的是不带标记的原文。
 */
object SmsMarker {
    fun decorate(context: Context, body: String, marked: Boolean): String {
        if (!marked) return body
        val suffix = context.getString(com.upnp.fakeCall.R.string.sms_marker_suffix)
        return body + "\n\n" + suffix
    }
}
