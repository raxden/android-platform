package com.raxdenstudios.platform.games.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ObserveGamesActivityAttachedUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()

    @Test
    fun `Given the repository emits When observed Then its values are forwarded`() = runTest {
        every { gamesRepository.observeActivityAttached() } returns
            flowOf(Answer.Success(false), Answer.Success(true))

        ObserveGamesActivityAttachedUseCaseImpl(gamesRepository)(ObserveGamesActivityAttachedUseCase.Params).test {
            assertEquals(Answer.Success(false), awaitItem())
            assertEquals(Answer.Success(true), awaitItem())
            awaitComplete()
        }
    }
}
