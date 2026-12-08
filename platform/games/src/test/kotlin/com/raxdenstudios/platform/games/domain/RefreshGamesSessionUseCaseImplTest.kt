package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesSession
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class RefreshGamesSessionUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()
    private val useCase = RefreshGamesSessionUseCaseImpl(gamesRepository)

    @Test
    fun `Given the repository refreshes When invoked Then its session is returned`() = runTest {
        val answer = Answer.Success(GamesSession.SignedIn(GamesPlayer.mock))
        coEvery { gamesRepository.refreshSession() } returns answer

        assertEquals(answer, useCase(RefreshGamesSessionUseCase.Params))
    }

    @Test
    fun `Given the repository fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("refresh"))
        coEvery { gamesRepository.refreshSession() } returns failure

        assertEquals(failure, useCase(RefreshGamesSessionUseCase.Params))
    }
}
