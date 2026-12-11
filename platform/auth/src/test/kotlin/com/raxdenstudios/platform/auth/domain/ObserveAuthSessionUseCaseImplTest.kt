package com.raxdenstudios.platform.auth.domain

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthSession
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ObserveAuthSessionUseCaseImplTest {

    private val authClient: AuthClient = mockk()
    private val useCase = ObserveAuthSessionUseCaseImpl(authClient)

    @Test
    fun `Given the client emits sessions When invoked Then every session is emitted`() = runTest {
        val signedIn = AuthSession.SignedIn(AuthUser.mock)
        every { authClient.observeSession() } returns flowOf(
            Answer.Success(AuthSession.SignedOut),
            Answer.Success(signedIn),
        )

        useCase(ObserveAuthSessionUseCase.Params).test {
            assertEquals(Answer.Success(AuthSession.SignedOut), awaitItem())
            assertEquals(Answer.Success(signedIn), awaitItem())
            awaitComplete()
        }
    }
}
