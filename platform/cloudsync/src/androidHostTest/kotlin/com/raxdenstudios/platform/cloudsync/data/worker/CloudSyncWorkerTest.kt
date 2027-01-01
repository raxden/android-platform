package com.raxdenstudios.platform.cloudsync.data.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.platform.cloudsync.data.executor.CloudSyncWorkExecutor
import com.raxdenstudios.platform.cloudsync.domain.SyncCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class CloudSyncWorkerTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val syncCloudSaveUseCase: SyncCloudSaveUseCase = mockk()
    private val cloudSyncWorkExecutor: CloudSyncWorkExecutor = mockk()

    @Test
    fun `Given a successful sync When the worker runs Then it succeeds with the background trigger`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns Answer.Success(CloudSyncFixtures.outcome)

        val result = buildWorker(runAttemptCount = 0).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        coVerify { syncCloudSaveUseCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.BACKGROUND)) }
    }

    @Test
    fun `Given a retryable failure on the first attempt When the worker runs Then it retries`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns Answer.Failure(Failure.Network.Connection("offline"))

        val result = buildWorker(runAttemptCount = 0).doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `Given a retryable failure on the seventh retry When the worker runs Then it still retries`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns Answer.Failure(Failure.Network.Connection("offline"))

        val result = buildWorker(runAttemptCount = 7).doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `Given a retryable failure after eight attempts When the worker runs Then it ends with success`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns Answer.Failure(Failure.Network.Connection("offline"))

        val result = buildWorker(runAttemptCount = 8).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `Given a document that is never kept When the worker runs Then it retries eight times and stops`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns
            Answer.Failure(CloudSyncFailure.SyncedDocumentNotKept(Failure.Unknown("disk full")))

        val results = (0..8).map { attempt -> buildWorker(runAttemptCount = attempt).doWork() }

        assertEquals(List(8) { ListenableWorker.Result.retry() } + ListenableWorker.Result.success(), results)
    }

    @Test
    fun `Given a rate limited failure When the worker runs Then it retries`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns
            Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = 5L, message = "slow down"))

        val result = buildWorker(runAttemptCount = 1).doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `Given a failure that is not retryable When the worker runs Then it ends with success`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns
            Answer.Failure(CloudSyncFailure.NotSignedIn("No account is signed in"))

        val result = buildWorker(runAttemptCount = 0).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `Given a newer schema failure When the worker runs Then it does not retry`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns Answer.Failure(CloudSyncFailure.NewerSchema("update"))

        val result = buildWorker(runAttemptCount = 0).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `Given a Retry-After longer than the backoff When the worker runs Then it chains a retry and succeeds`() =
        runTest {
            coEvery { syncCloudSaveUseCase(any()) } returns
                Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = 600L, message = "slow down"))
            coEvery { cloudSyncWorkExecutor.scheduleRetry(any(), any()) } returns Answer.Success(Unit)

            val result = buildWorker(runAttemptCount = 1).doWork()

            assertEquals(ListenableWorker.Result.success(), result)
            coVerify(exactly = 1) { cloudSyncWorkExecutor.scheduleRetry(600.seconds, 2) }
        }

    @Test
    fun `Given a Retry-After not longer than the backoff When the worker runs Then it retries without chaining`() =
        runTest {
            coEvery { syncCloudSaveUseCase(any()) } returns
                Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = 60L, message = "slow down"))

            val result = buildWorker(runAttemptCount = 1).doWork()

            assertEquals(ListenableWorker.Result.retry(), result)
            coVerify(exactly = 0) { cloudSyncWorkExecutor.scheduleRetry(any(), any()) }
        }

    @Test
    fun `Given the retry cannot be chained When the worker runs Then it retries with the backoff`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns
            Answer.Failure(CloudSyncFailure.Unavailable(retryAfterSeconds = 600L, message = "busy"))
        coEvery { cloudSyncWorkExecutor.scheduleRetry(any(), any()) } returns
            Answer.Failure(Failure.Unknown("boom"))

        val result = buildWorker(runAttemptCount = 1).doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `Given attempts spent before When the limit is reached Then the worker succeeds`() = runTest {
        coEvery { syncCloudSaveUseCase(any()) } returns
            Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = 600L, message = "slow down"))

        val result = buildWorker(runAttemptCount = 2, previousAttempts = 6).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        coVerify(exactly = 0) { cloudSyncWorkExecutor.scheduleRetry(any(), any()) }
    }

    private fun buildWorker(
        runAttemptCount: Int,
        previousAttempts: Int = 0,
    ): CloudSyncWorker = TestListenableWorkerBuilder<CloudSyncWorker>(context)
        .setRunAttemptCount(runAttemptCount)
        .setInputData(workDataOf(CloudSyncWorker.KEY_PREVIOUS_ATTEMPTS to previousAttempts))
        .setWorkerFactory(
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker = CloudSyncWorker(
                    context = appContext,
                    params = workerParameters,
                    syncCloudSaveUseCase = syncCloudSaveUseCase,
                    cloudSyncWorkExecutor = cloudSyncWorkExecutor,
                    dispatcherProvider = TestDispatcherProvider(UnconfinedTestDispatcher()),
                )
            },
        )
        .build()
}
