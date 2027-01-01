package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.combine
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccount
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncState
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * The account of the user, for the settings of the app ([CloudAccount]): [CloudAccount.Unavailable] while the
 * `CloudSyncSwitch` is off or this build cannot sign in, otherwise the session and, when signed in, the state of the
 * sync ([CloudSyncState]). Emits at once and again on every sign-in, sign-out and sync change. The last sync time only
 * counts when the data on the device belongs to the signed-in account.
 *
 * The switch is read once, when the collection starts.
 */
interface ObserveCloudAccountUseCase : FlowUseCase<ObserveCloudAccountUseCase.Params, CloudAccount> {

    data object Params
}

internal class ObserveCloudAccountUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) : ObserveCloudAccountUseCase {

    override fun invoke(
        params: ObserveCloudAccountUseCase.Params,
    ): Flow<Answer<CloudAccount, Failure>> = flow {
        if (cloudSyncGuard.checkEnabled() is Answer.Success) {
            emitAll(observeAccount())
        } else {
            emit(Answer.Success(CloudAccount.Unavailable))
        }
    }.distinctUntilChanged()

    private fun observeAccount(): Flow<Answer<CloudAccount, Failure>> = combine(
        cloudAccountRepository.observeSession(),
        cloudSyncStateRepository.observeRecord(),
        cloudSyncStateRepository.observeStatus(),
    ) { session, record, status -> toAccount(session, record, status) }

    private fun toAccount(
        session: Answer<CloudSession, Failure>,
        record: Answer<CloudSyncRecord, Failure>,
        status: Answer<CloudSyncStatus, Failure>,
    ): Answer<CloudAccount, Failure> = session
        .combine(record) { currentSession, currentRecord -> currentSession to currentRecord }
        .combine(status) { (currentSession, currentRecord), currentStatus ->
            toAccount(currentSession, currentRecord, currentStatus)
        }

    private fun toAccount(
        session: CloudSession,
        record: CloudSyncRecord,
        status: CloudSyncStatus,
    ): CloudAccount = when (session) {
        CloudSession.SignedOut -> CloudAccount.SignedOut

        is CloudSession.SignedIn -> CloudAccount.SignedIn(
            email = session.user.email,
            sync = toSyncState(lastSyncedAtOf(session.user, record), status),
        )
    }

    private fun lastSyncedAtOf(
        user: CloudUser,
        record: CloudSyncRecord,
    ): Long? = record.lastSyncedAtMillis?.takeIf { record.ownerUid == user.uid }

    private fun toSyncState(
        lastSyncedAtMillis: Long?,
        status: CloudSyncStatus,
    ): CloudSyncState = when (status) {
        CloudSyncStatus.Syncing -> CloudSyncState.Syncing

        CloudSyncStatus.UpdateRequired -> CloudSyncState.UpdateRequired

        is CloudSyncStatus.NeedsDecision -> CloudSyncState.NeedsDecision(status.decision)

        is CloudSyncStatus.Failed -> if (status.reason == CloudSyncErrorReason.NO_NETWORK) {
            CloudSyncState.Pending(lastSyncedAtMillis)
        } else {
            CloudSyncState.Error(status.reason, lastSyncedAtMillis)
        }

        CloudSyncStatus.Idle -> lastSyncedAtMillis?.let(CloudSyncState::Synced) ?: CloudSyncState.NeverSynced
    }
}
