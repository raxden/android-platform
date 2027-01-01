package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.commons.preferences.InMemoryKeyValueStore
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class CloudDeviceIdLocalDataSourceImplTest {

    private val keyValueStore = InMemoryKeyValueStore()

    private val dataSource = createDataSource()

    @Test
    fun `Given a stored id When read Then returns it without writing`() = runTest {
        keyValueStore.edit { putString("device_id", "stored-id") }
        keyValueStore.failNextEdit()

        val result = dataSource.getDeviceId()

        assertEquals(Answer.Success(CloudDeviceId("stored-id")), result)
        // The planned failure is still pending: the read made no edit.
        assertFalse(keyValueStore.edit {})
    }

    @Test
    fun `Given no stored id When read Then creates a UUID and commits it`() = runTest {
        val result = dataSource.getDeviceId()

        val id = (result as Answer.Success).value.value
        assertEquals(id, java.util.UUID.fromString(id).toString())
        assertEquals(id, keyValueStore.getString("device_id"))
    }

    @Test
    fun `Given the commit fails When read Then returns a failure`() = runTest {
        keyValueStore.failNextEdit()

        assertTrue(dataSource.getDeviceId() is Answer.Failure)
    }

    @Test
    fun `Given the preferences throw When read Then returns a failure`() = runTest {
        val failingStore: KeyValueStore = mockk()
        every { failingStore.getString(any()) } throws IllegalStateException("boom")

        assertTrue(createDataSource(failingStore).getDeviceId() is Answer.Failure)
    }

    @Test
    fun `Given no stored id When read twice Then the second read creates no new id`() = runTest {
        val first = dataSource.getDeviceId()
        keyValueStore.failNextEdit()
        val second = dataSource.getDeviceId()

        assertEquals(first, second)
        assertFalse(keyValueStore.edit {})
    }

    private fun createDataSource(
        store: KeyValueStore = keyValueStore,
    ) = CloudDeviceIdLocalDataSourceImpl(store, TestDispatcherProvider())
}
