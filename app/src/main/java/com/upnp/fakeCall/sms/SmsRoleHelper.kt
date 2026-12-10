package com.upnp.fakeCall.sms

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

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

    // Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT 的真实取值。
    // v2.11 / v2.12 误写成 "android.intent.action.CHANGE_DEFAULT"，系统里没有任何
    // 组件声明这个 action，startActivity 抛 ActivityNotFoundException 被 catch 之后
    // 表现就是"点了没反应、也不弹窗"。
    private const val ACTION_CHANGE_DEFAULT = "android.provider.Telephony.ACTION_CHANGE_DEFAULT"
    private const val EXTRA_PACKAGE_NAME = "package"

    private const val ACTION_SMS_DELIVER = "android.provider.Telephony.SMS_DELIVER"
    private const val ACTION_WAP_PUSH_DELIVER = "android.provider.Telephony.WAP_PUSH_DELIVER"
    private const val ACTION_RESPOND_VIA_MESSAGE = "android.intent.action.RESPOND_VIA_MESSAGE"

    /** 成为默认短信应用必须持有的五个运行时权限（官方文档列举的就是这五个）。 */
    val RequiredPermissions = arrayOf(
        Manifest.permission.SEND_SMS,
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.READ_SMS,
        Manifest.permission.RECEIVE_MMS,
        Manifest.permission.RECEIVE_WAP_PUSH
    )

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
     * 申请默认短信角色的候选路径，按"最容易成为一键确认"的顺序排列。
     *
     * 顺序是刻意的：RoleManager 的请求会弹系统自己的确认框（"允许 QCall 收发短信？"），
     * 用户点一下就完成，这才是"一键设置"；ACTION_CHANGE_DEFAULT 只是把用户丢进
     * "默认应用 → 短信"列表页，还得自己挑一行再点。所以 RoleManager 排第一，
     * 兼容 intent 作为定制 ROM 上的兜底。
     *
     * 注意：这两条路线都要求包本身"合格"（见 manifest 里那四个必需组件）。不合格时
     * RoleManager 的页面会被系统立刻 finish，ACTION_CHANGE_DEFAULT 打开的列表里也没有
     * 本应用——历史版本看到的"点了没反应"就是这么来的。
     */
    fun requestIntents(context: Context): List<Intent> {
        val candidates = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null &&
                    roleManager.isRoleAvailable(RoleManager.ROLE_SMS) &&
                    !roleManager.isRoleHeld(RoleManager.ROLE_SMS)
                ) {
                    candidates += roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
                }
            }.onFailure { Log.w(TAG, "role manager intent failed", it) }
        }
        candidates += Intent(ACTION_CHANGE_DEFAULT).putExtra(EXTRA_PACKAGE_NAME, context.packageName)
        return candidates.filter { it.resolveActivity(context.packageManager) != null }
    }

    /**
     * 复刻系统对"默认短信应用"的资格判定，并把每一项结果摊开给用户看。
     *
     * 这一步是必要的：当系统选择器里根本不列 QCall 时，界面上一句"系统没响应"毫无
     * 帮助——真正的卡点可能是少一个权限、短信入口没被解析到、接收器没注册。把这些
     * 逐项显示出来，才能判断是哪里不合格。
     */
    data class Diagnostics(
        val missingPermissions: List<String>,
        val handlesSmsUri: Boolean,
        val hasDeliverReceiver: Boolean,
        val hasWapPushReceiver: Boolean,
        val hasRespondService: Boolean,
        val roleAvailable: Boolean
    ) {
        val qualified: Boolean
            get() = missingPermissions.isEmpty() &&
                handlesSmsUri && hasDeliverReceiver && hasWapPushReceiver && hasRespondService
    }

    fun diagnose(context: Context): Diagnostics {
        val pm = context.packageManager
        val pkg = context.packageName
        val missing = RequiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        val handlesSms = runCatching {
            pm.queryIntentActivities(
                Intent(Intent.ACTION_SENDTO, Uri.parse("sms:")),
                PackageManager.MATCH_ALL
            ).any { it.activityInfo?.packageName == pkg }
        }.getOrDefault(false)
        val deliver = runCatching {
            pm.queryBroadcastReceivers(
                Intent(ACTION_SMS_DELIVER).setPackage(pkg),
                PackageManager.MATCH_ALL
            ).isNotEmpty()
        }.getOrDefault(false)
        val wap = runCatching {
            pm.queryBroadcastReceivers(
                Intent(ACTION_WAP_PUSH_DELIVER).setPackage(pkg).setType("application/vnd.wap.mms-message"),
                PackageManager.MATCH_ALL
            ).isNotEmpty()
        }.getOrDefault(false)
        val respond = runCatching {
            pm.queryIntentServices(
                Intent(ACTION_RESPOND_VIA_MESSAGE, Uri.parse("smsto:")),
                PackageManager.MATCH_ALL
            ).any { it.serviceInfo?.packageName == pkg }
        }.getOrDefault(false)
        val roleAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)
                ?.isRoleAvailable(RoleManager.ROLE_SMS) == true
        } else {
            true
        }
        return Diagnostics(
            missingPermissions = missing,
            handlesSmsUri = handlesSms,
            hasDeliverReceiver = deliver,
            hasWapPushReceiver = wap,
            hasRespondService = respond,
            roleAvailable = roleAvailable
        )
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
