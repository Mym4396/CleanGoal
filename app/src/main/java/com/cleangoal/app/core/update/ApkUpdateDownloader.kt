package com.cleangoal.app.core.update

import java.io.File
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Snapshot of in-progress APK download bytes. [totalBytes] is <= 0 when the server does not
 * report a Content-Length, in which case only byte count can be shown (indeterminate bar).
 */
data class ApkDownloadProgress(
    val bytesDownloaded: Long,
    val totalBytes: Long,
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

/**
 * Completed APK file on internal storage. [sha256Verified] is true when the digest matched the
 * published SHA256SUMS entry; Android's PackageManager independently enforces signing identity.
 */
data class DownloadedApk(
    val file: File,
    val sha256Hex: String,
    val sha256Verified: Boolean,
    val sizeBytes: Long,
)

class ApkDownloadException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

private val HEX64_REGEX = Regex("""^([0-9a-fA-F]{64})\s+\*?(.*)$""")
private val SAFE_TAG_REGEX = Regex("""[^A-Za-z0-9._-]""")
private val CANONICAL_APK_NAME_REGEX = Regex("""^CleanGoal-[A-Za-z0-9._-]+\.apk$""")

internal fun isAllowedUpdateDownloadUrl(url: String): Boolean {
    val lower = url.trim().lowercase(Locale.US)
    if (lower.startsWith("https://")) return true
    return lower.startsWith("http://127.0.0.1:") ||
        lower.startsWith("http://127.0.0.1/") ||
        lower.startsWith("http://localhost:") ||
        lower.startsWith("http://localhost/")
}

/** Deterministic, path-traversal-free local filename derived from the release tag. */
fun safeApkFileName(tagName: String): String {
    val clean = tagName.trim().replace(SAFE_TAG_REGEX, "").trim('.')
    val safeTag = clean.ifBlank { "latest" }
    return "CleanGoal-$safeTag.apk"
}

private fun normalizeAssetName(raw: String): String {
    val trimmed = raw.trim().removePrefix("*").trim().trimStart('.', '/')
    return trimmed.substringAfterLast('/').lowercase(Locale.US)
}

/**
 * Parses `sha256sum` output lines (`<64 hex>  <name>` or `<64 hex> *<name>`) and returns the hash
 * matching one of [candidateNames]. Falls back to the single entry when the file has only one
 * valid line. Returns null when nothing matches.
 */
fun parseSha256ForFile(sumsText: String, candidateNames: List<String>): String? {
    if (sumsText.isBlank()) return null
    val targets = candidateNames.map { normalizeAssetName(it) }.filter { it.isNotEmpty() }.toSet()
    if (targets.isEmpty()) return null

    val entries = ArrayList<Pair<String, String>>()
    for (rawLine in sumsText.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#")) continue
        val match = HEX64_REGEX.matchEntire(line) ?: continue
        entries.add(match.groupValues[1].lowercase(Locale.US) to normalizeAssetName(match.groupValues[2]))
    }
    if (entries.isEmpty()) return null
    entries.firstOrNull { (_, name) -> name in targets }?.let { return it.first }
    return if (entries.size == 1) entries.first().first else null
}

fun formatByteSize(bytes: Long): String = when {
    bytes < 0L -> "未知大小"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024f * 1024f))
}

fun formatDownloadStatus(progress: ApkDownloadProgress): String {
    val downloadedText = formatByteSize(progress.bytesDownloaded)
    val fraction = progress.fraction
    return when {
        progress.bytesDownloaded <= 0L -> "正在连接下载服务器…"
        fraction != null -> {
            val percent = (fraction * 100f).toInt().coerceIn(0, 100)
            "已下载 $downloadedText / ${formatByteSize(progress.totalBytes)}（$percent%）"
        }
        else -> "正在下载… 已下载 $downloadedText"
    }
}

private val UPDATE_APK_NAME_REGEX = Regex("""^CleanGoal-([A-Za-z0-9._-]+)\.apk$""")

