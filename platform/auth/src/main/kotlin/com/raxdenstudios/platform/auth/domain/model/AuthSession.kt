package com.raxdenstudios.platform.auth.domain.model

/**
 * Whether an account is signed in on this device. Signing in is optional: the app works the same while signed out,
 * and nothing is created in Firebase Auth until the user signs in.
 */
sealed interface AuthSession {

    /** No account is signed in. */
    data object SignedOut : AuthSession

    /** [user] is signed in. Firebase Auth keeps the session across app restarts until a sign-out or a deletion. */
    data class SignedIn(
        val user: AuthUser,
    ) : AuthSession {

        /** Uses the redacted [AuthUser.toString], so the session can be logged without personal data. */
        override fun toString(): String = "SignedIn(user=$user)"
    }
}
