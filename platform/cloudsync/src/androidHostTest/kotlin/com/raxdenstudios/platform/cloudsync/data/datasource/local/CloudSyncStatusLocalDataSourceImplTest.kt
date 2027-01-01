package com.raxdenstudios.platform.cloudsync.data.datasource.local

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncAnomaly
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class CloudSyncStatusLocalDataSourceImplTest {

    private val dataSource = CloudSyncStatusLocalDataSourceImpl()

    @Test
    fun `Given a new data source When the status is read Then it is Idle`() = runTest {
        assertEquals(Answer.Success(CloudSyncStatus.Idle), dataSource.getStatus())
    }

    @Test
    fun `Given a status set When the status is read Then it is the one set`() = runTest {
        val result = dataSource.setStatus(CloudSyncStatus.Syncing)

        assertEquals(Answer.Success(Unit), result)
        assertEquals(Answer.Success(CloudSyncStatus.Syncing), dataSource.getStatus())
    }

    @Test
    fun `Given an observer When the status changes Then it emits the current and the new status`() = runTest {
        dataSource.observeStatus().test {
            assertEquals(Answer.Success(CloudSyncStatus.Idle), awaitItem())

            dataSource.setStatus(CloudSyncStatus.Failed(CloudSyncErrorReason.NO_NETWORK))

            assertEquals(
                Answer.Success(CloudSyncStatus.Failed(CloudSyncErrorReason.NO_NETWORK)),
                awaitItem(),
            )
        }
    }

    @Test
    fun `Given a collector When an event is published Then it receives it`() = runTest {
        val event = CloudSyncEvent.MergeAnomaly(FakeCloudSyncAnomaly.TOO_MANY_NOTES)

        dataSource.observeEvents().test {
            val result = dataSource.publish(event)

            assertEquals(Answer.Success(Unit), result)
            assertEquals(event, awaitItem())
        }
    }

    @Test
    fun `Given no collector When an event is published Then it succeeds and is not replayed`() = runTest {
        val result = dataSource.publish(CloudSyncEvent.MergeAnomaly(FakeCloudSyncAnomaly.TOO_MANY_NOTES))

        assertEquals(Answer.Success(Unit), result)
        dataSource.observeEvents().test { expectNoEvents() }
    }

    @Test
    fun `Given a block When withLock is called Then it returns the block result`() = runTest {
        val result = dataSource.withLock { Answer.Success("done") }

        assertEquals(Answer.Success("done"), result)
    }

    @Test
    fun `Given a sync holding the lock When another asks for it Then it waits until the first ends`() = runTest {
        val order = mutableListOf<String>()
        val first = async {
            dataSource.withLock {
                order += "first start"
                yield()
                order += "first end"
                Answer.Success(Unit)
            }
        }
        runCurrent()
        val second = async {
            dataSource.withLock {
                order += "second"
                Answer.Success(Unit)
            }
        }

        advanceUntilIdle()
        first.await()
        second.await()

        assertEquals(listOf("first start", "first end", "second"), order)
    }

    @Test
    fun `Given local changes When the generation is bumped Then it counts each one from zero`() {
        assertEquals(0L, dataSource.getChangeGeneration())

        assertEquals(1L, dataSource.bumpChangeGeneration())
        assertEquals(2L, dataSource.bumpChangeGeneration())

        assertEquals(2L, dataSource.getChangeGeneration())
    }
}
