package com.cleangoal.app.core.update

import com.cleangoal.app.core.network.NetworkFactory
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Immutable snapshot of the latest published release metadata returned by the remote endpoint.
 * Optional asset URLs come directly from the release API response for in-app APK download.
 */
data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val htmlUrl: String,
    val body: String,
    val publishedAt: String,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0L,
    val sha256SumsUrl: String? = null,
)

/**
 * Outcome of comparing the installed version against the latest remote release.
 */
sealed interface UpdateCheckResult {
    val release: ReleaseInfo

    data class UpToDate(
        override val release: ReleaseInfo,
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        override val release: ReleaseInfo,
    ) : UpdateCheckResult
}

/**
 * Thrown when the remote release endpoint responds with a non-2xx HTTP status (e.g. 403 rate limit).
 */
class UpdateHttpException(
    val statusCode: Int,
    message: String = "HTTP $statusCode while checking for updates",
) : IOException(message)

/**
 * Pure version comparison: strips leading `v`/`V` and suffixes such as `-debug`, then compares
 * dot-separated numeric segments left to right.
 *
 * @return negative when [current] is older than [remoteTag], 0 when equal, positive when newer.
 */
fun compareVersions(current: String, remoteTag: String): Int =
    compareVersionsInternal(current, remoteTag)

private fun compareVersionsInternal(current: String, remoteTag: String): Int {
    val currentParts = parseVersionSegments(current)
    val remoteParts = parseVersionSegments(remoteTag)
    val size = maxOf(currentParts.size, remoteParts.size)
    for (index in 0 until size) {
        val left = currentParts.getOrElse(index) { 0L }
        val right = remoteParts.getOrElse(index) { 0L }
        if (left != right) {
            return if (left < right) -1 else 1
        }
    }
    return 0
}

/**
 * Converts raw Markdown release notes into short plain text (at most [maxLength] characters)
 * suitable for display inside an AlertDialog.
 */
fun formatReleaseNotesSummary(markdown: String, maxLength: Int = 400): String =
    formatReleaseNotesSummaryInternal(markdown, maxLength)

private fun formatReleaseNotesSummaryInternal(markdown: String, maxLength: Int): String {
    if (maxLength <= 0 || markdown.isBlank()) return ""
    val withoutMarkdownLinks = markdown
        .replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("\\[([^]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("https?://\\S+"), "")

    val plainText = withoutMarkdownLinks.lineSequence()
        .map { rawLine ->
            rawLine.trim()
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace(Regex("^>\\s*"), "")
                .replace(Regex("^[-*+]\\s+"), "- ")
                .replace("**", "")
                .replace("__", "")
                .replace("~~", "")
                .replace("`", "")
                .replace("*", "")
                .trim()
        }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

    return if (plainText.length <= maxLength) {
        plainText
    } else {
        plainText.take(maxLength).trimEnd()
    }
}

private fun parseVersionSegments(raw: String): List<Long> {
    val trimmed = raw.trim()
    val withoutV = when {
        trimmed.startsWith("v", ignoreCase = true) -> trimmed.substring(1)
        else -> trimmed
    }
    val core = withoutV.substringBefore('-').substringBefore('+')
    if (core.isBlank()) return emptyList()
    return core.split('.').map { segment ->
        val digits = segment.trim().takeWhile { it.isDigit() }
        when {
            digits.isEmpty() -> 0L
            else -> digits.toLongOrNull() ?: Long.MAX_VALUE
        }
    }
}

/**
 * Checks the project's GitHub Releases page for a newer version via OkHttp.
 *
 * Reads release metadata and, when available, exposes the release's APK and SHA256SUMS asset
 * URLs so the user can choose in-app download or the external browser release page.
 */
class UpdateChecker(
    private val client: OkHttpClient = NetworkFactory.createOkHttpClient(),
    private val latestReleaseUrl: String = DEFAULT_LATEST_URL,
    private val json: Json = NetworkFactory.createJson(),
) {

    suspend fun check(currentVersion: String): Result<UpdateCheckResult> {
        val releaseResult = fetchLatestRelease()
        val release = releaseResult.getOrElse { error ->
            return Result.failure(error)
        }
        return Result.success(
            if (compareVersions(currentVersion, release.tagName) < 0) {
                UpdateCheckResult.UpdateAvailable(
                    currentVersion = currentVersion,
                    release = release,
                )
            } else {
                UpdateCheckResult.UpToDate(release = release)
            },
        )
    }

    suspend fun fetchLatestRelease(): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(latestReleaseUrl)
                .header("Accept", GITHUB_JSON_ACCEPT)
                .get()
                .build()

            val release = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw UpdateHttpException(response.code)
                }
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) {
                    throw UpdateHttpException(response.code, "Empty body in release response")
                }
                parseReleaseJson(rawBody)
            }
            Result.success(release)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun parseReleaseJson(rawBody: String): ReleaseInfo {
        val root = json.parseToJsonElement(rawBody).jsonObject
        fun stringField(key: String): String =
            (root[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

        val tagName = stringField("tag_name")
        require(tagName.isNotEmpty()) { "Release response is missing tag_name" }

        val assets = (root["assets"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val assetName = (obj["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val downloadUrl = (obj["browser_download_url"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (assetName.isEmpty() || downloadUrl.isEmpty()) return@mapNotNull null
            val size = (obj["size"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
            Triple(assetName, downloadUrl, size)
        }.orEmpty()

        val apkAsset = assets
            .filter { (name, url, _) ->
                name.endsWith(".apk", ignoreCase = true) && isAllowedUpdateDownloadUrl(url)
            }
            .sortedByDescending { (name, _, _) -> name.startsWith("CleanGoal", ignoreCase = true) }
            .firstOrNull()
        val sumsAsset = assets
            .filter { (name, url, _) ->
                (name.startsWith("SHA256SUMS", ignoreCase = true) || name.endsWith(".sha256", ignoreCase = true)) &&
                    isAllowedUpdateDownloadUrl(url)
            }
            .firstOrNull()

        val rawHtmlUrl = stringField("html_url")
        val htmlUrl = if (rawHtmlUrl.startsWith("https://", ignoreCase = true)) {
            rawHtmlUrl
        } else {
            RELEASES_PAGE_URL
        }
        return ReleaseInfo(
            tagName = tagName,
            name = stringField("name"),
            htmlUrl = htmlUrl,
            body = stringField("body"),
            publishedAt = stringField("published_at"),
            apkDownloadUrl = apkAsset?.second,
            apkFileName = apkAsset?.first,
            apkSizeBytes = apkAsset?.third ?: 0L,
            sha256SumsUrl = sumsAsset?.second,
        )
    }

    companion object {
        const val DEFAULT_LATEST_URL: String =
            "https://api.github.com/repos/Mym4396/CleanGoal/releases/latest"
        const val RELEASES_PAGE_URL: String =
            "https://github.com/Mym4396/CleanGoal/releases"
        const val GITHUB_JSON_ACCEPT: String = "application/vnd.github+json"

        fun compareVersions(current: String, remoteTag: String): Int =
            compareVersionsInternal(current, remoteTag)

        fun formatReleaseNotesSummary(markdown: String, maxLength: Int = 400): String =
            formatReleaseNotesSummaryInternal(markdown, maxLength)
    }
}
