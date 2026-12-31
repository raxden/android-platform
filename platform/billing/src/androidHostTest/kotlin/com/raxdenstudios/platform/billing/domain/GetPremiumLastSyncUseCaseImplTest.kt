package com.raxdenstudios.platform.billing.domain

import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Instant

internal class GetPremiumLastSyncUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()

    private val useCase = GetPremiumLastSyncUseCaseImpl(premiumRepository)

    private fun stub(
        updatedAtMillis: Long,
    ) {
        every { premiumRepository.observeEntitlement() } returns
            MutableStateFlow(Answer.Success(PremiumEntitlement.default.copy(updatedAtMillis = updatedAtMillis)))
    }

    @Test
    fun `Given the entitlement was never stored When asked Then there is no last sync`() = runTest {
        stub(updatedAtMillis = 0L)

        assertThat(useCase(GetPremiumLastSyncUseCase.Params)).isEqualTo(Answer.Success(null))
    }

    @Test
    fun `Given the entitlement was stored When asked Then the last sync is that instant`() = runTest {
        stub(updatedAtMillis = 1_700_000_000_000L)

        assertThat(useCase(GetPremiumLastSyncUseCase.Params))
            .isEqualTo(Answer.Success(Instant.fromEpochMilliseconds(1_700_000_000_000L)))
    }

    @Test
    fun `Given the entitlement cannot be read When asked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("read"))
        every { premiumRepository.observeEntitlement() } returns MutableStateFlow(failure)

        assertThat(useCase(GetPremiumLastSyncUseCase.Params)).isEqualTo(failure)
    }
}
