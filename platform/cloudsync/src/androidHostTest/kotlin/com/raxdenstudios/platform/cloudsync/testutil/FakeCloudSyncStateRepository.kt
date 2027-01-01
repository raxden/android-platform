package com.raxdenstudios.platform.cloudsync.testutil

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Duration

/**
 * In-memory [CloudSyncStateRepository]: the record and the status are plain state, and every event, backup, schedule
 * and lock is recorded. A hand-written fake because the record holds value classes and the API takes lambdas.
 */
internal class FakeCloudSyncStateRepository(
    record: CloudSyncRecord = CloudSyncRecord.empty,
    status: CloudSyncStatus = CloudSyncStatus.Idle,
    var appVersion: String = APP_VERSION,
    var backupResult: Answer<Unit, Failure> = Answer.Success(Unit),
) : CloudSyncStateRepository {

    val recordState = MutableStateFlow(record)
    val statusState = MutableStateFlow(status)
    val statuses = mutableListOf<CloudSyncStatus>()
    val events = mutableListOf<CloudSyncEvent>()
    val backups = mutableListOf<ByteArray>()
    val eventFlow = MutableSharedFlow<CloudSyncEvent>(extraBufferCapacity = 16)
    var scheduledUploads = 0
    val delayedUploads = mutableListOf<Duration>()
    var cancelledUploads = 0
    var lockCount = 0
    var lockDepth = 0
    var generation = 0L

    /** When it returns a failure, the record is not written. Called with the number of writes so far. */
    var recordFailure: (Int) -> Failure? = { null }
    private var recordWrites = 0

    val record: CloudSyncRecord
        get() = recordState.value

    val status: CloudSyncStatus
        get() = statusState.value

    override fun observeRecord(): Flow<Answer<CloudSyncRecord, Failure>> =
        recordState.map { value -> Answer.Success(value) }

    override suspend fun getRecord(): Answer<CloudSyncRecord, Failure> = Answer.Success(recordState.value)

    override suspend fun updateRecord(
        transform: (CloudSyncRecord) -> CloudSyncRecord,
    ): Answer<CloudSyncRecord, Failure> {
        recordFailure(recordWrites++)?.let { failure -> return Answer.Failure(failure) }
        recordState.value = transform(recordState.value)
        return Answer.Success(recordState.value)
    }

    override fun observeStatus(): Flow<Answer<CloudSyncStatus, Failure>> =
        statusState.map { value -> Answer.Success(value) }

    override suspend fun getStatus(): Answer<CloudSyncStatus, Failure> = Answer.Success(statusState.value)

    override suspend fun setStatus(
        status: CloudSyncStatus,
    ): Answer<Unit, Failure> {
        statuses += status
        statusState.value = status
        return Answer.Success(Unit)
    }

    override fun observeEvents(): Flow<CloudSyncEvent> = eventFlow

    override suspend fun publish(
        event: CloudSyncEvent,
    ): Answer<Unit, Failure> {
        events += event
        eventFlow.tryEmit(event)
        return Answer.Success(Unit)
    }

    override suspend fun <T> withSyncLock(
        block: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure> {
        lockCount++
        lockDepth++
        return try {
            block()
        } finally {
            lockDepth--
        }
    }

    override suspend fun scheduleUpload(): Answer<Unit, Failure> {
        scheduledUploads++
        return Answer.Success(Unit)
    }

    override suspend fun scheduleUploadAfter(
        delay: Duration,
    ): Answer<Unit, Failure> {
        delayedUploads += delay
        return Answer.Success(Unit)
    }

    override suspend fun cancelUpload(): Answer<Unit, Failure> {
        cancelledUploads++
        return Answer.Success(Unit)
    }

    override suspend fun writeBackup(
        payload: ByteArray,
    ): Answer<Unit, Failure> {
        if (backupResult is Answer.Success) backups += payload
        return backupResult
    }

    override suspend fun getAppVersion(): Answer<String, Failure> = Answer.Success(appVersion)

    override fun getChangeGeneration(): Long = generation

    override suspend fun markDirty(): Answer<Unit, Failure> {
        generation++
        if (!recordState.value.isDirty) recordState.value = recordState.value.copy(isDirty = true)
        return Answer.Success(Unit)
    }

    override suspend fun markSynced(
        owner: CloudUserId,
        version: CloudSaveVersion,
        atMillis: Long,
        changeGeneration: Long,
    ): Answer<Unit, Failure> {
        val record = recordState.value
        recordState.value = record.copy(
            ownerUid = owner,
            version = version,
            lastSyncedAtMillis = atMillis,
            isDirty = record.isDirty && generation != changeGeneration,
        )
        return Answer.Success(Unit)
    }

    companion object {
        const val APP_VERSION = "1.23.0"
    }
}
