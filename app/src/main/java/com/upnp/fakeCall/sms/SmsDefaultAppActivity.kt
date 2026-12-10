package com.upnp.fakeCall.sms

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.upnp.fakeCall.MainActivity

/**
 * 处理 Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT 的入口。
 *
 * 官方《Becoming the default SMS app》要求应用提供"在应用内切换默认短信应用"的入口，
 * 系统在计算候选列表时也会查这个 action。v2.12 之前没有声明它，是 QCall 不出现在
 * 系统"默认短信应用"候选列表里的原因之一。
 *
 * 系统正常情况下不会真的调到这里（它走的是默认应用设置页）；万一被调用，就把用户
 * 送到 QCall 的短信页，而不是停在一个空白页上。
 */
class SmsDefaultAppActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .setAction(MainActivity.ACTION_OPEN_SMS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }
        finish()
    }
}
