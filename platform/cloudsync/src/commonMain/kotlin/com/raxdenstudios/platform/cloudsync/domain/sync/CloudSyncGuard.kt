package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.flatMap
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.cloudsync.CloudSyncSwitch
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The checks every account operation starts with: the [CloudSyncSwitch] is on
 * ([CloudSyncFailure.Disabled] otherwise), Google sign-in is set up ([CloudSyncFailure.AccountUnavailable]) and, for
 * [signedInUser], an account is signed in ([CloudSyncFailure.NotSignedIn]). Nothing is called when one fails.
 */
internal class CloudSyncGuard(
    private val cloudSyncSwitch: CloudSyncSwitch,
    private val cloudAccountRepository: CloudAccountRepository,
) {

    suspend fun checkEnabled(): Answer<Unit, Failure> = when {
        !isSwitchOn() -> Answer.Failure(CloudSyncFailure.Disabled("The cloud sync is switched off"))

        cloudAccountRepository.isAvailable().getValueOrNull() != true ->
            Answer.Failure(CloudSyncFailure.AccountUnavailable("Google sign-in is not set up in this build"))

        else -> Answer.Success(Unit)
    }

    suspend fun signedInUser(): Answer<CloudUser, Failure> = when (val enabled = checkEnabled()) {
        is Answer.Failure -> enabled
        is Answer.Success -> cloudAccountRepository.getSession().flatMap { session -> toUser(session) }
    }

    private fun toUser(
        session: CloudSession,
    ): Answer<CloudUser, Failure> = when (session) {
        is CloudSession.SignedIn -> Answer.Success(session.user)
        CloudSession.SignedOut -> Answer.Failure(CloudSyncFailure.NotSignedIn("No account is signed in"))
    }

    private suspend fun isSwitchOn(): Boolean = cloudSyncSwitch.isEnabled().getValueOrNull() ?: true
}
