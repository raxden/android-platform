package com.raxdenstudios.platform.featureflag.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.featureflag.data.repository.FeatureFlagRepository
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentAssignment
import com.raxdenstudios.platform.featureflag.domain.model.TestExperiment
import com.raxdenstudios.platform.featureflag.domain.model.TestExperimentVariant
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class GetExperimentVariantUseCaseImplTest {

    private val featureFlagRepository: FeatureFlagRepository = mockk()
    private val useCase = GetExperimentVariantUseCaseImpl(featureFlagRepository = featureFlagRepository)

    @Test
    fun `Given the repository answers Assigned When invoked Then returns it`() = runTest {
        coEvery {
            featureFlagRepository.getExperimentAssignment(TestExperiment)
        } returns Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.GREEN))

        val result = useCase(GetExperimentVariantUseCase.Params(TestExperiment))

        assertEquals(Answer.Success(ExperimentAssignment.Assigned(TestExperimentVariant.GREEN)), result)
        coVerify(exactly = 1) { featureFlagRepository.getExperimentAssignment(TestExperiment) }
    }

    @Test
    fun `Given the repository answers NotAssigned When invoked Then returns it`() = runTest {
        coEvery {
            featureFlagRepository.getExperimentAssignment(TestExperiment)
        } returns Answer.Success(ExperimentAssignment.NotAssigned)

        val result = useCase(GetExperimentVariantUseCase.Params(TestExperiment))

        assertEquals(Answer.Success(ExperimentAssignment.NotAssigned), result)
    }

    @Test
    fun `Given the repository fails When invoked Then returns success with NotAssigned`() = runTest {
        coEvery { featureFlagRepository.getExperimentAssignment(TestExperiment) } returns Answer.Failure(mockk())

        val result = useCase(GetExperimentVariantUseCase.Params(TestExperiment))

        assertEquals(Answer.Success(ExperimentAssignment.NotAssigned), result)
    }
}
