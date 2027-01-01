package com.raxdenstudios.platform.auth.data.datasource.remote

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.raxdenstudios.commons.android.ActivityHolder
import com.raxdenstudios.commons.android.resumedActivity
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coFlatMapFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.auth.activity.AuthActivityBinder
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Sign in with Google through Credential Manager: shows the Google account picker on the attached activity
 * ([AuthActivityBinder]) and returns the Google ID token of the chosen account. Cancelling the caller closes the
 * picker: a `CancellationException` is rethrown, never returned as a [Failure].
 */
internal interface GoogleCredentialDataSource {

    /**
     * Lets the user choose a Google account and returns its Google ID token. Shows the sheet with the accounts of the
     * device first; when the device has none, the "Sign in with Google" dialog, where the user can add one.
     * [AuthFailure.PlayServicesUnavailable] without Google Play services, [AuthFailure.Cancelled] when the user
     * closes the picker, the system interrupts it or its activity is destroyed, [AuthFailure.NoCredential] when no
     * account was chosen, [Failure.ResourceNotFound] while no attached activity is resumed.
     */
    suspend fun requestGoogleIdToken(): Answer<String, Failure>

    /**
     * Like [requestGoogleIdToken], but tries first the accounts that already signed in to this app, chosen without a
     * tap when there is only one. Used to reauthenticate the signed-in account.
     */
    suspend fun requestAuthorizedGoogleIdToken(): Answer<String, Failure>

    /**
     * Shows the sheet only with the accounts that already signed in to this app, and always waits for a tap. Without
     * any, it answers [AuthFailure.NoCredential] and the user sees nothing: no other picker follows. The other
     * failures are the ones of [requestGoogleIdToken].
     */
    suspend fun requestReturningGoogleIdToken(): Answer<String, Failure>

    /** Forgets the account chosen last, so the picker does not choose it on its own after a sign-out. */
    suspend fun clearCredentialState(): Answer<Unit, Failure>
}

/**
 * Activity callbacks and the picker run on the main thread ([DispatcherProvider.main]), so the attached activity
 * and the pending picker need no synchronisation. Detaching the activity (destroyed or replaced) cancels the picker
 * shown on it. Bind it as a single instance: the binder and the data source must share the activity.
 */
