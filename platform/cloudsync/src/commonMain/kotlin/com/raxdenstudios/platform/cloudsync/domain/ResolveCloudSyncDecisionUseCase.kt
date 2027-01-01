package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncChoice
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecision
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Applies the user's answer ([Params.choice]) to the pending [CloudSyncDecision] (`CloudSyncState.NeedsDecision`).
 * Ask the user to confirm the choices that throw data away before calling it.
 *
 * - [CloudSyncChoice.COMBINE]: merges both and makes the account the owner of the data on the device.
 * - [CloudSyncChoice.USE_CLOUD]: the data of the cloud replaces the device's (saved first in the local backup).
 * - [CloudSyncChoice.USE_DEVICE]: the data on the device replaces the cloud's (`X-Save-Replace: confirmed`).
 * - [CloudSyncChoice.CANCEL]: for another account, signs out (the data on the device stays as it is); after a refused
 *   write (`422`), leaves everything as it is and stops automatic syncs until "Sync now".
 *
 * Fails with [CloudSyncFailure.InvalidChoice] when nothing is pending or the decision does not offer that choice. The
 * sync that follows reports its result in the state, like any other.
 */
interface ResolveCloudSyncDecisionUseCase : SuspendUseCase<ResolveCloudSyncDecisionUseCase.Params, Unit> {

    data class Params(
        val choice: CloudSyncChoice,
    )
}

internal class ResolveCloudSyncDecisionUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudSyncRunner: CloudSyncRunner,
) : ResolveCloudSyncDecisionUseCase {

    override suspend fun invoke(
        params: ResolveCloudSyncDecisionUseCase.Params,
    ): Answer<Unit, Failure> = cloudSyncStateRepository.withSyncLock {
        cloudSyncGuard.signedInUser().coFlatMap { user -> resolveAs(user.uid, params.choice) }
    }

    private suspend fun resolveAs(
        account: CloudUserId,
        choice: CloudSyncChoice,
    ): Answer<Unit, Failure> = cloudSyncStateRepository.getStatus().coFlatMap { status ->
        val decision = (status as? CloudSyncStatus.NeedsDecision)?.decision
        if (decision == null || choice !in decision.choices) {
            Answer.Failure(CloudSyncFailure.InvalidChoice("$choice does not answer the pending decision ($status)"))
        } else {
            cloudSyncStateRepository.publish(CloudSyncEvent.DecisionMade(decision.kind, choice))
            apply(account, decision, choice)
        }
    }

    private suspend fun apply(
        account: CloudUserId,
        decision: CloudSyncDecision,
        choice: CloudSyncChoice,
    ): Answer<Unit, Failure> = when (choice) {
        CloudSyncChoice.CANCEL -> cancel(decision)
        CloudSyncChoice.COMBINE -> sync(account, CloudSyncMode.COMBINE)
        CloudSyncChoice.USE_CLOUD -> sync(account, CloudSyncMode.USE_CLOUD)
        CloudSyncChoice.USE_DEVICE -> sync(account, CloudSyncMode.USE_DEVICE)
    }

    /** The result reaches the UI through the state; only a sync that could not start fails here. */
    private suspend fun sync(
        account: CloudUserId,
        mode: CloudSyncMode,
    ): Answer<Unit, Failure> {
        cloudSyncRunner.run(account, CloudSyncTrigger.DECISION, mode)
        return Answer.Success(Unit)
    }

    private suspend fun cancel(
        decision: CloudSyncDecision,
    ): Answer<Unit, Failure> = when (decision) {
        is CloudSyncDecision.OtherAccount -> cloudAccountRepository.signOut()
            .coFlatMap { cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle) }

        is CloudSyncDecision.DataRegression ->
            cloudSyncStateRepository.setStatus(CloudSyncStatus.Failed(CloudSyncErrorReason.DATA_REGRESSION))

        // Not offered: the first sync always ends in one of its three choices.
        is CloudSyncDecision.FirstSync ->
            Answer.Failure(CloudSyncFailure.InvalidChoice("The first sync cannot be cancelled"))
    }
}
