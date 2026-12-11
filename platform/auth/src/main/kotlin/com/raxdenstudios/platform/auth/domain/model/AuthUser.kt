package com.raxdenstudios.platform.auth.domain.model

/**
 * Firebase Auth id of an account (`uid`). It is the same on every platform and for every provider linked to the
 * account, so it is the key a backend stores the account's data under.
 */
@JvmInline
value class AuthUserId(
    val value: String,
)

/** A sign-in provider linked to an account. */
enum class AuthProvider {
    /** Sign in with Google (`google.com`). */
    GOOGLE,

    /** Sign in with Apple (`apple.com`), used on iOS. */
    APPLE,

    /** Google Play Games (`playgames.google.com`). */
    PLAY_GAMES,
}

/**
 * The signed-in account.
 *
 * @property uid The Firebase Auth id of the account.
 * @property email The email of the account, `null` when no linked provider shares one. Personal data: never tracked
 * in analytics or logs.
 * @property displayName The name the provider shares (for Google, the name of the Google account), `null` when there
 * is none. Personal data: never tracked in analytics or logs.
 * @property providers The providers linked to the account that this library knows. An account may have several.
 */
data class AuthUser(
    val uid: AuthUserId,
    val email: String?,
    val displayName: String?,
    val providers: Set<AuthProvider>,
) {

    /** Leaves out [email] and [displayName], so the account can be logged without personal data. */
    override fun toString(): String = "AuthUser(uid=${uid.value}, email=***, displayName=***, providers=$providers)"

    companion object {

        /**
         * A ready-made account for unit tests in apps. It is public on purpose, so an app need not build its own.
         */
        val mock = AuthUser(
            uid = AuthUserId("uid-1"),
            email = "player@example.com",
            displayName = "Square Player",
            providers = setOf(AuthProvider.GOOGLE),
        )
    }
}
