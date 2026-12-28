package com.cleangoal.app.core.network

import java.io.IOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Runtime-configured remote endpoint bundle supplied by the user.
 * No third-party commercial service domains are bundled in this repository.
 */
data class DataSourceEndpoints(
    val feedBaseUrl: String = "",
    val statsBaseUrl: String = "",
    val webBaseUrl: String = "",
) {
    val isConfigured: Boolean
        get() = feedBaseUrl.isNotBlank() && statsBaseUrl.isNotBlank()

    val displayHostSummary: String
        get() = if (isConfigured) {
            feedBaseUrl.toHttpUrlOrNull()?.host ?: "未配置"
        } else {
            "未配置"
        }
}

/**
 * Raised by [DataSourceRoutingInterceptor] when a request targets an internal placeholder host
 * before the user has configured real endpoints in Settings -> 数据源配置.
 */
class DataSourceNotConfiguredException(
    message: String = DataSourceConfig.NOT_CONFIGURED_MESSAGE,
) : IOException(message)

/**
 * Centralized runtime data-source registry using RFC 2606 `.invalid` placeholder hosts for
 * Retrofit base URLs. Real HTTPS endpoints are supplied solely by the user at runtime and
 * persisted locally in DataStore.
 */
object DataSourceConfig {
    const val FEED_PLACEHOLDER_HOST: String = "feed.datasource.invalid"
    const val STATS_PLACEHOLDER_HOST: String = "stats.datasource.invalid"

    const val FEED_BASE_URL: String = "https://$FEED_PLACEHOLDER_HOST/"
    const val STATS_BASE_URL: String = "https://$STATS_PLACEHOLDER_HOST/"

    const val NOT_CONFIGURED_MESSAGE: String =
        "尚未配置数据源，请前往「设置 → 数据源配置」填写或导入接口地址"

    private val endpointsRef = AtomicReference(DataSourceEndpoints())
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private val prettyJson = Json { prettyPrint = true }

    fun currentEndpoints(): DataSourceEndpoints = endpointsRef.get()

    val isConfigured: Boolean
        get() = endpointsRef.get().isConfigured

    fun updateEndpoints(endpoints: DataSourceEndpoints) {
        val normalizedFeed = normalizeBaseUrl(endpoints.feedBaseUrl, trailingSlash = true).getOrDefault("")
        val normalizedStats = normalizeBaseUrl(endpoints.statsBaseUrl, trailingSlash = true).getOrDefault("")
        val normalizedWeb = normalizeBaseUrl(endpoints.webBaseUrl, trailingSlash = false).getOrDefault("")
        val normalized = DataSourceEndpoints(
            feedBaseUrl = normalizedFeed,
            statsBaseUrl = normalizedStats,
            webBaseUrl = normalizedWeb,
        )
        val previous = endpointsRef.getAndSet(normalized)
        if (previous != normalized) {
            _revision.value = _revision.value + 1L
        }
    }

    fun clearEndpoints() {
        updateEndpoints(DataSourceEndpoints())
    }

