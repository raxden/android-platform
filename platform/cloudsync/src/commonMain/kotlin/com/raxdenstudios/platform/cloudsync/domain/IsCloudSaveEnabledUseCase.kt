package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Whether the cloud sync can be used now: the `CloudSyncSwitch` of the app is on and this build can sign in. When
 * `false` nothing syncs: hide everything about the account. Never fails: a switch that cannot be read counts as on.
 */
interface IsCloudSaveEnabledUseCase : SuspendUseCase<IsCloudSaveEnabledUseCase.Params, Boolean> {

    data object Params
}

internal class IsCloudSaveEnabledUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
) : IsCloudSaveEnabledUseCase {

    override suspend fun invoke(
        params: IsCloudSaveEnabledUseCase.Params,
    ): Answer<Boolean, Failure> = Answer.Success(cloudSyncGuard.checkEnabled() is Answer.Success)
}
