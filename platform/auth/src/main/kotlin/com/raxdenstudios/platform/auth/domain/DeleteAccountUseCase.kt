package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Deletes the signed-in account from Firebase Auth and signs it out. Data the app keeps elsewhere (a backend, the
 * device) is not touched. [AuthFailure.RequiresRecentLogin] when Firebase asks for a recent sign-in: run
 * [ReauthenticateWithGoogleUseCase] and then this again. [AuthFailure.NotSignedIn] without an account.
 *
 * An app whose backend deletes the Firebase user itself calls the backend and then [SignOutUseCase] instead.
 */
interface DeleteAccountUseCase : SuspendUseCase<DeleteAccountUseCase.Params, Unit> {

    data object Params
}

internal class DeleteAccountUseCaseImpl(
    private val authClient: AuthClient,
) : DeleteAccountUseCase {

    override suspend fun invoke(
        params: DeleteAccountUseCase.Params,
    ): Answer<Unit, Failure> = authClient.deleteAccount()
}
