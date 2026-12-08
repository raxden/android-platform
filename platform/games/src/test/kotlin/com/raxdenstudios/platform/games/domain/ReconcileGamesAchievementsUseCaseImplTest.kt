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

internal class ReconcileGamesAchievementsUseCaseImplTest {

    private val gamesAchievementsRepository: GamesAchievementsRepository = mockk()
    private val useCase = ReconcileGamesAchievementsUseCaseImpl(gamesAchievementsRepository)
    private val unlocked = setOf(GamesAchievementKey("solved_10"))

    @Test
    fun `Given the repository reconciles When invoked Then the unlocked keys are forwarded and its result returned`() =
        runTest {
            val sync = GamesAchievementsSync(unlocked = unlocked, failed = emptySet())
            coEvery { gamesAchievementsRepository.reconcile(unlocked) } returns Answer.Success(sync)

            assertEquals(Answer.Success(sync), useCase(ReconcileGamesAchievementsUseCase.Params(unlocked)))
            coVerify(exactly = 1) { gamesAchievementsRepository.reconcile(unlocked) }
        }

    @Test
    fun `Given no signed in player When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.NotSignedIn("no player"))
        coEvery { gamesAchievementsRepository.reconcile(any()) } returns failure

        assertEquals(failure, useCase(ReconcileGamesAchievementsUseCase.Params(unlocked)))
    }
}
