package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.testing.premium
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

internal class ObserveBillingIssuesUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()

    private val useCase = ObserveBillingIssuesUseCaseImpl(premiumRepository)

    @Test
    fun `Given the repository reports issues When observed Then they are emitted as they come`() = runTest {
        val issues = listOf(
            Answer.Success(BillingIssue.AcknowledgeFailed(BillingFailure.Network("network"))),
            Answer.Success(BillingIssue.PurchaseRejected(premium)),
            Answer.Success(BillingIssue.PurchaseNotJudged(premium, PurchaseNotJudgedReason.UnknownState)),
        )
        every { premiumRepository.observeBillingIssues() } returns flowOf(*issues.toTypedArray())

        useCase(ObserveBillingIssuesUseCase.Params).test {
            issues.forEach { issue -> assertThat(awaitItem()).isEqualTo(issue) }
            awaitComplete()
        }
    }
}
