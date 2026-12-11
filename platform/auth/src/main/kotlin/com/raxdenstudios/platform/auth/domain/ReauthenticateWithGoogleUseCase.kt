package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Confirms the signed-in account with Google again, after an operation failed with
 * [AuthFailure.RequiresRecentLogin]. The account that signed in before is chosen without a tap when it is the only
 * one. [AuthFailure.NotSignedIn] without an account (the picker is not shown), [AuthFailure.AccountMismatch] when the
 * user picks another Google account, and the sign-in failures of [SignInWithGoogleUseCase].
 */
interface ReauthenticateWithGoogleUseCase : SuspendUseCase<ReauthenticateWithGoogleUseCase.Params, Unit> {

    data object Params
}

internal class ReauthenticateWithGoogleUseCaseImpl(
    private val authClient: AuthClient,
) : ReauthenticateWithGoogleUseCase {

    override suspend fun invoke(
        params: ReauthenticateWithGoogleUseCase.Params,
    ): Answer<Unit, Failure> = authClient.reauthenticateWithGoogle()
}
