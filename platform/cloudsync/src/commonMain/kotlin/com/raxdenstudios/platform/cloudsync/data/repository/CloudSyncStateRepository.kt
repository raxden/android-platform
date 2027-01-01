package com.raxdenstudios.platform.cloudsync.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.platform.cloudsync.data.datasource.local.AppVersionLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSaveBackupLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudSyncStatusLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutor
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

/**
 * The device side of the sync: the persisted [CloudSyncRecord], the in-process [CloudSyncStatus], its events and lock,
 * the background upload, the backup written before an import and the app version written in the save.
 */
internal interface CloudSyncStateRepository {

    fun observeRecord(): Flow<Answer<CloudSyncRecord, Failure>>

    suspend fun getRecord(): Answer<CloudSyncRecord, Failure>

    suspend fun updateRecord(
        transform: (CloudSyncRecord) -> CloudSyncRecord,
    ): Answer<CloudSyncRecord, Failure>

    fun observeStatus(): Flow<Answer<CloudSyncStatus, Failure>>

    suspend fun getStatus(): Answer<CloudSyncStatus, Failure>

    suspend fun setStatus(
        status: CloudSyncStatus,
    ): Answer<Unit, Failure>

    fun observeEvents(): Flow<CloudSyncEvent>

    suspend fun publish(
        event: CloudSyncEvent,
    ): Answer<Unit, Failure>

    suspend fun <T> withSyncLock(
        block: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure>

    suspend fun scheduleUpload(): Answer<Unit, Failure>

    /** Schedules the background upload no sooner than [delay] from now (`Retry-After`), replacing the one enqueued. */
    suspend fun scheduleUploadAfter(
        delay: Duration,
    ): Answer<Unit, Failure>

    suspend fun cancelUpload(): Answer<Unit, Failure>

    suspend fun writeBackup(
        payload: ByteArray,
    ): Answer<Unit, Failure>

    suspend fun getAppVersion(): Answer<String, Failure>

    /** The local change generation, read by a sync before it exports the device. */
    fun getChangeGeneration(): Long

    /**
     * Counts a local change and marks the record dirty. The flag is only written when it was clean; the generation
     * moves on every change, so a sync running meanwhile keeps the flag.
     */
    suspend fun markDirty(): Answer<Unit, Failure>

    /**
     * Records a sync that ended well: [owner], [version] and [atMillis]. The dirty flag is cleared only when the
     * generation is still [changeGeneration], the one read before the export.
     */
    suspend fun markSynced(
        owner: CloudUserId,
        version: CloudSaveVersion,
        atMillis: Long,
        changeGeneration: Long,
    ): Answer<Unit, Failure>
}

internal class CloudSyncStateRepositoryImpl(
    private val cloudSyncLocalDataSource: CloudSyncLocalDataSource,
    private val cloudSyncStatusLocalDataSource: CloudSyncStatusLocalDataSource,
    private val cloudSyncWorkExecutor: CloudSyncWorkExecutor,
    private val cloudSaveBackupLocalDataSource: CloudSaveBackupLocalDataSource,
    private val appVersionLocalDataSource: AppVersionLocalDataSource,
) : CloudSyncStateRepository {

    override fun observeRecord(): Flow<Answer<CloudSyncRecord, Failure>> = cloudSyncLocalDataSource.observeRecord()

    override suspend fun getRecord(): Answer<CloudSyncRecord, Failure> = cloudSyncLocalDataSource.getRecord()

    override suspend fun updateRecord(
        transform: (CloudSyncRecord) -> CloudSyncRecord,
    ): Answer<CloudSyncRecord, Failure> = cloudSyncLocalDataSource.update(transform)

    override fun observeStatus(): Flow<Answer<CloudSyncStatus, Failure>> =
        cloudSyncStatusLocalDataSource.observeStatus()

    override suspend fun getStatus(): Answer<CloudSyncStatus, Failure> = cloudSyncStatusLocalDataSource.getStatus()

    override suspend fun setStatus(
        status: CloudSyncStatus,
    ): Answer<Unit, Failure> = cloudSyncStatusLocalDataSource.setStatus(status)

    override fun observeEvents(): Flow<CloudSyncEvent> = cloudSyncStatusLocalDataSource.observeEvents()

    override suspend fun publish(
        event: CloudSyncEvent,
    ): Answer<Unit, Failure> = cloudSyncStatusLocalDataSource.publish(event)

    override suspend fun <T> withSyncLock(
        block: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure> = cloudSyncStatusLocalDataSource.withLock(block)

    override suspend fun scheduleUpload(): Answer<Unit, Failure> = cloudSyncWorkExecutor.scheduleUpload()

    override suspend fun scheduleUploadAfter(
        delay: Duration,
    ): Answer<Unit, Failure> = cloudSyncWorkExecutor.scheduleUploadAfter(delay)

    override suspend fun cancelUpload(): Answer<Unit, Failure> = cloudSyncWorkExecutor.cancelUpload()

    override suspend fun writeBackup(
        payload: ByteArray,
    ): Answer<Unit, Failure> = cloudSaveBackupLocalDataSource.write(payload)

    override suspend fun getAppVersion(): Answer<String, Failure> = appVersionLocalDataSource.getAppVersion()

    override fun getChangeGeneration(): Long = cloudSyncStatusLocalDataSource.getChangeGeneration()

    override suspend fun markDirty(): Answer<Unit, Failure> {
        cloudSyncStatusLocalDataSource.bumpChangeGeneration()
        return cloudSyncLocalDataSource.update { record -> if (record.isDirty) record else record.copy(isDirty = true) }
            .then { }
    }

    override suspend fun markSynced(
        owner: CloudUserId,
        version: CloudSaveVersion,
        atMillis: Long,
        changeGeneration: Long,
    ): Answer<Unit, Failure> = cloudSyncLocalDataSource.update { record ->
        val changedMeanwhile = cloudSyncStatusLocalDataSource.getChangeGeneration() != changeGeneration
        record.copy(
            ownerUid = owner,
            version = version,
            lastSyncedAtMillis = atMillis,
            isDirty = record.isDirty && changedMeanwhile,
        )
    }.then { }
}
