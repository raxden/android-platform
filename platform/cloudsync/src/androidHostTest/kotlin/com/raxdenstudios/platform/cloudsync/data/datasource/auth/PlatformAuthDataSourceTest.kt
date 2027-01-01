package com.raxdenstudios.platform.cloudsync.data.datasource.auth

import androidx.credentials.exceptions.GetCredentialUnknownException
import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCase
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCase
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignOutUseCase
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.auth.domain.model.AuthUserId
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class PlatformAuthDataSourceTest {

    private val observeAuthSessionUseCase: ObserveAuthSessionUseCase = mockk()
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase = mockk()
    private val signInReturningUserWithGoogleUseCase: SignInReturningUserWithGoogleUseCase = mockk()
    private val signOutUseCase: SignOutUseCase = mockk()
    private val getIdTokenUseCase: GetIdTokenUseCase = mockk()

    private val dataSource = PlatformAuthDataSource(
        observeAuthSessionUseCase = observeAuthSessionUseCase,
        signInWithGoogleUseCase = signInWithGoogleUseCase,
        signInReturningUserWithGoogleUseCase = signInReturningUserWithGoogleUseCase,
        signOutUseCase = signOutUseCase,
        getIdTokenUseCase = getIdTokenUseCase,
    )

    @Test
    fun `Given the platform-auth use cases When availability is asked Then it is available`() {
        assertEquals(Answer.Success(true), dataSource.isAvailable())
    }

    @Test
    fun `Given a session flow When it is observed Then the session emissions are forwarded`() = runTest {
        val session = MutableStateFlow<Answer<AuthSession, Failure>>(Answer.Success(AuthSession.SignedOut))
        every { observeAuthSessionUseCase(any()) } returns session

        dataSource.observeSession().test {
            assertEquals(Answer.Success(CloudSession.SignedOut), awaitItem())

            session.value = Answer.Success(AuthSession.SignedIn(authUser))

            assertEquals(Answer.Success(CloudSession.SignedIn(user)), awaitItem())
        }
    }

    @Test
    fun `Given a session flow When the session is read Then the first emission is returned`() = runTest {
        every { observeAuthSessionUseCase(any()) } returns
            MutableStateFlow(Answer.Success(AuthSession.SignedIn(authUser)))

        assertEquals(Answer.Success(CloudSession.SignedIn(user)), dataSource.getSession())
    }

    @Test
    fun `Given a failing session flow When the session is read Then the failure is returned`() = runTest {
        val failure = Failure.Network.Connection("offline")
        every { observeAuthSessionUseCase(any()) } returns MutableStateFlow(Answer.Failure(failure))

        assertEquals(Answer.Failure(failure), dataSource.getSession())
    }

    @Test
    fun `Given a successful sign-in When signIn is called Then the user is returned`() = runTest {
        coEvery { signInWithGoogleUseCase(any()) } returns Answer.Success(authUser)

        assertEquals(Answer.Success(user), dataSource.signIn())
        coVerify { signInWithGoogleUseCase(SignInWithGoogleUseCase.Params) }
    }

    @Test
    fun `Given a failed sign-in When signIn is called Then the failure is returned`() = runTest {
        val failure = Failure.Network.Connection("offline")
        coEvery { signInWithGoogleUseCase(any()) } returns Answer.Failure(failure)

        assertEquals(Answer.Failure(failure), dataSource.signIn())
    }

    @Test
    fun `Given an unknown failure caused by Credential Manager When signIn is called Then it is the picker failure`() =
        runTest {
            val cause = GetCredentialUnknownException("picker left open")
            coEvery { signInWithGoogleUseCase(any()) } returns
                Answer.Failure(Failure.Unknown(message = "unknown", cause = cause))

            val result = dataSource.signIn()

            val failure = (result as Answer.Failure).value
            assertTrue(failure is CloudSyncFailure.SignInPickerFailed)
            assertEquals(cause.type, (failure as CloudSyncFailure.SignInPickerFailed).errorType)
        }

    @Test
    fun `Given an unknown failure without a Credential Manager cause When signIn is called Then it is unchanged`() =
        runTest {
            val unknown = Failure.Unknown(message = "unknown", cause = IllegalStateException("boom"))
            val withoutCause = Failure.Unknown("unknown")

            coEvery { signInWithGoogleUseCase(any()) } returns Answer.Failure(unknown)
            assertEquals(Answer.Failure(unknown), dataSource.signIn())

            coEvery { signInWithGoogleUseCase(any()) } returns Answer.Failure(withoutCause)
            assertEquals(Answer.Failure(withoutCause), dataSource.signIn())
        }

    @Test
    fun `Given the user closed the picker When signIn is called Then the cancellation is unchanged`() = runTest {
        val cancelled = AuthFailure.Cancelled("closed")
        coEvery { signInWithGoogleUseCase(any()) } returns Answer.Failure(cancelled)

        assertEquals(Answer.Failure(cancelled), dataSource.signIn())
    }

    @Test
    fun `Given a returning user signs in When signInReturning is called Then the user is returned`() = runTest {
        val onAccountSelected: () -> Unit = {}
        coEvery { signInReturningUserWithGoogleUseCase(any()) } returns Answer.Success(authUser)

        assertEquals(Answer.Success(user), dataSource.signInReturning(onAccountSelected))
        coVerify {
            signInReturningUserWithGoogleUseCase(SignInReturningUserWithGoogleUseCase.Params(onAccountSelected))
        }
    }

    @Test
    fun `Given there is no returning account When signInReturning is called Then there is nothing to offer`() =
        runTest {
            coEvery { signInReturningUserWithGoogleUseCase(any()) } returns
                Answer.Failure(AuthFailure.NoCredential("none"))

            assertEquals(Answer.Failure(Failure.ResourceNotFound("none")), dataSource.signInReturning {})
        }

    @Test
    fun `Given Play services is unavailable When signInReturning is called Then there is nothing to offer`() = runTest {
        coEvery { signInReturningUserWithGoogleUseCase(any()) } returns
            Answer.Failure(AuthFailure.PlayServicesUnavailable("outdated"))

        assertEquals(Answer.Failure(Failure.ResourceNotFound("outdated")), dataSource.signInReturning {})
    }

    @Test
    fun `Given the user closed the sheet When signInReturning is called Then the cancellation is unchanged`() =
        runTest {
            val cancelled = AuthFailure.Cancelled("closed")
            coEvery { signInReturningUserWithGoogleUseCase(any()) } returns Answer.Failure(cancelled)

            assertEquals(Answer.Failure(cancelled), dataSource.signInReturning {})
        }

    @Test
    fun `Given a Credential Manager error When signInReturning is called Then it is the picker failure`() = runTest {
        val cause = GetCredentialUnknownException("sheet left open")
        coEvery { signInReturningUserWithGoogleUseCase(any()) } returns
            Answer.Failure(Failure.Unknown(message = "unknown", cause = cause))

        val result = dataSource.signInReturning {}

        val failure = (result as Answer.Failure).value
        assertTrue(failure is CloudSyncFailure.SignInPickerFailed)
        assertEquals(cause.type, (failure as CloudSyncFailure.SignInPickerFailed).errorType)
    }

    @Test
    fun `Given a signed-in account When signOut is called Then the use case result is returned`() = runTest {
        coEvery { signOutUseCase(any()) } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), dataSource.signOut())
        coVerify { signOutUseCase(SignOutUseCase.Params) }
    }

    @Test
    fun `Given a token request without refresh When getIdToken is called Then forceRefresh is false`() = runTest {
        coEvery { getIdTokenUseCase(any()) } returns Answer.Success(AuthIdToken("token"))

        val result = dataSource.getIdToken(forceRefresh = false)

        assertEquals("token", (result as Answer.Success).value.value)
        coVerify { getIdTokenUseCase(GetIdTokenUseCase.Params(forceRefresh = false)) }
    }

    @Test
    fun `Given a token request with refresh When getIdToken is called Then forceRefresh is true`() = runTest {
        coEvery { getIdTokenUseCase(any()) } returns Answer.Success(AuthIdToken("fresh"))

        dataSource.getIdToken(forceRefresh = true)

        coVerify { getIdTokenUseCase(GetIdTokenUseCase.Params(forceRefresh = true)) }
    }

    @Test
    fun `Given the unavailable data source When availability is asked Then it is not available`() {
        assertEquals(Answer.Success(false), UnavailableCloudAuthDataSource.isAvailable())
    }

    @Test
    fun `Given the unavailable data source When the session is observed Then it is signed out`() = runTest {
        UnavailableCloudAuthDataSource.observeSession().test {
            assertEquals(Answer.Success(CloudSession.SignedOut), awaitItem())
            awaitComplete()
        }
        assertEquals(Answer.Success(CloudSession.SignedOut), UnavailableCloudAuthDataSource.getSession())
    }

    @Test
    fun `Given the unavailable data source When signOut is called Then it succeeds`() = runTest {
        assertEquals(Answer.Success(Unit), UnavailableCloudAuthDataSource.signOut())
    }

    @Test
    fun `Given the unavailable data source When signing in or reading the token Then they fail`() = runTest {
        var selections = 0
        val results = listOf(
            UnavailableCloudAuthDataSource.signIn(),
            UnavailableCloudAuthDataSource.signInReturning { selections++ },
            UnavailableCloudAuthDataSource.getIdToken(forceRefresh = false),
        )

        results.forEach { result ->
            assertTrue(result is Answer.Failure)
            assertTrue((result as Answer.Failure).value is CloudSyncFailure.AccountUnavailable)
        }
        assertEquals(0, selections)
    }

    private companion object {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = "user@example.com")
        val authUser = AuthUser(
            uid = AuthUserId("uid-1"),
            email = "user@example.com",
            displayName = null,
            providers = emptySet(),
        )
    }
}
