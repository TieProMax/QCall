package com.upnp.fakeCall.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.upnp.fakeCall.MainActivity

/**
 * 「拒接来电并回短信」(ACTION_RESPOND_VIA_MESSAGE) 的接入口。
 *
 * 这个类本身不做短信发送——QCall 不是真实短信应用。它存在有两个作用：
 *
 * 1. 【资格必备】AOSP 在 PermissionController/res/xml/roles.xml 里把 SMS 角色的必需组件写成
 *    四件：SMS_DELIVER 接收器、WAP_PUSH_DELIVER 接收器、本服务、smsto: 的 SENDTO 入口。
 *    少任何一件，`Role.getQualifyingPackagesAsUser()` 都不会把这个包算作候选——
 *    表现就是"默认应用 → 短信"列表里看不见 QCall，`createRequestRoleIntent` 弹出的页面
 *    也会被系统立刻关掉（v2.11 / v2.12 / v2.13 弹不出窗口的真正原因就在这里）。
 *    清单里必须成对写上 android:permission="android.permission.SEND_RESPOND_VIA_MESSAGE"，
 *    系统是按"组件上声明的权限字符串完全相等"来匹配的，写成别的值同样不算数。
 *
 * 2. 【行为】用户在拨号盘上拒接来电、选择快捷回复时，系统会把这条回复投给当前默认短信
 *    应用，也就是 QCall。这里把号码和快捷回复内容原样带给模拟短信页，用户可以看到内容、
 *    决定是保存成模拟短信还是自己复制去发。绝不静默丢弃，也不冒充已经发出。
 */
class SmsRespondService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && intent.action == ACTION_RESPOND_VIA_MESSAGE) {
            runCatching { openCompose(intent) }
                .onFailure { Log.w(TAG, "respond via message failed", it) }
        }
        stopSelfResult(startId)
        return START_NOT_STICKY
    }

    private fun openCompose(intent: Intent) {
        // smsto:10086 形式的号码；带 ?body= 查询串的要截掉
        val address = intent.data?.schemeSpecificPart
            ?.substringBefore("?")
            ?.trim()
            .orEmpty()
        // 拨号盘用的键是 sms_body，个别 ROM 用 EXTRA_TEXT
        val body = intent.getStringExtra(EXTRA_SMS_BODY)
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)
            .orEmpty()
        if (address.isBlank() && body.isBlank()) return

        val open = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_SMS
            putExtra(MainActivity.EXTRA_SMS_ADDRESS, address)
            putExtra(MainActivity.EXTRA_SMS_BODY, body)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(open)
    }

    companion object {
        private const val TAG = "QCallSmsRespond"

        const val ACTION_RESPOND_VIA_MESSAGE = "android.intent.action.RESPOND_VIA_MESSAGE"
        private const val EXTRA_SMS_BODY = "sms_body"
    }
}
