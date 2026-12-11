package com.upnp.fakeCall

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.upnp.fakeCall.ui.FakeCallApp
import com.upnp.fakeCall.ui.theme.FakecallTheme
import android.graphics.Color

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        maybeShowAndroid6Dialog()
        val startInSettings = shouldOpenSettings(intent)
        val startInSms = intent?.action == ACTION_OPEN_SMS
        val smsAddress = intent?.getStringExtra(EXTRA_SMS_ADDRESS).orEmpty()
        val smsBody = intent?.getStringExtra(EXTRA_SMS_BODY).orEmpty()
        // 深浅色偏好在这里载入一次；设置页改动后经由 ThemeModeSettings.mode 的状态变化重新组合
        ThemeModeSettings.init(this)
        setContent {
            val useDarkTheme = when (ThemeModeSettings.mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            FakecallTheme(darkTheme = useDarkTheme) {
                PrivacyGate {
                    FakeCallApp(
                        startInSettings = startInSettings,
                        startInSms = startInSms,
                        initialSmsAddress = smsAddress,
                        initialSmsBody = smsBody
                    )
                }
            }
        }
    }

    private fun maybeShowAndroid6Dialog() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) return
        if (TelecomHelper(this).isAccountEnabled()) return
        showAndroid6Dialog(this)
    }

    private fun shouldOpenSettings(intent: Intent?): Boolean {
        val action = intent?.action.orEmpty()
        return action == ACTION_QS_TILE_PREFERENCES || action == ACTION_OPEN_SETTINGS
    }

    companion object {
        const val ACTION_OPEN_SETTINGS = "com.upnp.fakeCall.action.OPEN_SETTINGS"
        const val ACTION_OPEN_SMS = "com.upnp.fakeCall.action.OPEN_SMS"
        const val EXTRA_SMS_ADDRESS = "extra_sms_address"
        const val EXTRA_SMS_BODY = "extra_sms_body"
        private const val ACTION_QS_TILE_PREFERENCES = "android.service.quicksettings.action.QS_TILE_PREFERENCES"
    }
}
