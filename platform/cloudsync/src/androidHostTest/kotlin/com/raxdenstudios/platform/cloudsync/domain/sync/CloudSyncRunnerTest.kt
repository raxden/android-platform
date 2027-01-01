package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecisionKind
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncAnomaly
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal class CloudSyncRunnerTest {

    private val engine: CloudSyncEngine = mockk()
    private val state = FakeCloudSyncStateRepository()
    private val cloudAccountRepository: CloudAccountRepository = mockk()

    private val runner = CloudSyncRunner(
        cloudSyncEngine = engine,
        cloudSyncStateRepository = state,
        cloudAccountRepository = cloudAccountRepository,
    )

    @Before
    fun setUp() {
        coEvery { cloudAccountRepository.signOut() } returns Answer.Success(Unit)
    }

    @Test
    fun `Given the sync ends well When it runs Then the status goes back to idle and every event is published`() =
        runTest {
            val outcome = CloudSyncFixtures.outcome.copy(
                restored = CloudSyncFixtures.summary,
                anomalies = setOf(FakeCloudSyncAnomaly.TOO_MANY_NOTES),
            )
            coEvery { engine.run(ACCOUNT, CloudSyncMode.AUTOMATIC) } returns Answer.Success(outcome)

            val result = runner.run(ACCOUNT, CloudSyncTrigger.MANUAL, CloudSyncMode.AUTOMATIC)

            assertEquals(Answer.Success(outcome), result)
            assertEquals(listOf(CloudSyncStatus.Syncing, CloudSyncStatus.Idle), state.statuses)
            assertEquals(
                listOf(
                    CloudSyncEvent.Completed(CloudSyncTrigger.MANUAL, outcome),
                    CloudSyncEvent.Restored(CloudSyncFixtures.summary),
                    CloudSyncEvent.MergeAnomaly(FakeCloudSyncAnomaly.TOO_MANY_NOTES),
                ),
                state.events,
            )
        }

    @Test
    fun `Given the sync needs a decision When it runs Then the status asks the user`() = runTest {
        val decision = CloudSyncFixtures.firstSync
        coEvery { engine.run(any(), any()) } returns Answer.Failure(CloudSyncFailure.DecisionRequired(decision, "ask"))

        runner.run(ACCOUNT, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStatus.NeedsDecision(decision), state.status)
        assertEquals(listOf(CloudSyncEvent.DecisionShown(CloudSyncDecisionKind.FIRST_SYNC)), state.events)
        assertEquals(0, state.scheduledUploads)
    }

    @Test
    fun `Given the cloud save is newer When it runs Then the app must be updated`() = runTest {
        coEvery { engine.run(any(), any()) } returns Answer.Failure(CloudSyncFailure.NewerSchema("newer"))

        runner.run(ACCOUNT, CloudSyncTrigger.APP_OPEN, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStatus.UpdateRequired, state.status)
        assertEquals(
            listOf(CloudSyncEvent.Failed(CloudSyncTrigger.APP_OPEN, CloudSyncErrorReason.NEWER_SCHEMA)),
            state.events,
        )
    }

    @Test
    fun `Given the account is rejected When it runs Then the device signs out`() = runTest {
        coEvery { engine.run(any(), any()) } returns Answer.Failure(Failure.Unauthorized("401"))

        runner.run(ACCOUNT, CloudSyncTrigger.APP_OPEN, CloudSyncMode.AUTOMATIC)

        coVerify { cloudAccountRepository.signOut() }
        assertEquals(CloudSyncStatus.Idle, state.status)
        assertEquals(listOf(CloudSyncEvent.Failed(CloudSyncTrigger.APP_OPEN, CloudSyncErrorReason.AUTH)), state.events)
    }

    @Test
    fun `Given no connection When a foreground sync fails Then the save stays dirty and the upload is scheduled`() =
        runTest {
            coEvery { engine.run(any(), any()) } returns Answer.Failure(Failure.Network.Connection("offline"))

            runner.run(ACCOUNT, CloudSyncTrigger.LOCAL_CHANGE, CloudSyncMode.AUTOMATIC)

            assertEquals(CloudSyncStatus.Failed(CloudSyncErrorReason.NO_NETWORK), state.status)
            assertEquals(true, state.record.isDirty)
            assertEquals(1, state.scheduledUploads)
        }

    @Test
    fun `Given no connection When the background upload fails Then it schedules no other upload`() = runTest {
        coEvery { engine.run(any(), any()) } returns Answer.Failure(Failure.Network.Connection("offline"))

        runner.run(ACCOUNT, CloudSyncTrigger.BACKGROUND, CloudSyncMode.AUTOMATIC)

        assertEquals(true, state.record.isDirty)
        assertEquals(0, state.scheduledUploads)
    }

    @Test
    fun `Given a rate limit with Retry-After When a foreground sync fails Then the upload is delayed by it`() =
        runTest {
            coEvery { engine.run(any(), any()) } returns
                Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = 30L, message = "slow down"))

            runner.run(ACCOUNT, CloudSyncTrigger.LOCAL_CHANGE, CloudSyncMode.AUTOMATIC)

            assertEquals(true, state.record.isDirty)
            assertEquals(listOf(30.seconds), state.delayedUploads)
            assertEquals(0, state.scheduledUploads)
        }

    @Test
    fun `Given a rate limit without Retry-After When a foreground sync fails Then the usual upload is scheduled`() =
        runTest {
            coEvery { engine.run(any(), any()) } returns
                Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = null, message = "slow down"))

            runner.run(ACCOUNT, CloudSyncTrigger.LOCAL_CHANGE, CloudSyncMode.AUTOMATIC)

            assertEquals(1, state.scheduledUploads)
            assertEquals(emptyList<Duration>(), state.delayedUploads)
        }

    @Test
    fun `Given a rate limit with Retry-After When the background upload fails Then it schedules nothing`() = runTest {
        coEvery { engine.run(any(), any()) } returns
            Answer.Failure(CloudSyncFailure.RateLimited(retryAfterSeconds = 30L, message = "slow down"))

        runner.run(ACCOUNT, CloudSyncTrigger.BACKGROUND, CloudSyncMode.AUTOMATIC)

        assertEquals(true, state.record.isDirty)
        assertEquals(0, state.scheduledUploads)
        assertEquals(emptyList<Duration>(), state.delayedUploads)
    }

    @Test
    fun `Given a failure not worth retrying When it runs Then no upload is scheduled`() = runTest {
        coEvery { engine.run(any(), any()) } returns Answer.Failure(CloudSyncFailure.PayloadTooLarge("413"))

        runner.run(ACCOUNT, CloudSyncTrigger.MANUAL, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStatus.Failed(CloudSyncErrorReason.TOO_LARGE), state.status)
        assertEquals(0, state.scheduledUploads)
        assertEquals(false, state.record.isDirty)
    }

    @Test
    fun `Given the sync is cancelled When it runs Then the status goes back to what it was`() = runTest {
        val decision = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)
        state.statusState.value = decision
        coEvery { engine.run(any(), any()) } throws CancellationException("stopped")

        assertThrows(CancellationException::class.java) {
            runBlocking { runner.run(ACCOUNT, CloudSyncTrigger.DECISION, CloudSyncMode.COMBINE) }
        }

        assertEquals(decision, state.status)
        assertEquals(listOf(CloudSyncStatus.Syncing, decision), state.statuses)
        assertTrue(state.events.isEmpty())
    }

    @Test
    fun `Given the sync throws When it runs Then it is not left syncing`() = runTest {
        coEvery { engine.run(any(), any()) } throws IllegalStateException("boom")

        assertThrows(IllegalStateException::class.java) {
            runBlocking { runner.run(ACCOUNT, CloudSyncTrigger.MANUAL, CloudSyncMode.AUTOMATIC) }
        }

        assertEquals(CloudSyncStatus.Idle, state.status)
    }

    private companion object {
        val ACCOUNT = CloudUserId("uid-1")
    }
}
