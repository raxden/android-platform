package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/** What "Choose separately" offers in the question. The same during the whole process. */
internal interface GetConsentOptionsUseCase : SuspendUseCase<GetConsentOptionsUseCase.Params, ConsentOptions> {

    data object Params
}

internal class GetConsentOptionsUseCaseImpl(
    private val repository: ConsentRepository,
) : GetConsentOptionsUseCase {

    override suspend fun invoke(
        params: GetConsentOptionsUseCase.Params,
    ): Answer<ConsentOptions, Failure> = repository.getPolicy().then { policy -> policy.options }
}
