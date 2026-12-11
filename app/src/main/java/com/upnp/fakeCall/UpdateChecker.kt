package com.upnp.fakeCall

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val htmlUrl: String,
    /** 第一个 .apk 资产；为空说明这版没有上传安装包，只能走网页 */
    val apkUrl: String? = null,
    val apkSizeBytes: Long = 0L,
    /** Release 正文，用作更新说明 */
    val notes: String = ""
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object RateLimited : UpdateCheckResult
    data object Unavailable : UpdateCheckResult
}

class UpdateChecker {
    /**
     * 双源检查：Gitee 优先（国内直连快），失败或超时自动回退 GitHub。
     *
     * 两个源的 Release API 返回字段同名（tag_name / body / assets[].browser_download_url /
     * assets[].name），差异只有 Gitee 没有 html_url 和 size —— 用兜底值补上即可，
     * 所以解析逻辑共用一份，不为 Gitee 单独开一套。
     *
     * 注意版本比较用的是字符串版本号，不是时间戳：只要两个平台的 tag 一致，
     * 从哪个源拿到的结果都一样，不会出现"这个源说有新版本、那个源说没有"。
     */
    suspend fun checkForUpdate(currentVersionName: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        // Gitee 需要先配置好账号名（在下方 companion object 里），没配就直接用 GitHub
        if (GITEE_OWNER.isNotBlank() && GITEE_REPO.isNotBlank()) {
            when (val giteeResult = checkSource(
                GITEE_API, GITEE_RELEASE_WEB, isGitee = true,
                currentVersionName = currentVersionName
            )) {
                // Gitee 明确说"已是最新"——直接信，不用再问 GitHub，省一次请求
                is UpdateCheckResult.UpToDate,
                is UpdateCheckResult.UpdateAvailable -> return@withContext giteeResult

                // Gitee 限流/不可用/网络失败——回退 GitHub
                else -> Unit
            }
        }
        checkSource(
            GITHUB_API, GITHUB_RELEASE_WEB, isGitee = false,
            currentVersionName = currentVersionName
        )
    }

    /** 从单个源读取并解析 Release；所有异常在这里收敛成 Unavailable，交给上层回退 */
    private fun checkSource(
        apiUrl: String,
        webUrl: String,
        isGitee: Boolean,
        currentVersionName: String
    ): UpdateCheckResult {
        return runCatching {
            val connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "QCall-Android")
            }

            try {
                val responseCode = connection.responseCode
                val body = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()

                when (responseCode) {
                    200 -> parseRelease(body, webUrl, isGitee, currentVersionName)
                    // GitHub 匿名调用超限时给 RateLimited，UI 会提示稍后再试；
                    // Gitee 没有这个语义，按不可用以便上层回退
                    403 -> if (isGitee) UpdateCheckResult.Unavailable else UpdateCheckResult.RateLimited
                    else -> UpdateCheckResult.Unavailable
                }
            } finally {
                connection.disconnect()
            }
        }.getOrElse {
            UpdateCheckResult.Unavailable
        }
    }

    /** 解析单个源的 Release JSON。两个源字段同名，这里只做一次解析 */
    private fun parseRelease(
        body: String,
        webUrl: String,
        isGitee: Boolean,
        currentVersionName: String
    ): UpdateCheckResult {
        val json = JSONObject(body)
        val tag = json.optString("tag_name").orEmpty()
        if (tag.isBlank()) return UpdateCheckResult.Unavailable

        // Gitee 的 Release JSON 没有 html_url，用固定发布页兜底（两个平台各自有页面）
        val htmlUrl = json.optString("html_url").ifBlank { webUrl }
        if (!isRemoteNewer(tag, currentVersionName)) return UpdateCheckResult.UpToDate

        // Releases 里可能有多个资产，取第一个 .apk；拿不到就走网页，不能假装能下载
        var apkUrl: String? = null
        var apkSize = 0L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                // Gitee 的资产没有 size 字段，0 表示未知；UpdateInstaller 遇到 0 会跳过预检
                apkSize = asset.optLong("size", 0L)
                break
            }
        }
        return UpdateCheckResult.UpdateAvailable(
            release = ReleaseInfo(
                tagName = tag,
                htmlUrl = htmlUrl,
                apkUrl = apkUrl,
                apkSizeBytes = apkSize,
                notes = json.optString("body").orEmpty()
            )
        )
    }

    private fun isRemoteNewer(remoteVersion: String, localVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteVersion)
        val localParts = parseVersionParts(localVersion)
        val maxSize = maxOf(remoteParts.size, localParts.size)
        for (index in 0 until maxSize) {
            val remote = remoteParts.getOrElse(index) { 0 }
            val local = localParts.getOrElse(index) { 0 }
            if (remote > local) return true
            if (remote < local) return false
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        return version
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .split(Regex("[^0-9]+"))
            .filter { it.isNotBlank() }
            .map { it.toIntOrNull() ?: 0 }
            .ifEmpty { listOf(0) }
    }

    companion object {
        // ===== 双源配置 =====
        // GitHub 源（已上线，不动）
        private const val GITHUB_API = "https://api.github.com/repos/TieProMax/QCall/releases/latest"
        private const val GITHUB_RELEASE_WEB = "https://github.com/TieProMax/QCall/releases/latest"

        // Gitee 源：把下面两个常量填成你自己的账号名和仓库名即可启用。
        // 留空时自动跳过 Gitee、只用 GitHub —— 所以现在编译、发布都不受影响。
        // 例：仓库地址 https://gitee.com/zhangsan/QCall → OWNER="zhangsan" REPO="QCall"
        private const val GITEE_OWNER = "TieProMax"
        private const val GITEE_REPO = "QCall"

        private val GITEE_API: String
            get() = if (GITEE_OWNER.isBlank()) "" else
                "https://gitee.com/api/v5/repos/$GITEE_OWNER/$GITEE_REPO/releases/latest"
        private val GITEE_RELEASE_WEB: String
            get() = if (GITEE_OWNER.isBlank()) "" else
                "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/releases/latest"
    }
}
