package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The [CloudSyncRecord] of the device (owner, last version, last sync, dirty flag), stored in its own preferences file
 * ([PREFERENCES_NAME]) and mirrored in memory. Bind it as a single instance: it holds the mirror and the lock that
 * keeps read-modify-write updates atomic.
 *
 * Users already have this file. Its name, keys and types never change: without `owner_uid` every user would get the
 * question of the first sync again.
 */
internal interface CloudSyncLocalDataSource {

    /** The record now and after every change. Never fails. */
    fun observeRecord(): Flow<Answer<CloudSyncRecord, Failure>>

    /** The record now. Never fails. */
    suspend fun getRecord(): Answer<CloudSyncRecord, Failure>

    /** Applies [transform] to the stored record and stores the result; returns it. */
    suspend fun update(
        transform: (CloudSyncRecord) -> CloudSyncRecord,
    ): Answer<CloudSyncRecord, Failure>

    companion object {

        /** On Android, `shared_prefs/cloud_save.xml` in the data directory of the app. */
        const val PREFERENCES_NAME = "cloud_save"
    }
}

internal class CloudSyncLocalDataSourceImpl(
    private val keyValueStore: KeyValueStore,
    private val dispatcherProvider: DispatcherProvider,
) : CloudSyncLocalDataSource {

    private val mutex = Mutex()
    private val record = MutableStateFlow(load())

    override fun observeRecord(): Flow<Answer<CloudSyncRecord, Failure>> = record.map { value -> Answer.Success(value) }

    override suspend fun getRecord(): Answer<CloudSyncRecord, Failure> = Answer.Success(record.value)

    override suspend fun update(
        transform: (CloudSyncRecord) -> CloudSyncRecord,
    ): Answer<CloudSyncRecord, Failure> = mutex.withLock {
        withContext(dispatcherProvider.io) {
            coRunCatching {
                val updated = transform(record.value)
                // Nothing to write when the transform changed nothing (marking an already dirty record dirty).
                if (updated != record.value) {
                    store(updated)
                    record.value = updated
                }
                updated
            }.thenFailure { error -> error.toUnknownError("Error saving the cloud sync record") }
        }
    }

    private fun store(
        value: CloudSyncRecord,
    ) {
        val isWritten = keyValueStore.edit {
            putString(OWNER_UID_KEY, value.ownerUid?.value)
            putOrRemove(VERSION_KEY, value.version?.value)
            putOrRemove(LAST_SYNCED_AT_KEY, value.lastSyncedAtMillis)
            putBoolean(DIRTY_KEY, value.isDirty)
        }
        check(isWritten) { "The cloud sync record could not be written" }
    }

    private fun load(): CloudSyncRecord = CloudSyncRecord(
        ownerUid = keyValueStore.getString(OWNER_UID_KEY)?.let(::CloudUserId),
        version = longOrNull(VERSION_KEY)?.let(::CloudSaveVersion),
        lastSyncedAtMillis = longOrNull(LAST_SYNCED_AT_KEY),
        isDirty = keyValueStore.getBoolean(DIRTY_KEY, false),
    )

    private fun longOrNull(
        key: String,
    ): Long? = if (keyValueStore.contains(key)) keyValueStore.getLong(key, 0L) else null

    private fun KeyValueStore.Editor.putOrRemove(
        key: String,
        value: Long?,
    ) {
        if (value == null) remove(key) else putLong(key, value)
    }

    private companion object {
        const val OWNER_UID_KEY = "owner_uid"
        const val VERSION_KEY = "version"
        const val LAST_SYNCED_AT_KEY = "last_synced_at"
        const val DIRTY_KEY = "dirty"
    }
}
