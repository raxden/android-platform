package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Offers to sign in again to someone who already used this app with a Google account of the device, for example on the
 * first launch after a reinstall. The Google sheet lists only those accounts and waits for a tap. A new user sees
 * nothing: it answers [AuthFailure.NoCredential] at once. Google decides whether the sheet shows, so a returning user
 * may not see it either (for example after they closed it several times); the answer is then
 * [AuthFailure.NoCredential] or [AuthFailure.Cancelled]. Keep another way to sign in ([SignInWithGoogleUseCase]). The
 * other failures are the ones of [SignInWithGoogleUseCase].
 */
interface SignInReturningUserWithGoogleUseCase :
    SuspendUseCase<SignInReturningUserWithGoogleUseCase.Params, AuthUser> {

    /** @property onAccountSelected See [AuthClient.signInReturningUserWithGoogle]. */
    data class Params(
        val onAccountSelected: () -> Unit = {},
    )
}

internal class SignInReturningUserWithGoogleUseCaseImpl(
    private val authClient: AuthClient,
) : SignInReturningUserWithGoogleUseCase {

    override suspend fun invoke(
        params: SignInReturningUserWithGoogleUseCase.Params,
    ): Answer<AuthUser, Failure> = authClient.signInReturningUserWithGoogle(params.onAccountSelected)
}
