package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudDeviceIdLocalDataSource
import com.raxdenstudios.platform.cloudsync.data.datasource.local.CloudPayloadLocalDataSourceImpl
import com.raxdenstudios.platform.cloudsync.data.datasource.local.GzipCloudSaveCompressor
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepositoryImpl
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.testutil.KeptDocumentStore
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Clock

/**
 * Two devices of one account on the same cloud save, from the store to the bytes. Each store keeps the last synced
 * document and compares with it only when the ids of the saves match, as the README explains.
 */
internal class CloudSyncTwoDevicesTest {

    private val server = InMemoryCloudSave()

    @Test
    fun `Given both notes on B When A replaces the cloud with one Then B ends with only that one`() = runTest {
        val a = Device("a", notes = setOf("a"))
        val b = Device("b", notes = setOf("a", "b"))
        b.sync()

        assertTrue((a.sync() as Answer.Failure).value is CloudSyncFailure.DecisionRequired)
        assertTrue(a.sync(CloudSyncMode.USE_DEVICE) is Answer.Success)
        assertTrue(b.sync() is Answer.Success)

        assertEquals(setOf("a"), a.store.notes)
        assertEquals(setOf("a"), b.store.notes)
    }

    @Test
    fun `Given the save is created again without a note When B syncs Then B keeps its note`() = runTest {
        val a = Device("a", notes = setOf("a"))
        val b = Device("b", notes = setOf("a", "b"))
        b.sync()
        server.delete()
        a.sync()

        assertTrue(b.sync() is Answer.Success)

        assertEquals(setOf("a", "b"), b.store.notes)
    }

    private inner class Device(
        name: String,
        notes: Set<String>,
    ) {

        val store = KeptDocumentStore(notes)
        private val engine = CloudSyncEngine(
            remoteCloudSaveRepository = server,
            cloudSyncStateRepository = FakeCloudSyncStateRepository(),
            cloudDocumentRepository = CloudDocumentRepositoryImpl(
                cloudDocumentStore = store,
                cloudDeviceIdLocalDataSource = object : CloudDeviceIdLocalDataSource {
                    override suspend fun getDeviceId(): Answer<CloudDeviceId, Failure> =
                        Answer.Success(CloudDeviceId(name))
                },
                cloudPayloadLocalDataSource = CloudPayloadLocalDataSourceImpl(
                    GzipCloudSaveCompressor(),
                    TestDispatcherProvider(),
                ),
                dispatcherProvider = TestDispatcherProvider(),
            ),
            clock = Clock.System,
        )

        suspend fun sync(
            mode: CloudSyncMode = CloudSyncMode.AUTOMATIC,
        ) = engine.run(CloudUserId("uid-1"), mode)
    }

    /** The conditional writes of the server, in memory. */
    private class InMemoryCloudSave : RemoteCloudSaveRepository {

        private var save: RemoteCloudSave? = null
        private var lastVersion = 0L

        override suspend fun read(): Answer<RemoteCloudSave?, Failure> = Answer.Success(save)

        override suspend fun write(
            write: CloudSaveWrite,
        ): Answer<CloudSaveVersion, Failure> {
            if (write.expectedVersion != save?.version) return Answer.Failure(CloudSyncFailure.VersionConflict("412"))
            val version = CloudSaveVersion(++lastVersion)
            save = RemoteCloudSave(write.payload, version, write.schemaVersion, updatedAtMillis = null)
            return Answer.Success(version)
        }

        override suspend fun delete(): Answer<Unit, Failure> {
            save = null
            return Answer.Success(Unit)
        }

        override suspend fun getAccount(): Answer<CloudAccountInfo, Failure> = error("Not used")

        override suspend fun deleteAccount(): Answer<Unit, Failure> = error("Not used")
    }
}
