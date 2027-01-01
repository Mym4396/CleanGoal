package com.cleangoal.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.network.DataSourceEndpoints
import com.cleangoal.app.core.network.NetworkFactory
import com.cleangoal.app.core.preferences.FileDataSourceBackupStore
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.ui.convergeAppIconOnColdStart
import com.cleangoal.app.core.update.UpdateChecker
import com.cleangoal.app.core.update.UpdateSessionManager
import com.cleangoal.app.data.di.DataContainer
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

class CleanGoalApp : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var coreContainer: CoreContainer
        private set

    /**
     * First preferences snapshot read synchronously during process start so Compose's initial
     * frame renders with the exact saved theme and configured data source endpoints.
     */
    lateinit var initialPreferences: UserPreferences
        private set

    val dataContainer: DataContainer by lazy {
        DataContainer(coreContainer)
    }

    /** Shared HTTP client for lightweight GitHub Releases metadata checks. */
    val updateHttpClient: OkHttpClient by lazy {
        NetworkFactory.createOkHttpClient()
    }

    /** Process-lifetime update check session so rotation never loses the check result. */
    val updateSessionManager: UpdateSessionManager by lazy {
        UpdateSessionManager(
            updateChecker = UpdateChecker(client = updateHttpClient),
        )
    }

    override fun onCreate() {
        super.onCreate()
        coreContainer = CoreContainer(applicationContext)

        // Reconcile DataStore and the atomic backup mirror before any Activity or ViewModel runs.
        val restoredEndpoints = runCatching {
            runBlocking(Dispatchers.IO) {
                coreContainer.preferencesRepository.restoreOrSyncDataSourceEndpoints()
            }
        }.getOrNull()
            ?: runCatching { FileDataSourceBackupStore.create(applicationContext).read() }.getOrNull()
            ?: DataSourceEndpoints()

        val loadedPreferences = runCatching {
            runBlocking(Dispatchers.IO) {
                coreContainer.preferencesRepository.preferences.first()
            }
        }.getOrDefault(UserPreferences())

        initialPreferences = if (!loadedPreferences.isDataSourceConfigured && restoredEndpoints.isConfigured) {
            loadedPreferences.copy(
                dataSourceFeedBaseUrl = restoredEndpoints.feedBaseUrl,
                dataSourceStatsBaseUrl = restoredEndpoints.statsBaseUrl,
                dataSourceWebBaseUrl = restoredEndpoints.webBaseUrl,
            )
        } else {
            loadedPreferences
        }

        // Restore user-configured endpoints before any Activity or ViewModel initiates requests.
        DataSourceConfig.updateEndpoints(initialPreferences.dataSourceEndpoints)

        // Continuously keep DataSourceConfig aligned with persisted preferences across the process lifetime.
        appScope.launch {
            coreContainer.preferencesRepository.preferences
                .map { it.dataSourceEndpoints }
                .distinctUntilChanged()
                .collect { endpoints ->
                    DataSourceConfig.updateEndpoints(endpoints)
                }
        }

        // Align launcher icon aliases once per cold process start before any Activity is created.
        runCatching { convergeAppIconOnColdStart(applicationContext, initialPreferences.appIconStyle) }

        // Remove any legacy installer cache left behind by earlier versions (< 1.2.0).
        val legacyUpdatesDir = File(filesDir, "updates")
        Executors.newSingleThreadExecutor().let { executor ->
            executor.execute {
                runCatching {
                    if (legacyUpdatesDir.exists()) {
                        legacyUpdatesDir.deleteRecursively()
                    }
                }
                executor.shutdown()
            }
        }
    }

    override fun newImageLoader(): ImageLoader = coreContainer.imageLoader
}
