package com.raxdenstudios.platform.auth.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

internal class AuthUserTest {

    @Test
    fun `Given a user with email and name When printed Then both are redacted`() {
        val printed = AuthUser.mock.toString()

        assertEquals("AuthUser(uid=uid-1, email=***, displayName=***, providers=[GOOGLE])", printed)
        assertFalse(printed.contains(AuthUser.mock.email.orEmpty()))
        assertFalse(printed.contains(AuthUser.mock.displayName.orEmpty()))
    }

    @Test
    fun `Given a signed-in session When printed Then the user inside is redacted`() {
        val printed = AuthSession.SignedIn(AuthUser.mock).toString()

        assertEquals("SignedIn(user=AuthUser(uid=uid-1, email=***, displayName=***, providers=[GOOGLE]))", printed)
    }

    @Test
    fun `Given two users that differ only in email When compared Then they are not equal`() {
        assertFalse(AuthUser.mock == AuthUser.mock.copy(email = "other@example.com"))
    }
}
