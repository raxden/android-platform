package com.raxdenstudios.platform.auth.domain.model

/**
 * A Firebase ID token (a signed JWT) of the signed-in account. A backend verifies it to know which account calls it,
 * usually from an `Authorization: Bearer <token>` header. It expires one hour after it was issued. Secret: never log
 * it or keep it in UI state.
 */
@JvmInline
value class AuthIdToken(
    val value: String,
) {
    override fun toString(): String = "AuthIdToken(***)"
}
