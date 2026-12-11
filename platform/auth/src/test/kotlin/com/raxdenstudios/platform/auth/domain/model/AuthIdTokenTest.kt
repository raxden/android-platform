package com.raxdenstudios.platform.auth.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class AuthIdTokenTest {

    @Test
    fun `Given a token When printed Then its value is redacted`() {
        assertEquals("AuthIdToken(***)", AuthIdToken("secret-jwt").toString())
    }

    @Test
    fun `Given a token When its value is read Then it is the raw token`() {
        assertEquals("secret-jwt", AuthIdToken("secret-jwt").value)
    }
}