internal class GoogleCredentialDataSourceImpl(
    context: Context,
    private val credentialManager: CredentialManager,
    private val requestFactory: GoogleCredentialRequestFactory,
    private val dispatcherProvider: DispatcherProvider,
) : GoogleCredentialDataSource,
    AuthActivityBinder,
    DefaultLifecycleObserver {

    private val appContext = context.applicationContext
    private val activityHolder = ActivityHolder()
    private var pendingPicker: Job? = null

    override fun attach(
        activity: ComponentActivity,
    ) {
        if (activityHolder.activity === activity) return

        detach()
        activityHolder.attach(activity)
        activity.lifecycle.addObserver(this)
    }

    override fun onDestroy(
        owner: LifecycleOwner,
    ) {
        if (activityHolder.activity === owner) detach()
    }

    override suspend fun requestGoogleIdToken(): Answer<String, Failure> =
        requestIdToken(requestFactory.createAccountSheetRequest(authorizedAccountsOnly = false))
            .orWhenNoCredential { requestIdToken(requestFactory.createSignInWithGoogleRequest()) }

    override suspend fun requestAuthorizedGoogleIdToken(): Answer<String, Failure> =
        requestIdToken(requestFactory.createAccountSheetRequest(authorizedAccountsOnly = true))
            .orWhenNoCredential { requestGoogleIdToken() }

    override suspend fun requestReturningGoogleIdToken(): Answer<String, Failure> = requestIdToken(
        requestFactory.createAccountSheetRequest(authorizedAccountsOnly = true, isAutoSelectEnabled = false),
    )

    override suspend fun clearCredentialState(): Answer<Unit, Failure> =
        coRunCatching { credentialManager.clearCredentialState(requestFactory.createClearStateRequest()) }
            .thenFailure { error -> error.toUnknownError("Google credential state could not be cleared") }

    /**
     * An empty sheet fails at once with [AuthFailure.NoCredential] without showing anything, so the next picker
     * ([fallback]) is the first one the user sees.
     */
    private suspend fun Answer<String, Failure>.orWhenNoCredential(
        fallback: suspend () -> Answer<String, Failure>,
    ): Answer<String, Failure> = coFlatMapFailure { failure ->
        if (failure is AuthFailure.NoCredential) fallback() else Answer.Failure(failure)
    }

    private suspend fun requestIdToken(
        request: GetCredentialRequest,
    ): Answer<String, Failure> = withContext(dispatcherProvider.main) {
        val activity = activityHolder.resumedActivity()
        when {
            !isPlayServicesAvailable() -> Answer.Failure(AuthFailure.PlayServicesUnavailable(NO_PLAY_SERVICES))
            activity == null -> Answer.Failure(Failure.ResourceNotFound(NO_RESUMED_ACTIVITY))
            else -> showPicker(activity, request)
        }
    }

    /**
     * Runs the picker as a child job that [detach] cancels, so a destroyed activity is not held until the picker
     * returns. A picker cancelled that way answers [AuthFailure.Cancelled]; when the caller itself is cancelled,
     * `join` rethrows its `CancellationException`.
     */
    private suspend fun showPicker(
        activity: ComponentActivity,
        request: GetCredentialRequest,
    ): Answer<String, Failure> = coroutineScope {
        val picker = async { getGoogleIdToken(activity, request) }
        pendingPicker = picker
        try {
            picker.join()
        } finally {
            if (pendingPicker === picker) pendingPicker = null
        }
        if (picker.isCancelled) Answer.Failure(AuthFailure.Cancelled(DETACHED)) else picker.await()
    }

    private suspend fun getGoogleIdToken(
        activity: ComponentActivity,
        request: GetCredentialRequest,
    ): Answer<String, Failure> =
        coRunCatching { credentialManager.getCredential(activity, request).credential.toGoogleIdToken() }
            .thenFailure { error -> error.toAuthFailure() }

    private fun Credential.toGoogleIdToken(): String {
        check(this is CustomCredential && type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential type: $type"
        }
        return GoogleIdTokenCredential.createFrom(data).idToken
    }

    private fun Throwable.toAuthFailure(): Failure = when (this) {
        is GetCredentialCancellationException -> AuthFailure.Cancelled(CANCELLED)

        // The picker was closed by the system (for example the app went to the background): the user can try again.
        is GetCredentialInterruptedException -> AuthFailure.Cancelled(INTERRUPTED)

        is NoCredentialException -> AuthFailure.NoCredential(NO_CREDENTIAL)

        is GetCredentialProviderConfigurationException,
        is GetCredentialUnsupportedException,
        -> AuthFailure.PlayServicesUnavailable(NO_CREDENTIAL_PROVIDER)

        else -> toUnknownError("Google ID token could not be read")
    }

    private fun isPlayServicesAvailable(): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS

    /** Releases the activity and cancels the picker shown on it, if any. */
    private fun detach() {
        pendingPicker?.cancel()
        pendingPicker = null
        activityHolder.activity?.let { activity ->
            activity.lifecycle.removeObserver(this)
            activityHolder.detach(activity)
        }
    }

    private companion object {
        const val NO_PLAY_SERVICES = "Google Play services is not available"
        const val NO_RESUMED_ACTIVITY = "No resumed activity to show the Google account picker"
        const val CANCELLED = "The user closed the Google account picker"
        const val INTERRUPTED = "The Google account picker was interrupted"
        const val DETACHED = "The activity of the Google account picker was destroyed"
        const val NO_CREDENTIAL = "No Google account was chosen"
        const val NO_CREDENTIAL_PROVIDER = "No credential provider for Sign in with Google on this device"
    }
}
