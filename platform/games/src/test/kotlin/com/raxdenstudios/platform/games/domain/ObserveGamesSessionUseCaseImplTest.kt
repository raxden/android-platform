package com.raxdenstudios.platform.games.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesSession
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ObserveGamesSessionUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()

    @Test
    fun `Given the repository emits When observed Then its sessions are forwarded`() = runTest {
        every { gamesRepository.observeSession() } returns flowOf(Answer.Success(GamesSession.SignedOut))

        ObserveGamesSessionUseCaseImpl(gamesRepository)(ObserveGamesSessionUseCase.Params).test {
            assertEquals(Answer.Success(GamesSession.SignedOut), awaitItem())
            awaitComplete()
        }
    }
}