/**
 * Removes interrupted `.part` files and installer APKs whose version is <= [installedVersion]
 * (already installed or obsolete). Installers for a *newer* not-yet-installed release are kept
 * so restarting the app does not discard a ready-to-install update.
 *
 * @return number of files deleted
 */
fun cleanupStaleUpdateFiles(destDir: File, installedVersion: String): Int {
    if (!destDir.isDirectory) return 0
    val files = destDir.listFiles() ?: return 0
    var removed = 0
    for (file in files) {
        if (!file.isFile) continue
        val name = file.name
        if (name.endsWith(".part", ignoreCase = true)) {
            if (runCatching { file.delete() }.getOrDefault(false)) removed++
            continue
        }
        val match = UPDATE_APK_NAME_REGEX.matchEntire(name) ?: continue
        val tagToken = match.groupValues[1]
        val cmp = runCatching { compareVersions(installedVersion, tagToken) }.getOrDefault(-1)
        if (cmp >= 0 && runCatching { file.delete() }.getOrDefault(false)) {
            removed++
        }
    }
    return removed
}

internal fun sha256HexString(digestBytes: ByteArray): String {
    val alphabet = "0123456789abcdef"
    val out = StringBuilder(digestBytes.size * 2)
    for (byte in digestBytes) {
        val v = byte.toInt() and 0xFF
        out.append(alphabet[v ushr 4]).append(alphabet[v and 0x0F])
    }
    return out.toString()
}

/**
 * Downloads a release APK into app-internal [destDir] (no storage permission required), streams
 * SHA-256 during download and checks it against the release's SHA256SUMS asset when present.
 *
 * Reuses an already-downloaded file when its hash matches, and removes stale or partial files on
 * failure/cancellation so app storage never accumulates leftover installers.
 */
