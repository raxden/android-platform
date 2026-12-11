package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Returns the Firebase [AuthIdToken] of the signed-in account, to authenticate a call to a backend. The cached token
 * is returned while it is valid. [AuthFailure.NotSignedIn] without an account, `Failure.Network.Connection` when a
 * refresh cannot reach Firebase, and `Failure.Unauthorized` when Firebase no longer accepts the account.
 */
interface GetIdTokenUseCase : SuspendUseCase<GetIdTokenUseCase.Params, AuthIdToken> {

    /** @property forceRefresh Asks Firebase for a new token, for example after the backend rejected the cached one. */
    data class Params(
        val forceRefresh: Boolean = false,
    )
}

internal class GetIdTokenUseCaseImpl(
    private val authClient: AuthClient,
) : GetIdTokenUseCase {

    override suspend fun invoke(
        params: GetIdTokenUseCase.Params,
    ): Answer<AuthIdToken, Failure> = authClient.getIdToken(forceRefresh = params.forceRefresh)
}
