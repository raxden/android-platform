package com.raxdenstudios.platform.cloudsync.domain.model

/** How far the restore offered to a returning user has got (`RestoreReturningUserUseCase`). */
enum class ReturningUserRestore {

    /**
     * Nothing was shown: a new user, the sync is not available, or there was no screen to show it on. The last one.
     */
    NOT_OFFERED,

    /** The user chose an account: they are being signed in and their data read. Show progress until the last one. */
    RESTORING,

    /** The account is signed in. It follows [RESTORING], and is left out when the user was signed in already. */
    SIGNED_IN,

    /** The device has the data of the user. The last one. */
    RESTORED,

    /**
     * There is nothing on the device: the cloud is empty or could not be read. The last one. The server may also have
     * rejected the account, which signs it out: `ObserveCloudAccountUseCase` tells if it is still signed in. It is also
     * the last one when the cloud save was deleted from another device, which signs out too, even if the device has
     * data: that data stays, but it was not restored.
     */
    NOTHING_RESTORED,
}
