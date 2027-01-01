package com.raxdenstudios.platform.auth.data.datasource.remote

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class GoogleCredentialDataSourceImplTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val dispatcherProvider: DispatcherProvider = mockk {
        every { io } returns dispatcher
        every { main } returns dispatcher
        every { default } returns dispatcher
    }
    private val appContext: Context = mockk()
    private val context: Context = mockk {
        every { applicationContext } returns appContext
    }
    private val googleApiAvailability: GoogleApiAvailability = mockk()
    private val credentialManager: CredentialManager = mockk()
    private val sheetRequest: GetCredentialRequest = mockk()
    private val authorizedSheetRequest: GetCredentialRequest = mockk()
    private val returningSheetRequest: GetCredentialRequest = mockk()
    private val signInWithGoogleRequest: GetCredentialRequest = mockk()
    private val clearStateRequest: ClearCredentialStateRequest = mockk()
    private val requestFactory: GoogleCredentialRequestFactory = mockk {
        every { createAccountSheetRequest(authorizedAccountsOnly = false) } returns sheetRequest
        every { createAccountSheetRequest(authorizedAccountsOnly = true) } returns authorizedSheetRequest
        every {
            createAccountSheetRequest(authorizedAccountsOnly = true, isAutoSelectEnabled = false)
        } returns returningSheetRequest
        every { createSignInWithGoogleRequest() } returns signInWithGoogleRequest
        every { createClearStateRequest() } returns clearStateRequest
    }
    private val googleIdTokenData: Bundle = mockk()

    private lateinit var dataSource: GoogleCredentialDataSourceImpl

    @Before
    fun setUp() {
        mockkStatic(GoogleApiAvailability::class)
        mockkObject(GoogleIdTokenCredential.Companion)
        every { GoogleApiAvailability.getInstance() } returns googleApiAvailability
        givenPlayServices(ConnectionResult.SUCCESS)
        every { GoogleIdTokenCredential.createFrom(googleIdTokenData) } returns mockk {
            every { idToken } returns GOOGLE_ID_TOKEN
        }
        dataSource = GoogleCredentialDataSourceImpl(
            context = context,
            credentialManager = credentialManager,
            requestFactory = requestFactory,
            dispatcherProvider = dispatcherProvider,
        )
    }

    @After
    fun tearDown() {
        unmockkStatic(GoogleApiAvailability::class)
        unmockkObject(GoogleIdTokenCredential.Companion)
    }

    @Test
    fun `Given no attached activity When a Google ID token is requested Then it fails with ResourceNotFound`() =
        runTest {
            val result = dataSource.requestGoogleIdToken()

            assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), any<GetCredentialRequest>()) }
        }

    @Test
    fun `Given the attached activity is not resumed When a Google ID token is requested Then it fails`() = runTest {
        dataSource.attach(activity(state = Lifecycle.State.CREATED))

        val result = dataSource.requestGoogleIdToken()

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
    }

    @Test
    fun `Given Play services is unavailable When a Google ID token is requested Then it fails and shows nothing`() =
        runTest {
            givenPlayServices(ConnectionResult.SERVICE_MISSING)
            dataSource.attach(activity())

            val result = dataSource.requestGoogleIdToken()

            assertTrue((result as Answer.Failure).value is AuthFailure.PlayServicesUnavailable)
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), any<GetCredentialRequest>()) }
        }

    @Test
    fun `Given the user picks an account in the sheet When a Google ID token is requested Then it is returned`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } returns googleIdTokenResponse()

            assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestGoogleIdToken())
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), signInWithGoogleRequest) }
        }

    @Test
    fun `Given the sheet has no account When a Google ID token is requested Then the Google dialog is shown`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } throws NoCredentialException()
            coEvery { credentialManager.getCredential(activity, signInWithGoogleRequest) } returns
                googleIdTokenResponse()

            assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestGoogleIdToken())
        }

    @Test
    fun `Given neither picker has an account When a Google ID token is requested Then it fails with NoCredential`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, any<GetCredentialRequest>()) } throws
                NoCredentialException()

            val result = dataSource.requestGoogleIdToken()

            assertTrue((result as Answer.Failure).value is AuthFailure.NoCredential)
        }

    @Test
    fun `Given the user closes the sheet When a Google ID token is requested Then it fails with Cancelled only`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } throws
                GetCredentialCancellationException()

            val result = dataSource.requestGoogleIdToken()

            assertTrue((result as Answer.Failure).value is AuthFailure.Cancelled)
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), signInWithGoogleRequest) }
        }

    @Test
    fun `Given no credential provider When a token is requested Then it fails with PlayServicesUnavailable`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } throws
                GetCredentialProviderConfigurationException()

            val result = dataSource.requestGoogleIdToken()

            assertTrue((result as Answer.Failure).value is AuthFailure.PlayServicesUnavailable)
        }

    @Test
    fun `Given the picker is interrupted When a Google ID token is requested Then it fails with Cancelled`() = runTest {
        val activity = activity()
        dataSource.attach(activity)
        coEvery { credentialManager.getCredential(activity, sheetRequest) } throws
            GetCredentialInterruptedException()

        val result = dataSource.requestGoogleIdToken()

        assertTrue((result as Answer.Failure).value is AuthFailure.Cancelled)
        coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), signInWithGoogleRequest) }
    }

    @Test
    fun `Given the picker is open When its activity is destroyed Then the picker is cancelled with Cancelled`() =
        runTest(dispatcher) {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } coAnswers { awaitCancellation() }
            val request = async { dataSource.requestGoogleIdToken() }

            dataSource.onDestroy(activity)

            val failure = (request.await() as Answer.Failure).value
            assertEquals(AuthFailure.Cancelled("The activity of the Google account picker was destroyed"), failure)
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), signInWithGoogleRequest) }
        }

    @Test
    fun `Given the picker is open When another activity is attached Then the picker is cancelled with Cancelled`() =
        runTest(dispatcher) {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } coAnswers { awaitCancellation() }
            val request = async { dataSource.requestGoogleIdToken() }

            dataSource.attach(activity())

            assertTrue((request.await() as Answer.Failure).value is AuthFailure.Cancelled)
        }

    @Test
    fun `Given the picker is open When the caller is cancelled Then the cancellation is rethrown`() =
        runTest(dispatcher) {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } coAnswers { awaitCancellation() }
            val request = async { dataSource.requestGoogleIdToken() }

            request.cancel()

            try {
                request.await()
                fail("Expected CancellationException")
            } catch (expected: CancellationException) {
                assertTrue(request.isCancelled)
            }
        }

    @Test
    fun `Given a picker cancelled by its caller When a token is requested again Then the new picker runs`() =
        runTest(dispatcher) {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } coAnswers { awaitCancellation() }
            async { dataSource.requestGoogleIdToken() }.cancel()
            coEvery { credentialManager.getCredential(activity, sheetRequest) } returns googleIdTokenResponse()

            assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestGoogleIdToken())
        }

    @Test
    fun `Given the same activity When it is attached twice Then it is observed once and kept`() = runTest {
        val activity = activity()
        val lifecycle = activity.lifecycle
        coEvery { credentialManager.getCredential(activity, sheetRequest) } returns googleIdTokenResponse()

        dataSource.attach(activity)
        dataSource.attach(activity)

        verify(exactly = 1) { lifecycle.addObserver(dataSource) }
        verify(exactly = 0) { lifecycle.removeObserver(any()) }
        assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestGoogleIdToken())
    }

    @Test
    fun `Given a credential that is not a Google ID token When it is requested Then it fails with Unknown`() = runTest {
        val activity = activity()
        dataSource.attach(activity)
        val response: GetCredentialResponse = mockk {
            every { credential } returns mockk<PasswordCredential> { every { type } returns "password" }
        }
        coEvery { credentialManager.getCredential(activity, sheetRequest) } returns response

        val result = dataSource.requestGoogleIdToken()

        assertTrue((result as Answer.Failure).value is Failure.Unknown)
    }

    @Test
    fun `Given an authorized account When an authorized token is requested Then the authorized sheet is used`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, authorizedSheetRequest) } returns
                googleIdTokenResponse()

            assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestAuthorizedGoogleIdToken())
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), sheetRequest) }
        }

    @Test
    fun `Given no authorized account When an authorized token is requested Then every account is offered`() = runTest {
        val activity = activity()
        dataSource.attach(activity)
        coEvery { credentialManager.getCredential(activity, authorizedSheetRequest) } throws
            NoCredentialException()
        coEvery { credentialManager.getCredential(activity, sheetRequest) } returns googleIdTokenResponse()

        assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestAuthorizedGoogleIdToken())
    }

    @Test
    fun `Given a returning user picks an account When a returning token is requested Then it is returned`() = runTest {
        val activity = activity()
        dataSource.attach(activity)
        coEvery { credentialManager.getCredential(activity, returningSheetRequest) } returns googleIdTokenResponse()

        assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestReturningGoogleIdToken())
        coVerify(exactly = 1) { credentialManager.getCredential(any<Context>(), any<GetCredentialRequest>()) }
    }

    @Test
    fun `Given no account signed in before When a returning token is requested Then no other picker is shown`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, returningSheetRequest) } throws
                NoCredentialException()
            coEvery { credentialManager.getCredential(activity, sheetRequest) } returns googleIdTokenResponse()
            coEvery { credentialManager.getCredential(activity, signInWithGoogleRequest) } returns
                googleIdTokenResponse()

            val result = dataSource.requestReturningGoogleIdToken()

            assertTrue((result as Answer.Failure).value is AuthFailure.NoCredential)
            coVerify(exactly = 1) { credentialManager.getCredential(any<Context>(), any<GetCredentialRequest>()) }
            coVerify(exactly = 1) { credentialManager.getCredential(activity, returningSheetRequest) }
        }

    @Test
    fun `Given the user closes the sheet When a returning token is requested Then it fails with Cancelled`() = runTest {
        val activity = activity()
        dataSource.attach(activity)
        coEvery { credentialManager.getCredential(activity, returningSheetRequest) } throws
            GetCredentialCancellationException()

        val result = dataSource.requestReturningGoogleIdToken()

        assertTrue((result as Answer.Failure).value is AuthFailure.Cancelled)
        coVerify(exactly = 1) { credentialManager.getCredential(any<Context>(), any<GetCredentialRequest>()) }
    }

    @Test
    fun `Given no resumed activity When a returning token is requested Then it fails with ResourceNotFound`() =
        runTest {
            dataSource.attach(activity(state = Lifecycle.State.CREATED))

            val result = dataSource.requestReturningGoogleIdToken()

            assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
            coVerify(exactly = 0) { credentialManager.getCredential(any<Context>(), any<GetCredentialRequest>()) }
        }

    @Test
    fun `Given the attached activity is destroyed When a Google ID token is requested Then it fails`() = runTest {
        val activity = activity()
        val lifecycle = activity.lifecycle
        dataSource.attach(activity)

        dataSource.onDestroy(activity)
        val result = dataSource.requestGoogleIdToken()

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
        verify(exactly = 1) { lifecycle.removeObserver(dataSource) }
    }

    @Test
    fun `Given another activity is destroyed When a Google ID token is requested Then the attached one is kept`() =
        runTest {
            val activity = activity()
            dataSource.attach(activity)
            coEvery { credentialManager.getCredential(activity, sheetRequest) } returns googleIdTokenResponse()

            dataSource.onDestroy(mockk<LifecycleOwner>())

            assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestGoogleIdToken())
        }

    @Test
    fun `Given the second activity is destroyed When the first is attached again Then the picker opens on it`() =
        runTest {
            val first = activity()
            val second = activity()
            dataSource.attach(first)
            dataSource.attach(second)
            dataSource.onDestroy(second)
            dataSource.attach(first)
            coEvery { credentialManager.getCredential(first, sheetRequest) } returns googleIdTokenResponse()

            assertEquals(Answer.Success(GOOGLE_ID_TOKEN), dataSource.requestGoogleIdToken())
            coVerify(exactly = 0) { credentialManager.getCredential(second, any<GetCredentialRequest>()) }
        }

    @Test
    fun `Given a new activity When it is attached Then the previous one is released`() = runTest {
        val previous = activity()
        val previousLifecycle = previous.lifecycle
        val next = activity()
        val nextLifecycle = next.lifecycle
        dataSource.attach(previous)

        dataSource.attach(next)

        verify(exactly = 1) { previousLifecycle.removeObserver(dataSource) }
        verify(exactly = 1) { nextLifecycle.addObserver(dataSource) }
    }

    @Test
    fun `Given Credential Manager clears its state When the state is cleared Then it succeeds`() = runTest {
        coEvery { credentialManager.clearCredentialState(clearStateRequest) } returns Unit

        assertEquals(Answer.Success(Unit), dataSource.clearCredentialState())
    }

    @Test
    fun `Given Credential Manager fails When the state is cleared Then it fails with Unknown`() = runTest {
        coEvery { credentialManager.clearCredentialState(clearStateRequest) } throws IllegalStateException("boom")

        val result = dataSource.clearCredentialState()

        assertTrue((result as Answer.Failure).value is Failure.Unknown)
    }

    private fun givenPlayServices(
        result: Int,
    ) {
        every { googleApiAvailability.isGooglePlayServicesAvailable(appContext) } returns result
    }

    private fun activity(
        state: Lifecycle.State = Lifecycle.State.RESUMED,
    ): ComponentActivity {
        val lifecycle: Lifecycle = mockk(relaxed = true) {
            every { currentState } returns state
        }
        return mockk(relaxed = true) {
            every { this@mockk.lifecycle } returns lifecycle
        }
    }

    private fun googleIdTokenResponse(): GetCredentialResponse {
        val credential: CustomCredential = mockk {
            every { type } returns GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            every { data } returns googleIdTokenData
        }
        return mockk { every { this@mockk.credential } returns credential }
    }

    private companion object {
        const val GOOGLE_ID_TOKEN = "google-id-token"
    }
}
