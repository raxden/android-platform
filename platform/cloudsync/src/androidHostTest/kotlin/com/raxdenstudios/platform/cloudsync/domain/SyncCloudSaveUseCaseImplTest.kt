package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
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

internal class SyncCloudSaveUseCaseImplTest {

    private val guard: CloudSyncGuard = mockk()
    private val state = FakeCloudSyncStateRepository()
    private val runner: CloudSyncRunner = mockk()

    private val useCase = SyncCloudSaveUseCaseImpl(
        cloudSyncGuard = guard,
        cloudSyncStateRepository = state,
        cloudSyncRunner = runner,
    )

    @Before
    fun setUp() {
        coEvery { guard.signedInUser() } returns Answer.Success(user)
        coEvery { runner.run(any(), any(), any()) } returns Answer.Success(CloudSyncFixtures.outcome)
    }

    @Test
    fun `Given the cloud save is off When syncing Then it fails as disabled and nothing runs`() = runTest {
        coEvery { guard.signedInUser() } returns Answer.Failure(CloudSyncFailure.Disabled("off"))

        val result = useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.APP_OPEN))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.Disabled)
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given a signed-in account When syncing Then the runner syncs it under the lock`() = runTest {
        val result = useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.APP_OPEN))

        assertEquals(Answer.Success(CloudSyncFixtures.outcome), result)
        assertEquals(1, state.lockCount)
        coVerify { runner.run(user.uid, CloudSyncTrigger.APP_OPEN, CloudSyncMode.AUTOMATIC) }
    }

    @Test
    fun `Given a decision waits When an automatic sync starts Then it waits for the user`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)

        val result = useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.LOCAL_CHANGE))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.WaitingForUser)
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given a cancelled regression When the background upload starts Then it waits for the user`() = runTest {
        state.statusState.value = CloudSyncStatus.Failed(CloudSyncErrorReason.DATA_REGRESSION)

        val result = useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.BACKGROUND))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.WaitingForUser)
    }

    @Test
    fun `Given a cancelled regression When the user syncs now Then it runs`() = runTest {
        state.statusState.value = CloudSyncStatus.Failed(CloudSyncErrorReason.DATA_REGRESSION)

        useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.MANUAL))

        coVerify { runner.run(user.uid, CloudSyncTrigger.MANUAL, CloudSyncMode.AUTOMATIC) }
    }

    @Test
    fun `Given the account changed while the sync waited When it runs Then it syncs the account signed in then`() =
        runTest {
            val other = user.copy(uid = CloudUserId("uid-2"))
            // Only an answer read under the lock counts: outside it, the old account would be returned.
            coEvery { guard.signedInUser() } answers {
                Answer.Success(if (state.lockDepth > 0) other else user)
            }

            useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.LOCAL_CHANGE))

            coVerify { runner.run(other.uid, CloudSyncTrigger.LOCAL_CHANGE, CloudSyncMode.AUTOMATIC) }
            coVerify(exactly = 0) { runner.run(user.uid, any(), any()) }
        }

    @Test
    fun `Given the account signed out while the sync waited When it runs Then nothing syncs`() = runTest {
        coEvery { guard.signedInUser() } answers {
            if (state.lockDepth > 0) Answer.Failure(CloudSyncFailure.NotSignedIn("gone")) else Answer.Success(user)
        }

        val result = useCase(SyncCloudSaveUseCase.Params(CloudSyncTrigger.LOCAL_CHANGE))

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.NotSignedIn)
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    private companion object {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
    }
}
