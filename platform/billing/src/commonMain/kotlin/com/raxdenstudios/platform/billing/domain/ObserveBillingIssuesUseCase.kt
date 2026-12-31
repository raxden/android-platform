package com.raxdenstudios.platform.billing.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/**
 * The [BillingIssue]s met while the purchases are synced: a purchase rejected or not judged, or a paid purchase that
 * could not be acknowledged. For diagnostics only: nothing here changes Premium, and it never emits a failure. An app
 * should report [BillingIssue.PurchaseNotJudged], because buyers cannot get Premium until it is solved.
 *
 * Emits only while collected and replays nothing, so collect it from the start of the process, before the first sync;
 * an issue met before that is lost. An issue that lasts is reported again on every sync.
 *
 * ## Usage
 *
 * ```kotlin
 * observeBillingIssues(ObserveBillingIssuesUseCase.Params).collect { answer ->
 *     answer.onSuccess { issue -> track(issue) }
 * }
 * ```
 */
interface ObserveBillingIssuesUseCase : FlowUseCase<ObserveBillingIssuesUseCase.Params, BillingIssue> {

    data object Params
}

internal class ObserveBillingIssuesUseCaseImpl(
    private val premiumRepository: PremiumRepository,
) : ObserveBillingIssuesUseCase {

    override fun invoke(
        params: ObserveBillingIssuesUseCase.Params,
    ): Flow<Answer<BillingIssue, Failure>> = premiumRepository.observeBillingIssues()
}
