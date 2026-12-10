package com.upnp.fakeCall

import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * 来电走哪条路：
 * - SYSTEM：注册通话账户，交给系统 Telecom 弹系统来电界面（原行为，功能最全，但要系统允许启用账户）。
 * - IN_APP：不依赖 Telecom，自己弹一个全屏 Activity 当来电界面（鸿蒙容器、被系统拦账户时可用）。
 */
enum class CallUIMode(val storageValue: String) {
    SYSTEM("system"),
    IN_APP("in_app");

    companion object {
        /**
         * 默认走应用内界面：系统界面必须先让系统允许启用通话账户，很多机型（尤其鸿蒙的安卓容器）
         * 压根放不开，新用户第一步就会卡在"点了没反应"。应用内界面不依赖账户，装完就能用；
         * 想要系统通话记录的用户在引导页手动切过去，切换时会直接把他带到通话账户设置页。
         */
        fun fromStorage(value: String?): CallUIMode =
            entries.firstOrNull { it.storageValue == value } ?: IN_APP
    }
}

object CallUIModeSettings {
    private const val PREFS_NAME = "fake_call_prefs"
    private const val KEY_MODE = "call_ui_mode"

    fun load(context: Context): CallUIMode =
        CallUIMode.fromStorage(prefs(context).getString(KEY_MODE, null))

    fun save(context: Context, mode: CallUIMode) {
        prefs(context).edit().putString(KEY_MODE, mode.storageValue).apply()
    }

    /**
     * Android 14 起 USE_FULL_SCREEN_INTENT 不再默认同意，只有系统认定的通话/闹钟类应用免申请。
     * 拿不到就只能退化成横幅通知，锁屏上弹不出全屏来电。
     */
    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        return runCatching {
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        }.getOrDefault(false)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

object CallTriggerRouter {

    /**
     * 统一的来电触发入口：按当前模式分流。
     * 返回 false 表示这次没能弹出来（系统模式下账户没启用、应用内模式启动失败）。
     */
    fun trigger(
        context: Context,
        callerName: String,
        callerNumber: String,
        providerName: String,
        source: IncomingCallSource = IncomingCallSource.CALL
    ): Boolean {
        val appContext = context.applicationContext
        // 两种模式都注册账户：一是系统模式本来就需要，二是用户随时可能切回系统模式，
        // 提前注册好可以省掉一次"去设置里启用"的操作。
        val telecomHelper = TelecomHelper(appContext)
        runCatching {
            telecomHelper.registerOrUpdatePhoneAccount(
                providerName.ifBlank { appContext.getString(R.string.default_provider_name) }
            )
        }
        return if (CallUIModeSettings.load(appContext) == CallUIMode.IN_APP) {
            InAppCallService.start(appContext, callerName, callerNumber, source)
        } else {
            runCatching {
                telecomHelper.isAccountEnabled() &&
                    telecomHelper.triggerIncomingCall(callerName, callerNumber, source)
            }.getOrDefault(false)
        }
    }
}
