package com.raxdenstudios.platform.auth.data.datasource.remote

import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric: the Credential Manager options keep their values in an android.os.Bundle.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class GoogleCredentialRequestFactoryImplTest {

    private val factory = GoogleCredentialRequestFactoryImpl(serverClientId = SERVER_CLIENT_ID)

    @Test
    fun `Given every account When the sheet request is built Then it does not filter nor auto-select`() {
        val option = factory.createAccountSheetRequest(authorizedAccountsOnly = false)
            .credentialOptions.single() as GetGoogleIdOption

        assertEquals(SERVER_CLIENT_ID, option.serverClientId)
        assertFalse(option.filterByAuthorizedAccounts)
        assertFalse(option.autoSelectEnabled)
    }

    @Test
    fun `Given authorized accounts only When the sheet request is built Then it filters and auto-selects`() {
        val option = factory.createAccountSheetRequest(authorizedAccountsOnly = true)
            .credentialOptions.single() as GetGoogleIdOption

        assertEquals(SERVER_CLIENT_ID, option.serverClientId)
        assertTrue(option.filterByAuthorizedAccounts)
        assertTrue(option.autoSelectEnabled)
    }

    @Test
    fun `Given authorized accounts without auto-select When the sheet request is built Then it only filters`() {
        val option = factory.createAccountSheetRequest(authorizedAccountsOnly = true, isAutoSelectEnabled = false)
            .credentialOptions.single() as GetGoogleIdOption

        assertEquals(SERVER_CLIENT_ID, option.serverClientId)
        assertTrue(option.filterByAuthorizedAccounts)
        assertFalse(option.autoSelectEnabled)
    }

    @Test
    fun `Given the server client id When the Sign in with Google request is built Then it uses it`() {
        val option = factory.createSignInWithGoogleRequest()
            .credentialOptions.single() as GetSignInWithGoogleOption

        assertEquals(SERVER_CLIENT_ID, option.serverClientId)
    }

    @Test
    fun `Given the factory When the clear state request is built Then it is created`() {
        factory.createClearStateRequest()
    }

    private companion object {
        const val SERVER_CLIENT_ID = "1234-web.apps.googleusercontent.com"
    }
}
