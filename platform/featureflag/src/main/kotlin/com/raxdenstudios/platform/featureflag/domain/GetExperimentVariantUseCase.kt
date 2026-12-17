package com.raxdenstudios.platform.featureflag.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.data.repository.FeatureFlagRepository
import com.raxdenstudios.platform.featureflag.domain.model.Experiment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentAssignment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentVariant

/**
 * The group of this installation in [Params.experiment]. Waits briefly for the fetch started at app
 * launch (the same wait as [IsFeatureFlagEnabledUseCase]), then answers from the last activated remote
 * value, which may come from an earlier process. Without a usable remote value it answers
 * [ExperimentAssignment.NotAssigned], so it always succeeds.
 *
 * The answer can change between two reads, for example from [ExperimentAssignment.NotAssigned] to a
 * group when the first fetch ends after the wait. Read once per screen and keep the result.
 *
 * It sends no analytics and stores nothing: Firebase keeps the group of each installation, and the app
 * sends its own exposure event when it shows an [ExperimentAssignment.Assigned] group.
 *
 * Not a `SuspendUseCase`: its result type follows the experiment it is called with, so [invoke] is
 * generic.
 *
 * ```kotlin
 * val assignment = getExperimentVariantUseCase(
 *     GetExperimentVariantUseCase.Params(ButtonColorExperiment),
 * ).getValueOrDefault(ExperimentAssignment.NotAssigned)
 * ```
 *
 * In tests, stub it per experiment with mockk:
 *
 * ```kotlin
 * coEvery {
 *     getExperimentVariantUseCase(GetExperimentVariantUseCase.Params(ButtonColorExperiment))
 * } returns Answer.Success(ExperimentAssignment.Assigned(ButtonColorVariant.GREEN))
 * ```
 */
interface GetExperimentVariantUseCase {

    suspend operator fun <V : ExperimentVariant> invoke(
        params: Params<V>,
    ): Answer<ExperimentAssignment<V>, Failure>

    data class Params<V : ExperimentVariant>(
        val experiment: Experiment<V>,
    )
}

internal class GetExperimentVariantUseCaseImpl(
    private val featureFlagRepository: FeatureFlagRepository,
) : GetExperimentVariantUseCase {

    override suspend fun <V : ExperimentVariant> invoke(
        params: GetExperimentVariantUseCase.Params<V>,
    ): Answer<ExperimentAssignment<V>, Failure> = Answer.Success(
        featureFlagRepository.getExperimentAssignment(params.experiment)
            .getValueOrDefault(ExperimentAssignment.NotAssigned),
    )
}
