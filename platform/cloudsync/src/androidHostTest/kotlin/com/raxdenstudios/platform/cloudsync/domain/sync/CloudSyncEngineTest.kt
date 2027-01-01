package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepository
import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecision
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDirection
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocument
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncAnomaly
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.testutil.FakeRemoteCloudSaveRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Instant

internal class CloudSyncEngineTest {

    private val remote = FakeRemoteCloudSaveRepository()
    private val state = FakeCloudSyncStateRepository()
    private val documents: CloudDocumentRepository = mockk()
    private val clock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(NOW)
    }

    private val engine = CloudSyncEngine(
        remoteCloudSaveRepository = remote,
        cloudSyncStateRepository = state,
        cloudDocumentRepository = documents,
        clock = clock,
    )

    @Before
    fun setUp() {
        coEvery { documents.export(any(), any()) } returns Answer.Success(device)
        coEvery { documents.exportOver(any(), any(), any()) } returns Answer.Success(deviceOverCloud)
        coEvery { documents.decode(any()) } returns Answer.Success(cloud)
        coEvery { documents.encode(any()) } returns Answer.Success(ENCODED)
        coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(merged)
        coEvery { documents.replace(any(), any(), any()) } returns Answer.Success(cloud)
        coEvery { documents.onSynced(any()) } returns Answer.Success(Unit)
    }

    @Test
    fun `Given no cloud save When the device syncs Then its save is uploaded with If-None-Match and recorded`() =
        runTest {
            remote.writeResults = listOf(Answer.Success(CloudSaveVersion(1L)))

            val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            val outcome = (result as Answer.Success).value
            assertEquals(CloudSyncDirection.UP, outcome.direction)
            assertEquals(0, outcome.retries)
            assertEquals(ENCODED.size, outcome.sizeBytes)
            val write = remote.writes.single()
            assertEquals(null, write.expectedVersion)
            assertEquals(false, write.replace)
            assertEquals("""{"notes":1}""", write.summaryHeader)
            assertEquals(FakeCloudSyncStateRepository.APP_VERSION, write.appVersion)
            assertEquals(
                CloudSyncRecord(ownerUid = ACCOUNT, version = CloudSaveVersion(1L), lastSyncedAtMillis = NOW),
                state.record,
            )
            coVerify(exactly = 0) { documents.merge(any(), any(), any()) }
            coVerify(exactly = 0) { documents.replace(any(), any(), any()) }
        }

    @Test
    fun `Given the device belongs to the account When the cloud has more Then both merge and upload with If-Match`() =
        runTest {
            state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
            remote.writeResults = listOf(Answer.Success(CloudSaveVersion(8L)))

            val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertEquals(CloudSyncDirection.MERGE, (result as Answer.Success).value.direction)
            assertEquals(CloudSaveVersion(7L), remote.writes.single().expectedVersion)
            // A merge only adds: the last pre-replace backup is kept.
            assertTrue(state.backups.isEmpty())
            coVerify {
                documents.merge(cloud, FakeCloudSyncStateRepository.APP_VERSION, NOW)
            }
            assertEquals(
                CloudSyncRecord(ownerUid = ACCOUNT, version = CloudSaveVersion(8L), lastSyncedAtMillis = NOW),
                state.record,
            )
        }

    @Test
    fun `Given the merge equals the cloud When the device syncs Then nothing is uploaded and it is recorded as down`() =
        runTest {
            state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
            coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(cloud.copy(savedAtMillis = NOW))

            val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertEquals(CloudSyncDirection.DOWN, (result as Answer.Success).value.direction)
            assertTrue(remote.writes.isEmpty())
            assertEquals(CloudSaveVersion(7L), state.record.version)
            assertEquals(NOW, state.record.lastSyncedAtMillis)
        }

    @Test
    fun `Given another device wrote first When the device syncs Then it reads again and retries`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)), Answer.Success(remoteSave(version = 9L)))
        remote.writeResults = listOf(
            Answer.Failure(CloudSyncFailure.VersionConflict("412")),
            Answer.Success(CloudSaveVersion(10L)),
        )

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(1, (result as Answer.Success).value.retries)
        assertEquals(2, remote.readCount)
        assertEquals(listOf(CloudSaveVersion(7L), CloudSaveVersion(9L)), remote.writes.map { it.expectedVersion })
        assertEquals(CloudSaveVersion(10L), state.record.version)
    }

    @Test
    fun `Given every write conflicts When the device syncs Then it gives up after three attempts`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        remote.writeResults = listOf(Answer.Failure(CloudSyncFailure.VersionConflict("412")))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.ConflictRetriesExhausted)
        assertEquals(3, remote.writes.size)
        assertEquals(true, state.record.isDirty)
    }

    @Test
    fun `Given the server refuses a regression When the device uploads Then the user is asked`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        remote.writeResults = listOf(Answer.Failure(CloudSyncFailure.DataRegression("422")))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        val failure = (result as Answer.Failure).value as CloudSyncFailure.DecisionRequired
        assertEquals(
            CloudSyncDecision.DataRegression(
                device = merged.summary,
                cloud = cloud.summary,
            ),
            failure.decision,
        )
        assertEquals(null, state.record.lastSyncedAtMillis)
    }

    @Test
    fun `Given a cloud save of a newer format When the device syncs Then it merges but never uploads`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L, schemaVersion = 2)))
        coEvery { documents.decode(any()) } returns Answer.Success(cloud.copy(schemaVersion = 2))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.NewerSchema)
        assertTrue(remote.writes.isEmpty())
        assertEquals(CloudSyncRecord(ownerUid = ACCOUNT, version = CloudSaveVersion(7L)), state.record)
    }

    @Test
    fun `Given a newer format When the user keeps this device Then nothing is uploaded`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L, schemaVersion = 2)))
        coEvery { documents.decode(any()) } returns Answer.Success(cloud.copy(schemaVersion = 2))

        val result = engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE)

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.NewerSchema)
        assertTrue(remote.writes.isEmpty())
    }

    @Test
    fun `Given the device belongs to another account When it syncs Then the user is asked and nothing changes`() =
        runTest {
            state.recordState.value = CloudSyncRecord(ownerUid = CloudUserId("other"))
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

            val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            val failure = (result as Answer.Failure).value as CloudSyncFailure.DecisionRequired
            assertEquals(CloudSyncDecision.OtherAccount(cloud = cloud.summary), failure.decision)
            assertTrue(remote.writes.isEmpty())
            assertTrue(state.backups.isEmpty())
            coVerify(exactly = 0) { documents.merge(any(), any(), any()) }
            coVerify(exactly = 0) { documents.replace(any(), any(), any()) }
        }

    @Test
    fun `Given both sides have content on the first sync When it syncs Then the user is asked`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        val failure = (result as Answer.Failure).value as CloudSyncFailure.DecisionRequired
        assertEquals(
            CloudSyncDecision.FirstSync(
                device = device.summary,
                cloud = cloud.summary,
            ),
            failure.decision,
        )
        coVerify(exactly = 0) { documents.merge(any(), any(), any()) }
        coVerify(exactly = 0) { documents.replace(any(), any(), any()) }
    }

    @Test
    fun `Given a device without content When the cloud has some Then it is restored without a question`() = runTest {
        coEvery { documents.export(any(), any()) } returns Answer.Success(emptyDevice)
        coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(cloud)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        val outcome = (result as Answer.Success).value
        assertEquals(cloud.summary, outcome.restored)
        assertEquals(CloudSyncDirection.DOWN, outcome.direction)
        assertEquals(ACCOUNT, state.record.ownerUid)
    }

    @Test
    fun `Given the user keeps this device When it syncs Then the cloud is replaced with confirmation`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        remote.writeResults = listOf(Answer.Success(CloudSaveVersion(8L)))

        val result = engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE)

        assertEquals(CloudSyncDirection.UP, (result as Answer.Success).value.direction)
        val write = remote.writes.single()
        assertEquals(true, write.replace)
        assertEquals(CloudSaveVersion(7L), write.expectedVersion)
        coVerify(exactly = 0) { documents.merge(any(), any(), any()) }
        coVerify(exactly = 0) { documents.replace(any(), any(), any()) }
        assertEquals(ACCOUNT, state.record.ownerUid)
    }

    @Test
    fun `Given the user takes the cloud When it syncs Then the device is backed up and replaced`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        coEvery { documents.replace(any(), any(), any()) } returns Answer.Success(cloud)

        val result = engine.run(ACCOUNT, CloudSyncMode.USE_CLOUD)

        assertEquals(CloudSyncDirection.DOWN, (result as Answer.Success).value.direction)
        assertEquals(1, state.backups.size)
        assertTrue(remote.writes.isEmpty())
        coVerify {
            documents.replace(cloud, FakeCloudSyncStateRepository.APP_VERSION, NOW)
        }
    }

    @Test
    fun `Given the backup cannot be written When the device would be replaced Then nothing is imported`() = runTest {
        state.backupResult = Answer.Failure(Failure.Unknown("disk full"))
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

        val result = engine.run(ACCOUNT, CloudSyncMode.USE_CLOUD)

        assertEquals(Failure.Unknown("disk full"), (result as Answer.Failure).value)
        coVerify(exactly = 0) { documents.merge(any(), any(), any()) }
        coVerify(exactly = 0) { documents.replace(any(), any(), any()) }
        assertTrue(remote.writes.isEmpty())
    }

    @Test
    fun `Given the cloud holds the same content When the user takes it Then no backup is written`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        coEvery { documents.decode(any()) } returns Answer.Success(device.copy(savedAtMillis = 1L))
        coEvery { documents.replace(any(), any(), any()) } returns Answer.Success(device)

        engine.run(ACCOUNT, CloudSyncMode.USE_CLOUD)

        assertTrue(state.backups.isEmpty())
        coVerify(exactly = 1) { documents.replace(any(), any(), any()) }
    }

    @Test
    fun `Given a local change during the sync When it ends well Then the record stays dirty`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
        coEvery { documents.export(any(), any()) } coAnswers {
            state.generation++
            Answer.Success(device)
        }

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertTrue(result is Answer.Success)
        assertEquals(true, state.record.isDirty)
        assertEquals(NOW, state.record.lastSyncedAtMillis)
    }

    @Test
    fun `Given no local change during the sync When it ends well Then the dirty flag is cleared`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
        state.generation = 3L

        engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(false, state.record.isDirty)
    }

    @Test
    fun `Given no connection When the device syncs Then the failure is returned and nothing is recorded`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
        remote.reads = listOf(Answer.Failure(Failure.Network.Connection("offline")))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(Failure.Network.Connection("offline"), (result as Answer.Failure).value)
        assertEquals(CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true), state.record)
    }

    @Test
    fun `Given a merge with an anomaly When it ends well Then the outcome carries it`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(crowded)

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(setOf(FakeCloudSyncAnomaly.TOO_MANY_NOTES), (result as Answer.Success).value.anomalies)
    }

    @Test
    fun `Given the user takes the cloud When it would be an anomaly in a merge Then none is reported`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        coEvery { documents.replace(any(), any(), any()) } returns Answer.Success(crowded)

        val result = engine.run(ACCOUNT, CloudSyncMode.USE_CLOUD)

        assertTrue((result as Answer.Success).value.anomalies.isEmpty())
    }

    @Test
    fun `Given the server accepts the upload When it ends well Then the store gets the uploaded document once`() =
        runTest {
            state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

            engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertOnlySynced(merged)
        }

    @Test
    fun `Given an empty cloud When the device is uploaded Then the store gets the document of the device`() = runTest {
        engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertOnlySynced(device)
    }

    @Test
    fun `Given the cloud holds the same content When it syncs Then the store gets the merged document`() = runTest {
        val sameAsCloud = cloud.copy(savedAtMillis = NOW)
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(sameAsCloud)

        engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertTrue(remote.writes.isEmpty())
        assertOnlySynced(sameAsCloud)
    }

    @Test
    fun `Given the user keeps this device When it is uploaded Then it is exported over the cloud and told`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

        engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE)

        coVerify(exactly = 1) { documents.exportOver(cloud, FakeCloudSyncStateRepository.APP_VERSION, NOW) }
        coVerify(exactly = 1) { documents.encode(deviceOverCloud) }
        assertOnlySynced(deviceOverCloud)
    }

    @Test
    fun `Given the user takes the cloud When the device is replaced Then the store gets the result of the replace`() =
        runTest {
            val replaced = cloud.copy(savedAtMillis = NOW)
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
            coEvery { documents.replace(any(), any(), any()) } returns Answer.Success(replaced)

            engine.run(ACCOUNT, CloudSyncMode.USE_CLOUD)

            assertOnlySynced(replaced)
        }

    @Test
    fun `Given a conflict first When the retry ends well Then the store only gets the document of the retry`() =
        runTest {
            val second = merged.copy(notes = setOf("a", "b", "c"))
            state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)), Answer.Success(remoteSave(version = 9L)))
            remote.writeResults = listOf(
                Answer.Failure(CloudSyncFailure.VersionConflict("412")),
                Answer.Success(CloudSaveVersion(10L)),
            )
            coEvery { documents.merge(any(), any(), any()) } returnsMany
                listOf(Answer.Success(merged), Answer.Success(second))

            engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertOnlySynced(second)
        }

    @Test
    fun `Given the upload does not end well When it syncs Then the store is not told`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        val failures = listOf(
            Failure.Network.Connection("offline"),
            CloudSyncFailure.VersionConflict("412"),
            CloudSyncFailure.DataRegression("422"),
        )

        failures.forEach { failure ->
            remote.writeResults = listOf(Answer.Failure(failure))
            assertTrue(engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC) is Answer.Failure)
        }

        coVerify(exactly = 0) { documents.onSynced(any()) }
    }

    @Test
    fun `Given a cloud save of a newer format When it syncs Then the store is not told`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT)
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L, schemaVersion = 2)))
        coEvery { documents.decode(any()) } returns Answer.Success(cloud.copy(schemaVersion = 2))

        engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)
        engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE)

        coVerify(exactly = 0) { documents.onSynced(any()) }
    }

    @Test
    fun `Given the sync stops to ask When it syncs Then the store is not told`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.DecisionRequired)
        coVerify(exactly = 0) { documents.onSynced(any()) }
    }

    @Test
    fun `Given the server accepts the upload When the store is told Then nothing is recorded yet`() = runTest {
        val before = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
        state.recordState.value = before
        var uploadsSeen = 0
        var recordSeen: CloudSyncRecord? = null
        coEvery { documents.onSynced(any()) } coAnswers {
            uploadsSeen = remote.writes.size
            recordSeen = state.record
            Answer.Success(Unit)
        }

        engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(1, uploadsSeen)
        assertEquals(before, recordSeen)
        assertEquals(CloudSaveVersion(1L), state.record.version)
    }

    @Test
    fun `Given the store cannot keep the document When told Then the sync fails and the next one tells it again`() =
        runTest {
            val before = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
            val failure = Failure.Unknown("disk full")
            state.recordState.value = before
            remote.reads = listOf(Answer.Success(null), Answer.Success(remoteSave(version = 1L)))
            coEvery { documents.decode(any()) } returns Answer.Success(device)
            coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(device)
            coEvery { documents.onSynced(any()) } returnsMany listOf(Answer.Failure(failure), Answer.Success(Unit))

            val first = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertEquals(Answer.Failure(CloudSyncFailure.SyncedDocumentNotKept(failure)), first)
            assertEquals(before.copy(version = CloudSaveVersion(1L)), state.record)

            val second = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertTrue(second is Answer.Success)
            assertEquals(1, remote.writes.size)
            coVerify(exactly = 2) { documents.onSynced(device) }
            assertEquals(
                CloudSyncRecord(ownerUid = ACCOUNT, version = CloudSaveVersion(1L), lastSyncedAtMillis = NOW),
                state.record,
            )
        }

    @Test
    fun `Given a synced device When the cloud save is gone Then it was deleted elsewhere whatever the mode`() =
        runTest {
            state.recordState.value = synced

            CloudSyncMode.entries.forEach { mode ->
                val result = engine.run(ACCOUNT, mode)

                val failure = (result as Answer.Failure).value
                assertTrue("$mode: $failure", failure is CloudSyncFailure.SaveDeletedElsewhere)
            }

            assertTrue(remote.writes.isEmpty())
            assertEquals(synced, state.record)
            coVerify(exactly = 0) { documents.merge(any(), any(), any()) }
            coVerify(exactly = 0) { documents.replace(any(), any(), any()) }
            coVerify(exactly = 0) { documents.onSynced(any()) }
        }

    @Test
    fun `Given the save is deleted between the read and the write When it retries Then it was deleted elsewhere`() =
        runTest {
            state.recordState.value = synced
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)), Answer.Success(null))
            remote.writeResults = listOf(Answer.Failure(CloudSyncFailure.VersionConflict("412")))

            val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertTrue((result as Answer.Failure).value is CloudSyncFailure.SaveDeletedElsewhere)
            assertEquals(1, remote.writes.size)
        }

    @Test
    fun `Given the save was deleted from this device When it syncs again Then the device is uploaded as a new save`() =
        runTest {
            state.recordState.value = synced.copy(version = null, lastSyncedAtMillis = null)

            val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

            assertTrue(result is Answer.Success)
            assertEquals(null, remote.writes.single().expectedVersion)
        }

    @Test
    fun `Given the device belongs to another account When the cloud is empty Then the user is asked`() = runTest {
        state.recordState.value = synced.copy(ownerUid = CloudUserId("other"))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        val failure = (result as Answer.Failure).value as CloudSyncFailure.DecisionRequired
        assertEquals(CloudSyncDecision.OtherAccount(cloud = null), failure.decision)
    }

    @Test
    fun `Given a synced device When the read fails with another error Then that failure is returned`() = runTest {
        state.recordState.value = synced
        remote.reads = listOf(Answer.Failure(Failure.Network.Server("500")))

        val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(Answer.Failure(Failure.Network.Server("500")), result)
        assertEquals(synced, state.record)
    }

    @Test
    fun `Given a first sync whose document is not kept When it syncs again Then the user is not asked`() = runTest {
        coEvery { documents.export(any(), any()) } returnsMany
            listOf(Answer.Success(emptyDevice), Answer.Success(cloud))
        coEvery { documents.merge(any(), any(), any()) } returns Answer.Success(cloud)
        coEvery { documents.onSynced(any()) } returnsMany
            listOf(Answer.Failure(Failure.Unknown("disk full")), Answer.Success(Unit))
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))

        engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncRecord(ownerUid = ACCOUNT, version = CloudSaveVersion(7L)), state.record)
        assertTrue(engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC) is Answer.Success)
    }

    /** These failures mean something else when the server answers them. */
    @Test
    fun `Given a store that fails like the server When it is told Then it is neither a conflict nor a question`() =
        runTest {
            listOf(CloudSyncFailure.VersionConflict("x"), CloudSyncFailure.DataRegression("x")).forEach { failure ->
                coEvery { documents.onSynced(any()) } returns Answer.Failure(failure)
                state.recordState.value = CloudSyncRecord.empty

                val result = engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC)

                assertEquals(Answer.Failure(CloudSyncFailure.SyncedDocumentNotKept(failure)), result)
            }
            assertEquals(2, remote.writes.size)
        }

    @Test
    fun `Given the user keeps this device When the cloud is empty Then the plain export is uploaded`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = CloudUserId("other"))

        engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE)

        coVerify(exactly = 0) { documents.exportOver(any(), any(), any()) }
        assertOnlySynced(device)
        assertEquals(ACCOUNT, state.record.ownerUid)
    }

    /** The three questions with "use this device", told apart by the owner. All of them can find a cloud document. */
    @Test
    fun `Given each question When the user keeps this device Then it is exported over the cloud`() = runTest {
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        val owners = mapOf("first sync" to null, "other account" to CloudUserId("other"), "regression" to ACCOUNT)

        owners.values.forEachIndexed { index, owner ->
            state.recordState.value = CloudSyncRecord(ownerUid = owner)

            assertTrue(engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE) is Answer.Success)

            coVerify(exactly = index + 1) { documents.exportOver(cloud, any(), any()) }
            coVerify(exactly = index + 1) { documents.onSynced(deviceOverCloud) }
        }
    }

    @Test
    fun `Given a conflict while the user keeps this device When it retries Then it is exported over the newer cloud`() =
        runTest {
            val newerCloud = cloud.copy(saveId = "newer")
            val newerOver = device.copy(saveId = "newer")
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)), Answer.Success(remoteSave(version = 9L)))
            remote.writeResults = listOf(
                Answer.Failure(CloudSyncFailure.VersionConflict("412")),
                Answer.Success(CloudSaveVersion(10L)),
            )
            coEvery { documents.decode(any()) } returnsMany listOf(Answer.Success(cloud), Answer.Success(newerCloud))
            coEvery { documents.exportOver(newerCloud, any(), any()) } returns Answer.Success(newerOver)

            engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE)

            assertEquals(CloudSaveVersion(9L), remote.writes.last().expectedVersion)
            assertOnlySynced(newerOver)
        }

    @Test
    fun `Given a local change before the export over the cloud When it ends well Then the record stays dirty`() =
        runTest {
            state.recordState.value = CloudSyncRecord(ownerUid = ACCOUNT, isDirty = true)
            remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
            coEvery { documents.exportOver(any(), any(), any()) } coAnswers {
                state.generation++
                Answer.Success(deviceOverCloud)
            }

            assertTrue(engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE) is Answer.Success)

            assertEquals(true, state.record.isDirty)
        }

    @Test
    fun `Given the export over the cloud fails When the user keeps this device Then nothing is uploaded`() = runTest {
        val failure = Failure.Unknown("disk")
        remote.reads = listOf(Answer.Success(remoteSave(version = 7L)))
        coEvery { documents.exportOver(any(), any(), any()) } returns Answer.Failure(failure)

        assertEquals(Answer.Failure(failure), engine.run(ACCOUNT, CloudSyncMode.USE_DEVICE))

        assertTrue(remote.writes.isEmpty())
        coVerify(exactly = 0) { documents.onSynced(any()) }
    }

    private fun assertOnlySynced(
        document: FakeCloudDocument,
    ) {
        coVerify(exactly = 1) { documents.onSynced(any()) }
        coVerify(exactly = 1) { documents.onSynced(document) }
    }

    private fun remoteSave(
        version: Long,
        schemaVersion: Int = FakeCloudDocument.SCHEMA_VERSION,
    ) = RemoteCloudSave(
        payload = byteArrayOf(9, 9),
        version = CloudSaveVersion(version),
        schemaVersion = schemaVersion,
        updatedAtMillis = null,
    )

    private companion object {
        val ACCOUNT = CloudUserId("uid-1")
        const val NOW = 50_000L
        val ENCODED = byteArrayOf(1, 2, 3, 4)
        val synced = CloudSyncRecord(
            ownerUid = ACCOUNT,
            version = CloudSaveVersion(7L),
            lastSyncedAtMillis = 1_000L,
            isDirty = true,
        )
        val device = FakeCloudDocument(notes = setOf("a"))
        val emptyDevice = FakeCloudDocument()
        val deviceOverCloud = device.copy(saveId = "cloud")
        val cloud = FakeCloudDocument(notes = setOf("b"), writer = CloudDeviceId("device-b"), saveId = "cloud")
        val crowded = FakeCloudDocument(notes = setOf("a", "b", "c", "d"))
        val merged = FakeCloudDocument(notes = setOf("a", "b"))
    }
}
