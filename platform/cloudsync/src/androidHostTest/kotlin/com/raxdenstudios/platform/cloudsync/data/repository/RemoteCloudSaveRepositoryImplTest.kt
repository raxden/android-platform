package com.raxdenstudios.platform.cloudsync.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.datasource.remote.CloudSaveRemoteDataSource
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

internal class RemoteCloudSaveRepositoryImplTest {

    private val cloudSaveRemoteDataSource: CloudSaveRemoteDataSource = mockk()
    private val repository = RemoteCloudSaveRepositoryImpl(cloudSaveRemoteDataSource)

    @Test
    fun `Given a cloud save When read is called Then the data source answer is returned`() = runTest {
        val save = RemoteCloudSave(
            payload = byteArrayOf(1),
            version = CloudSaveVersion(3L),
            schemaVersion = 1,
            updatedAtMillis = 10L,
        )
        coEvery { cloudSaveRemoteDataSource.read() } returns Answer.Success(save)

        val result = repository.read()

        assertSame(save, (result as Answer.Success).value)
    }

    @Test
    fun `Given no cloud save When read is called Then null is returned`() = runTest {
        coEvery { cloudSaveRemoteDataSource.read() } returns Answer.Success(null)

        assertEquals(Answer.Success(null), repository.read())
    }

    @Test
    fun `Given a write When write is called Then it is forwarded and the new version returned`() = runTest {
        val write = CloudSaveWrite(
            payload = byteArrayOf(1, 2),
            schemaVersion = 1,
            summaryHeader = "summary",
            expectedVersion = null,
            replace = false,
            appVersion = "1.0.0",
        )
        coEvery { cloudSaveRemoteDataSource.write(write) } returns Answer.Success(CloudSaveVersion(4L))

        val result = repository.write(write)

        assertEquals(CloudSaveVersion(4L), (result as Answer.Success).value)
        coVerify { cloudSaveRemoteDataSource.write(write) }
    }

    @Test
    fun `Given a failing delete When delete is called Then the failure is returned`() = runTest {
        val failure = Failure.Network.Connection("offline")
        coEvery { cloudSaveRemoteDataSource.delete() } returns Answer.Failure(failure)

        assertEquals(Answer.Failure(failure), repository.delete())
    }

    @Test
    fun `Given an account When getAccount is called Then it is returned`() = runTest {
        val account = CloudAccountInfo(providers = setOf("google.com"), createdAtMillis = 5L, save = null)
        coEvery { cloudSaveRemoteDataSource.getAccount() } returns Answer.Success(account)

        assertEquals(Answer.Success(account), repository.getAccount())
    }

    @Test
    fun `Given an account deletion When deleteAccount is called Then the data source answer is returned`() = runTest {
        coEvery { cloudSaveRemoteDataSource.deleteAccount() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), repository.deleteAccount())
    }
}
