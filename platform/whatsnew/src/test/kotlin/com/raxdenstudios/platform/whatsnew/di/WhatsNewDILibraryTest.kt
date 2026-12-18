package com.raxdenstudios.platform.whatsnew.di

import android.content.SharedPreferences
import com.google.firebase.analytics.FirebaseAnalytics
import com.raxdenstudios.platform.core.di.CoreDILibrary
import com.raxdenstudios.platform.whatsnew.domain.GetPendingWhatsNewUseCase
import com.raxdenstudios.platform.whatsnew.domain.LaunchWhatsNewUseCase
import com.raxdenstudios.platform.whatsnew.domain.SaveWhatsNewSeenUseCase
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalog
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import com.raxdenstudios.platform.whatsnew.test.newSharedPreferences
import com.raxdenstudios.platform.whatsnew.test.testRelease
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewDILibraryTest {

    private var koin: Koin? = null

    @Before
    fun setUp() {
        mockkStatic(FirebaseAnalytics::class)
        every { FirebaseAnalytics.getInstance(any()) } returns mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        koin?.close()
        unmockkStatic(FirebaseAnalytics::class)
    }

    @Test
    fun `Given a catalog with a version of two numbers When constructed Then throws IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) {
            WhatsNewDILibrary(catalog = catalogOf(testRelease("1.16")))
        }
    }

    @Test
    fun `Given a valid catalog When constructed Then builds the data, domain and UI modules`() {
        val library = WhatsNewDILibrary(catalog = catalogOf(testRelease("1.16.0")))

        assertEquals(3, library.getModules().size)
    }

    @Test
    fun `Given the library When initialized Then it does nothing`() {
        WhatsNewDILibrary(catalog = catalogOf(testRelease("1.16.0"))).initialize()
    }

    @Test
    fun `Given the core and whatsnew libraries When resolving the public use cases Then each one is provided`() {
        val koin = startKoin()

        assertNotNull(koin.get<LaunchWhatsNewUseCase>())
        assertNotNull(koin.get<GetPendingWhatsNewUseCase>())
        assertNotNull(koin.get<SaveWhatsNewSeenUseCase>())
    }

    @Test
    fun `Given the libraries When resolving the launch use case twice Then it is a single`() {
        val koin = startKoin()

        assertSame(koin.get<LaunchWhatsNewUseCase>(), koin.get<LaunchWhatsNewUseCase>())
    }

    private fun startKoin(): Koin {
        val library = WhatsNewDILibrary(catalog = catalogOf(testRelease("1.16.0")))
        val modules = CoreDILibrary().getModules() + library.getModules()
        val sharedPreferences: SharedPreferences = newSharedPreferences()
        return koinApplication {
            androidContext(RuntimeEnvironment.getApplication())
            modules(
                modules.map { module -> module.get() } + module {
                    single { sharedPreferences }
                },
            )
        }.koin.also { koin = it }
    }

    private fun catalogOf(
        vararg releases: WhatsNewRelease,
    ) = object : WhatsNewCatalog {
        override val releases: List<WhatsNewRelease> = releases.toList()
    }
}
