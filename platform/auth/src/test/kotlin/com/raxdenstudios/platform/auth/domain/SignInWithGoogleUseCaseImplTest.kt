package com.raxdenstudios.platform.auth.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.domain.model.AuthFailure
import com.raxdenstudios.platform.auth.domain.model.AuthUser
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class SignInWithGoogleUseCaseImplTest {

    private val authClient: AuthClient = mockk()
    private val useCase = SignInWithGoogleUseCaseImpl(authClient)

    @Test
    fun `Given the client succeeds When invoked Then its value is returned`() = runTest {
        coEvery { authClient.signInWithGoogle() } returns Answer.Success(AuthUser.mock)

        assertEquals(Answer.Success(AuthUser.mock), useCase(SignInWithGoogleUseCase.Params))
    }

    @Test
    fun `Given the client fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(AuthFailure.Cancelled("closed"))
        coEvery { authClient.signInWithGoogle() } returns failure

        assertEquals(failure, useCase(SignInWithGoogleUseCase.Params))
    }
}