    fun normalizeBaseUrl(raw: String, trailingSlash: Boolean): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.success("")
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("接口地址必须使用 HTTPS 协议"))
        }
        val parsed = trimmed.toHttpUrlOrNull()
        val host = parsed?.host?.lowercase(Locale.US).orEmpty()
        if (parsed == null ||
            host.isBlank() ||
            host == FEED_PLACEHOLDER_HOST ||
            host == STATS_PLACEHOLDER_HOST
        ) {
            return Result.failure(IllegalArgumentException("请输入有效的 HTTPS 域名地址"))
        }
        val withoutTrailingSlashes = trimmed.trimEnd('/')
        return Result.success(if (trailingSlash) "$withoutTrailingSlashes/" else withoutTrailingSlashes)
    }

    fun validateAndBuildEndpoints(
        feedRaw: String,
        statsRaw: String,
        webRaw: String,
    ): Result<DataSourceEndpoints> {
        val feedResult = normalizeBaseUrl(feedRaw, trailingSlash = true)
        val feed = feedResult.getOrElse { return Result.failure(it) }
        if (feed.isEmpty()) {
            return Result.failure(IllegalArgumentException("请填写资讯与赛程接口地址（feedBaseUrl）"))
        }

        val statsResult = normalizeBaseUrl(statsRaw, trailingSlash = true)
        val stats = statsResult.getOrElse { return Result.failure(it) }
        if (stats.isEmpty()) {
            return Result.failure(IllegalArgumentException("请填写赛事与统计接口地址（statsBaseUrl）"))
        }

        val webResult = normalizeBaseUrl(webRaw, trailingSlash = false)
        val web = webResult.getOrElse { return Result.failure(it) }

        return Result.success(
            DataSourceEndpoints(
                feedBaseUrl = feed,
                statsBaseUrl = stats,
                webBaseUrl = web,
            ),
        )
    }

    fun parseEndpointsJson(
        rawJson: String,
        json: Json = NetworkFactory.createJson(),
    ): Result<DataSourceEndpoints> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("JSON 内容不能为空"))
        }
        val obj: JsonObject = try {
            json.parseToJsonElement(trimmed).jsonObject
        } catch (_: Throwable) {
            return Result.failure(IllegalArgumentException("JSON 格式无效，请检查括号与引号"))
        }
        fun field(primary: String, fallback: String): String =
            ((obj[primary] ?: obj[fallback]) as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

        return validateAndBuildEndpoints(
            feedRaw = field("feedBaseUrl", "feed_base_url"),
            statsRaw = field("statsBaseUrl", "stats_base_url"),
            webRaw = field("webBaseUrl", "web_base_url"),
        )
    }

    fun exportEndpointsJson(endpoints: DataSourceEndpoints): String {
        val obj = if (endpoints.isConfigured) {
            buildJsonObject {
                put("feedBaseUrl", endpoints.feedBaseUrl)
                put("statsBaseUrl", endpoints.statsBaseUrl)
                put("webBaseUrl", endpoints.webBaseUrl)
            }
        } else {
            buildJsonObject {
                put("feedBaseUrl", "https://api.example.com/")
                put("statsBaseUrl", "https://stats.example.com/")
                put("webBaseUrl", "https://www.example.com")
            }
        }
        return prettyJson.encodeToString(JsonObject.serializer(), obj)
    }

    fun feedUrl(path: String): String =
        "$FEED_BASE_URL${path.removePrefix("/")}"

    fun stripFeedBasePrefix(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val activeFeed = currentEndpoints().feedBaseUrl
        if (activeFeed.isNotBlank() && trimmed.startsWith(activeFeed, ignoreCase = true)) {
            return trimmed.substring(activeFeed.length).removePrefix("/")
        }
        if (trimmed.startsWith(FEED_BASE_URL, ignoreCase = true)) {
            return trimmed.substring(FEED_BASE_URL.length).removePrefix("/")
        }
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            trimmed.removePrefix("/")
        }
    }

    fun articleShareUrl(articleId: String): String {
        val web = currentEndpoints().webBaseUrl
        return if (web.isBlank()) "" else "$web/article/$articleId"
    }

    fun matchShareUrl(matchId: String): String {
        val web = currentEndpoints().webBaseUrl
        return if (web.isBlank()) "" else "$web/matchDetail/$matchId"
    }
}

/**
 * Rewrites requests aimed at internal `.invalid` placeholder hosts to the user-configured HTTPS
 * endpoints at request time, preserving encoded path segments (including any base path prefix)
 * and query parameters. Non-placeholder hosts pass through untouched.
 */
class DataSourceRoutingInterceptor(
    private val endpointsProvider: () -> DataSourceEndpoints = DataSourceConfig::currentEndpoints,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val origUrl = request.url
        val endpoints = endpointsProvider()
        val targetBaseRaw = when (origUrl.host.lowercase(Locale.US)) {
            DataSourceConfig.FEED_PLACEHOLDER_HOST -> endpoints.feedBaseUrl
            DataSourceConfig.STATS_PLACEHOLDER_HOST -> endpoints.statsBaseUrl
            else -> null
        } ?: return chain.proceed(request)

        if (targetBaseRaw.isBlank()) {
            throw DataSourceNotConfiguredException()
        }
        val targetBase = targetBaseRaw.toHttpUrlOrNull()
            ?: throw DataSourceNotConfiguredException("数据源地址无效，请重新配置")

        val builder = targetBase.newBuilder()
            .encodedPath("/")

        val baseSegments = targetBase.encodedPathSegments.let { segs ->
            if (segs.size == 1 && segs[0].isEmpty()) {
                emptyList()
            } else if (segs.isNotEmpty() && segs.last().isEmpty()) {
                segs.dropLast(1)
            } else {
                segs
            }
        }
        val origSegments = origUrl.encodedPathSegments.let { segs ->
            if (segs.size == 1 && segs[0].isEmpty()) emptyList() else segs
        }
        for (segment in baseSegments) {
            if (segment.isNotEmpty()) builder.addEncodedPathSegment(segment)
        }
        for (segment in origSegments) {
            builder.addEncodedPathSegment(segment)
        }
        builder.encodedQuery(origUrl.encodedQuery)

        val rewrittenUrl = builder.build()
        return chain.proceed(request.newBuilder().url(rewrittenUrl).build())
    }
}
