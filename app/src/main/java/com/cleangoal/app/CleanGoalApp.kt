package com.cleangoal.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.ui.convergeAppIconOnColdStart
import com.cleangoal.app.core.update.ApkDownloader
import com.cleangoal.app.core.update.UpdateChecker
import com.cleangoal.app.core.update.UpdateSessionManager
import com.cleangoal.app.core.update.cleanupStaleUpdateFiles
import com.cleangoal.app.data.di.DataContainer
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

class CleanGoalApp : Application(), ImageLoaderFactory {

    lateinit var coreContainer: CoreContainer
        private set

    /**
     * First preferences snapshot read synchronously during process start so Compose's initial
     * frame renders with the exact saved theme instead of flashing a default light skeleton.
     */
    lateinit var initialPreferences: UserPreferences
        private set

    val dataContainer: DataContainer by lazy {
        DataContainer(coreContainer)
    }

    /** Shared HTTP client for update check + APK download so connection pools are reused. */
    val updateHttpClient: OkHttpClient by lazy {
        NetworkFactory.createOkHttpClient()
            .newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** Process-lifetime update session so rotation or page navigation never aborts a download. */
    val updateSessionManager: UpdateSessionManager by lazy {
        UpdateSessionManager(
            updateChecker = UpdateChecker(client = updateHttpClient),
            downloader = ApkDownloader(
                client = updateHttpClient,
                destDir = File(filesDir, "updates"),
            ),
        )
    }

    override fun onCreate() {
        super.onCreate()
        coreContainer = CoreContainer(applicationContext)
        initialPreferences = runCatching {
            runBlocking { coreContainer.preferencesRepository.preferences.first() }
        }.getOrDefault(UserPreferences())

        // Align launcher icon aliases once per cold process start before any Activity is created.
        runCatching { convergeAppIconOnColdStart(applicationContext, initialPreferences.appIconStyle) }

        // Clean up .part leftovers and installers for versions already installed on this device.
        val updatesDir = File(filesDir, "updates")
        val installedVersion = BuildConfig.VERSION_NAME
        Executors.newSingleThreadExecutor().let { executor ->
            executor.execute {
                runCatching { cleanupStaleUpdateFiles(updatesDir, installedVersion) }
                executor.shutdown()
            }
        }
    }

    override fun newImageLoader(): ImageLoader = coreContainer.imageLoader
}
