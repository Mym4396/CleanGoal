package com.cleangoal.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.core.update.ApkDownloader
import com.cleangoal.app.core.update.UpdateChecker
import com.cleangoal.app.core.update.UpdateSessionManager
import com.cleangoal.app.core.update.cleanupStaleUpdateFiles
import com.cleangoal.app.data.di.DataContainer
import java.io.File
import java.util.concurrent.Executors
import okhttp3.OkHttpClient

class CleanGoalApp : Application(), ImageLoaderFactory {

    lateinit var coreContainer: CoreContainer
        private set

    val dataContainer: DataContainer by lazy {
        DataContainer(coreContainer)
    }

    /** Shared HTTP client for update check + APK download so connection pools are reused. */
    val updateHttpClient: OkHttpClient by lazy {
        NetworkFactory.createOkHttpClient()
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
