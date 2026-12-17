package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.coroutines.ext.onCoFailure
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.first

/**
 * Turns data collection on or off as the user chose, or as the policy and the country say while there is no valid
 * choice. When that cannot be read both are turned off, as the services remember what was set in an earlier process.
 */
internal interface ApplyConsentUseCase : SuspendUseCase<ApplyConsentUseCase.Params, Unit> {

    data object Params
}

internal class ApplyConsentUseCaseImpl(
    private val observeConsentStateUseCase: ObserveConsentStateUseCase,
    private val repository: ConsentRepository,
) : ApplyConsentUseCase {

    override suspend fun invoke(
        params: ApplyConsentUseCase.Params,
    ): Answer<Unit, Failure> = observeConsentStateUseCase(ObserveConsentStateUseCase.Params)
        .first()
        .onCoFailure { repository.applyConsent(Consent.denied) }
        .coFlatMap { state -> repository.applyConsent(state.consent) }
}
