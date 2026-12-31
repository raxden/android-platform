package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.data.repository.PremiumRepository
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement.Status
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class ObservePremiumUseCaseImplTest {

    private val premiumRepository: PremiumRepository = mockk()

    private val useCase = ObservePremiumUseCaseImpl(premiumRepository)

    private fun stub(
        status: Status,
        isAvailable: Boolean,
    ) {
        every { premiumRepository.observeEntitlement() } returns
            MutableStateFlow(Answer.Success(PremiumEntitlement.default.copy(status = status)))
        every { premiumRepository.observeBillingAvailability() } returns MutableStateFlow(Answer.Success(isAvailable))
    }

    private suspend fun stateOf(
        status: Status,
        isAvailable: Boolean,
    ): Answer<PremiumState, Failure> {
        stub(status, isAvailable)
        var result: Answer<PremiumState, Failure>? = null
        useCase(ObservePremiumUseCase.Params).test { result = awaitItem() }
        return result!!
    }

    @Test
    fun `Given owned and billing available When observed Then it is Owned`() = runTest {
        assertEquals(Answer.Success(PremiumState.Owned), stateOf(Status.Owned, isAvailable = true))
    }

    @Test
    fun `Given owned and billing unavailable When observed Then it is Owned`() = runTest {
        assertEquals(Answer.Success(PremiumState.Owned), stateOf(Status.Owned, isAvailable = false))
    }

    @Test
    fun `Given pending and billing available When observed Then it is Pending`() = runTest {
        assertEquals(Answer.Success(PremiumState.Pending), stateOf(Status.Pending, isAvailable = true))
    }

    @Test
    fun `Given pending and billing unavailable When observed Then it is Pending`() = runTest {
        assertEquals(Answer.Success(PremiumState.Pending), stateOf(Status.Pending, isAvailable = false))
    }

    @Test
    fun `Given not owned and billing available When observed Then it is NotOwned`() = runTest {
        assertEquals(Answer.Success(PremiumState.NotOwned), stateOf(Status.NotOwned, isAvailable = true))
    }

    @Test
    fun `Given not owned and billing unavailable When observed Then it is Unavailable`() = runTest {
        assertEquals(Answer.Success(PremiumState.Unavailable), stateOf(Status.NotOwned, isAvailable = false))
    }

    @Test
    fun `Given the entitlement fails When observed Then the failure is emitted`() = runTest {
        every { premiumRepository.observeEntitlement() } returns
            MutableStateFlow(Answer.Failure(mockk<Failure>()))
        every { premiumRepository.observeBillingAvailability() } returns MutableStateFlow(Answer.Success(true))

        useCase(ObservePremiumUseCase.Params).test {
            assertTrue(awaitItem() is Answer.Failure)
        }
    }

    @Test
    fun `Given billing becomes unavailable When observed Then the state changes to Unavailable`() = runTest {
        val availability = MutableStateFlow<Answer<Boolean, Failure>>(Answer.Success(true))
        every { premiumRepository.observeEntitlement() } returns
            MutableStateFlow(Answer.Success(PremiumEntitlement.default))
        every { premiumRepository.observeBillingAvailability() } returns availability

        useCase(ObservePremiumUseCase.Params).test {
            assertEquals(Answer.Success(PremiumState.NotOwned), awaitItem())

            availability.value = Answer.Success(false)

            assertEquals(Answer.Success(PremiumState.Unavailable), awaitItem())
        }
    }

    @Test
    fun `Given a change that keeps the state When observed Then it is not emitted again`() = runTest {
        val entitlement = MutableStateFlow<Answer<PremiumEntitlement, Failure>>(
            Answer.Success(PremiumEntitlement.default.copy(status = Status.Owned)),
        )
        every { premiumRepository.observeEntitlement() } returns entitlement
        every { premiumRepository.observeBillingAvailability() } returns MutableStateFlow(Answer.Success(true))

        useCase(ObservePremiumUseCase.Params).test {
            assertEquals(Answer.Success(PremiumState.Owned), awaitItem())

            entitlement.value = Answer.Success(
                PremiumEntitlement.default.copy(status = Status.Owned, updatedAtMillis = 5),
            )

            expectNoEvents()
        }
    }
}
