package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSignInHandler
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.cloudsync.domain.sync.DeletedCloudSaveHandler
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.testutil.FakeRemoteCloudSaveRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Sign-in, sign-out, deletions and the dirty flag: the account use cases Settings and `:app` call. */
internal class CloudAccountUseCasesTest {

    private val guard: CloudSyncGuard = mockk()
    private val cloudAccountRepository: CloudAccountRepository = mockk()
    private val remote = FakeRemoteCloudSaveRepository()
    private val state = FakeCloudSyncStateRepository(record = CloudSyncFixtures.record)
    private val runner: CloudSyncRunner = mockk()
    private val cloudSignInHandler = CloudSignInHandler(guard, cloudAccountRepository, state, runner)
    private val deletedCloudSaveHandler = DeletedCloudSaveHandler(cloudAccountRepository, state)

    @Before
    fun setUp() {
        coEvery { guard.checkEnabled() } returns Answer.Success(Unit)
        coEvery { guard.signedInUser() } returns Answer.Success(user)
        coEvery { cloudAccountRepository.getSession() } returns Answer.Success(CloudSession.SignedOut)
        coEvery { cloudAccountRepository.signIn() } returns Answer.Success(user)
        coEvery { cloudAccountRepository.signOut() } returns Answer.Success(Unit)
        coEvery { runner.run(any(), any(), any()) } returns Answer.Success(CloudSyncFixtures.outcome)
        coEvery { runner.reportFailure(any(), any()) } returns Unit
    }

    @Test
    fun `Given the user signs in When it succeeds Then the first sync runs`() = runTest {
        val useCase = SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)

