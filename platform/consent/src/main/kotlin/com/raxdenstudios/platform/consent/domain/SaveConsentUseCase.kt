package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Applies and saves the choice of the user. It is applied first: whoever waits for the saved choice finds the
 * services already as they have to be. Saying no to analytics also forgets its identifier on this device.
 *
 * A choice that cannot be applied now is saved all the same, and applied at the next start: otherwise the user
 * would be asked forever. So the answer only fails when the choice is not saved.
 *
 * ```kotlin
 * saveConsentUseCase(SaveConsentUseCase.Params(Consent(analytics = true, crashReports = false)))
 * ```
 */
interface SaveConsentUseCase : SuspendUseCase<SaveConsentUseCase.Params, Unit> {

    data class Params(
        val consent: Consent,
    )
}

internal class SaveConsentUseCaseImpl(
    private val repository: ConsentRepository,
) : SaveConsentUseCase {

    override suspend fun invoke(
        params: SaveConsentUseCase.Params,
    ): Answer<Unit, Failure> {
        repository.applyConsent(params.consent)
        if (!params.consent.analytics) repository.resetAnalytics()
        val policy = repository.getPolicy().getValueOrDefault(ConsentPolicy())
        return repository.saveConsent(SavedConsent(params.consent, policy.version))
    }
}
