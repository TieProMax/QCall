package com.upnp.fakeCall

import android.app.Application
import android.content.Context
import com.upnp.fakeCall.sms.VirtualSmsRepository

/**
 * 进程级语言覆盖：让 Service / Receiver / Application 取到的字符串也遵循 App 内语言选择。
 * Android 13+ 由系统 per-app language 处理，[AppLocale.wrap] 会原样返回。
 */
class FakeCallApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        // 提前加载虚拟短信，保证 Receiver 在冷启动时也能读到已排队待写的消息
        VirtualSmsRepository.init(this)
    }
}