class ApkDownloader(
    private val client: OkHttpClient,
    private val destDir: File,
) {

    suspend fun downloadApk(
        apkUrl: String,
        expectedFileName: String?,
        sha256SumsUrl: String?,
        onProgress: (ApkDownloadProgress) -> Unit = {},
    ): Result<DownloadedApk> = withContext(Dispatchers.IO) {
        val coroutineContext = currentCoroutineContext()
        val partFile = File(destDir, ".download-${System.currentTimeMillis()}.part")
        try {
            if (!isAllowedUpdateDownloadUrl(apkUrl)) {
                throw ApkDownloadException("下载地址必须使用 HTTPS 安全连接")
            }
            if (!sha256SumsUrl.isNullOrBlank() && !isAllowedUpdateDownloadUrl(sha256SumsUrl)) {
                throw ApkDownloadException("校验文件地址必须使用 HTTPS 安全连接")
            }

            val localName = safeApkFileName(
                expectedFileName
                    ?.removeSuffix(".apk")
                    ?.takeIf { it.isNotBlank() }
                    ?: "latest",
            )
            // Keep release filenames matching CleanGoal-*.apk so cleanupStaleUpdateFiles can always prune them.
            val targetFile = if (!expectedFileName.isNullOrBlank() &&
                CANONICAL_APK_NAME_REGEX.matches(expectedFileName)
            ) {
                File(destDir, expectedFileName)
            } else {
                File(destDir, localName)
            }

            if (!destDir.exists() && !destDir.mkdirs()) {
                throw ApkDownloadException("无法创建更新下载目录")
            }
            val canonicalDir = destDir.canonicalFile
            val canonicalTarget = targetFile.canonicalFile
            if (canonicalTarget.parentFile != canonicalDir) {
                throw ApkDownloadException("无效的安装包文件名")
            }

            val expectedHash: String? = if (!sha256SumsUrl.isNullOrBlank()) {
                val sumsText = fetchText(sha256SumsUrl.trim(), coroutineContext)
                parseSha256ForFile(
                    sumsText,
                    listOfNotNull(expectedFileName, targetFile.name),
                ) ?: throw ApkDownloadException("未在校验文件中找到该安装包的 SHA-256 条目")
            } else {
                null
            }

            // Fast path: reuse a previously completed, hash-verified download.
            if (expectedHash != null && targetFile.isFile && targetFile.length() > 0L) {
                val cachedSha = sha256OfFile(targetFile, coroutineContext)
                if (cachedSha.equals(expectedHash, ignoreCase = true)) {
                    cleanupOtherApks(destDir, keep = targetFile)
                    onProgress(ApkDownloadProgress(targetFile.length(), targetFile.length()))
                    return@withContext Result.success(
                        DownloadedApk(
                            file = targetFile,
                            sha256Hex = cachedSha,
                            sha256Verified = true,
                            sizeBytes = targetFile.length(),
                        ),
                    )
                }
            }

            cleanupOtherApks(destDir, keep = targetFile)
            if (partFile.exists()) partFile.delete()

            val (copiedBytes, digestHex) = streamToFile(apkUrl.trim(), partFile, coroutineContext, onProgress)

            if (expectedHash != null && !expectedHash.equals(digestHex, ignoreCase = true)) {
                partFile.delete()
                throw ApkDownloadException("安装包 SHA-256 校验不一致，已删除损坏文件，请重试")
            }

            if (targetFile.exists() && !targetFile.delete()) {
                throw ApkDownloadException("无法替换旧的安装包文件")
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            Result.success(
                DownloadedApk(
                    file = targetFile,
                    sha256Hex = digestHex,
                    sha256Verified = expectedHash != null,
                    sizeBytes = copiedBytes,
                ),
            )
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            if (t is ApkDownloadException || t is UpdateHttpException) {
                Result.failure(t)
            } else {
                Result.failure(ApkDownloadException(t.message ?: "安装包下载失败", t))
            }
        }
    }

    private fun cleanupOtherApks(dir: File, keep: File) {
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath != keep.absolutePath &&
                (file.name.endsWith(".apk", ignoreCase = true) || file.name.endsWith(".part", ignoreCase = true))
            ) {
                runCatching { file.delete() }
            }
        }
    }

    private fun fetchText(url: String, coroutineContext: CoroutineContext): String {
        val call = client.newCall(Request.Builder().url(url).get().build())
        val handle = coroutineContext.job.invokeOnCompletion { call.cancel() }
        try {
            return call.execute().use { response ->
                if (!response.isSuccessful) throw UpdateHttpException(response.code)
                response.body?.string().orEmpty()
            }
        } finally {
            handle.dispose()
        }
    }

    private fun streamToFile(
        apkUrl: String,
        partFile: File,
        coroutineContext: CoroutineContext,
        onProgress: (ApkDownloadProgress) -> Unit,
    ): Pair<Long, String> {
        val request = Request.Builder().url(apkUrl).get().build()
        val call = client.newCall(request)
        val handle = coroutineContext.job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw UpdateHttpException(response.code)
                val body = response.body ?: throw ApkDownloadException("下载响应为空")
                val totalBytes = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var copied = 0L
                var lastReported = -64L * 1024L

                partFile.outputStream().buffered(128 * 1024).use { output ->
                    body.byteStream().use { input ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            copied += read
                            if (copied - lastReported >= 128L * 1024L ||
                                (totalBytes > 0L && copied >= totalBytes)
                            ) {
                                lastReported = copied
                                onProgress(ApkDownloadProgress(copied, totalBytes))
                            }
                        }
                    }
                }

                if (!coroutineContext.isActive) throw CancellationException("Download cancelled")
                if (copied <= 0L) {
                    throw ApkDownloadException("下载的安装包为空，请重试")
                }
                if (totalBytes > 0L && copied != totalBytes) {
                    throw ApkDownloadException("安装包下载不完整，请重试")
                }
                return copied to sha256HexString(digest.digest())
            }
        } finally {
            handle.dispose()
        }
    }

    private fun sha256OfFile(file: File, coroutineContext: CoroutineContext): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                coroutineContext.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return sha256HexString(digest.digest())
    }
}
