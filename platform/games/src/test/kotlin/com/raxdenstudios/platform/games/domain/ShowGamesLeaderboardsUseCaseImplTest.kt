package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ShowGamesLeaderboardsUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()
    private val useCase = ShowGamesLeaderboardsUseCaseImpl(gamesRepository)

    @Test
    fun `Given the repository shows the screen When invoked Then success is returned`() = runTest {
        coEvery { gamesRepository.showLeaderboards() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), useCase(ShowGamesLeaderboardsUseCase.Params))
    }

    @Test
    fun `Given no signed in player When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.NotSignedIn("no player"))
        coEvery { gamesRepository.showLeaderboards() } returns failure

        assertEquals(failure, useCase(ShowGamesLeaderboardsUseCase.Params))
    }
}
