package com.raxdenstudios.platform.cloudsync.domain.model

/**
 * The account of the user and its cloud save, to show it in the settings of the app. The account is optional: the app
 * works the same while signed out.
 */
sealed interface CloudAccount {

    /**
     * The cloud sync cannot be used: the `CloudSyncSwitch` of the app is off, or this build cannot sign in
     * (`CloudSyncConfig.isAccountAvailable`). Hide everything about the account.
     */
    data object Unavailable : CloudAccount

    /** Nobody is signed in. The data on the device is kept and nothing syncs. */
    data object SignedOut : CloudAccount

    /**
     * A Google account is signed in.
     *
     * @property email The email of the account, `null` when Google shares none. Personal data: never tracked or
     * logged.
     * @property sync What the sync is doing or did last.
     */
    data class SignedIn(
        val email: String?,
        val sync: CloudSyncState,
    ) : CloudAccount {

        /** Leaves out [email], so the account can be logged without personal data. */
        override fun toString(): String = "SignedIn(email=***, sync=$sync)"
    }
}
