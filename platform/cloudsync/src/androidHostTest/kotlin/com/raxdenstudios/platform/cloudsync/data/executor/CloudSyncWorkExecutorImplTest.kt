package com.raxdenstudios.platform.cloudsync.data.executor

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.worker.CloudSyncWorker
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class CloudSyncWorkExecutorImplTest {

    private lateinit var workManager: WorkManager
    private lateinit var executor: CloudSyncWorkExecutorImpl

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        workManager = WorkManager.getInstance(context)
        executor = CloudSyncWorkExecutorImpl(workManager)
    }

    @Test
    fun `Given nothing enqueued When an upload is scheduled Then one unique work is enqueued`() = runTest {
        val result = executor.scheduleUpload()

        assertEquals(Answer.Success(Unit), result)
        val infos = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.single().state)
        assertEquals("cloud_save_upload", CloudSyncWorkExecutorImpl.UNIQUE_WORK_NAME)
    }

    @Test
    fun `Given an upload scheduled When it is scheduled again Then the existing work is kept`() = runTest {
        executor.scheduleUpload()
        val first = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get().single().id

        executor.scheduleUpload()

        val infos = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get()
        assertEquals(1, infos.size)
        assertEquals(first, infos.single().id)
    }

    @Test
    fun `Given an upload scheduled When its request is read Then it needs a network and targets the worker`() =
        runTest {
            executor.scheduleUpload()

            val info = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get().single()

            assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
            assertTrue(info.tags.contains(CloudSyncWorker::class.java.name))
        }

    @Test
    fun `Given an upload scheduled When it is scheduled after a delay Then the work is replaced`() = runTest {
        executor.scheduleUpload()
        val first = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get().single().id

        val result = executor.scheduleUploadAfter(60.seconds)

        assertEquals(Answer.Success(Unit), result)
        val infos = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get()
        assertEquals(1, infos.size)
        assertNotEquals(first, infos.single().id)
    }

    @Test
    fun `Given a delay When scheduleUploadAfter is called Then it replaces with the initial delay and no attempts`() =
        runTest {
            val manager = mockk<WorkManager>(relaxed = true)
            val request = slot<OneTimeWorkRequest>()
            every {
                manager.enqueueUniqueWork("cloud_save_upload", ExistingWorkPolicy.REPLACE, capture(request))
            } returns mockk(relaxed = true)

            CloudSyncWorkExecutorImpl(manager).scheduleUploadAfter(90.seconds)

            assertEquals(90_000L, request.captured.workSpec.initialDelay)
            assertEquals(0, request.captured.workSpec.input.getInt("previous_attempts", -1))
        }

    @Test
    fun `Given an upload running When scheduleRetry is called Then a child work is appended`() = runTest {
        executor.scheduleUpload()

        val result = executor.scheduleRetry(120.seconds, previousAttempts = 3)

        assertEquals(Answer.Success(Unit), result)
        val infos = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get()
        assertEquals(2, infos.size)
        assertTrue(infos.any { info -> info.state == WorkInfo.State.BLOCKED })
    }

    @Test
    fun `Given a delay and attempts When scheduleRetry is called Then it appends with them`() = runTest {
        val manager = mockk<WorkManager>(relaxed = true)
        val request = slot<OneTimeWorkRequest>()
        every {
            manager.enqueueUniqueWork("cloud_save_upload", ExistingWorkPolicy.APPEND_OR_REPLACE, capture(request))
        } returns mockk(relaxed = true)

        CloudSyncWorkExecutorImpl(manager).scheduleRetry(120.seconds, previousAttempts = 3)

        verify(exactly = 1) {
            manager.enqueueUniqueWork(any(), ExistingWorkPolicy.APPEND_OR_REPLACE, any<OneTimeWorkRequest>())
        }
        assertEquals(120_000L, request.captured.workSpec.initialDelay)
        assertEquals(3, request.captured.workSpec.input.getInt("previous_attempts", -1))
    }

    @Test
    fun `Given a work manager that throws When a delayed upload or a retry is scheduled Then it fails`() = runTest {
        val failing = mockk<WorkManager>()
        every { failing.enqueueUniqueWork(any(), any(), any<OneTimeWorkRequest>()) } throws
            IllegalStateException("boom")
        val failingExecutor = CloudSyncWorkExecutorImpl(failing)

        assertTrue(failingExecutor.scheduleUploadAfter(10.seconds) is Answer.Failure)
        assertTrue(failingExecutor.scheduleRetry(10.seconds, previousAttempts = 1) is Answer.Failure)
    }

    @Test
    fun `Given an upload scheduled When it is cancelled Then the work is cancelled`() = runTest {
        executor.scheduleUpload()

        val result = executor.cancelUpload()

        assertEquals(Answer.Success(Unit), result)
        val info = workManager.getWorkInfosForUniqueWork("cloud_save_upload").get().single()
        assertEquals(WorkInfo.State.CANCELLED, info.state)
    }

    @Test
    fun `Given nothing scheduled When the upload is cancelled Then it succeeds`() = runTest {
        assertEquals(Answer.Success(Unit), executor.cancelUpload())
    }

    @Test
    fun `Given a work manager that throws When an upload is scheduled Then it fails`() = runTest {
        val failing = mockk<WorkManager>()
        every { failing.enqueueUniqueWork(any(), any(), any<OneTimeWorkRequest>()) } throws
            IllegalStateException("boom")

        val result = CloudSyncWorkExecutorImpl(failing).scheduleUpload()

        assertTrue(result is Answer.Failure)
    }

    @Test
    fun `Given a work manager that throws When the upload is cancelled Then it fails`() = runTest {
        val failing = mockk<WorkManager>()
        every { failing.cancelUniqueWork(any()) } throws IllegalStateException("boom")

        val result = CloudSyncWorkExecutorImpl(failing).cancelUpload()

        assertTrue(result is Answer.Failure)
    }
}
