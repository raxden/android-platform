package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the sync is doing in this process: its [CloudSyncStatus], the [CloudSyncEvent]s it publishes and the lock
 * that lets only one sync (or account operation) run at a time, whoever starts it (the foreground, a local change,
 * the background worker, a button of the app). Nothing here survives the process. Bind it as a single instance.
 */
internal interface CloudSyncStatusLocalDataSource {

    /** The status now and after every change. Never fails. */
    fun observeStatus(): Flow<Answer<CloudSyncStatus, Failure>>

    /** The status now. Never fails. */
    suspend fun getStatus(): Answer<CloudSyncStatus, Failure>

    suspend fun setStatus(
        status: CloudSyncStatus,
    ): Answer<Unit, Failure>

    /** Every event published from now on; none is replayed. Never fails. */
    fun observeEvents(): Flow<CloudSyncEvent>

    /** Publishes [event] to the current collectors; dropped when nobody collects or the buffer is full. */
    suspend fun publish(
        event: CloudSyncEvent,
    ): Answer<Unit, Failure>

    /** Runs [block] while holding the sync lock, waiting for the sync that holds it to end. */
    suspend fun <T> withLock(
        block: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure>

    /** How many local changes this process has seen; only compared within the process, never stored. */
    fun getChangeGeneration(): Long

    /** Counts one more local change and returns the new generation. */
    fun bumpChangeGeneration(): Long
}

internal class CloudSyncStatusLocalDataSourceImpl : CloudSyncStatusLocalDataSource {

    private val mutex = Mutex()
    private val status = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Idle)
    private val events = MutableSharedFlow<CloudSyncEvent>(extraBufferCapacity = EVENT_BUFFER)
    private val changeGeneration = MutableStateFlow(0L)

    override fun observeStatus(): Flow<Answer<CloudSyncStatus, Failure>> = status.map { value -> Answer.Success(value) }

    override suspend fun getStatus(): Answer<CloudSyncStatus, Failure> = Answer.Success(status.value)

    override suspend fun setStatus(
        status: CloudSyncStatus,
    ): Answer<Unit, Failure> {
        this.status.value = status
        return Answer.Success(Unit)
    }

    override fun observeEvents(): Flow<CloudSyncEvent> = events

    override suspend fun publish(
        event: CloudSyncEvent,
    ): Answer<Unit, Failure> {
        events.tryEmit(event)
        return Answer.Success(Unit)
    }

    override suspend fun <T> withLock(
        block: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure> = mutex.withLock { block() }

    override fun getChangeGeneration(): Long = changeGeneration.value

    override fun bumpChangeGeneration(): Long = changeGeneration.updateAndGet { generation -> generation + 1 }

    private companion object {
        const val EVENT_BUFFER = 16
    }
}