        val result = useCase(SignInToCloudUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        coVerify { runner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC) }
    }

    @Test
    fun `Given a device that synced before When the user signs in Then the first sync runs without the old version`() =
        runTest {
            var recordSeen: CloudSyncRecord? = null
            coEvery { cloudAccountRepository.getSession() } returns Answer.Success(CloudSession.SignedIn(user))
            coEvery { runner.run(any(), any(), any()) } coAnswers {
                recordSeen = state.record
                Answer.Success(CloudSyncFixtures.outcome)
            }

            SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)(SignInToCloudUseCase.Params)

            assertEquals(CloudSyncFixtures.record.copy(version = null), recordSeen)
        }

    /** The app comes back from the picker and syncs by itself before the first sync takes the lock. */
    @Test
    fun `Given a signed-out device When the picker opens Then the old version is already forgotten`() = runTest {
        var recordSeen: CloudSyncRecord? = null
        coEvery { cloudAccountRepository.signIn() } coAnswers {
            recordSeen = state.record
            Answer.Success(user)
        }

        SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)(SignInToCloudUseCase.Params)

        assertEquals(CloudSyncFixtures.record.copy(version = null), recordSeen)
    }

    @Test
    fun `Given a signed-in device When the user closes the picker Then the version stays`() = runTest {
        coEvery { cloudAccountRepository.getSession() } returns Answer.Success(CloudSession.SignedIn(user))
        coEvery { cloudAccountRepository.signIn() } returns Answer.Failure(AuthFailure.Cancelled("closed"))

        SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)(SignInToCloudUseCase.Params)

        assertEquals(CloudSyncFixtures.record, state.record)
    }

    @Test
    fun `Given the version cannot be forgotten When a signed-out user signs in Then it fails without the picker`() =
        runTest {
            val failure = Failure.Unknown("disk full")
            state.recordFailure = { failure }

            val result = SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)(
                SignInToCloudUseCase.Params,
            )

            assertEquals(Answer.Failure(failure), result)
            coVerify(exactly = 0) { cloudAccountRepository.signIn() }
            coVerify(exactly = 0) { runner.run(any(), any(), any()) }
        }

    @Test
    fun `Given the version cannot be forgotten When already signed in Then the first sync is reported as failed`() =
        runTest {
            val failure = Failure.Unknown("disk full")
            state.recordFailure = { writes -> failure.takeIf { writes == 1 } }

            val result = SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)(
                SignInToCloudUseCase.Params,
            )

            assertEquals(Answer.Success(Unit), result)
            coVerify(exactly = 1) { runner.reportFailure(CloudSyncTrigger.SIGN_IN, failure) }
            coVerify(exactly = 0) { runner.run(any(), any(), any()) }
        }

    @Test
    fun `Given the user closes the picker When signing in Then it fails and nothing syncs`() = runTest {
        coEvery { cloudAccountRepository.signIn() } returns Answer.Failure(AuthFailure.Cancelled("closed"))
        val useCase = SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)

        val result = useCase(SignInToCloudUseCase.Params)

        assertTrue((result as Answer.Failure).value is AuthFailure.Cancelled)
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given the cloud save is off When signing in Then the picker is not shown`() = runTest {
        coEvery { guard.checkEnabled() } returns Answer.Failure(CloudSyncFailure.Disabled("off"))
        val useCase = SignInToCloudUseCaseImpl(cloudAccountRepository, cloudSignInHandler)

        useCase(SignInToCloudUseCase.Params)

        coVerify(exactly = 0) { cloudAccountRepository.signIn() }
    }

    @Test
    fun `Given a signed-in account When signing out Then the upload is cancelled and the owner is kept`() = runTest {
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)
        val useCase = SignOutOfCloudUseCaseImpl(cloudAccountRepository, state)

        val result = useCase(SignOutOfCloudUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        assertEquals(1, state.cancelledUploads)
        coVerify { cloudAccountRepository.signOut() }
        assertEquals(CloudSyncStatus.Idle, state.status)
        assertEquals(CloudSyncFixtures.record, state.record)
    }

    @Test
    fun `Given a signed-in account When the cloud data is deleted Then the save is deleted and the device signs out`() =
        runTest {
            val useCase = DeleteCloudSaveUseCaseImpl(guard, remote, state, deletedCloudSaveHandler)

            val result = useCase(DeleteCloudSaveUseCase.Params)

            assertEquals(Answer.Success(Unit), result)
            assertEquals(1, remote.deleteCount)
            assertEquals(CloudSyncFixtures.record.copy(version = null, lastSyncedAtMillis = null), state.record)
            coVerify { cloudAccountRepository.signOut() }
            assertEquals(1, state.cancelledUploads)
            assertEquals(CloudSyncStatus.Idle, state.status)
            assertTrue(state.events.isEmpty())
        }

    @Test
    fun `Given the delete fails When the cloud data is deleted Then the device stays signed in`() = runTest {
        remote.deleteResult = Answer.Failure(Failure.Network.Connection("offline"))
        val useCase = DeleteCloudSaveUseCaseImpl(guard, remote, state, deletedCloudSaveHandler)

        val result = useCase(DeleteCloudSaveUseCase.Params)

        assertTrue((result as Answer.Failure).value is Failure.Network.Connection)
        coVerify(exactly = 0) { cloudAccountRepository.signOut() }
        assertEquals(CloudSyncFixtures.record, state.record)
    }

    @Test
    fun `Given a signed-in account When it is deleted Then the device signs out and forgets the owner`() = runTest {
        val useCase = DeleteCloudAccountUseCaseImpl(guard, cloudAccountRepository, remote, state)

        val result = useCase(DeleteCloudAccountUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        assertEquals(1, remote.deleteAccountCount)
        assertEquals(CloudSyncRecord.empty, state.record)
        coVerify { cloudAccountRepository.signOut() }
    }

    @Test
    fun `Given the delete fails When the account is deleted Then the device stays signed in and keeps its owner`() =
        runTest {
            remote.deleteAccountResults = listOf(Answer.Failure(Failure.Network.Connection("offline")))
            val useCase = DeleteCloudAccountUseCaseImpl(guard, cloudAccountRepository, remote, state)

            val result = useCase(DeleteCloudAccountUseCase.Params)

            assertTrue((result as Answer.Failure).value is Failure.Network.Connection)
            assertEquals(1, remote.deleteAccountCount)
            assertEquals(CloudSyncFixtures.record, state.record)
            coVerify(exactly = 0) { cloudAccountRepository.signOut() }
        }

    @Test
    fun `Given the account signed out while the deletion waited When it runs Then nothing is deleted`() = runTest {
        coEvery { guard.signedInUser() } answers {
            if (state.lockDepth > 0) Answer.Failure(CloudSyncFailure.NotSignedIn("gone")) else Answer.Success(user)
        }

        DeleteCloudAccountUseCaseImpl(guard, cloudAccountRepository, remote, state)(DeleteCloudAccountUseCase.Params)
        DeleteCloudSaveUseCaseImpl(guard, remote, state, deletedCloudSaveHandler)(DeleteCloudSaveUseCase.Params)

        assertEquals(0, remote.deleteAccountCount)
        assertEquals(0, remote.deleteCount)
    }

    @Test
    fun `Given a local change When the save is marked dirty Then the record says so and the generation moves`() =
        runTest {
            val useCase = MarkCloudSaveDirtyUseCaseImpl(guard, state)

            useCase(MarkCloudSaveDirtyUseCase.Params)

            assertEquals(true, state.record.isDirty)
            assertEquals(1L, state.generation)
        }

    @Test
    fun `Given the cloud save is off or nobody is signed in When a change comes Then nothing is written`() = runTest {
        coEvery { guard.signedInUser() } returnsMany listOf(
            Answer.Failure(CloudSyncFailure.Disabled("off")),
            Answer.Failure(CloudSyncFailure.NotSignedIn("no")),
        )
        val useCase = MarkCloudSaveDirtyUseCaseImpl(guard, state)

        assertEquals(Answer.Success(Unit), useCase(MarkCloudSaveDirtyUseCase.Params))
        assertEquals(Answer.Success(Unit), useCase(MarkCloudSaveDirtyUseCase.Params))

        assertEquals(CloudSyncFixtures.record, state.record)
        assertEquals(0L, state.generation)
    }

    @Test
    fun `Given changes pending When the app goes to the background Then the upload is scheduled`() = runTest {
        state.recordState.value = CloudSyncFixtures.record.copy(isDirty = true)
        val useCase = ScheduleCloudSaveUploadUseCaseImpl(guard, state)

        useCase(ScheduleCloudSaveUploadUseCase.Params)

        assertEquals(1, state.scheduledUploads)
    }

    @Test
    fun `Given nothing pending When the app goes to the background Then nothing is scheduled`() = runTest {
        val useCase = ScheduleCloudSaveUploadUseCaseImpl(guard, state)

        useCase(ScheduleCloudSaveUploadUseCase.Params)

        assertEquals(0, state.scheduledUploads)
    }

    @Test
    fun `Given a decision waits When the app goes to the background Then nothing is scheduled`() = runTest {
        state.recordState.value = CloudSyncFixtures.record.copy(isDirty = true)
        state.statusState.value = CloudSyncStatus.NeedsDecision(CloudSyncFixtures.firstSync)
        val useCase = ScheduleCloudSaveUploadUseCaseImpl(guard, state)

        useCase(ScheduleCloudSaveUploadUseCase.Params)

        assertEquals(0, state.scheduledUploads)
    }

    @Test
    fun `Given nobody is signed in When the app goes to the background Then it succeeds without scheduling`() =
        runTest {
            state.recordState.value = CloudSyncFixtures.record.copy(isDirty = true, version = CloudSaveVersion(3L))
            coEvery { guard.signedInUser() } returns Answer.Failure(CloudSyncFailure.NotSignedIn("no"))
            val useCase = ScheduleCloudSaveUploadUseCaseImpl(guard, state)

            val result = useCase(ScheduleCloudSaveUploadUseCase.Params)

            assertEquals(Answer.Success(Unit), result)
            assertEquals(0, state.scheduledUploads)
        }

    private companion object {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
    }
}
