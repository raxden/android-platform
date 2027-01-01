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
 * Google may not show the sheet to a returning user (for example after they closed it several times), so keep
 * [SignInToCloudUseCase] in the app.
 *
 * Call it only while the device has no data of the user, on the first launch: [ReturningUserRestore.RESTORED] only says
 * that the device has data in the end, so it means nothing on a device that had it before.
 *
 * Fails like [SignInToCloudUseCase] when the user closed the sheet or the sign-in failed, also after
 * [ReturningUserRestore.RESTORING].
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
    private val clock: Clock,
) : RestoreReturningUserUseCase {

    override fun invoke(
        params: RestoreReturningUserUseCase.Params,
    ): Flow<Answer<ReturningUserRestore, Failure>> = channelFlow {
        if (cloudSyncGuard.signedInUser() is Answer.Success) {
            send(Answer.Success(ReturningUserRestore.RESTORING))
            restore()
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
                restore()
            }
        }
    }

    private suspend fun ProducerScope<Answer<ReturningUserRestore, Failure>>.restore() {
        sync()
        send(Answer.Success(getResult()))
    }

    private suspend fun signIn(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure> = cloudSyncGuard.checkEnabled()
        .coFlatMap { cloudAccountRepository.signInReturning(onAccountSelected) }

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

    /** Read from the device and not from the sync, which restores nothing when an earlier one already did. */
    private suspend fun getResult(): ReturningUserRestore =
        if (hasContent()) ReturningUserRestore.RESTORED else ReturningUserRestore.NOTHING_RESTORED

    private suspend fun hasContent(): Boolean = cloudSyncStateRepository.getAppVersion()
        .coFlatMap { appVersion -> cloudDocumentRepository.export(appVersion, clock.now().toEpochMilliseconds()) }
        .then { document -> document.summary.hasContent }
        .getValueOrDefault(false)

    /** The session is read again under the lock, as in [SignInToCloudUseCase]. */
    private suspend fun sync(): Answer<CloudSyncOutcome, Failure> = cloudSyncStateRepository.withSyncLock {
        cloudSyncGuard.signedInUser().coFlatMap { user ->
            cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
            cloudSyncRunner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC)
        }
    }
}
