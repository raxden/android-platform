package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The prices of the Premium products of the `BillingConfig` in the store country of the user, read from the store on
 * each call: one [PremiumOffer] per product. A product without a price, or missing in the store, is left out, so look
 * the offer up by its id and never by its position. [BillingFailure.Unavailable] when billing cannot be used or no
 * product is left.
 *
 * ## Usage
 *
 * ```kotlin
 * getPremiumOffers(GetPremiumOffersUseCase.Params).fold(
 *     onSuccess = { offers -> showPrice(offers.firstOrNull { offer -> offer.productId == ProductId("premium") }) },
 *     onFailure = { failure -> hidePrice() },
 * )
 * ```
 */
interface GetPremiumOffersUseCase : SuspendUseCase<GetPremiumOffersUseCase.Params, List<PremiumOffer>> {

    data object Params
}

internal class GetPremiumOffersUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : GetPremiumOffersUseCase {

    override suspend fun invoke(
        params: GetPremiumOffersUseCase.Params,
    ): Answer<List<PremiumOffer>, Failure> = premiumRepository.getPremiumOffers()
}
