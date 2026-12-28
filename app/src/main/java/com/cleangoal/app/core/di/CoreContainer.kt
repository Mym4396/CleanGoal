package com.cleangoal.app.core.di

import android.content.Context
import coil.ImageLoader
import com.cleangoal.app.BuildConfig
import com.cleangoal.app.core.database.CleanGoalDatabase
import com.cleangoal.app.core.network.DataSourceRoutingInterceptor
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * Manual dependency container for core infrastructure singletons.
 * Wave 2 data/repository modules can wrap this in DataContainer(coreContainer) without touching core/.
 */
class CoreContainer(
    val appContext: Context,
) {
    val json: Json by lazy {
        NetworkFactory.createJson()
    }

    val okHttpClient: OkHttpClient by lazy {
        NetworkFactory.createOkHttpClient(
            cacheDir = appContext.cacheDir,
            isDebug = BuildConfig.DEBUG,
            extraInterceptors = listOf(DataSourceRoutingInterceptor()),
        )
    }

    val imageLoader: ImageLoader by lazy {
        NetworkFactory.createImageLoader(
            context = appContext,
            okHttpClient = okHttpClient,
        )
    }

    val database: CleanGoalDatabase by lazy {
        CleanGoalDatabase.create(appContext)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository.create(appContext)
    }

    fun createRetrofit(baseUrl: String): Retrofit =
        NetworkFactory.createRetrofit(
            baseUrl = baseUrl,
            okHttpClient = okHttpClient,
            json = json,
        )
}
