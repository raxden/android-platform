package com.raxdenstudios.platform.announcement.service

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class DeviceLanguageProviderImplTest {

    private fun contextWith(
        languageTags: String,
    ): Context = RuntimeEnvironment.getApplication().createConfigurationContext(
        Configuration().apply { setLocales(LocaleList.forLanguageTags(languageTags)) },
    )

    @Test
    fun `Given one language When asked Then it is the only tag`() {
        val provider = DeviceLanguageProviderImpl(contextWith("es-ES"))

        assertEquals(listOf("es-ES"), provider.languageTags())
    }

    @Test
    fun `Given several languages When asked Then they come preferred first`() {
        val provider = DeviceLanguageProviderImpl(contextWith("pt-BR,en-GB,ca"))

        assertEquals(listOf("pt-BR", "en-GB", "ca"), provider.languageTags())
    }

    @Test
    fun `Given the default application context When asked Then it is the configured locale`() {
        val provider = DeviceLanguageProviderImpl(RuntimeEnvironment.getApplication())

        assertEquals(listOf("en-US"), provider.languageTags())
    }
}
