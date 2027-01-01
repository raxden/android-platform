package com.raxdenstudios.platform.auth.data.datasource.remote

import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialOption
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption

/** Builds the Credential Manager requests of Sign in with Google for the app's server client id. */
internal interface GoogleCredentialRequestFactory {

    /**
     * The bottom sheet with the Google accounts of the device. With [authorizedAccountsOnly], only the accounts that
     * already signed in to this app are listed. With [isAutoSelectEnabled], a single one is chosen without a tap.
     */
    fun createAccountSheetRequest(
        authorizedAccountsOnly: Boolean,
        isAutoSelectEnabled: Boolean = authorizedAccountsOnly,
    ): GetCredentialRequest

    /** The "Sign in with Google" dialog, which also lets the user add a Google account to the device. */
    fun createSignInWithGoogleRequest(): GetCredentialRequest

    /** Forgets the account chosen last, so the next sheet does not choose it on its own. */
    fun createClearStateRequest(): ClearCredentialStateRequest
}

/**
 * [serverClientId] is the OAuth client id of type "Web application" of the Firebase project: Google signs the ID
 * token for it, and Firebase Auth only accepts tokens signed for its own web client.
 */
internal class GoogleCredentialRequestFactoryImpl(
    private val serverClientId: String,
) : GoogleCredentialRequestFactory {

    override fun createAccountSheetRequest(
        authorizedAccountsOnly: Boolean,
        isAutoSelectEnabled: Boolean,
    ): GetCredentialRequest = GetGoogleIdOption.Builder()
        .setServerClientId(serverClientId)
        .setFilterByAuthorizedAccounts(authorizedAccountsOnly)
        .setAutoSelectEnabled(isAutoSelectEnabled)
        .build()
        .toRequest()

    override fun createSignInWithGoogleRequest(): GetCredentialRequest =
        GetSignInWithGoogleOption.Builder(serverClientId)
            .build()
            .toRequest()

    override fun createClearStateRequest(): ClearCredentialStateRequest = ClearCredentialStateRequest()

    private fun CredentialOption.toRequest(): GetCredentialRequest = GetCredentialRequest.Builder()
        .addCredentialOption(this)
        .build()
}
