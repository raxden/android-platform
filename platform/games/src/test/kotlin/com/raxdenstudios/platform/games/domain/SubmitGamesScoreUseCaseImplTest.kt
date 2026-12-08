package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesLeaderboardsRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.TestGamesLeaderboard
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class SubmitGamesScoreUseCaseImplTest {

    private val repository: GamesLeaderboardsRepository = mockk()
    private val useCase = SubmitGamesScoreUseCaseImpl(repository)
    private val params = SubmitGamesScoreUseCase.Params(TestGamesLeaderboard.TOTAL_XP, 1_200L)

    @Test
    fun `Given the repository stores the score When invoked Then success is returned`() = runTest {
        coEvery { repository.submitScore(TestGamesLeaderboard.TOTAL_XP, 1_200L) } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), useCase(params))
        coVerify(exactly = 1) { repository.submitScore(TestGamesLeaderboard.TOTAL_XP, 1_200L) }
    }

    @Test
    fun `Given no signed in player When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.NotSignedIn("no player"))
        coEvery { repository.submitScore(any(), any()) } returns failure

        assertEquals(failure, useCase(params))
    }
}
