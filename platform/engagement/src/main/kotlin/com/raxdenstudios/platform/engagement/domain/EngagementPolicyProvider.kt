package com.raxdenstudios.platform.engagement.domain

import com.raxdenstudios.platform.engagement.domain.model.EngagementPolicy

/**
 * Gives [EngagementUseCase] the limits in force. Bind it when they come from a source that must be waited for, such as
 * Remote Config. When they are known at startup, bind an [EngagementPolicy] instead: the default provider answers it.
 *
 * Bind it in an app module loaded after `EngagementDILibrary`, so it overrides the default one:
 *
 * ```kotlin
 * internal class RemoteEngagementPolicyProvider(
 *     private val getRemoteParamUseCase: GetRemoteParamUseCase,
 * ) : EngagementPolicyProvider {
 *
 *     override suspend fun policy(): EngagementPolicy = EngagementPolicy(
 *         minInstallAge = getRemoteParamUseCase(GetRemoteParamUseCase.Params(MIN_INSTALL_DAYS))
 *             .getValueOrDefault(MIN_INSTALL_DAYS.defaultValue).days,
 *     )
 * }
 * ```
 */
fun interface EngagementPolicyProvider {

    /**
     * Called once per [EngagementUseCase] call, before the occurrence is counted, so every rule of that call uses the
     * same limits. A value that cannot be read should take its own default; if this throws, that call uses the
     * default [EngagementPolicy].
     */
    suspend fun policy(): EngagementPolicy
}
