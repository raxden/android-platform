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

internal class SignInReturningUserWithGoogleUseCaseImplTest {

    private val authClient: AuthClient = mockk()
    private val useCase = SignInReturningUserWithGoogleUseCaseImpl(authClient)

    private val onAccountSelected: () -> Unit = {}
    private val params = SignInReturningUserWithGoogleUseCase.Params(onAccountSelected)

    @Test
    fun `Given the client succeeds When invoked Then its value is returned`() = runTest {
        coEvery { authClient.signInReturningUserWithGoogle(onAccountSelected) } returns Answer.Success(AuthUser.mock)

        assertEquals(Answer.Success(AuthUser.mock), useCase(params))
    }

    @Test
    fun `Given the client fails When invoked Then the failure is returned`() = runTest {
        val failure = Answer.Failure(AuthFailure.NoCredential("none"))
        coEvery { authClient.signInReturningUserWithGoogle(onAccountSelected) } returns failure

        assertEquals(failure, useCase(params))
    }
}
