package com.raxdenstudios.platform.auth.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.raxdenstudios.platform.auth.activity.AuthActivityBinder
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialDataSource
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialDataSourceImpl
import com.raxdenstudios.platform.auth.domain.DeleteAccountUseCase
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCase
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCase
import com.raxdenstudios.platform.auth.domain.ReauthenticateWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignOutUseCase
import com.raxdenstudios.platform.core.di.CoreDILibrary
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication

internal class AuthDILibraryTest {

    private var koin: Koin? = null

    @Before
    fun setUp() {
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk()
    }

    @After
    fun tearDown() {
        koin?.close()
        unmockkStatic(FirebaseAuth::class)
    }

    @Test
    fun `Given a server client id When constructed Then builds the data and domain modules`() {
        val library = AuthDILibrary(googleServerClientId = SERVER_CLIENT_ID)

        assertEquals(2, library.getModules().size)
    }

    @Test
    fun `Given a blank server client id When constructed Then throws IllegalArgumentException`() {
        try {
            AuthDILibrary(googleServerClientId = " ")
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("googleServerClientId must not be blank"))
        }
    }

    @Test
    fun `Given the library When initialized Then it does nothing`() {
        AuthDILibrary(googleServerClientId = SERVER_CLIENT_ID).initialize()
    }

    @Test
    fun `Given the core and auth libraries When resolving every public type Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<AuthClient>())
        assertNotNull(koin.get<ObserveAuthSessionUseCase>())
        assertNotNull(koin.get<SignInWithGoogleUseCase>())
        assertNotNull(koin.get<SignInReturningUserWithGoogleUseCase>())
        assertNotNull(koin.get<ReauthenticateWithGoogleUseCase>())
        assertNotNull(koin.get<GetIdTokenUseCase>())
        assertNotNull(koin.get<SignOutUseCase>())
        assertNotNull(koin.get<DeleteAccountUseCase>())
    }

    @Test
    fun `Given the core and auth libraries When resolving the activity binder Then it is a single instance`() {
        val koin = startKoin()

        assertSame(koin.get<AuthActivityBinder>(), koin.get<AuthActivityBinder>())
    }

    @Test
    fun `Given a JVM Context mock When the credential data source is resolved Then it is the binder instance`() {
        val koin = startKoin()

        val dataSource = koin.get<GoogleCredentialDataSource>()

        assertTrue(dataSource is GoogleCredentialDataSourceImpl)
        assertSame(dataSource, koin.get<AuthActivityBinder>())
    }

    private fun startKoin(): Koin {
        val auth = AuthDILibrary(googleServerClientId = SERVER_CLIENT_ID)
        return koinApplication {
            androidContext(mockk<Context>(relaxed = true))
            modules((CoreDILibrary().getModules() + auth.getModules()).map { module -> module.get() })
        }.koin.also { koin = it }
    }

    private companion object {
        const val SERVER_CLIENT_ID = "1234-web.apps.googleusercontent.com"
    }
}
