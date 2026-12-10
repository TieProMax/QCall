package com.upnp.fakeCall.sms

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import android.util.Log

/**
 * 把虚拟短信镜像进系统短信库。
 *
 * 只做 insert：thread_id / type 由 SmsProvider 自己补（AOSP L795 会调
 * Threads.getOrCreateThreadId），所以我们不要自己塞 thread_id，塞了反而可能把不同号码
 * 的消息并进同一个会话。
 *
 * date 用用户自己选的时间（[VirtualSms.timestamp]）原样写入——用户要求"设几点就几点"。
 * read 固定写 0（未读），这样系统「信息」里会正常亮未读角标、跳"未读"筛选。
 *
 * 正文不再附加任何尾巴（v2.14 及以前会拼一行 [QCall 模拟短信]），用户要求去掉。
 * 想区分来源就靠 creator 列，系统短信界面本身不展示它。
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

    /** 写入一条，成功返回系统返回的 uri（会被存进本地记录，供之后修改/删除用）。 */
    fun write(context: Context, message: VirtualSms): Uri? {
        val values = ContentValues().apply {
            put(COL_ADDRESS, message.address)
            put(COL_BODY, message.body)
            put(COL_DATE, message.timestamp)
            // 收件一律未读；发件在系统库里本来就没有"未读"概念，写 1 保持干净
            put(COL_READ, if (message.incoming) 0 else 1)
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

    /** 写入并同步本地状态（含系统 uri）；返回是否成功。 */
    fun writeAndMark(context: Context, message: VirtualSms): Boolean {
        val uri = write(context, message)
        if (uri != null) {
            VirtualSmsRepository.markWritten(message, uri.toString())
            return true
        }
        // 写失败就把待写标记清掉，避免每次回前台都重试一遍已经注定失败的消息
        VirtualSmsRepository.upsert(message.copy(pendingWrite = false))
        return false
    }

    /**
     * 改系统库里的那一条（正文 / 时间）。
     *
     * 只有当前持有默认短信应用角色时才允许；而且必须靠当初 insert 返回的 uri 精确定位，
     * 不靠 address+body 去猜——猜错就会改到别人的真实短信。
     */
    fun updateInSystem(context: Context, message: VirtualSms): Boolean {
        val uri = message.systemUri ?: return false
        if (!canWrite(context)) return false
        val values = ContentValues().apply {
            put(COL_BODY, message.body)
            put(COL_DATE, message.timestamp)
            if (message.incoming) put(COL_READ, 0)
        }
        return try {
            val rows = context.contentResolver.update(Uri.parse(uri), values, null, null)
            rows > 0
        } catch (t: Throwable) {
            Log.w(TAG, "update $uri failed", t)
            false
        }
    }

    /** 删系统库里的那一条。同样要求持有角色 + 有 uri。 */
    fun deleteFromSystem(context: Context, message: VirtualSms): Boolean {
        val uri = message.systemUri ?: return false
        if (!canWrite(context)) return false
        return try {
            context.contentResolver.delete(Uri.parse(uri), null, null) > 0
        } catch (t: Throwable) {
            Log.w(TAG, "delete $uri failed", t)
            false
        }
    }

    /**
     * 拿到默认短信应用角色后，把之前排队等待的消息补写进系统库。
     * 返回成功写入的条数，调用方据此提示用户。
     */
    fun flushPending(context: Context): Int {
        if (!canWrite(context)) return 0
        var done = 0
        VirtualSmsRepository.pending().forEach { message ->
            if (writeAndMark(context, message)) done++
        }
        return done
    }
}

/** 虚拟短信相关的用户开关。 */
object SmsSettings {
    private const val PREFS_NAME = "qcall_sms_settings"
    private const val KEY_WRITE_SYSTEM = "write_system_default"

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun writeToSystemDefault(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WRITE_SYSTEM, true)

    fun setWriteToSystemDefault(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WRITE_SYSTEM, enabled).apply()
    }
}
