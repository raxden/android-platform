package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumOwnership
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class ObservePremiumOwnershipUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()
    private val entitlement =
        MutableStateFlow<Answer<PremiumEntitlement, Failure>>(Answer.Success(PremiumEntitlement.default))

    private val owned = PremiumEntitlement(
        status = PremiumEntitlement.Status.Owned,
        token = PurchaseToken("t"),
        updatedAtMillis = 100L,
        purchasedAtMillis = 50L,
    )

    private lateinit var useCase: ObservePremiumOwnershipUseCaseImpl

    @Before
    fun setUp() {
        every { premiumRepository.observeEntitlement() } returns entitlement
        useCase = ObservePremiumOwnershipUseCaseImpl(premiumRepository)
    }

    @Test
    fun `Given Premium is owned When observed Then it says when it was bought`() = runTest {
        entitlement.value = Answer.Success(owned)

        assertEquals(Answer.Success(PremiumOwnership(isOwned = true, purchasedAtMillis = 50L)), ownership())
    }

    @Test
    fun `Given Premium owned with no known time When observed Then the time is unknown`() = runTest {
        entitlement.value = Answer.Success(owned.copy(purchasedAtMillis = null))

        assertEquals(Answer.Success(PremiumOwnership(isOwned = true, purchasedAtMillis = null)), ownership())
    }

    @Test
    fun `Given a pending payment, no Premium or a failed read When observed Then it is not owned and has no time`() =
        runTest {
            listOf(
                Answer.Success(owned.copy(status = PremiumEntitlement.Status.Pending)),
                Answer.Success(PremiumEntitlement.default),
                Answer.Failure(Failure.Unknown("prefs")),
            ).forEach { answer ->
                entitlement.value = answer

                assertEquals(Answer.Success(PremiumOwnership.NotOwned), ownership())
            }
        }

    @Test
    fun `Given Premium is synced again When only its stamp changes Then nothing is emitted`() = runTest {
        entitlement.value = Answer.Success(owned)

        useCase(ObservePremiumOwnershipUseCase.Params).test {
            awaitItem()
            entitlement.value = Answer.Success(owned.copy(updatedAtMillis = 200L))

            expectNoEvents()
        }
    }

    private suspend fun ownership(): Answer<PremiumOwnership, Failure> =
        useCase(ObservePremiumOwnershipUseCase.Params).first()
}
