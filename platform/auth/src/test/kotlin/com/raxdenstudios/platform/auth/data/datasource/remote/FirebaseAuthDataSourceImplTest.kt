package com.raxdenstudios.platform.auth.data.datasource.remote

import app.cash.turbine.test
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserInfo
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.auth.domain.model.AuthProvider
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

internal class FirebaseAuthDataSourceImplTest {

    private val firebaseAuth: FirebaseAuth = mockk()
    private val credential: AuthCredential = mockk()
    private val dataSource = FirebaseAuthDataSourceImpl(firebaseAuth)

    @Before
    fun setUp() {
        mockkStatic(GoogleAuthProvider::class)
        every { GoogleAuthProvider.getCredential(GOOGLE_ID_TOKEN, null) } returns credential
    }

    @After
    fun tearDown() {
        unmockkStatic(GoogleAuthProvider::class)
    }

    @Test
    fun `Given a signed-in user with several providers When the current user is read Then it is mapped`() {
        every { firebaseAuth.currentUser } returns firebaseUser(providerIds = listOf("firebase", "google.com"))

        assertEquals(Answer.Success(AuthUser.mock), dataSource.getCurrentUser())
    }

    @Test
    fun `Given Apple, Play Games and unknown providers When the current user is read Then only known ones are kept`() {
        every { firebaseAuth.currentUser } returns firebaseUser(
            providerIds = listOf("firebase", "apple.com", "playgames.google.com", "password"),
        )

        val user = (dataSource.getCurrentUser() as Answer.Success).value

        assertEquals(setOf(AuthProvider.APPLE, AuthProvider.PLAY_GAMES), user?.providers)
    }

    @Test
    fun `Given no signed-in user When the current user is read Then it is null`() {
        every { firebaseAuth.currentUser } returns null

        assertEquals(Answer.Success(null), dataSource.getCurrentUser())
    }

    @Test
    fun `Given auth state changes When the user is observed Then each state is emitted and the listener removed`() =
        runTest {
            val listener = slot<FirebaseAuth.AuthStateListener>()
            every { firebaseAuth.addAuthStateListener(capture(listener)) } returns Unit
            every { firebaseAuth.removeAuthStateListener(any()) } returns Unit

            dataSource.observeUser().test {
                every { firebaseAuth.currentUser } returns null
                listener.captured.onAuthStateChanged(firebaseAuth)
                assertEquals(Answer.Success(null), awaitItem())

                every { firebaseAuth.currentUser } returns firebaseUser()
                listener.captured.onAuthStateChanged(firebaseAuth)
                assertEquals(Answer.Success(AuthUser.mock), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }

            verify(exactly = 1) { firebaseAuth.removeAuthStateListener(listener.captured) }
        }

    @Test
    fun `Given Firebase accepts the token When signing in with Google Then the user is returned`() = runTest {
        val authResult: AuthResult = mockk { every { user } returns firebaseUser() }
        every { firebaseAuth.signInWithCredential(credential) } returns completedTask(authResult)

        assertEquals(Answer.Success(AuthUser.mock), dataSource.signInWithGoogle(GOOGLE_ID_TOKEN))
    }

    @Test
    fun `Given Firebase returns no user When signing in with Google Then it fails with Unknown`() = runTest {
        val authResult: AuthResult = mockk { every { user } returns null }
        every { firebaseAuth.signInWithCredential(credential) } returns completedTask(authResult)

        val result = dataSource.signInWithGoogle(GOOGLE_ID_TOKEN)

        assertTrue((result as Answer.Failure).value is Failure.Unknown)
    }

    @Test
    fun `Given no connection When signing in with Google Then it fails with a connection failure`() = runTest {
        every { firebaseAuth.signInWithCredential(credential) } returns
            failedTask(mockk<FirebaseNetworkException>(relaxed = true))

        val result = dataSource.signInWithGoogle(GOOGLE_ID_TOKEN)

        assertTrue((result as Answer.Failure).value is Failure.Network.Connection)
    }

    @Test
    fun `Given Firebase cancels the task When signing in with Google Then the cancellation is rethrown`() = runTest {
        every { firebaseAuth.signInWithCredential(credential) } returns cancelledTask()

        try {
            dataSource.signInWithGoogle(GOOGLE_ID_TOKEN)
            fail("Expected CancellationException")
        } catch (expected: CancellationException) {
            assertTrue(expected.message.orEmpty().contains("cancelled"))
        }
    }

    @Test
    fun `Given Firebase cancels the task When the ID token is read Then the cancellation is rethrown`() = runTest {
        val user = firebaseUser()
        every { user.getIdToken(false) } returns cancelledTask()
        every { firebaseAuth.currentUser } returns user

        try {
            dataSource.getIdToken(forceRefresh = false)
            fail("Expected CancellationException")
        } catch (expected: CancellationException) {
            assertTrue(expected.message.orEmpty().contains("cancelled"))
        }
    }

    @Test
    fun `Given no signed-in user When the ID token is read Then it fails with NotSignedIn`() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = dataSource.getIdToken(forceRefresh = false)

        assertTrue((result as Answer.Failure).value is AuthFailure.NotSignedIn)
    }

