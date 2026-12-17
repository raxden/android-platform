package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import android.telephony.TelephonyManager
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

internal class DeviceCountryLocalDataSourceImplTest {

    private val context: Context = mockk(relaxed = true)
    private val resources: Resources = mockk()
    private val configuration: Configuration = mockk()
    private val localeList: LocaleList = mockk()
    private val telephonyManager: TelephonyManager = mockk()

    init {
        every { context.resources } returns resources
        every { resources.configuration } returns configuration
        every { configuration.locales } returns localeList
        every { localeList.get(0) } returns Locale("es", "ar")
        every { context.getSystemService(Context.TELEPHONY_SERVICE) } returns telephonyManager
        every { telephonyManager.isNetworkRoaming } returns false
        every { telephonyManager.networkCountryIso } returns ""
        every { telephonyManager.simCountryIso } returns ""
    }

    private fun createDataSource() = DeviceCountryLocalDataSourceImpl(context = context)

    @Test
    fun `Given a network country and not roaming When getting the country Then it is the network one`() = runTest {
        every { telephonyManager.networkCountryIso } returns "fr"
        every { telephonyManager.simCountryIso } returns "de"

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("FR", DeviceCountry.Source.NETWORK)), result)
    }

    @Test
    fun `Given roaming When getting the country Then it is the SIM one`() = runTest {
        every { telephonyManager.isNetworkRoaming } returns true
        every { telephonyManager.networkCountryIso } returns "fr"
        every { telephonyManager.simCountryIso } returns "de"

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("DE", DeviceCountry.Source.SIM)), result)
    }

    @Test
    fun `Given an empty network country When getting the country Then it is the SIM one`() = runTest {
        every { telephonyManager.simCountryIso } returns "it"

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("IT", DeviceCountry.Source.SIM)), result)
    }

    @Test
    fun `Given an invalid network country When getting the country Then it is the SIM one`() = runTest {
        every { telephonyManager.networkCountryIso } returns "12"
        every { telephonyManager.simCountryIso } returns "pt"

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("PT", DeviceCountry.Source.SIM)), result)
    }

    @Test
    fun `Given no telephony service When getting the country Then it is the locale region`() = runTest {
        every { context.getSystemService(Context.TELEPHONY_SERVICE) } returns null

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("AR", DeviceCountry.Source.LOCALE)), result)
    }

    @Test
    fun `Given empty telephony codes When getting the country Then it is the locale region`() = runTest {
        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("AR", DeviceCountry.Source.LOCALE)), result)
    }

    @Test
    fun `Given a language-only locale and no telephony When getting the country Then it is US`() = runTest {
        every { localeList.get(0) } returns Locale("es")

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("US", DeviceCountry.Source.FALLBACK)), result)
    }

    @Test
    fun `Given a lowercase padded code When getting the country Then it is uppercased and trimmed`() = runTest {
        every { telephonyManager.networkCountryIso } returns " es "

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("ES", DeviceCountry.Source.NETWORK)), result)
    }

    @Test
    fun `Given a code that is not an ISO country When getting the country Then it is rejected`() = runTest {
        every { telephonyManager.networkCountryIso } returns "zz"
        every { telephonyManager.simCountryIso } returns "ZZ"
        every { localeList.get(0) } returns Locale("es", "ZZ")

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry.fallback), result)
    }

    @Test
    fun `Given a throwing network source When getting the country Then it is skipped`() = runTest {
        every { telephonyManager.networkCountryIso } throws SecurityException()
        every { telephonyManager.simCountryIso } returns "de"

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("DE", DeviceCountry.Source.SIM)), result)
    }

    @Test
    fun `Given a throwing telephony service and locale When getting the country Then it is the fallback`() = runTest {
        every { context.getSystemService(Context.TELEPHONY_SERVICE) } throws IllegalStateException()
        every { localeList.get(0) } throws IllegalStateException()

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry.fallback), result)
    }

    @Test
    fun `Given a throwing roaming flag When getting the country Then the network is used`() = runTest {
        every { telephonyManager.isNetworkRoaming } throws SecurityException()
        every { telephonyManager.networkCountryIso } returns "fr"

        val result = createDataSource().getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("FR", DeviceCountry.Source.NETWORK)), result)
    }

    @Test
    fun `Given a resolved country When it changes on the device Then the first one is kept`() = runTest {
        every { telephonyManager.networkCountryIso } returns "fr"
        val dataSource = createDataSource()
        val first = dataSource.getDeviceCountry()

        every { telephonyManager.networkCountryIso } returns "de"
        val second = dataSource.getDeviceCountry()

        assertEquals(Answer.Success(DeviceCountry("FR", DeviceCountry.Source.NETWORK)), first)
        assertEquals(first, second)
        verify(exactly = 1) { context.getSystemService(Context.TELEPHONY_SERVICE) }
    }
}
