package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthIdToken
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class GetIdTokenUseCaseImplTest {

    private val authClient: AuthClient = mockk()
    private val useCase = GetIdTokenUseCaseImpl(authClient)

    @Test
    fun `Given default params When invoked Then the cached token is asked for and returned`() = runTest {
        coEvery { authClient.getIdToken(forceRefresh = false) } returns Answer.Success(AuthIdToken("token"))

        assertEquals(Answer.Success(AuthIdToken("token")), useCase(GetIdTokenUseCase.Params()))
        coVerify(exactly = 1) { authClient.getIdToken(forceRefresh = false) }
    }

    @Test
    fun `Given forceRefresh When invoked Then a new token is asked for`() = runTest {
        coEvery { authClient.getIdToken(forceRefresh = true) } returns Answer.Success(AuthIdToken("fresh"))

        assertEquals(Answer.Success(AuthIdToken("fresh")), useCase(GetIdTokenUseCase.Params(forceRefresh = true)))
        coVerify(exactly = 1) { authClient.getIdToken(forceRefresh = true) }
    }

    @Test
    fun `Given the client fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(AuthFailure.NotSignedIn("none"))
        coEvery { authClient.getIdToken(any()) } returns failure

        assertEquals(failure, useCase(GetIdTokenUseCase.Params()))
    }
}
