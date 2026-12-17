package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentRemoteParams
import com.raxdenstudios.platform.consent.domain.model.toRemoteBoolean
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.domain.GetRemoteParamUseCase
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam

/**
 * Reads [ConsentRemoteParams] and saves them for the next start of the app. Nothing changes in this process, so the
 * question never appears in the middle of a session.
 *
 * It can wait about two seconds for the first fetch of Remote Config: never call it while something blocks on it.
 * When a value cannot be read nothing is saved, and the last policy received stays.
 */
internal interface RefreshConsentPolicyUseCase : SuspendUseCase<RefreshConsentPolicyUseCase.Params, Unit> {

    data object Params
}

internal class RefreshConsentPolicyUseCaseImpl(
    private val getRemoteParamUseCase: GetRemoteParamUseCase,
    private val repository: ConsentRepository,
) : RefreshConsentPolicyUseCase {

    override suspend fun invoke(
        params: RefreshConsentPolicyUseCase.Params,
    ): Answer<Unit, Failure> = readPolicy().coFlatMap { policy -> repository.savePolicy(policy) }

    private suspend fun readPolicy(): Answer<ConsentPolicy, Failure> = readMode().coFlatMap { mode ->
        read(ConsentRemoteParams.ExtraCountries).coFlatMap { extraCountries ->
            read(ConsentRemoteParams.Version).coFlatMap { version ->
                read(ConsentRemoteParams.ShowOnLaunch).coFlatMap { showOnLaunch ->
                    readOptions().then { options ->
                        ConsentPolicy.from(mode, extraCountries, version, showOnLaunch, options)
                    }
                }
            }
        }
    }

    private suspend fun readMode(): Answer<String, Failure> =
        read(ConsentRemoteParams.ScreenEnabled).coFlatMap { screenEnabled ->
            read(ConsentRemoteParams.Mode).then { mode ->
                if (screenEnabled.toRemoteBoolean(default = false)) mode else ConsentMode.OFF.key
            }
        }

    private suspend fun readOptions(): Answer<ConsentOptions, Failure> =
        read(ConsentRemoteParams.ChooseSeparately).coFlatMap { chooseSeparately ->
            read(ConsentRemoteParams.AnalyticsDefault).coFlatMap { analyticsDefault ->
                read(ConsentRemoteParams.CrashReportsDefault).then { crashReportsDefault ->
                    ConsentOptions.from(chooseSeparately, analyticsDefault, crashReportsDefault)
                }
            }
        }

    private suspend fun <T : Any> read(
        param: RemoteParam<T>,
    ): Answer<T, Failure> = getRemoteParamUseCase(GetRemoteParamUseCase.Params(param))
}
