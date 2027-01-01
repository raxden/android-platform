package com.raxdenstudios.platform.cloudsync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Turns the cloud sync on or off, usually with a remote flag. The app implements it and binds it in Koin.
 *
 * It is read each time a use case is called and its value is not kept, so a change counts from the next call
 * (`SignInToCloudUseCase` reads it again before its first sync). `ObserveCloudAccountUseCase` reads it once per
 * collection, when it starts: a collection that is already running does not see the change.
 *
 * While it is off nothing is called, nothing is scheduled and `ObserveCloudAccountUseCase` answers
 * `CloudAccount.Unavailable`; the session, the data on the device and the cloud save stay as they are. Two use cases
 * never read it: `SignOutOfCloudUseCase`, which always works, and `ObserveCloudSyncEventsUseCase`.
 */
interface CloudSyncSwitch {

    /** Whether the cloud sync is on. A failure counts as on, so a flag that cannot be read never stops the sync. */
    suspend fun isEnabled(): Answer<Boolean, Failure>
}
