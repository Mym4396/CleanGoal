package com.cleangoal.app.core.preferences

import android.content.Context
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.network.DataSourceEndpoints
import com.cleangoal.app.core.network.NetworkFactory
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Redundant local backup mirror for user-configured [DataSourceEndpoints].
 * Protects configured endpoints against DataStore corruption, transient I/O errors,
 * or incomplete writes during process restarts and in-place app updates.
 */
interface DataSourceBackupStore {
    fun read(): DataSourceEndpoints?
    fun write(endpoints: DataSourceEndpoints)
    fun clear()
}

class FileDataSourceBackupStore(
    private val file: File,
    private val json: Json = NetworkFactory.createJson(),
) : DataSourceBackupStore {

    private val ioLock = Any()

    private fun tempFile(): File =
        file.parentFile?.let { File(it, "${file.name}.tmp") } ?: File("${file.path}.tmp")

    override fun read(): DataSourceEndpoints? = synchronized(ioLock) {
        if (!file.exists() || !file.isFile) return null
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        if (raw.isBlank()) return null
        DataSourceConfig.parseEndpointsJson(raw, json)
            .getOrNull()
            ?.takeIf { it.isConfigured }
    }

    override fun write(endpoints: DataSourceEndpoints) = synchronized(ioLock) {
        if (!endpoints.isConfigured) {
            clearUnlocked()
            return
        }

        val normalized = DataSourceConfig.validateAndBuildEndpoints(
            feedRaw = endpoints.feedBaseUrl,
            statsRaw = endpoints.statsBaseUrl,
            webRaw = endpoints.webBaseUrl,
        ).getOrElse {
            DataSourceEndpoints(
                feedBaseUrl = endpoints.feedBaseUrl.trim(),
                statsBaseUrl = endpoints.statsBaseUrl.trim(),
                webBaseUrl = endpoints.webBaseUrl.trim(),
            )
        }

        val payload = buildJsonObject {
            put("schemaVersion", SCHEMA_VERSION)
            put("feedBaseUrl", normalized.feedBaseUrl)
            put("statsBaseUrl", normalized.statsBaseUrl)
            put("webBaseUrl", normalized.webBaseUrl)
        }
        val encodedBytes = json.encodeToString(JsonObject.serializer(), payload)
            .toByteArray(Charsets.UTF_8)

        file.parentFile?.mkdirs()
        val tmp = tempFile()
        FileOutputStream(tmp).use { fos ->
            fos.write(encodedBytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }

        replaceAtomically(tmp = tmp, target = file, fallbackBytes = encodedBytes)
    }

    override fun clear() = synchronized(ioLock) {
        clearUnlocked()
    }

    private fun clearUnlocked() {
        val tmp = tempFile()
        runCatching { if (tmp.exists()) tmp.delete() }
        runCatching { if (file.exists()) file.delete() }
    }

    private fun replaceAtomically(
        tmp: File,
        target: File,
        fallbackBytes: ByteArray,
    ) {
        val tmpPath = tmp.toPath()
        val targetPath = target.toPath()
        try {
            Files.move(
                tmpPath,
                targetPath,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
            return
        } catch (_: Throwable) {
            // Fall through to non-atomic move when the filesystem forbids atomic replace.
        }

        try {
            Files.move(tmpPath, targetPath, StandardCopyOption.REPLACE_EXISTING)
            return
        } catch (_: Throwable) {
            // Fall through to delete + rename / direct write fallback.
        }

        if (target.exists()) {
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            FileOutputStream(target).use { fos ->
                fos.write(fallbackBytes)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            runCatching { if (tmp.exists()) tmp.delete() }
        }
    }

    companion object {
        const val SCHEMA_VERSION: Int = 1
        const val DEFAULT_FILE_NAME: String = "cleangoal_datasource_backup.json"

        fun create(context: Context): FileDataSourceBackupStore =
            FileDataSourceBackupStore(
                file = File(context.applicationContext.filesDir, DEFAULT_FILE_NAME),
            )
    }
}
