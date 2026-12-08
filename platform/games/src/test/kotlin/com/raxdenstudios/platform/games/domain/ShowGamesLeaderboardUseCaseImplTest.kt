package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ShowGamesLeaderboardUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()
    private val useCase = ShowGamesLeaderboardUseCaseImpl(gamesRepository)
    private val params = ShowGamesLeaderboardUseCase.Params(TestGamesLeaderboard.DAILY_CLASSIC)

    @Test
    fun `Given the repository shows the screen When invoked Then success is returned`() = runTest {
        coEvery { gamesRepository.showLeaderboard(TestGamesLeaderboard.DAILY_CLASSIC) } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), useCase(params))
    }

    @Test
    fun `Given no signed in player When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.NotSignedIn("no player"))
        coEvery { gamesRepository.showLeaderboard(any()) } returns failure

        assertEquals(failure, useCase(params))
    }
}
