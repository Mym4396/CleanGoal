package com.cleangoal.app.core.network

import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object NetworkFactory {

    /**
     * Clean, generic mobile browser User-Agent with zero device/tracking identifiers.
     */
    const val DEFAULT_MOBILE_USER_AGENT: String =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private const val HTTP_CACHE_SIZE_BYTES = ImageLoadingPolicy.HTTP_API_CACHE_MAX_BYTES // 20 MB
    private const val IMAGE_DISK_CACHE_SIZE_BYTES = ImageLoadingPolicy.IMAGE_DISK_CACHE_MAX_BYTES // 144 MB
    private const val TIMEOUT_SECONDS = 15L

    fun createJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }

    fun createOkHttpClient(
        cacheDir: File? = null,
        isDebug: Boolean = false,
        userAgent: String = DEFAULT_MOBILE_USER_AGENT,
        defaultHeaders: Map<String, String> = emptyMap(),
        extraInterceptors: List<Interceptor> = emptyList(),
    ): OkHttpClient {
        val headerInterceptor = Interceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
            if (original.header("User-Agent") == null) {
                builder.header("User-Agent", userAgent)
            }
            if (original.header("Accept-Language") == null) {
                builder.header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.5")
            }
            defaultHeaders.forEach { (key, value) ->
                if (original.header(key) == null) {
                    builder.header(key, value)
                }
            }
            chain.proceed(builder.build())
        }

        val builder = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
        extraInterceptors.forEach(builder::addInterceptor)
        builder.addInterceptor(headerInterceptor)

        if (cacheDir != null) {
            val httpCacheDir = File(cacheDir, "http_cache")
            builder.cache(Cache(httpCacheDir, HTTP_CACHE_SIZE_BYTES))
        }

        if (isDebug) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    fun createRetrofit(
        baseUrl: String,
        okHttpClient: OkHttpClient,
        json: Json = createJson(),
    ): Retrofit {
        val normalizedBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()
    }

    /**
     * Derives an OkHttpClient dedicated to Coil image/GIF fetching without mutating the shared
     * Retrofit client.
     *
     * - Shares connectionPool, dispatcher, interceptors (User-Agent / Accept-Language headers),
     *   and timeouts with [okHttpClient] via OkHttp's `newBuilder()`.
     * - Disables OkHttp's small shared HTTP `cache` (`http_cache`, 20 MB) for image requests only.
     *   Coil's HttpUriFetcher already maintains its own image DiskCache (`image_cache`, with
     *   `respectCacheHeaders(false)`). With OkHttp's cache also enabled, every image response was
     *   written to disk twice, multi-megabyte GIFs evicted cached API JSON responses and each other,
     *   and responses with strict `Cache-Control` headers were not cached by OkHttp anyway.
     */
    fun createImageOkHttpClient(okHttpClient: OkHttpClient): OkHttpClient =
        okHttpClient.newBuilder()
            .cache(null)
            .build()

    fun createImageLoader(
        context: Context,
        okHttpClient: OkHttpClient,
    ): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .okHttpClient(createImageOkHttpClient(okHttpClient))
            .components {
                // ImageDecoderDecoder (API 28+) produces AnimatedImageDrawable for GIFs (auto-played
                // by Coil's DrawablePainter + ScaleDrawable) and handles animated WebP/HEIF too.
                // Keep enforceMinimumFrameDelay default (true) so frame timing stays faithful.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "image_cache"))
                    .maxSizeBytes(IMAGE_DISK_CACHE_SIZE_BYTES)
                    .build()
            }
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
