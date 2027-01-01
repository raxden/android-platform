package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncChoice
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecisionKind
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class ResolveCloudSyncDecisionUseCaseImplTest {

    private val guard: CloudSyncGuard = mockk()
    private val cloudAccountRepository: CloudAccountRepository = mockk()
    private val state = FakeCloudSyncStateRepository()
    private val runner: CloudSyncRunner = mockk()

    private val useCase = ResolveCloudSyncDecisionUseCaseImpl(
        cloudSyncGuard = guard,
        cloudAccountRepository = cloudAccountRepository,
        cloudSyncStateRepository = state,
        cloudSyncRunner = runner,
    )

    @Before
    fun setUp() {
        coEvery { guard.signedInUser() } returns Answer.Success(user)
        coEvery { runner.run(any(), any(), any()) } returns Answer.Success(CloudSyncFixtures.outcome)
        coEvery { cloudAccountRepository.signOut() } returns Answer.Success(Unit)
    }

    @Test
    fun `Given no decision is pending When a choice comes Then it is invalid`() = runTest {
        val result = useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.COMBINE))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.InvalidChoice)
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given a choice the decision does not offer When it comes Then it is invalid`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.otherAccount)

        val result = useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.COMBINE))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.InvalidChoice)
        assertTrue(state.events.isEmpty())
    }

    @Test
    fun `Given the first sync asks When the user combines Then both merge and the choice is published`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)

        val result = useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.COMBINE))

        assertEquals(Answer.Success(Unit), result)
        coVerify { runner.run(user.uid, CloudSyncTrigger.DECISION, CloudSyncMode.COMBINE) }
        assertEquals(
            listOf(CloudSyncEvent.DecisionMade(CloudSyncDecisionKind.FIRST_SYNC, CloudSyncChoice.COMBINE)),
            state.events,
        )
    }

    @Test
    fun `Given the first sync asks When the user takes the cloud Then the device is replaced`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)

        useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.USE_CLOUD))

        coVerify { runner.run(user.uid, CloudSyncTrigger.DECISION, CloudSyncMode.USE_CLOUD) }
    }

    @Test
    fun `Given a regression asks When the user keeps this device Then the cloud is replaced`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.dataRegression)

        useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.USE_DEVICE))

        coVerify { runner.run(user.uid, CloudSyncTrigger.DECISION, CloudSyncMode.USE_DEVICE) }
    }

    @Test
    fun `Given another account asks When the user cancels Then the device signs out`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.otherAccount)

        val result = useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.CANCEL))

        assertEquals(Answer.Success(Unit), result)
        coVerify { cloudAccountRepository.signOut() }
        assertEquals(CloudSyncStatus.Idle, state.status)
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given a regression asks When the user cancels Then automatic syncs stop`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.dataRegression)

        useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.CANCEL))

        assertEquals(CloudSyncStatus.Failed(CloudSyncErrorReason.DATA_REGRESSION), state.status)
        coVerify(exactly = 0) { cloudAccountRepository.signOut() }
    }

    @Test
    fun `Given the account changed before the lock When the user answers Then the account signed in then is used`() =
        runTest {
            val other = user.copy(uid = CloudUserId("uid-2"))
            coEvery { guard.signedInUser() } answers { Answer.Success(if (state.lockDepth > 0) other else user) }
            state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)

            useCase(ResolveCloudSyncDecisionUseCase.Params(CloudSyncChoice.COMBINE))

            coVerify { runner.run(other.uid, CloudSyncTrigger.DECISION, CloudSyncMode.COMBINE) }
        }

    private companion object {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
    }
}
