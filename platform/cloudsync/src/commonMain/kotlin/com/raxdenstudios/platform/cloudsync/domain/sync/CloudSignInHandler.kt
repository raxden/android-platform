package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncStatus
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncTrigger
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * A sign-in that the user chose, from the picker or from the sheet for returning users, and its first sync. It forgets
 * the version the device had, so a cloud save deleted meanwhile is uploaded as a new one instead of signing out again
 * ([CloudSyncEngine]).
 */
internal class CloudSignInHandler(
    private val cloudSyncGuard: CloudSyncGuard,
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudSyncRunner: CloudSyncRunner,
) {

    /**
     * Runs [chooseAccount], which shows the accounts to the user, unless the sync is not available. While signed out,
     * the version is forgotten before: another sync (the app coming back to the foreground) can take the lock before
     * [runFirstSync] does. If it cannot be forgotten, fails without showing anything.
     */
    suspend fun signIn(
        chooseAccount: suspend () -> Answer<CloudUser, Failure>,
    ): Answer<CloudUser, Failure> = cloudSyncGuard.checkEnabled()
        .coFlatMap { if (isSignedOut()) forgetVersion() else Answer.Success(Unit) }
        .coFlatMap { chooseAccount() }

    /**
     * Runs the first sync, after [signIn]. Succeeds whatever the sync did, and fails only when it could not run because
     * nobody is signed in any more or the sync was switched off. Takes the sync lock.
     */
    suspend fun runFirstSync(): Answer<Unit, Failure> = cloudSyncStateRepository.withSyncLock {
        // The session is read again under the lock: the first sync runs as whoever is signed in by then.
        cloudSyncGuard.signedInUser().coFlatMap { user -> syncWithoutVersion(user) }
    }

    private suspend fun isSignedOut(): Boolean =
        cloudAccountRepository.getSession().getValueOrNull() == CloudSession.SignedOut

    private suspend fun syncWithoutVersion(
        user: CloudUser,
    ): Answer<Unit, Failure> {
        cloudSyncStateRepository.setStatus(CloudSyncStatus.Idle)
        when (val forgotten = forgetVersion()) {
            // Syncing with the old version could sign out again: the first sync fails instead, and a later one runs.
            is Answer.Failure -> cloudSyncRunner.reportFailure(CloudSyncTrigger.SIGN_IN, forgotten.value)

            is Answer.Success -> cloudSyncRunner.run(user.uid, CloudSyncTrigger.SIGN_IN, CloudSyncMode.AUTOMATIC)
        }
        return Answer.Success(Unit)
    }

    /**
     * Without a version, a missing cloud save is not taken for one deleted elsewhere, which would sign out again. It
     * stays so until a sync is recorded, also when this one fails or asks the user. Nothing else reads the version.
     */
    private suspend fun forgetVersion(): Answer<Unit, Failure> = cloudSyncStateRepository
        .updateRecord { record -> record.copy(version = null) }
        .then { }
}
