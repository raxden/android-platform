package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/**
 * Observes the [AuthSession] of the device. Emits the current session at once and again after every sign-in,
 * sign-out and deletion, so the app can start or stop what needs an account without polling. It never emits a
 * failure.
 */
interface ObserveAuthSessionUseCase : FlowUseCase<ObserveAuthSessionUseCase.Params, AuthSession> {

    data object Params
}

internal class ObserveAuthSessionUseCaseImpl(
    private val authClient: AuthClient,
) : ObserveAuthSessionUseCase {

    override fun invoke(
        params: ObserveAuthSessionUseCase.Params,
    ): Flow<Answer<AuthSession, Failure>> = authClient.observeSession()
}
