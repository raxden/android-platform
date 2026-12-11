package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Signs in with Google (the user asked for it, for example from Settings): shows the Google account picker on the
 * attached activity and returns the signed-in [AuthUser]. The Firebase account is created the first time.
 * [AuthFailure.Cancelled] when the user closes the picker (not an error to show), [AuthFailure.NoCredential],
 * [AuthFailure.PlayServicesUnavailable], `Failure.Network.Connection`, and `Failure.ResourceNotFound` while no attached
 * activity is resumed.
 */
interface SignInWithGoogleUseCase : SuspendUseCase<SignInWithGoogleUseCase.Params, AuthUser> {

    data object Params
}

internal class SignInWithGoogleUseCaseImpl(
    private val authClient: AuthClient,
) : SignInWithGoogleUseCase {

    override suspend fun invoke(
        params: SignInWithGoogleUseCase.Params,
    ): Answer<AuthUser, Failure> = authClient.signInWithGoogle()
}
