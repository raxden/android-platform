package com.raxdenstudios.platform.cloudsync.data.repository

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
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
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncAnomaly
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

internal class CloudSyncStateRepositoryImplTest {

    private val cloudSyncLocalDataSource: CloudSyncLocalDataSource = mockk()
    private val cloudSyncStatusLocalDataSource: CloudSyncStatusLocalDataSource = mockk()
    private val cloudSyncWorkExecutor: CloudSyncWorkExecutor = mockk()
    private val cloudSaveBackupLocalDataSource: CloudSaveBackupLocalDataSource = mockk()
    private val appVersionLocalDataSource: AppVersionLocalDataSource = mockk()

    private val repository = CloudSyncStateRepositoryImpl(
        cloudSyncLocalDataSource = cloudSyncLocalDataSource,
        cloudSyncStatusLocalDataSource = cloudSyncStatusLocalDataSource,
        cloudSyncWorkExecutor = cloudSyncWorkExecutor,
        cloudSaveBackupLocalDataSource = cloudSaveBackupLocalDataSource,
        appVersionLocalDataSource = appVersionLocalDataSource,
    )

    @Test
    fun `Given a record flow When observeRecord is called Then the data source flow is emitted`() = runTest {
        every { cloudSyncLocalDataSource.observeRecord() } returns flowOf(Answer.Success(CloudSyncFixtures.record))

        repository.observeRecord().test {
            assertEquals(Answer.Success(CloudSyncFixtures.record), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given a record When getRecord is called Then it is returned`() = runTest {
        coEvery { cloudSyncLocalDataSource.getRecord() } returns Answer.Success(CloudSyncFixtures.record)

        assertEquals(Answer.Success(CloudSyncFixtures.record), repository.getRecord())
    }

    @Test
    fun `Given a transform When updateRecord is called Then it is forwarded to the data source`() = runTest {
        val transform: (CloudSyncRecord) -> CloudSyncRecord = { record -> record.copy(isDirty = true) }
        coEvery { cloudSyncLocalDataSource.update(transform) } returns
            Answer.Success(CloudSyncFixtures.record.copy(isDirty = true))

        val result = repository.updateRecord(transform)

        assertEquals(Answer.Success(CloudSyncFixtures.record.copy(isDirty = true)), result)
        coVerify { cloudSyncLocalDataSource.update(transform) }
    }

    @Test
    fun `Given a status flow When observeStatus is called Then the data source flow is emitted`() = runTest {
        every { cloudSyncStatusLocalDataSource.observeStatus() } returns flowOf(Answer.Success(CloudSyncStatus.Idle))

        repository.observeStatus().test {
            assertEquals(Answer.Success(CloudSyncStatus.Idle), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given a status When getStatus is called Then it is returned`() = runTest {
        coEvery { cloudSyncStatusLocalDataSource.getStatus() } returns Answer.Success(CloudSyncStatus.Syncing)

        assertEquals(Answer.Success(CloudSyncStatus.Syncing), repository.getStatus())
    }

    @Test
    fun `Given a status When setStatus is called Then it is forwarded to the data source`() = runTest {
        coEvery { cloudSyncStatusLocalDataSource.setStatus(any()) } returns Answer.Success(Unit)

        val result = repository.setStatus(CloudSyncStatus.UpdateRequired)

        assertEquals(Answer.Success(Unit), result)
        coVerify { cloudSyncStatusLocalDataSource.setStatus(CloudSyncStatus.UpdateRequired) }
    }

    @Test
    fun `Given an event flow When observeEvents is called Then the data source events are emitted`() = runTest {
        val event = CloudSyncEvent.MergeAnomaly(FakeCloudSyncAnomaly.TOO_MANY_NOTES)
        every { cloudSyncStatusLocalDataSource.observeEvents() } returns flowOf(event)

        repository.observeEvents().test {
            assertEquals(event, awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given an event When publish is called Then it is forwarded to the data source`() = runTest {
        val event = CloudSyncEvent.MergeAnomaly(FakeCloudSyncAnomaly.TOO_MANY_NOTES)
        coEvery { cloudSyncStatusLocalDataSource.publish(any()) } returns Answer.Success(Unit)

        val result = repository.publish(event)

        assertEquals(Answer.Success(Unit), result)
        coVerify { cloudSyncStatusLocalDataSource.publish(event) }
    }

    @Test
    fun `Given a block When withSyncLock is called Then the data source lock runs it`() = runTest {
        coEvery { cloudSyncStatusLocalDataSource.withLock<String>(any()) } coAnswers {
            firstArg<suspend () -> Answer<String, Failure>>().invoke()
        }

        val result = repository.withSyncLock { Answer.Success("done") }

        assertEquals(Answer.Success("done"), result)
        coVerify { cloudSyncStatusLocalDataSource.withLock<String>(any()) }
    }

    @Test
    fun `Given a work executor When scheduleUpload is called Then it is delegated`() = runTest {
        coEvery { cloudSyncWorkExecutor.scheduleUpload() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), repository.scheduleUpload())
        coVerify { cloudSyncWorkExecutor.scheduleUpload() }
    }

    @Test
    fun `Given a work executor When scheduleUploadAfter is called Then it is delegated`() = runTest {
        coEvery { cloudSyncWorkExecutor.scheduleUploadAfter(any()) } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), repository.scheduleUploadAfter(45.seconds))
        coVerify { cloudSyncWorkExecutor.scheduleUploadAfter(45.seconds) }
    }

    @Test
    fun `Given a work executor When cancelUpload is called Then it is delegated`() = runTest {
        coEvery { cloudSyncWorkExecutor.cancelUpload() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), repository.cancelUpload())
        coVerify { cloudSyncWorkExecutor.cancelUpload() }
    }

    @Test
    fun `Given a payload When writeBackup is called Then it is written by the backup data source`() = runTest {
        val payload = byteArrayOf(1, 2, 3)
        coEvery { cloudSaveBackupLocalDataSource.write(any()) } returns Answer.Success(Unit)

        val result = repository.writeBackup(payload)

        assertEquals(Answer.Success(Unit), result)
        coVerify { cloudSaveBackupLocalDataSource.write(payload) }
    }

    @Test
    fun `Given a failing backup When writeBackup is called Then the failure is returned`() = runTest {
        val failure = Failure.Network.Connection("disk")
        coEvery { cloudSaveBackupLocalDataSource.write(any()) } returns Answer.Failure(failure)

        assertEquals(Answer.Failure(failure), repository.writeBackup(byteArrayOf(1)))
    }

    @Test
    fun `Given an app version When getAppVersion is called Then it is returned`() = runTest {
        coEvery { appVersionLocalDataSource.getAppVersion() } returns Answer.Success("1.22.0")

        assertEquals(Answer.Success("1.22.0"), repository.getAppVersion())
    }

    @Test
    fun `Given a clean record When markDirty is called Then the generation moves and the record becomes dirty`() =
        runTest {
            val transform = slot<(CloudSyncRecord) -> CloudSyncRecord>()
            every { cloudSyncStatusLocalDataSource.bumpChangeGeneration() } returns 1L
            coEvery { cloudSyncLocalDataSource.update(capture(transform)) } answers {
                Answer.Success(transform.captured(CloudSyncFixtures.record))
            }

            val result = repository.markDirty()

            assertEquals(Answer.Success(Unit), result)
            verify { cloudSyncStatusLocalDataSource.bumpChangeGeneration() }
            assertEquals(CloudSyncFixtures.record.copy(isDirty = true), transform.captured(CloudSyncFixtures.record))
            val dirty = CloudSyncFixtures.record.copy(isDirty = true)
            assertSame(dirty, transform.captured(dirty))
        }

    @Test
    fun `Given no change since the export When markSynced is called Then the dirty flag is cleared`() = runTest {
        val transform = slot<(CloudSyncRecord) -> CloudSyncRecord>()
        every { cloudSyncStatusLocalDataSource.getChangeGeneration() } returns 4L
        coEvery { cloudSyncLocalDataSource.update(capture(transform)) } answers {
            Answer.Success(transform.captured(CloudSyncRecord.empty))
        }

        repository.markSynced(OWNER, CloudSaveVersion(7L), atMillis = 9_000L, changeGeneration = 4L)

        assertEquals(
            CloudSyncRecord(ownerUid = OWNER, version = CloudSaveVersion(7L), lastSyncedAtMillis = 9_000L),
            transform.captured(CloudSyncRecord(isDirty = true)),
        )
    }

    @Test
    fun `Given a change since the export When markSynced is called Then the record stays dirty`() = runTest {
        val transform = slot<(CloudSyncRecord) -> CloudSyncRecord>()
        every { cloudSyncStatusLocalDataSource.getChangeGeneration() } returns 5L
        coEvery { cloudSyncLocalDataSource.update(capture(transform)) } answers {
            Answer.Success(transform.captured(CloudSyncRecord.empty))
        }

        repository.markSynced(OWNER, CloudSaveVersion(7L), atMillis = 9_000L, changeGeneration = 4L)

        assertEquals(
            CloudSyncRecord(
                ownerUid = OWNER,
                version = CloudSaveVersion(7L),
                lastSyncedAtMillis = 9_000L,
                isDirty = true,
            ),
            transform.captured(CloudSyncRecord(isDirty = true)),
        )
    }

    private companion object {
        val OWNER = CloudUserId("uid-1")
    }
}
