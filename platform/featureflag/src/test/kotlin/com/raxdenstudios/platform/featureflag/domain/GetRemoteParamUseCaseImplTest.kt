package com.raxdenstudios.platform.featureflag.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.featureflag.data.repository.FeatureFlagRepository
import com.raxdenstudios.platform.featureflag.domain.model.TestDoubleParam
import com.raxdenstudios.platform.featureflag.domain.model.TestLongParam
import com.raxdenstudios.platform.featureflag.domain.model.TestStringParam
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class GetRemoteParamUseCaseImplTest {

    private val featureFlagRepository: FeatureFlagRepository = mockk()
    private val useCase = GetRemoteParamUseCaseImpl(featureFlagRepository = featureFlagRepository)

    @Test
    fun `Given the repository answers a Long When invoked Then returns it`() = runTest {
        coEvery { featureFlagRepository.getParam(TestLongParam.COINS_PER_PUZZLE) } returns Answer.Success(9L)

        val result = useCase(GetRemoteParamUseCase.Params(TestLongParam.COINS_PER_PUZZLE))

        assertEquals(Answer.Success(9L), result)
        coVerify(exactly = 1) { featureFlagRepository.getParam(TestLongParam.COINS_PER_PUZZLE) }
    }

    @Test
    fun `Given the repository answers a Double When invoked Then returns it`() = runTest {
        coEvery { featureFlagRepository.getParam(TestDoubleParam.REWARD_MULTIPLIER) } returns Answer.Success(2.5)

        val result = useCase(GetRemoteParamUseCase.Params(TestDoubleParam.REWARD_MULTIPLIER))

        assertEquals(Answer.Success(2.5), result)
    }

    @Test
    fun `Given the repository answers a String When invoked Then returns it`() = runTest {
        coEvery { featureFlagRepository.getParam(TestStringParam.WELCOME_TITLE) } returns Answer.Success("Hi")

        val result = useCase(GetRemoteParamUseCase.Params(TestStringParam.WELCOME_TITLE))

        assertEquals(Answer.Success("Hi"), result)
    }

    @Test
    fun `Given the repository fails for a Long When invoked Then returns the param default`() = runTest {
        coEvery { featureFlagRepository.getParam(TestLongParam.COINS_PER_PUZZLE) } returns Answer.Failure(mockk())

        val result = useCase(GetRemoteParamUseCase.Params(TestLongParam.COINS_PER_PUZZLE))

        assertEquals(Answer.Success(TestLongParam.COINS_PER_PUZZLE.defaultValue), result)
    }

    @Test
    fun `Given the repository fails for a Double When invoked Then returns the param default`() = runTest {
        coEvery { featureFlagRepository.getParam(TestDoubleParam.REWARD_MULTIPLIER) } returns Answer.Failure(mockk())

        val result = useCase(GetRemoteParamUseCase.Params(TestDoubleParam.REWARD_MULTIPLIER))

        assertEquals(Answer.Success(TestDoubleParam.REWARD_MULTIPLIER.defaultValue), result)
    }

    @Test
    fun `Given the repository fails for a String When invoked Then returns the param default`() = runTest {
        coEvery { featureFlagRepository.getParam(TestStringParam.WELCOME_TITLE) } returns Answer.Failure(mockk())

        val result = useCase(GetRemoteParamUseCase.Params(TestStringParam.WELCOME_TITLE))

        assertEquals(Answer.Success(TestStringParam.WELCOME_TITLE.defaultValue), result)
    }
}
