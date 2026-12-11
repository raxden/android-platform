package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Signs out on this device. The account and its data are kept, and the next sign-in shows the Google account picker
 * again. What the app keeps on the device (local progress, the last owner) is up to the app.
 */
interface SignOutUseCase : SuspendUseCase<SignOutUseCase.Params, Unit> {

    data object Params
}

internal class SignOutUseCaseImpl(
    private val authClient: AuthClient,
) : SignOutUseCase {

    override suspend fun invoke(
        params: SignOutUseCase.Params,
    ): Answer<Unit, Failure> = authClient.signOut()
}
