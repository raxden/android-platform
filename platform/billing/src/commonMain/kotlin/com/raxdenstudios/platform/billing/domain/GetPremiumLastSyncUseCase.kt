package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.first
import kotlin.time.Instant

/**
 * When a sync last stored what the store said on this install ([SyncPurchasesUseCase] succeeded), or `null` when it
 * never did: a fresh install, cleared data, or an install restored from a backup that leaves the file of the library
 * out. Every successful sync updates it, whatever it found; a failed one does not.
 *
 * Use it before concluding anything from "not owned": with `null`, "not owned" only means "not asked yet".
 */
interface GetPremiumLastSyncUseCase : SuspendUseCase<GetPremiumLastSyncUseCase.Params, Instant?> {

    data object Params
}

internal class GetPremiumLastSyncUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : GetPremiumLastSyncUseCase {

    override suspend fun invoke(
        params: GetPremiumLastSyncUseCase.Params,
    ): Answer<Instant?, Failure> = premiumRepository.observeEntitlement().first()
        .then { entitlement -> toInstant(entitlement.updatedAtMillis) }

    // The entitlement says 0 when it was never stored.
    private fun toInstant(
        millis: Long,
    ): Instant? = millis.takeIf { value -> value > 0L }?.let(Instant::fromEpochMilliseconds)
}
