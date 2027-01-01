package com.raxdenstudios.platform.auth.client

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.data.datasource.remote.FirebaseAuthDataSource
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialDataSource
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class AuthClientImplTest {

    private val firebaseAuthDataSource: FirebaseAuthDataSource = mockk()
    private val googleCredentialDataSource: GoogleCredentialDataSource = mockk()
    private val client = AuthClientImpl(
        firebaseAuthDataSource = firebaseAuthDataSource,
        googleCredentialDataSource = googleCredentialDataSource,
    )

    @Test
    fun `Given users signing in and out When the session is observed Then each user is mapped to its session`() =
        runTest {
            every { firebaseAuthDataSource.observeUser() } returns flowOf(
                Answer.Success(null),
                Answer.Success(AuthUser.mock),
                Answer.Success(null),
            )

            client.observeSession().test {
                assertEquals(Answer.Success(AuthSession.SignedOut), awaitItem())
                assertEquals(Answer.Success(AuthSession.SignedIn(AuthUser.mock)), awaitItem())
                assertEquals(Answer.Success(AuthSession.SignedOut), awaitItem())
                awaitComplete()
            }
        }

    @Test
    fun `Given the same user twice When the session is observed Then it is emitted once`() = runTest {
        every { firebaseAuthDataSource.observeUser() } returns flowOf(
            Answer.Success(AuthUser.mock),
            Answer.Success(AuthUser.mock),
        )

        client.observeSession().test {
            assertEquals(Answer.Success(AuthSession.SignedIn(AuthUser.mock)), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given a Google ID token When signing in Then Firebase signs in with it and the user is returned`() = runTest {
        coEvery { googleCredentialDataSource.requestGoogleIdToken() } returns Answer.Success(GOOGLE_ID_TOKEN)
        coEvery { firebaseAuthDataSource.signInWithGoogle(GOOGLE_ID_TOKEN) } returns Answer.Success(AuthUser.mock)

        assertEquals(Answer.Success(AuthUser.mock), client.signInWithGoogle())
    }

    @Test
    fun `Given the picker is cancelled When signing in Then it fails with Cancelled and Firebase is not called`() =
        runTest {
            val failure = Answer.Failure(AuthFailure.Cancelled("closed"))
            coEvery { googleCredentialDataSource.requestGoogleIdToken() } returns failure

            assertEquals(failure, client.signInWithGoogle())
            coVerify(exactly = 0) { firebaseAuthDataSource.signInWithGoogle(any()) }
        }

    @Test
    fun `Given Firebase fails When signing in Then its failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Network.Connection("offline"))
        coEvery { googleCredentialDataSource.requestGoogleIdToken() } returns Answer.Success(GOOGLE_ID_TOKEN)
        coEvery { firebaseAuthDataSource.signInWithGoogle(GOOGLE_ID_TOKEN) } returns failure

        assertEquals(failure, client.signInWithGoogle())
    }

    @Test
    fun `Given a returning Google ID token When signing a returning user in Then Firebase signs in with it`() =
        runTest {
            coEvery { googleCredentialDataSource.requestReturningGoogleIdToken() } returns
                Answer.Success(GOOGLE_ID_TOKEN)
            coEvery { firebaseAuthDataSource.signInWithGoogle(GOOGLE_ID_TOKEN) } returns Answer.Success(AuthUser.mock)

            assertEquals(Answer.Success(AuthUser.mock), client.signInReturningUserWithGoogle())
            coVerify(exactly = 1) { firebaseAuthDataSource.signInWithGoogle(GOOGLE_ID_TOKEN) }
        }

    @Test
    fun `Given no returning account When signing a returning user in Then it fails and Firebase is not called`() =
        runTest {
            val failure = Answer.Failure(AuthFailure.NoCredential("none"))
            coEvery { googleCredentialDataSource.requestReturningGoogleIdToken() } returns failure

            assertEquals(failure, client.signInReturningUserWithGoogle())
            coVerify(exactly = 0) { firebaseAuthDataSource.signInWithGoogle(any()) }
        }

    @Test
    fun `Given a returning account is chosen When signing in Then the callback runs once before Firebase`() = runTest {
        val calls = mutableListOf<String>()
        coEvery { googleCredentialDataSource.requestReturningGoogleIdToken() } returns
            Answer.Success(GOOGLE_ID_TOKEN)
        coEvery { firebaseAuthDataSource.signInWithGoogle(GOOGLE_ID_TOKEN) } coAnswers {
            calls += "firebase"
            Answer.Success(AuthUser.mock)
        }

        client.signInReturningUserWithGoogle { calls += "accountSelected" }

        assertEquals(listOf("accountSelected", "firebase"), calls)
    }

    @Test
    fun `Given Firebase fails When signing a returning user in Then the callback still ran once`() = runTest {
        val failure = Answer.Failure(Failure.Network.Connection("offline"))
        var selections = 0
        coEvery { googleCredentialDataSource.requestReturningGoogleIdToken() } returns
            Answer.Success(GOOGLE_ID_TOKEN)
        coEvery { firebaseAuthDataSource.signInWithGoogle(GOOGLE_ID_TOKEN) } returns failure

        val result = client.signInReturningUserWithGoogle { selections++ }

        assertEquals(failure, result)
        assertEquals(1, selections)
    }

    @Test
    fun `Given no account is given When signing a returning user in Then the callback does not run`() = runTest {
        var selections = 0
        coEvery { googleCredentialDataSource.requestReturningGoogleIdToken() } returns
            Answer.Failure(AuthFailure.Cancelled("closed"))

        client.signInReturningUserWithGoogle { selections++ }

        assertEquals(0, selections)
    }

    @Test
    fun `Given no signed-in user When reauthenticating Then it fails with NotSignedIn and shows no picker`() = runTest {
        every { firebaseAuthDataSource.getCurrentUser() } returns Answer.Success(null)

        val result = client.reauthenticateWithGoogle()

        assertEquals(AuthFailure.NotSignedIn("No account is signed in"), (result as Answer.Failure).value)
        coVerify(exactly = 0) { googleCredentialDataSource.requestAuthorizedGoogleIdToken() }
    }

    @Test
    fun `Given the current user cannot be read When reauthenticating Then it fails with NotSignedIn`() = runTest {
        every { firebaseAuthDataSource.getCurrentUser() } returns Answer.Failure(Failure.Unknown("boom"))

        val result = client.reauthenticateWithGoogle()

        assertEquals(AuthFailure.NotSignedIn("No account is signed in"), (result as Answer.Failure).value)
    }

    @Test
    fun `Given a signed-in user When reauthenticating Then Firebase reauthenticates with the authorized token`() =
        runTest {
            every { firebaseAuthDataSource.getCurrentUser() } returns Answer.Success(AuthUser.mock)
            coEvery { googleCredentialDataSource.requestAuthorizedGoogleIdToken() } returns
                Answer.Success(GOOGLE_ID_TOKEN)
            coEvery { firebaseAuthDataSource.reauthenticateWithGoogle(GOOGLE_ID_TOKEN) } returns Answer.Success(Unit)

            assertEquals(Answer.Success(Unit), client.reauthenticateWithGoogle())
            coVerify(exactly = 1) { firebaseAuthDataSource.reauthenticateWithGoogle(GOOGLE_ID_TOKEN) }
        }

    @Test
    fun `Given the picker fails When reauthenticating Then its failure is returned and Firebase is not called`() =
        runTest {
            val failure = Answer.Failure(AuthFailure.Cancelled("closed"))
            every { firebaseAuthDataSource.getCurrentUser() } returns Answer.Success(AuthUser.mock)
            coEvery { googleCredentialDataSource.requestAuthorizedGoogleIdToken() } returns failure

            assertEquals(failure, client.reauthenticateWithGoogle())
            coVerify(exactly = 0) { firebaseAuthDataSource.reauthenticateWithGoogle(any()) }
        }

    @Test
    fun `Given forceRefresh When the ID token is read Then the data source is asked with it`() = runTest {
        coEvery { firebaseAuthDataSource.getIdToken(true) } returns Answer.Success(AuthIdToken("fresh"))

        assertEquals(Answer.Success(AuthIdToken("fresh")), client.getIdToken(forceRefresh = true))
    }

    @Test
    fun `Given Firebase signs out When signing out Then the Google state is cleared and it succeeds`() = runTest {
        every { firebaseAuthDataSource.signOut() } returns Answer.Success(Unit)
        coEvery { googleCredentialDataSource.clearCredentialState() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), client.signOut())
        coVerify(exactly = 1) { googleCredentialDataSource.clearCredentialState() }
    }

    @Test
    fun `Given the Google state cannot be cleared When signing out Then it still succeeds`() = runTest {
        every { firebaseAuthDataSource.signOut() } returns Answer.Success(Unit)
        coEvery { googleCredentialDataSource.clearCredentialState() } returns
            Answer.Failure(Failure.Unknown("boom"))

        assertEquals(Answer.Success(Unit), client.signOut())
    }

    @Test
    fun `Given Firebase fails to sign out When signing out Then the failure is returned and nothing is cleared`() =
        runTest {
            val failure = Answer.Failure(Failure.Unknown("boom"))
            every { firebaseAuthDataSource.signOut() } returns failure

            assertEquals(failure, client.signOut())
            coVerify(exactly = 0) { googleCredentialDataSource.clearCredentialState() }
        }

    @Test
    fun `Given Firebase deletes the user When deleting the account Then the Google state is cleared`() = runTest {
        coEvery { firebaseAuthDataSource.deleteUser() } returns Answer.Success(Unit)
        coEvery { googleCredentialDataSource.clearCredentialState() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), client.deleteAccount())
        coVerify(exactly = 1) { googleCredentialDataSource.clearCredentialState() }
    }

    @Test
    fun `Given Firebase asks for a recent login When deleting the account Then RequiresRecentLogin is returned`() =
        runTest {
            val failure = Answer.Failure(AuthFailure.RequiresRecentLogin("recent"))
            coEvery { firebaseAuthDataSource.deleteUser() } returns failure

            assertEquals(failure, client.deleteAccount())
            coVerify(exactly = 0) { googleCredentialDataSource.clearCredentialState() }
        }

    private companion object {
        const val GOOGLE_ID_TOKEN = "google-id-token"
    }
}
