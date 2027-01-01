package com.raxdenstudios.platform.cloudsync.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccount
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncState
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class ObserveCloudAccountUseCaseImplTest {

    private val guard: CloudSyncGuard = mockk()
    private val cloudAccountRepository: CloudAccountRepository = mockk()
    private val state = FakeCloudSyncStateRepository()
    private val session = MutableStateFlow<Answer<CloudSession, Failure>>(Answer.Success(CloudSession.SignedIn(user)))

    private val useCase = ObserveCloudAccountUseCaseImpl(
        cloudSyncGuard = guard,
        cloudAccountRepository = cloudAccountRepository,
        cloudSyncStateRepository = state,
    )

    @Before
    fun setUp() {
        coEvery { guard.checkEnabled() } returns Answer.Success(Unit)
        every { cloudAccountRepository.observeSession() } returns session
    }

    @Test
    fun `Given the cloud save is off When observed Then it is unavailable and the session is not observed`() = runTest {
        coEvery { guard.checkEnabled() } returns Answer.Failure(CloudSyncFailure.Disabled("off"))

        useCase(ObserveCloudAccountUseCase.Params).test {
            assertEquals(Answer.Success(CloudAccount.Unavailable), awaitItem())
            awaitComplete()
        }
        verify(exactly = 0) { cloudAccountRepository.observeSession() }
    }

    @Test
    fun `Given nobody is signed in When observed Then it is signed out`() = runTest {
        session.value = Answer.Success(CloudSession.SignedOut)

        useCase(ObserveCloudAccountUseCase.Params).test {
            assertEquals(Answer.Success(CloudAccount.SignedOut), awaitItem())
        }
    }

    @Test
    fun `Given the device was synced by the account When observed Then it shows the last sync`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = user.uid, lastSyncedAtMillis = 1_000L)

        useCase(ObserveCloudAccountUseCase.Params).test {
            assertEquals(signedIn(CloudSyncState.Synced(1_000L)), awaitItem())
        }
    }

    @Test
    fun `Given the device was synced by another account When observed Then it never synced`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = CloudUserId("other"), lastSyncedAtMillis = 1_000L)

        useCase(ObserveCloudAccountUseCase.Params).test {
            assertEquals(signedIn(CloudSyncState.NeverSynced), awaitItem())
        }
    }

    @Test
    fun `Given each sync status When observed Then it becomes the state the UI shows`() = runTest {
        state.recordState.value = CloudSyncRecord(ownerUid = user.uid, lastSyncedAtMillis = 1_000L)
        val decision = CloudSyncFixtures.firstSync

        useCase(ObserveCloudAccountUseCase.Params).test {
            assertEquals(signedIn(CloudSyncState.Synced(1_000L)), awaitItem())
            state.statusState.value = CloudSyncStatus.Syncing
            assertEquals(signedIn(CloudSyncState.Syncing), awaitItem())
            state.statusState.value = CloudSyncStatus.Failed(CloudSyncErrorReason.NO_NETWORK)
            assertEquals(signedIn(CloudSyncState.Pending(1_000L)), awaitItem())
            state.statusState.value = CloudSyncStatus.Failed(CloudSyncErrorReason.SERVER)
            assertEquals(signedIn(CloudSyncState.Error(CloudSyncErrorReason.SERVER, 1_000L)), awaitItem())
            state.statusState.value = CloudSyncStatus.UpdateRequired
            assertEquals(signedIn(CloudSyncState.UpdateRequired), awaitItem())
            state.statusState.value = CloudSyncStatus.NeedsDecision(decision)
            assertEquals(signedIn(CloudSyncState.NeedsDecision(decision)), awaitItem())
        }
    }

    private fun signedIn(
        sync: CloudSyncState,
    ): Answer<CloudAccount, Failure> = Answer.Success(CloudAccount.SignedIn(email = user.email, sync = sync))

    private companion object {
        val user = CloudUser(
            uid = CloudUserId("uid-1"),
            email = "user@example.com",
        )
    }
}
