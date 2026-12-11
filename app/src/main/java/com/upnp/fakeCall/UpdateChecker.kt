package com.upnp.fakeCall

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 商店版（华为等应用市场上架）不包含任何联网行为：更新检查与应用内安装全部停用，
 * 权限在 src/store/AndroidManifest.xml 里用 tools:node="remove" 移除。
 * 判断依据是编译 flavor，direct（直发版）不受任何影响。
 */
val IS_STORE_EDITION: Boolean = BuildConfig.FLAVOR == "store"

/**
 * 一条可下载的线路。两个平台发的是同一个版本、同一份安装包，
 * 区别只在网络路径 —— 国内 Gitee 快，海外/直连 GitHub 快，所以两条都留。
 */
data class DownloadMirror(
    val label: String,
    val apkUrl: String
)

data class ReleaseInfo(
    val tagName: String,
    val htmlUrl: String,
    /** 主线路（谁先给出结论就用谁）；为空说明这版没有上传安装包，只能走网页 */
    val apkUrl: String? = null,
    val apkSizeBytes: Long = 0L,
    /** Release 正文，用作更新说明 */
    val notes: String = "",
    /** 已经拿到的所有线路（含主线路），下载前逐个测速再决定走哪条 */
    val mirrors: List<DownloadMirror> = emptyList()
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object RateLimited : UpdateCheckResult
    data object Unavailable : UpdateCheckResult
}

class UpdateChecker {
    /**
     * 双源检查：Gitee 与 GitHub 同时请求，谁先给出可用结论用谁。
     *
     * 为什么不用"Gitee 失败再等 GitHub"：串行的话，Gitee 在国内以外的网络经常要等到
     * 8 秒超时才回退，用户点"检查更新"就是干等。并行下总耗时取两者较快的那个。
     *
     * 两个源的 Release API 返回字段同名（tag_name / body / assets[].browser_download_url /
     * assets[].name），差异只有 Gitee 没有 html_url 和 size —— 用兜底值补上即可，
     * 所以解析逻辑共用一份，不为 Gitee 单独开一套。
     */
    suspend fun checkForUpdate(currentVersionName: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val giteeConfigured = GITEE_OWNER.isNotBlank() && GITEE_REPO.isNotBlank()

        val (giteeResult, githubResult) = coroutineScope {
            val gitee = if (giteeConfigured) {
                async {
                    checkSource(
                        GITEE_API, GITEE_RELEASE_WEB, isGitee = true,
                        currentVersionName = currentVersionName
                    )
                }
            } else {
                null
            }
            val github = async {
                checkSource(
                    GITHUB_API, GITHUB_RELEASE_WEB, isGitee = false,
                    currentVersionName = currentVersionName
                )
            }
            (gitee?.await()) to github.await()
        }

        // 两个源 tag 一致，所以"有更新/已最新"这两个结论从哪边拿都一样；
        // 优先 Gitee 只为了顺手带上国内下载线路。
        val chosen = listOfNotNull(giteeResult, githubResult).firstOrNull {
            it is UpdateCheckResult.UpdateAvailable || it is UpdateCheckResult.UpToDate
        } ?: return@withContext when {
            githubResult is UpdateCheckResult.RateLimited -> UpdateCheckResult.RateLimited
            else -> UpdateCheckResult.Unavailable
        }

        if (chosen !is UpdateCheckResult.UpdateAvailable) return@withContext chosen

        // 有更新：把另一条线路的安装包地址也补上，后面测速才有得选。
        // 查不到就只留一条，不影响下载。
        val base = chosen.release
        val mirrors = buildList {
            if (base.apkUrl != null) {
                add(DownloadMirror(label = if (chosen === giteeResult) GITEE_LABEL else GITHUB_LABEL, apkUrl = base.apkUrl))
            }
            val other = if (chosen === giteeResult) githubResult else giteeResult
            val otherUrl = (other as? UpdateCheckResult.UpdateAvailable)?.release?.apkUrl
            if (otherUrl != null && otherUrl != base.apkUrl) {
                add(DownloadMirror(label = if (chosen === giteeResult) GITHUB_LABEL else GITEE_LABEL, apkUrl = otherUrl))
            }
        }
        UpdateCheckResult.UpdateAvailable(release = base.copy(mirrors = mirrors))
    }

    /**
     * 下载前测速：对每条线路真下一小段（[PROBE_BYTES]），按实测速度排序。
     *
     * 为什么不只测 ping：延迟低不等于下载快，CDN 节点差异经常是"握手很快、一传就卡"。
     * 也不整包下载对比：那要下两次 12MB，用户等不起。取 384KB 既能反映真实吞吐，
     * 又几乎不花流量（约等于安装包的 3%）。
     *
     * 失败/超时的线路排到最后，但不丢弃 —— 万一是瞬时抖动，还能当兜底。
     */
    suspend fun orderMirrorsBySpeed(release: ReleaseInfo): List<DownloadMirror> = withContext(Dispatchers.IO) {
        val candidates = release.mirrors.ifEmpty {
            release.apkUrl?.let { listOf(DownloadMirror(label = "", apkUrl = it)) } ?: emptyList()
        }
        if (candidates.size <= 1) return@withContext candidates

        val measured = coroutineScope {
            candidates.map { mirror ->
                async { mirror to measureSpeed(mirror.apkUrl) }
            }.map { it.await() }
        }
        // 测不出速度的（-1）沉到末尾，其余按字节/毫秒从高到低
        measured
            .sortedByDescending { (_, speed) -> speed }
            .map { (mirror, _) -> mirror }
    }

    /** 返回实测速度（千字节/秒）；失败返回 -1 */
    private fun measureSpeed(url: String): Long {
        val start = System.currentTimeMillis()
        return runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "QCall-Android")
                setRequestProperty("Range", "bytes=0-${PROBE_BYTES - 1}")
            }
            var read = 0L
            try {
                val code = connection.responseCode
                // 200（服务器不支持 Range，会整包吐）与 206（按片返回）都能用来测速
                if (code != 200 && code != 206) return -1
                connection.inputStream.use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (read < PROBE_BYTES) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        read += n
                    }
                }
            } finally {
                connection.disconnect()
            }
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (read < 64L * 1024) -1 else (read / elapsed) // KB/s
        }.getOrDefault(-1)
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
                    200 -> parseRelease(body, webUrl, currentVersionName)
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
                // Gitee 的资产没有 size 字段，0 表示未知；下载时遇到 0 会跳过大小预检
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
        private const val PROBE_BYTES = 384L * 1024

        // ===== 双源配置 =====
        // GitHub 源
        private const val GITHUB_API = "https://api.github.com/repos/TieProMax/QCall/releases/latest"
        private const val GITHUB_RELEASE_WEB = "https://github.com/TieProMax/QCall/releases/latest"

        // Gitee 源：留空时自动跳过 Gitee、只用 GitHub
        private const val GITEE_OWNER = "TieProMax"
        private const val GITEE_REPO = "qcall"

        // 线路名只用于界面提示（"下载线路：Gitee"），不翻译成 36 种语言，
        // 因为这就是两个平台的品牌名
        const val GITEE_LABEL = "Gitee"
        const val GITHUB_LABEL = "GitHub"

        private val GITEE_API: String
            get() = if (GITEE_OWNER.isBlank() || GITEE_REPO.isBlank()) "" else
                "https://gitee.com/api/v5/repos/$GITEE_OWNER/$GITEE_REPO/releases/latest"
        private val GITEE_RELEASE_WEB: String
            get() = if (GITEE_OWNER.isBlank() || GITEE_REPO.isBlank()) "" else
                "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/releases/latest"
    }
}
