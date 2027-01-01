package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncOutcome
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.ReturningUserRestore
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSignInHandler
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncMode
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlin.time.Clock

/**
 * Offers someone who already signed in to the app on this device, before its data was cleared or it was reinstalled, to
 * get their data back. Google's sheet lists only those accounts, so a new user sees nothing
 * ([ReturningUserRestore.NOT_OFFERED]) and the app can call it on its own, for example on the first launch.
 *
 * Once the user chooses an account it emits [ReturningUserRestore.RESTORING], signs in
 * ([ReturningUserRestore.SIGNED_IN]), runs the first sync ([CloudSyncTrigger.SIGN_IN]) and ends with
 * [ReturningUserRestore.RESTORED] or [ReturningUserRestore.NOTHING_RESTORED]. Someone signed in already (the app was
 * closed during an earlier restore) is not asked again: it starts at [ReturningUserRestore.RESTORING], and the data may
 * be on the device by then, which also counts as restored.
 *
 * If the cloud save was deleted from another device, choosing an account uploads the data on the device as a new one,
 * like [SignInToCloudUseCase]. Someone signed in already is signed out instead, as in any other sync
 * (`CloudSyncEvent.SaveDeletedElsewhere`), and it ends with [ReturningUserRestore.NOTHING_RESTORED].
 *
 * Google may not show the sheet to a returning user (for example after they closed it several times), so keep
 * [SignInToCloudUseCase] in the app.
 *
 * Call it only while the device has no data of the user, on the first launch: [ReturningUserRestore.RESTORED] only says
 * that the device has data in the end, so it means nothing on a device that had it before.
 *
 * Fails like [SignInToCloudUseCase] when the user closed the sheet or the sign-in failed, also after
 * [ReturningUserRestore.RESTORING], or when the device could not prepare its sync record, without showing the sheet.
 */
interface RestoreReturningUserUseCase : FlowUseCase<RestoreReturningUserUseCase.Params, ReturningUserRestore> {

    data object Params
}

internal class RestoreReturningUserUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudDocumentRepository: CloudDocumentRepository,
    private val cloudSyncRunner: CloudSyncRunner,
    private val cloudSignInHandler: CloudSignInHandler,
    private val clock: Clock,
) : RestoreReturningUserUseCase {

    override fun invoke(
        params: RestoreReturningUserUseCase.Params,
    ): Flow<Answer<ReturningUserRestore, Failure>> = channelFlow {
        if (cloudSyncGuard.signedInUser() is Answer.Success) {
            send(Answer.Success(ReturningUserRestore.RESTORING))
            sendResult(sync())
        } else {
            signInAndRestore()
        }
    }

    private suspend fun ProducerScope<Answer<ReturningUserRestore, Failure>>.signInAndRestore() {
        var isAccountSelected = false
        val signIn = signIn {
            isAccountSelected = true
            trySend(Answer.Success(ReturningUserRestore.RESTORING))
        }
        when (signIn) {
            is Answer.Failure -> send(toNotSignedIn(signIn.value, isAccountSelected))

            is Answer.Success -> {
                send(Answer.Success(ReturningUserRestore.SIGNED_IN))
                sendResult(cloudSignInHandler.runFirstSync())
            }
        }
    }

    private suspend fun ProducerScope<Answer<ReturningUserRestore, Failure>>.sendResult(
        sync: Answer<*, Failure>,
    ) {
        send(Answer.Success(getResult(sync)))
    }

    private suspend fun signIn(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure> = cloudSignInHandler.signIn {
        cloudAccountRepository.signInReturning(onAccountSelected)
    }

    /** The failures that come before the sheet are not errors: there was nothing to offer. */
    private fun toNotSignedIn(
        failure: Failure,
        isAccountSelected: Boolean,
    ): Answer<ReturningUserRestore, Failure> = if (!isAccountSelected && failure.isNothingToOffer()) {
        Answer.Success(ReturningUserRestore.NOT_OFFERED)
    } else {
        Answer.Failure(failure)
    }

    private fun Failure.isNothingToOffer(): Boolean = this is CloudSyncFailure.Disabled ||
        this is CloudSyncFailure.AccountUnavailable ||
        this is Failure.ResourceNotFound

    /**
     * Read from the device and not from the sync, which restores nothing when an earlier one already did. But when the
     * cloud save was deleted from another device, or the account was signed out meanwhile, the data that stays on the
     * device was not restored.
     */
    private suspend fun getResult(
        sync: Answer<*, Failure>,
    ): ReturningUserRestore = if (!sync.isSignedOut() && hasContent()) {
        ReturningUserRestore.RESTORED
    } else {
        ReturningUserRestore.NOTHING_RESTORED
    }

    private fun Answer<*, Failure>.isSignedOut(): Boolean = this is Answer.Failure &&
        (value is CloudSyncFailure.SaveDeletedElsewhere || value is CloudSyncFailure.NotSignedIn)

    private suspend fun hasContent(): Boolean = cloudSyncStateRepository.getAppVersion()
        .coFlatMap { appVersion -> cloudDocumentRepository.export(appVersion, clock.now().toEpochMilliseconds()) }
        .then { document -> document.summary.hasContent }
        .getValueOrDefault(false)

    /**
     * For someone signed in already, who chose nothing now: it keeps the version, so a cloud save deleted from another
     * device signs out as in any other sync. The session is read again under the lock, as in [CloudSignInHandler].
     */
    private suspend fun sync(): Answer<CloudSyncOutcome, Failure> = cloudSyncStateRepository.withSyncLock {
        cloudSyncGuard.signedInUser().coFlatMap { user ->
            cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
            cloudSyncRunner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC)
        }
    }
}
