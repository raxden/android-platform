package com.raxdenstudios.platform.cloudsync.data.datasource.local

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.commons.preferences.InMemoryKeyValueStore
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class CloudSyncLocalDataSourceImplTest {

    private val keyValueStore = InMemoryKeyValueStore()
    private val dispatcherProvider = TestDispatcherProvider(UnconfinedTestDispatcher())

    @Test
    fun `Given empty preferences When the record is read Then it is the empty record`() = runTest {
        val dataSource = createDataSource()

        assertEquals(Answer.Success(CloudSyncRecord.empty), dataSource.getRecord())
    }

    @Test
    fun `Given stored values When the data source is created Then the record is loaded from them`() = runTest {
        keyValueStore.edit {
            putString("owner_uid", "uid-1")
            putLong("version", 42L)
            putLong("last_synced_at", 1_000L)
            putBoolean("dirty", true)
        }

        val dataSource = createDataSource()

        assertEquals(
            Answer.Success(CloudSyncFixtures.record.copy(isDirty = true)),
            dataSource.getRecord(),
        )
    }

    @Test
    fun `Given a version of zero stored When the record is read Then the version is not null`() = runTest {
        keyValueStore.edit { putLong("version", 0L) }

        val dataSource = createDataSource()

        assertEquals(CloudSaveVersion(0L), (dataSource.getRecord() as Answer.Success).value.version)
    }

    @Test
    fun `Given a transform When update is called Then the result is returned and persisted`() = runTest {
        val dataSource = createDataSource()

        val result = dataSource.update { CloudSyncFixtures.record }

        assertEquals(Answer.Success(CloudSyncFixtures.record), result)
        assertEquals("uid-1", keyValueStore.getString("owner_uid"))
        assertEquals(42L, keyValueStore.getLong("version", -1L))
        assertEquals(1_000L, keyValueStore.getLong("last_synced_at", -1L))
        assertFalse(keyValueStore.getBoolean("dirty", true))
    }

    @Test
    fun `Given a persisted record When update clears the nullable fields Then their keys are removed`() = runTest {
        val dataSource = createDataSource()
        dataSource.update { CloudSyncFixtures.record }

        dataSource.update { CloudSyncRecord(isDirty = true) }

        assertFalse("owner_uid" in keyValueStore)
        assertFalse("version" in keyValueStore)
        assertFalse("last_synced_at" in keyValueStore)
        assertTrue(keyValueStore.getBoolean("dirty", false))
    }

    @Test
    fun `Given an update When the record is read Then it reflects the update`() = runTest {
        val dataSource = createDataSource()

        dataSource.update { record -> record.copy(ownerUid = CloudUserId("uid-2"), isDirty = true) }

        assertEquals(
            Answer.Success(CloudSyncRecord(ownerUid = CloudUserId("uid-2"), isDirty = true)),
            dataSource.getRecord(),
        )
    }

    @Test
    fun `Given a persisted record When a new data source is created Then it reads the same record`() = runTest {
        createDataSource().update { CloudSyncFixtures.record }

        assertEquals(Answer.Success(CloudSyncFixtures.record), createDataSource().getRecord())
    }

    @Test
    fun `Given an observer When the record is updated Then it emits the initial and the updated record`() = runTest {
        val dataSource = createDataSource()

        dataSource.observeRecord().test {
            assertEquals(Answer.Success(CloudSyncRecord.empty), awaitItem())

            dataSource.update { CloudSyncFixtures.record }

            assertEquals(Answer.Success(CloudSyncFixtures.record), awaitItem())
        }
    }

    @Test
    fun `Given a transform that throws When update is called Then it fails and the record is kept`() = runTest {
        val dataSource = createDataSource()
        dataSource.update { CloudSyncFixtures.record }

        val result = dataSource.update { error("boom") }

        assertTrue(result is Answer.Failure)
        assertEquals(Answer.Success(CloudSyncFixtures.record), dataSource.getRecord())
    }

    @Test
    fun `Given a commit that fails When update is called Then it fails and the record is kept`() = runTest {
        val dataSource = createDataSource()
        keyValueStore.failNextEdit()

        val result = dataSource.update { CloudSyncFixtures.record }

        assertTrue(result is Answer.Failure)
        assertEquals(Answer.Success(CloudSyncRecord.empty), dataSource.getRecord())
    }

    @Test
    fun `Given a transform that changes nothing When update is called Then nothing is written`() = runTest {
        val dataSource = createDataSource()
        keyValueStore.failNextEdit()

        val result = dataSource.update { record -> record }

        assertEquals(Answer.Success(CloudSyncRecord.empty), result)
        // The planned failure is still pending: the update made no edit.
        assertFalse(keyValueStore.edit {})
    }

    private fun createDataSource() = CloudSyncLocalDataSourceImpl(keyValueStore, dispatcherProvider)
}
