package com.raxdenstudios.platform.billing.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.PremiumState
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class ObserveIsPremiumUseCaseImplTest {

    private val observePremiumUseCase: ObservePremiumUseCase = mockk()
    private val premium = MutableStateFlow<Answer<PremiumState, Failure>>(Answer.Success(PremiumState.NotOwned))

    private lateinit var useCase: ObserveIsPremiumUseCaseImpl

    @Before
    fun setUp() {
        every { observePremiumUseCase(any()) } returns premium
        useCase = ObserveIsPremiumUseCaseImpl(observePremiumUseCase)
    }

    @Test
    fun `Given Premium is owned When observed Then it emits true`() = runTest {
        premium.value = Answer.Success(PremiumState.Owned)

        useCase(ObserveIsPremiumUseCase.Params).test {
            assertEquals(Answer.Success(true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given any state that is not owned When observed Then it emits false`() = runTest {
        listOf(PremiumState.NotOwned, PremiumState.Pending, PremiumState.Unavailable).forEach { state ->
            premium.value = Answer.Success(state)

            useCase(ObserveIsPremiumUseCase.Params).test {
                assertEquals(Answer.Success(false), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun `Given the state cannot be read When observed Then it emits a success with false`() = runTest {
        premium.value = Answer.Failure(Failure.Unknown("prefs"))

        useCase(ObserveIsPremiumUseCase.Params).test {
            assertEquals(Answer.Success(false), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given a stream of states When observed Then it emits only when the answer changes`() = runTest {
        useCase(ObserveIsPremiumUseCase.Params).test {
            assertEquals(Answer.Success(false), awaitItem())

            premium.value = Answer.Success(PremiumState.Pending)
            premium.value = Answer.Failure(Failure.Unknown("prefs"))
            expectNoEvents()

            premium.value = Answer.Success(PremiumState.Owned)
            assertEquals(Answer.Success(true), awaitItem())

            premium.value = Answer.Success(PremiumState.NotOwned)
            assertEquals(Answer.Success(false), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
