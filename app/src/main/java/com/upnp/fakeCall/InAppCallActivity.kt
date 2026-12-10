package com.upnp.fakeCall

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upnp.fakeCall.ui.screens.InAppCallScreen
import com.upnp.fakeCall.ui.theme.FakecallTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用内全屏来电界面。不注册 Telecom 通话账户，所以不依赖系统的通话服务，
 * 在系统不允许启用通话账户的机器（例如鸿蒙的安卓兼容容器）上也能弹出。
 */
class InAppCallActivity : ComponentActivity() {

    private var wasActive = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureWindow()
        setContent {
            val state by InAppCallSession.state.collectAsStateWithLifecycle()
            var wallpaper by remember { mutableStateOf<ImageBitmap?>(null) }

            LaunchedEffect(Unit) {
                wallpaper = withContext(Dispatchers.IO) { loadBlurredWallpaper(this@InAppCallActivity) }
            }

            LaunchedEffect(state.active) {
                if (state.active) {
                    wasActive = true
                } else if (wasActive) {
                    // 通话结束（对方挂断/超时/用户挂断）就自己退出，避免留个空界面。
                    finish()
                }
            }

            LaunchedEffect(Unit) {
                // 兜底：服务若没能把通话状态建起来，别让用户对着一个空界面发呆。
                kotlinx.coroutines.delay(3_000L)
                if (!wasActive && !InAppCallSession.current().active) {
                    finish()
                }
            }

            // 来电界面固定走深色：各家系统的来电界面都是"壁纸压暗 + 白字"，不跟随浅色模式才像真的。
            FakecallTheme(darkTheme = true, dynamicColor = false) {
                InAppCallScreen(
                    state = state,
                    wallpaper = wallpaper,
                    onAnswer = {
                        // 先让界面立刻响应，再去解锁；解锁会导致 Activity 重建，
                        // 放到后面做不会挡住"接通 + 静音"这两个用户能立刻感知的动作。
                        InAppCallSession.answer()
                        requestDismissKeyguard()
                    },
                    onHangUp = { InAppCallSession.hangUp() },
                    onToggleMute = { InAppCallSession.toggleMute() },
                    onToggleSpeaker = { InAppCallSession.toggleSpeaker() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        // 用户把来电界面划掉，等于没接这通电话；但界面因为通话结束而自己退出时不能再挂一次。
        if (isFinishing && InAppCallSession.current().active) {
            InAppCallSession.hangUp()
        }
    }

    private fun configureWindow() {
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        // 注意：这里刻意不在打开界面时请求解锁。真机来电是"浮在锁屏之上"，等用户按下接听
        // 才解锁进入通话；一进来就自动解锁会让锁屏流程变得莫名其妙。
    }

    private fun requestDismissKeyguard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
            }
        }
    }

    companion object {
        fun intentFor(context: Context): Intent {
            return Intent(context, InAppCallActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
        }

        /**
         * 壁纸是"是不是真来电"最直观的信号：各家系统的来电界面都是壁纸铺满再压暗。
         * 拿不到壁纸（部分精简系统会拒绝）就返回 null，界面退回深色渐变，不影响使用。
         */
        fun loadBlurredWallpaper(context: Context): ImageBitmap? {
            val bitmap = runCatching {
                val drawable = android.app.WallpaperManager.getInstance(context).drawable
                (drawable as? BitmapDrawable)?.bitmap
            }.getOrNull() ?: return null

            return runCatching {
                // 先大幅缩小再交给 Compose 放大，等于一次廉价的模糊处理：
                // 全版本可用，不依赖 RenderEffect（Android 12 以下没有）。
                val targetWidth = (bitmap.width / 14).coerceAtLeast(24)
                val targetHeight = (bitmap.height / 14).coerceAtLeast(24)
                val small = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
                small.asImageBitmap()
            }.getOrNull()
        }
    }
}
