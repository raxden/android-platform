package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncOutcome
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Syncs the device with the cloud save of the signed-in account: read, merge,
 * write to the device, upload with a conditional write, retry on conflicts. Only one sync runs at a time, whoever
 * starts it; a second one waits for the first and then runs on what it left. The state it goes through is observed
 * with `ObserveCloudAccountUseCase` and its events with `ObserveCloudSyncEventsUseCase`.
 *
 * Fails with [CloudSyncFailure.Disabled], [CloudSyncFailure.AccountUnavailable] or [CloudSyncFailure.NotSignedIn]
 * without calling anything; with [CloudSyncFailure.WaitingForUser] when [Params.trigger] is automatic while a
 * decision (or a cancelled regression) waits for the user; with [CloudSyncFailure.DecisionRequired] when the sync
 * stopped to ask; with [CloudSyncFailure.SaveDeletedElsewhere] when the cloud save was deleted from another device,
 * which also signs out on this one; and with the failures of the account API.
 */
interface SyncCloudSaveUseCase : SuspendUseCase<SyncCloudSaveUseCase.Params, CloudSyncOutcome> {

    data class Params(
        val trigger: CloudSyncTrigger,
    )
}

internal class SyncCloudSaveUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudSyncRunner: CloudSyncRunner,
) : SyncCloudSaveUseCase {

    override suspend fun invoke(
        params: SyncCloudSaveUseCase.Params,
    ): Answer<CloudSyncOutcome, Failure> = cloudSyncStateRepository.withSyncLock {
        // Resolved under the lock: a sync queued behind another one runs as whoever is signed in by then.
        cloudSyncGuard.signedInUser().coFlatMap { user -> syncAs(user.uid, params.trigger) }
    }

    private suspend fun syncAs(
        account: CloudUserId,
        trigger: CloudSyncTrigger,
    ): Answer<CloudSyncOutcome, Failure> = cloudSyncStateRepository.getStatus().coFlatMap { status ->
        if (!trigger.isUserInitiated && status.isWaitingForUser) {
            Answer.Failure(CloudSyncFailure.WaitingForUser("A decision waits for the user"))
        } else {
            cloudSyncRunner.run(account, trigger, CloudSyncMode.AUTOMATIC)
        }
    }
}
