package com.raxdenstudios.platform.auth.domain.model

import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Business failures of the account calls, returned as the `Answer.Failure` of the use cases. Besides these:
 *
 * - `Failure.Network.Connection` (from platform-core): Firebase could not reach its servers. Retry later.
 * - `Failure.Unauthorized`: Firebase no longer accepts the account (deleted, disabled, or its tokens revoked). The
 *   app signs out and offers to sign in again.
 * - `Failure.ResourceNotFound`: no activity is attached and resumed to show the Google account picker on.
 * - `Failure.Unknown`: any other error of Credential Manager or Firebase.
 */
sealed interface AuthFailure : Failure {

    /**
     * The Google account picker closed without an account: the user closed it, the system interrupted it, or its
     * activity was destroyed. Not an error to show; the user can try again.
     */
    data class Cancelled(
        override val message: String,
    ) : AuthFailure

    /** There is no Google account to sign in with on the device, and the user did not add one. */
    data class NoCredential(
        override val message: String,
    ) : AuthFailure

    /** Google Play services is missing, disabled or too old, so Sign in with Google cannot run. */
    data class PlayServicesUnavailable(
        override val message: String,
    ) : AuthFailure

    /** The call needs a signed-in account and there is none. Nothing was sent to Firebase. */
    data class NotSignedIn(
        override val message: String,
    ) : AuthFailure

    /**
     * Firebase asks for a recent sign-in before this sensitive operation (deleting the account). Reauthenticate with
     * `ReauthenticateWithGoogleUseCase` and call the operation again.
     */
    data class RequiresRecentLogin(
        override val message: String,
    ) : AuthFailure

    /** The user reauthenticated with a Google account that is not the signed-in one. The session is unchanged. */
    data class AccountMismatch(
        override val message: String,
    ) : AuthFailure
}
