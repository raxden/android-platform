package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The [CloudDeviceId] of this installation: a random UUID created the first time it is asked for and stored in its own
 * preferences file ([PREFERENCES_NAME]), so the app can leave that file out of its backup (a restored copy on a second
 * device would share the id and its counters). Bound as a single instance: the [Mutex] makes sure only one id is ever
 * created.
 *
 * Users already have this file. Its name, key and type never change.
 */
internal interface CloudDeviceIdLocalDataSource {

    suspend fun getDeviceId(): Answer<CloudDeviceId, Failure>

    companion object {

        /** On Android, `shared_prefs/cloud_save_device.xml` of the app. Keep it out of backups. */
        const val PREFERENCES_NAME = "cloud_save_device"
    }
}

internal class CloudDeviceIdLocalDataSourceImpl(
    private val keyValueStore: KeyValueStore,
    private val dispatcherProvider: DispatcherProvider,
) : CloudDeviceIdLocalDataSource {

    private val mutex = Mutex()

    override suspend fun getDeviceId(): Answer<CloudDeviceId, Failure> = mutex.withLock {
        withContext(dispatcherProvider.io) {
            coRunCatching { readDeviceId() ?: createDeviceId() }
                .thenFailure { error -> error.toUnknownError("Error reading the device id") }
        }
    }

    private fun readDeviceId(): CloudDeviceId? = keyValueStore.getString(DEVICE_ID_KEY)?.let(::CloudDeviceId)

    @OptIn(ExperimentalUuidApi::class)
    private fun createDeviceId(): CloudDeviceId {
        val deviceId = CloudDeviceId(Uuid.random().toString())
        val isWritten = keyValueStore.edit { putString(DEVICE_ID_KEY, deviceId.value) }
        check(isWritten) { "The device id could not be stored" }
        return deviceId
    }

    private companion object {
        const val DEVICE_ID_KEY = "device_id"
    }
}
