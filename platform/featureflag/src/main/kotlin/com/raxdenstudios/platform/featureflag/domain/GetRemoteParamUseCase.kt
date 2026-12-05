package com.raxdenstudios.platform.featureflag.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.data.repository.FeatureFlagRepository
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam

/**
 * The value of [Params.param]. Waits briefly for the fetch started at app launch (the same wait as
 * [IsFeatureFlagEnabledUseCase]), then answers the last activated remote value; when the param cannot
 * be read as its type it answers the param's [RemoteParam.defaultValue], so it always succeeds.
 *
 * Not a `SuspendUseCase`: its result type follows the param it is called with, so [invoke] is generic.
 *
 * ```kotlin
 * val coins: Long = getRemoteParamUseCase(
 *     GetRemoteParamUseCase.Params(EconomyParam.COINS_PER_PUZZLE),
 * ).getValueOrDefault(EconomyParam.COINS_PER_PUZZLE.defaultValue)
 * ```
 *
 * In tests, stub it per param with mockk:
 *
 * ```kotlin
 * coEvery {
 *     getRemoteParamUseCase(GetRemoteParamUseCase.Params(EconomyParam.COINS_PER_PUZZLE))
 * } returns Answer.Success(7L)
 * ```
 */
interface GetRemoteParamUseCase {

    suspend operator fun <T : Any> invoke(
        params: Params<T>,
    ): Answer<T, Failure>

    data class Params<out T : Any>(
        val param: RemoteParam<T>,
    )
}

internal class GetRemoteParamUseCaseImpl(
    private val featureFlagRepository: FeatureFlagRepository,
) : GetRemoteParamUseCase {

    override suspend fun <T : Any> invoke(
        params: GetRemoteParamUseCase.Params<T>,
    ): Answer<T, Failure> = Answer.Success(
        featureFlagRepository.getParam(params.param).getValueOrDefault(params.param.defaultValue),
    )
}
