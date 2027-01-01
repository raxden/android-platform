package com.raxdenstudios.platform.cloudsync.domain.model

/** What started a sync. The library starts only [BACKGROUND], [SIGN_IN] and [DECISION]; the app starts the others. */
enum class CloudSyncTrigger {

    /** The app started or came back to the foreground. Do it at most every few minutes. */
    APP_OPEN,

    /** The data on the device changed. Wait for a pause in the changes before the sync. */
    LOCAL_CHANGE,

    /** The background upload (WorkManager) of changes left pending. */
    BACKGROUND,

    /** The user asked for it ("Sync now"). Also runs while an automatic sync would wait (a cancelled regression). */
    MANUAL,

    /** Right after a sign-in. */
    SIGN_IN,

    /** Right after the user resolved a [CloudSyncDecision]. */
    DECISION,
    ;

    /** Whether the user asked for it; automatic syncs wait while a decision or a cancelled regression is pending. */
    val isUserInitiated: Boolean
        get() = this == MANUAL || this == SIGN_IN || this == DECISION
}
