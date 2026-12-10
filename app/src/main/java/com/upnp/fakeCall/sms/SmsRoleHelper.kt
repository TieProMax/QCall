package com.upnp.fakeCall.sms

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log

/**
 * 默认短信应用角色的申请 / 查询 / 归还。
 *
 * 关键事实（AOSP SmsProvider，L106 `setAppOps(OP_READ_SMS, OP_WRITE_SMS)`）：
 * 往 content://sms 写入看的是 AppOps 的 OP_WRITE_SMS，而这个 op 由系统在"该包成为
 * 默认短信应用"时自动置为 allowed。所以普通应用只要拿到 ROLE_SMS 就能写，写入完成
 * 后把角色还回去，已经落库的消息仍在库里，系统短信应用照常能读到。
 *
 * 但"归还"这一步普通应用做不到静默完成——角色不能被自己转授给别的包，必须由用户
 * 在系统对话框或系统设置页里点一次。这个类只负责把用户送到那一步。
 */
object SmsRoleHelper {
    private const val TAG = "QCallSmsRole"

    private const val SECURE_DEFAULT_SMS = "sms_default_application"

    private const val ACTION_CHANGE_DEFAULT = "android.intent.action.CHANGE_DEFAULT"
    private const val EXTRA_PACKAGE_NAME = "package"

    fun isDefaultSmsApp(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_SMS)
            }
        }
        return context.packageName == currentDefaultPackage(context)
    }

    fun isRoleAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return context.getSystemService(RoleManager::class.java)
            ?.isRoleAvailable(RoleManager.ROLE_SMS) == true
    }

    /** 当前系统的默认短信应用包名，可能为空（部分 ROM 不写这个 secure 项）。 */
    fun currentDefaultPackage(context: Context): String? = runCatching {
        Settings.Secure.getString(context.contentResolver, SECURE_DEFAULT_SMS)
    }.getOrNull()

    /**
     * 在申请角色之前把"原来的默认短信应用"记下来。
     *
     * 必须提前记：一旦 QCall 拿到角色，[currentDefaultPackage] 返回的就是 QCall 自己，
     * 那时候再问"原来是谁"已经问不出来了，归还时就没有目标包名可用。
     */
    fun rememberCurrentAsPrevious(context: Context) {
        val current = currentDefaultPackage(context) ?: return
        if (current == context.packageName) return
        rolePrefs(context)?.edit()?.putString(KEY_PREVIOUS, current)?.apply()
    }

    fun previousPackage(context: Context): String? =
        rolePrefs(context)?.getString(KEY_PREVIOUS, null)

    private const val ROLE_PREFS_NAME = "qcall_sms_role"
    private const val KEY_PREVIOUS = "previous_default_package"

    private fun rolePrefs(context: Context) = context.applicationContext
        .getSharedPreferences(ROLE_PREFS_NAME, Context.MODE_PRIVATE)

    /** 申请成为默认短信应用；返回 null 表示这台设备不支持该角色。 */
    fun requestIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
            if (!roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) return null
            return try {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
            } catch (t: Throwable) {
                Log.w(TAG, "createRequestRoleIntent failed", t)
                null
            }
        }
        return Intent(ACTION_CHANGE_DEFAULT).putExtra(EXTRA_PACKAGE_NAME, context.packageName)
    }

    /**
     * 把默认短信应用改回 [target]。
     *
     * 先试系统的旧版兼容 intent（Android 10+ 由角色服务接管，会弹一次确认框）；
     * 这条在部分定制 ROM 上会被丢弃，所以调用方必须准备好 [openDefaultAppsSettings] 兜底。
     */
    fun restoreIntent(context: Context, target: String?): Intent? {
        if (target.isNullOrBlank() || target == context.packageName) return null
        return Intent(ACTION_CHANGE_DEFAULT).putExtra(EXTRA_PACKAGE_NAME, target)
    }

    /** 跳系统"默认应用"设置页，这是任何 ROM 都有的兜底路径。 */
    fun openDefaultAppsSettings(context: Context): Boolean {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                add(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            }
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "no activity for ${intent.action}", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "security exception for ${intent.action}", e)
            }
        }
        return false
    }

    /** 尽量走系统确认框，失败再跳设置页。返回 true 表示已经给了用户一个入口。 */
    fun tryRestore(context: Context, target: String?): Boolean {
        val intent = restoreIntent(context, target)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "restore intent not handled", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "restore intent denied", e)
            }
        }
        return openDefaultAppsSettings(context)
    }
}
