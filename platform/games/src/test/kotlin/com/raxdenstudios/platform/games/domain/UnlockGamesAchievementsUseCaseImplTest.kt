package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesAchievementsRepository
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesAchievementsSync
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class UnlockGamesAchievementsUseCaseImplTest {

    private val gamesAchievementsRepository: GamesAchievementsRepository = mockk()
    private val useCase = UnlockGamesAchievementsUseCaseImpl(gamesAchievementsRepository)
    private val keys = setOf(GamesAchievementKey("solved_10"))

    @Test
    fun `Given the repository unlocks When invoked Then the keys are forwarded and its result returned`() = runTest {
        val sync = GamesAchievementsSync(unlocked = keys, failed = emptySet())
        coEvery { gamesAchievementsRepository.unlock(keys) } returns Answer.Success(sync)

        assertEquals(Answer.Success(sync), useCase(UnlockGamesAchievementsUseCase.Params(keys)))
        coVerify(exactly = 1) { gamesAchievementsRepository.unlock(keys) }
    }

    @Test
    fun `Given no signed in player When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.NotSignedIn("no player"))
        coEvery { gamesAchievementsRepository.unlock(any()) } returns failure

        assertEquals(failure, useCase(UnlockGamesAchievementsUseCase.Params(keys)))
    }
}
