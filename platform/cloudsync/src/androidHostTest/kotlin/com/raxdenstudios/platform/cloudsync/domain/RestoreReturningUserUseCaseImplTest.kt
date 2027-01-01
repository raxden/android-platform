package com.raxdenstudios.platform.cloudsync.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.model.ReturningUserRestore
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSignInHandler
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.cloudsync.testutil.CloudSyncFixtures
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocument
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudSyncStateRepository
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import kotlin.time.Clock
import kotlin.time.Instant

internal class RestoreReturningUserUseCaseImplTest {

    private val guard: CloudSyncGuard = mockk()
    private val cloudAccountRepository: CloudAccountRepository = mockk()
    private val state = FakeCloudSyncStateRepository()
    private val cloudDocumentRepository: CloudDocumentRepository = mockk()
    private val runner: CloudSyncRunner = mockk()
    private val clock: Clock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(NOW_MILLIS)
    }

    private val useCase = RestoreReturningUserUseCaseImpl(
        cloudSyncGuard = guard,
        cloudAccountRepository = cloudAccountRepository,
        cloudSyncStateRepository = state,
        cloudDocumentRepository = cloudDocumentRepository,
        cloudSyncRunner = runner,
        cloudSignInHandler = CloudSignInHandler(guard, cloudAccountRepository, state, runner),
        clock = clock,
    )

    private var isSignedIn = false

    @Before
    fun setUp() {
        coEvery { guard.checkEnabled() } returns Answer.Success(Unit)
        coEvery { guard.signedInUser() } answers {
            if (isSignedIn) Answer.Success(user) else Answer.Failure(CloudSyncFailure.NotSignedIn("no"))
        }
        coEvery { cloudAccountRepository.getSession() } answers {
            Answer.Success(if (isSignedIn) CloudSession.SignedIn(user) else CloudSession.SignedOut)
        }
        coEvery { cloudAccountRepository.signInReturning(any()) } coAnswers {
            firstArg<() -> Unit>().invoke()
            isSignedIn = true
            Answer.Success(user)
        }
        coEvery { runner.run(any(), any(), any()) } returns Answer.Success(CloudSyncFixtures.outcome)
        coEvery { runner.reportFailure(any(), any()) } returns Unit
        coEvery { cloudDocumentRepository.export(any(), any()) } returns
            Answer.Success(FakeCloudDocument(notes = setOf("note")))
    }

    @Test
    fun `Given a new user When invoked Then it is only not offered and nothing syncs`() = runTest {
        coEvery { cloudAccountRepository.signInReturning(any()) } returns
            Answer.Failure(Failure.ResourceNotFound("none"))

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.NOT_OFFERED), awaitItem())
            awaitComplete()
        }
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given the cloud save is off When invoked Then it is not offered and no sheet is shown`() = runTest {
        coEvery { guard.checkEnabled() } returns Answer.Failure(CloudSyncFailure.Disabled("off"))
        coEvery { guard.signedInUser() } returns Answer.Failure(CloudSyncFailure.Disabled("off"))

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.NOT_OFFERED), awaitItem())
            awaitComplete()
        }
        coVerify(exactly = 0) { cloudAccountRepository.signInReturning(any()) }
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given the account is unavailable When invoked Then it is not offered and no sheet is shown`() = runTest {
        coEvery { guard.checkEnabled() } returns Answer.Failure(CloudSyncFailure.AccountUnavailable("none"))
        coEvery { guard.signedInUser() } returns Answer.Failure(CloudSyncFailure.AccountUnavailable("none"))

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.NOT_OFFERED), awaitItem())
            awaitComplete()
        }
        coVerify(exactly = 0) { cloudAccountRepository.signInReturning(any()) }
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given a returning user accepts When the data has content Then it is restored after one sign-in sync`() =
        runTest {
            useCase(RestoreReturningUserUseCase.Params).test {
                assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
                assertEquals(Answer.Success(ReturningUserRestore.SIGNED_IN), awaitItem())
                assertEquals(Answer.Success(ReturningUserRestore.RESTORED), awaitItem())
                awaitComplete()
            }
            coVerify(exactly = 1) { runner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC) }
            coVerify { cloudDocumentRepository.export(FakeCloudSyncStateRepository.APP_VERSION, NOW_MILLIS) }
        }

    @Test
    fun `Given the sign-in is still running When the account is chosen Then restoring is already emitted`() = runTest {
        val signInEnd = CompletableDeferred<Unit>()
        coEvery { cloudAccountRepository.signInReturning(any()) } coAnswers {
            firstArg<() -> Unit>().invoke()
            signInEnd.await()
            isSignedIn = true
            Answer.Success(user)
        }

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
            expectNoEvents()

            signInEnd.complete(Unit)

            assertEquals(Answer.Success(ReturningUserRestore.SIGNED_IN), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.RESTORED), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given an empty cloud and device When the restore ends Then nothing is restored`() = runTest {
        coEvery { cloudDocumentRepository.export(any(), any()) } returns Answer.Success(FakeCloudDocument())

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.SIGNED_IN), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.NOTHING_RESTORED), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given the sync fails on an empty device When the restore ends Then nothing is restored`() = runTest {
        coEvery { runner.run(any(), any(), any()) } returns Answer.Failure(Failure.Network.Connection("offline"))
        coEvery { cloudDocumentRepository.export(any(), any()) } returns Answer.Success(FakeCloudDocument())

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.SIGNED_IN), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.NOTHING_RESTORED), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given the data cannot be exported When the restore ends Then nothing is restored`() = runTest {
        coEvery { cloudDocumentRepository.export(any(), any()) } returns Answer.Failure(Failure.Unknown("boom"))

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.SIGNED_IN), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.NOTHING_RESTORED), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given the user closes the sheet When invoked Then there is only the failure`() = runTest {
        val failure = Answer.Failure(AuthFailure.Cancelled("closed"))
        coEvery { cloudAccountRepository.signInReturning(any()) } returns failure

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(failure, awaitItem())
            awaitComplete()
        }
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given the sign-in fails after the account is chosen When invoked Then restoring ends with the failure`() =
        runTest {
            val failure = Answer.Failure(Failure.Network.Connection("offline"))
            coEvery { cloudAccountRepository.signInReturning(any()) } coAnswers {
                firstArg<() -> Unit>().invoke()
                failure
            }

            useCase(RestoreReturningUserUseCase.Params).test {
                assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
                assertEquals(failure, awaitItem())
                awaitComplete()
            }
            coVerify(exactly = 0) { runner.run(any(), any(), any()) }
        }

    @Test
    fun `Given resource not found after the account is chosen When invoked Then it fails and is not not offered`() =
        runTest {
            val failure = Answer.Failure(Failure.ResourceNotFound("gone"))
            coEvery { cloudAccountRepository.signInReturning(any()) } coAnswers {
                firstArg<() -> Unit>().invoke()
                failure
            }

            useCase(RestoreReturningUserUseCase.Params).test {
                assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
                assertEquals(failure, awaitItem())
                awaitComplete()
            }
        }

    @Test
    fun `Given the user is signed in already When invoked Then it restores without asking again`() = runTest {
        isSignedIn = true

        useCase(RestoreReturningUserUseCase.Params).test {
            assertEquals(Answer.Success(ReturningUserRestore.RESTORING), awaitItem())
            assertEquals(Answer.Success(ReturningUserRestore.RESTORED), awaitItem())
            awaitComplete()
        }
        coVerify(exactly = 0) { cloudAccountRepository.signInReturning(any()) }
        coVerify(exactly = 1) { runner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC) }
    }

    /** The app comes back from the sheet and syncs by itself before the first sync takes the lock. */
    @Test
    fun `Given a device that synced before When the sheet opens Then the old version is already forgotten`() = runTest {
        state.recordState.value = CloudSyncFixtures.record
        var recordSeen: CloudSyncRecord? = null
        coEvery { cloudAccountRepository.signInReturning(any()) } coAnswers {
            recordSeen = state.record
            isSignedIn = true
            Answer.Success(user)
        }

        useCase(RestoreReturningUserUseCase.Params).toList()

        assertEquals(CloudSyncFixtures.record.copy(version = null), recordSeen)
    }

    @Test
    fun `Given the version cannot be forgotten When invoked Then it fails without the sheet`() = runTest {
        val failure = Failure.Unknown("disk full")
        state.recordFailure = { failure }

        val steps = useCase(RestoreReturningUserUseCase.Params).toList()

        assertEquals(listOf(Answer.Failure(failure)), steps)
        coVerify(exactly = 0) { cloudAccountRepository.signInReturning(any()) }
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given the user is signed in already When invoked Then it syncs with the version it had`() = runTest {
        isSignedIn = true
        state.recordState.value = CloudSyncFixtures.record
        var recordSeen: CloudSyncRecord? = null
        coEvery { runner.run(any(), any(), any()) } coAnswers {
            recordSeen = state.record
            Answer.Success(CloudSyncFixtures.outcome)
        }

        useCase(RestoreReturningUserUseCase.Params).toList()

        assertEquals(CloudSyncFixtures.record, recordSeen)
    }

    @Test
    fun `Given a signed-in user whose save was deleted elsewhere When invoked Then nothing is restored`() = runTest {
        isSignedIn = true
        coEvery { runner.run(any(), any(), any()) } returns
            Answer.Failure(CloudSyncFailure.SaveDeletedElsewhere("gone"))

        val steps = useCase(RestoreReturningUserUseCase.Params).toList()

        val expected = listOf(ReturningUserRestore.RESTORING, ReturningUserRestore.NOTHING_RESTORED)
        assertEquals(expected.map { step -> Answer.Success(step) }, steps)
    }

    /** A sync that ran before took the lock, found the cloud save deleted and signed out. */
    @Test
    fun `Given a signed-in user signed out by another sync When it waits for it Then nothing is restored`() = runTest {
        isSignedIn = true
        coEvery { guard.signedInUser() } answers {
            if (state.lockDepth > 0) Answer.Failure(CloudSyncFailure.NotSignedIn("gone")) else Answer.Success(user)
        }

        val steps = useCase(RestoreReturningUserUseCase.Params).toList()

        assertEquals(Answer.Success(ReturningUserRestore.NOTHING_RESTORED), steps.last())
        coVerify(exactly = 0) { runner.run(any(), any(), any()) }
    }

    @Test
    fun `Given a signed-in user with the data When the sync fails Then it is still restored`() = runTest {
        isSignedIn = true
        coEvery { runner.run(any(), any(), any()) } returns Answer.Failure(Failure.Network.Connection("offline"))

        val steps = useCase(RestoreReturningUserUseCase.Params).toList()

        assertEquals(Answer.Success(ReturningUserRestore.RESTORED), steps.last())
    }

    private companion object {
        const val NOW_MILLIS = 5_000L
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
    }
}
