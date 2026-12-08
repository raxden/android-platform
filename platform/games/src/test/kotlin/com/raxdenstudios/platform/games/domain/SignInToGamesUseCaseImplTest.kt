package com.raxdenstudios.platform.games.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.games.data.repository.GamesRepository
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesSession
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class SignInToGamesUseCaseImplTest {

    private val gamesRepository: GamesRepository = mockk()
    private val useCase = SignInToGamesUseCaseImpl(gamesRepository)

    @Test
    fun `Given the repository signs in When invoked Then its session is returned`() = runTest {
        coEvery { gamesRepository.signIn() } returns Answer.Success(GamesSession.SignedOut)

        assertEquals(Answer.Success(GamesSession.SignedOut), useCase(SignInToGamesUseCase.Params))
    }

    @Test
    fun `Given the repository fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(GamesFailure.Unavailable("off"))
        coEvery { gamesRepository.signIn() } returns failure

        assertEquals(failure, useCase(SignInToGamesUseCase.Params))
    }
}
