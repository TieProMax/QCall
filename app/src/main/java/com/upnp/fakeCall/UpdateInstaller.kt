package com.upnp.fakeCall

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 应用内更新：下载 APK → 校验签名 → 拉起系统安装器。
 *
 * 三条不能绕过的系统限制（写在这里，避免以后误以为可以做得更"自动"）：
 * 1. Android 8.0 起，安装非市场来源的应用必须由用户在系统安装器上点一次「安装」，
 *    应用无权静默安装（除非是系统应用或 root）；
 * 2. 同样从 8.0 起，还要求用户先在系统设置里为本应用打开「允许安装未知应用」；
 * 3. 这两步都只能由用户操作，应用最多负责跳到对应页面。
 *
 * 所以这里的职责边界是：把下载、校验、跳转做到位，把用户点击压到最少。
 */
object UpdateInstaller {

    private const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".fileprovider"

    /** 下载目录；放应用私有缓存，不申请任何存储权限 */
    fun updateDir(context: Context): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    fun apkFileFor(context: Context, tagName: String): File {
        val safeTag = tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(updateDir(context), "QCall-$safeTag.apk")
    }

    /**
     * 下载到应用私有目录。
     *
     * onProgress 在 IO 线程回调，调用方需要自己切线程更新 UI。
     * 进度按 256KB 节流，避免小文件也刷几百次。
     */
    suspend fun download(
        url: String,
        target: File,
        expectedSize: Long = 0L,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val parent = target.parentFile
            if (parent != null) {
                parent.mkdirs()
                // 空间不够时提前失败，别下到一半写满分区
                val needed = if (expectedSize > 0) expectedSize else 24L * 1024 * 1024
                if (parent.usableSpace in 1 until needed + 4L * 1024 * 1024) {
                    throw IOException("Not enough free space")
                }
            }

            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "QCall-Android")
                setRequestProperty("Accept", "application/octet-stream")
            }

            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")

                val total = if (connection.contentLengthLong > 0) {
                    connection.contentLengthLong
                } else {
                    expectedSize
                }

                var downloaded = 0L
                var lastReported = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastReported >= 256L * 1024 || (total > 0 && downloaded >= total)) {
                                lastReported = downloaded
                                onProgress(downloaded, total)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded == 0L) throw IOException("Empty response")
                if (expectedSize > 0 && downloaded < expectedSize) {
                    throw IOException("Truncated download")
                }
                onProgress(downloaded, if (total > 0) total else downloaded)
                target
            } finally {
                connection.disconnect()
            }
        }.onFailure { error ->
            runCatching { target.delete() }
            // 用户主动取消时必须让取消正常向上传播，否则会被 UI 当成"下载失败"
            if (error is CancellationException) throw error
        }
    }

    /**
     * 校验下载到的安装包确实是本应用的官方构建。
     *
     * 为什么必须做：安装包里如果签名和已安装版本不一致，系统会直接拒绝覆盖安装；
     * 而如果来源被替换成另一个同包名的包，用户装上后通话账户、短信写入等绑定关系全部失效。
     * 这里同时校验包名和签名证书摘要，任何一项对不上都不装。
     */
    fun isGenuineBuild(context: Context, apkFile: File): Boolean {
        if (!apkFile.isFile || apkFile.length() <= 0L) return false
        val packageManager = context.packageManager
        val flags = signatureFlags()
        val downloaded = runCatching {
            packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }.getOrNull() ?: return false

        // 包名不一致说明拿到的根本不是 QCall
        if (downloaded.packageName != context.packageName) return false

        val installed = runCatching {
            packageManager.getPackageInfo(context.packageName, flags)
        }.getOrNull() ?: return false

        val downloadedDigests = signatureDigests(downloaded)
        val installedDigests = signatureDigests(installed)
        if (downloadedDigests.isEmpty() || installedDigests.isEmpty()) return false
        return downloadedDigests == installedDigests
    }

    private fun signatureFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun signatureDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                // 支持密钥轮换：历史上出现过的证书都算同一来源
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: return emptySet()
        }
        return signatures
            .filterNotNull()
            .map { signature ->
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { byte -> "%02x".format(byte) }
            }
            .toSet()
    }

    /** Android 8.0 起必须由用户授予「安装未知应用」；更低版本按包路径直接装，不需要 */
    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    /** 跳到本应用的「安装未知应用」授权页；厂商 ROM 路径不同，失败时退到总列表 */
    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appSpecific = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching { context.startActivity(appSpecific) }.isSuccess
            if (opened) return
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SECURITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * 拉起系统安装器。
     *
     * 安装器由系统绘制，用户还需要在上面点一次「安装」——
     * 这是 Android 的安全边界，不是这里的实现偷懒。
     */
    fun installApk(context: Context, apkFile: File) {
        val authority = "${context.packageName}$FILE_PROVIDER_AUTHORITY_SUFFIX"
        val uri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** 清理历史安装包，避免缓存目录里堆几十个 12MB 的旧版本 */
    fun cleanOldApks(context: Context, keep: File?) {
        val dir = updateDir(context)
        dir.listFiles()?.forEach { file ->
            if (keep == null || file.absolutePath != keep.absolutePath) {
                runCatching { file.delete() }
            }
        }
    }
}
