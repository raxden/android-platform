package com.raxdenstudios.platform.cloudsync.domain.model

import kotlin.jvm.JvmInline

/** Id of an account: the key its cloud save is stored under, and the owner of the data on the device. */
@JvmInline
internal value class CloudUserId(
    val value: String,
)

/**
 * The signed-in account.
 *
 * @property email Personal data: never tracked or logged. `null` when the provider shares none.
 */
internal data class CloudUser(
    val uid: CloudUserId,
    val email: String?,
) {

    /** Leaves out [email], so the account can be logged without personal data. */
    override fun toString(): String = "CloudUser(uid=${uid.value}, email=***)"
}

/** Whether an account is signed in on this device. */
internal sealed interface CloudSession {

    data object SignedOut : CloudSession

    data class SignedIn(
        val user: CloudUser,
    ) : CloudSession
}

/** The token the server checks to know which account calls it. Secret: never logged. */
@JvmInline
internal value class CloudIdToken(
    val value: String,
) {

    override fun toString(): String = "CloudIdToken(***)"
}
