package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesSession
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class DisableGamesUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()
    private val useCase = DisableGamesUseCaseImpl(gamesRepository)

    @Test
    fun `Given the repository disables When invoked Then the disabled session is returned`() = runTest {
        val answer = Answer.Success(GamesSession.Unavailable(GamesSession.Unavailable.Reason.DISABLED))
        coEvery { gamesRepository.disable() } returns answer

        assertEquals(answer, useCase(DisableGamesUseCase.Params))
    }

    @Test
    fun `Given the repository fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("disable"))
        coEvery { gamesRepository.disable() } returns failure

        assertEquals(failure, useCase(DisableGamesUseCase.Params))
    }
}
