package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesLeaderboardsRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboardRank
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class GetGamesLeaderboardRankUseCaseImplTest {

    private val repository: GamesLeaderboardsRepository = mockk()
    private val useCase = GetGamesLeaderboardRankUseCaseImpl(repository)
    private val params = GetGamesLeaderboardRankUseCase.Params(TestGamesLeaderboard.DAILY_LINKS)

    @Test
    fun `Given the repository has a rank When invoked Then it is returned`() = runTest {
        val rank = GamesLeaderboardRank(rank = 2, scoreCount = 10)
        coEvery { repository.getDailyRank(TestGamesLeaderboard.DAILY_LINKS) } returns Answer.Success(rank)

        assertEquals(Answer.Success(rank), useCase(params))
    }

    @Test
    fun `Given the player has no rank When invoked Then null is returned`() = runTest {
        coEvery { repository.getDailyRank(any()) } returns Answer.Success(null)

        assertEquals(Answer.Success(null), useCase(params))
    }

    @Test
    fun `Given no signed in player When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.NotSignedIn("no player"))
        coEvery { repository.getDailyRank(any()) } returns failure

        assertEquals(failure, useCase(params))
    }
}
