package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ReauthenticateWithGoogleUseCaseImplTest {

    private val authClient: AuthClient = mockk()
    private val useCase = ReauthenticateWithGoogleUseCaseImpl(authClient)

    @Test
    fun `Given the client succeeds When invoked Then its value is returned`() = runTest {
        coEvery { authClient.reauthenticateWithGoogle() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), useCase(ReauthenticateWithGoogleUseCase.Params))
    }

    @Test
    fun `Given the client fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(AuthFailure.AccountMismatch("other"))
        coEvery { authClient.reauthenticateWithGoogle() } returns failure

        assertEquals(failure, useCase(ReauthenticateWithGoogleUseCase.Params))
    }
}