    @Test
    fun `Given a signed-in user When the ID token is read Then the token for forceRefresh is returned`() = runTest {
        val user = firebaseUser()
        val tokenResult: GetTokenResult = mockk { every { token } returns "id-token" }
        every { user.getIdToken(true) } returns completedTask(tokenResult)
        every { firebaseAuth.currentUser } returns user

        assertEquals(Answer.Success(AuthIdToken("id-token")), dataSource.getIdToken(forceRefresh = true))
    }

    @Test
    fun `Given Firebase returns no token When the ID token is read Then it fails with Unknown`() = runTest {
        val user = firebaseUser()
        val tokenResult: GetTokenResult = mockk { every { token } returns null }
        every { user.getIdToken(false) } returns completedTask(tokenResult)
        every { firebaseAuth.currentUser } returns user

        val result = dataSource.getIdToken(forceRefresh = false)

        assertTrue((result as Answer.Failure).value is Failure.Unknown)
    }

    @Test
    fun `Given the account was disabled When the ID token is read Then it fails with Unauthorized`() = runTest {
        val user = firebaseUser()
        every { user.getIdToken(false) } returns
            failedTask(firebaseAuthError<FirebaseAuthInvalidUserException>("ERROR_USER_DISABLED"))
        every { firebaseAuth.currentUser } returns user

        val result = dataSource.getIdToken(forceRefresh = false)

        assertTrue((result as Answer.Failure).value is Failure.Unauthorized)
    }

    @Test
    fun `Given a signed-in user When reauthenticating with Google Then it succeeds`() = runTest {
        val user = firebaseUser()
        every { user.reauthenticate(credential) } returns completedTask<Void?>(null)
        every { firebaseAuth.currentUser } returns user

        assertEquals(Answer.Success(Unit), dataSource.reauthenticateWithGoogle(GOOGLE_ID_TOKEN))
    }

    @Test
    fun `Given another Google account When reauthenticating Then it fails with AccountMismatch`() = runTest {
        val user = firebaseUser()
        every { user.reauthenticate(credential) } returns
            failedTask(firebaseAuthError<FirebaseAuthInvalidUserException>("ERROR_USER_MISMATCH"))
        every { firebaseAuth.currentUser } returns user

        val result = dataSource.reauthenticateWithGoogle(GOOGLE_ID_TOKEN)

        assertTrue((result as Answer.Failure).value is AuthFailure.AccountMismatch)
    }

    @Test
    fun `Given no signed-in user When reauthenticating Then it fails with NotSignedIn`() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = dataSource.reauthenticateWithGoogle(GOOGLE_ID_TOKEN)

        assertTrue((result as Answer.Failure).value is AuthFailure.NotSignedIn)
    }

    @Test
    fun `Given a signed-in user When the user is deleted Then it succeeds`() = runTest {
        val user = firebaseUser()
        every { user.delete() } returns completedTask<Void?>(null)
        every { firebaseAuth.currentUser } returns user

        assertEquals(Answer.Success(Unit), dataSource.deleteUser())
    }

    @Test
    fun `Given an old sign-in When the user is deleted Then it fails with RequiresRecentLogin`() = runTest {
        val user = firebaseUser()
        every { user.delete() } returns
            failedTask(firebaseAuthError<FirebaseAuthRecentLoginRequiredException>("ERROR_REQUIRES_RECENT_LOGIN"))
        every { firebaseAuth.currentUser } returns user

        val result = dataSource.deleteUser()

        assertTrue((result as Answer.Failure).value is AuthFailure.RequiresRecentLogin)
    }

    @Test
    fun `Given another Firebase error When the user is deleted Then it fails with Unknown`() = runTest {
        val user = firebaseUser()
        every { user.delete() } returns failedTask(firebaseAuthError<FirebaseAuthException>("ERROR_INTERNAL_ERROR"))
        every { firebaseAuth.currentUser } returns user

        val result = dataSource.deleteUser()

        assertTrue((result as Answer.Failure).value is Failure.Unknown)
    }

    @Test
    fun `Given a signed-in user When signing out Then Firebase signs out`() {
        every { firebaseAuth.signOut() } returns Unit

        assertEquals(Answer.Success(Unit), dataSource.signOut())
        verify(exactly = 1) { firebaseAuth.signOut() }
    }

    private fun firebaseUser(
        providerIds: List<String> = listOf("firebase", "google.com"),
    ): FirebaseUser = mockk {
        every { uid } returns AuthUser.mock.uid.value
        every { email } returns AuthUser.mock.email
        every { displayName } returns AuthUser.mock.displayName
        every { providerData } returns providerIds.map { id -> mockk<UserInfo> { every { providerId } returns id } }
    }

    // Firebase exceptions call android.text.TextUtils in their constructors, so they are mocked.
    private inline fun <reified E : FirebaseAuthException> firebaseAuthError(
        code: String,
    ): E = mockk(relaxed = true) {
        every { errorCode } returns code
    }

    private fun <T> completedTask(
        value: T,
    ): Task<T> = mockk {
        every { isComplete } returns true
        every { isCanceled } returns false
        every { exception } returns null
        every { result } returns value
    }

    private fun <T> cancelledTask(): Task<T> = mockk {
        every { isComplete } returns true
        every { isCanceled } returns true
        every { exception } returns null
    }

    private fun <T> failedTask(
        error: Exception,
    ): Task<T> = mockk {
        every { isComplete } returns true
        every { isCanceled } returns false
        every { exception } returns error
    }

    private companion object {
        const val GOOGLE_ID_TOKEN = "google-id-token"
    }
}
