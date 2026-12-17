package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Counts this process as a launch of the app, once. `consent_show_on_launch` says on which one the question appears.
 */
internal interface RegisterConsentLaunchUseCase : SuspendUseCase<RegisterConsentLaunchUseCase.Params, Unit> {

    data object Params
}

internal class RegisterConsentLaunchUseCaseImpl(
    private val repository: ConsentRepository,
) : RegisterConsentLaunchUseCase {

    override suspend fun invoke(
        params: RegisterConsentLaunchUseCase.Params,
    ): Answer<Unit, Failure> = repository.registerLaunch()
}
