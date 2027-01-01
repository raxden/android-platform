package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Remembers that the data on the device changed since the last sync, so the next sync or the background upload sends
 * it. Call it on every change. Cleared by a sync that ends well, unless another change came while it ran. Does nothing,
 * and succeeds, while the cloud sync is off or nobody is signed in; the flag is only written when it was clean.
 */
interface MarkCloudSaveDirtyUseCase : SuspendUseCase<MarkCloudSaveDirtyUseCase.Params, Unit> {

    data object Params
}

internal class MarkCloudSaveDirtyUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) : MarkCloudSaveDirtyUseCase {

    override suspend fun invoke(
        params: MarkCloudSaveDirtyUseCase.Params,
    ): Answer<Unit, Failure> = when (cloudSyncGuard.signedInUser()) {
        is Answer.Failure -> Answer.Success(Unit)
        is Answer.Success -> cloudSyncStateRepository.markDirty()
    }
}
