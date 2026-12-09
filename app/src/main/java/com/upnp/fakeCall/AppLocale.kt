package com.upnp.fakeCall

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * App 内语言切换。
 *
 * - Android 13+（API 33）：走系统 per-app language（[LocaleManager]），系统设置里也能看到，Activity 自动重建。
 * - Android 6~12（API 23~32）：偏好存在 SharedPreferences，[wrap] 通过 attachBaseContext 覆盖配置，
 *   切换后由调用方触发 Activity.recreate() 生效。
 */
object AppLocale {

    const val FOLLOW_SYSTEM = ""

    private const val PREFS_NAME = "app_locale"
    private const val KEY_TAG = "locale_tag"

    /** 与 res/xml/locales_config.xml 保持一致。 */
    val supportedTags: List<String> = listOf(
        "en", "zh-CN", "ja-JP", "ko-KR", "de-DE", "fr-FR", "es-ES", "ru-RU", "pt-BR", "it-IT",
        "af-ZA", "ar-SA", "ca-ES", "cs-CZ", "da-DK", "de-AT", "el-GR", "en-US", "fi-FI",
        "hi-IN", "hu-HU", "he-IL", "kk-KZ", "ne-IN", "ne-NP", "nl-NL", "nb-NO", "pl-PL",
        "pt-PT", "ro-RO", "sr-RS", "sv-SE", "tr-TR", "uk-UA", "vi-VN"
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 当前生效的语言 tag；空串表示跟随系统。 */
    fun currentTag(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.toLanguageTags()
                .orEmpty()
            if (locales.isNotBlank()) return locales
        }
        return prefs(context).getString(KEY_TAG, FOLLOW_SYSTEM).orEmpty()
    }

    /** 设置语言；[tag] 传 [FOLLOW_SYSTEM] 表示恢复跟随系统。 */
    fun setTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_TAG, tag).apply()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = context.getSystemService(LocaleManager::class.java) ?: return
            manager.applicationLocales = if (tag.isBlank()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(tag)
            }
        }
    }

    /** 语言显示名（本地自称，如「日本語」）；[tag] 为空时返回空串。 */
    fun displayName(tag: String): String {
        if (tag.isBlank()) return ""
        val locale = Locale.forLanguageTag(tag)
        val self = locale.getDisplayName(locale)
        return self.ifBlank { locale.getDisplayName(Locale.ENGLISH) }
    }

    /** 语言的英文名，用于次要说明。 */
    fun displayNameEnglish(tag: String): String {
        if (tag.isBlank()) return ""
        return Locale.forLanguageTag(tag).getDisplayName(Locale.ENGLISH)
    }

    /**
     * 供 attachBaseContext 使用：API 33+ 由系统处理，直接返回原 context；
     * 低版本按偏好覆盖 locale 配置。
     */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = prefs(base).getString(KEY_TAG, FOLLOW_SYSTEM).orEmpty()
        if (tag.isBlank()) return base
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(base.resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATION")
            config.locale = locale
        }
        return base.createConfigurationContext(config)
    }
}
