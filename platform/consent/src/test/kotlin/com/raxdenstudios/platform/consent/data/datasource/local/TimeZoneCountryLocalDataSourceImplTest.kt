package com.raxdenstudios.platform.consent.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class TimeZoneCountryLocalDataSourceImplTest {

    private suspend fun countryOf(
        timeZoneId: String,
    ): Answer<String, *> = TimeZoneCountryLocalDataSourceImpl(timeZoneId = { timeZoneId }).getCountryCode()

    @Test
    fun `Given Europe Madrid When asked Then the country is ES`() = runTest {
        assertEquals(Answer.Success("ES"), countryOf("Europe/Madrid"))
    }

    @Test
    fun `Given America New York When asked Then the country is US`() = runTest {
        assertEquals(Answer.Success("US"), countryOf("America/New_York"))
    }

    @Test
    fun `Given zones without a country When asked Then it is not an ISO country`() = runTest {
        val isoCountries = Locale.getISOCountries().toSet()

        listOf("UTC", "GMT+01:00", "Nowhere/Unknown").forEach { id ->
            val result = countryOf(id)

            assertTrue(id, result is Answer.Failure || (result as Answer.Success).value !in isoCountries)
        }
        assertFalse(Locale.getISOCountries().contains("001"))
    }

    @Test
    fun `Given the default constructor When asked Then it reads the time zone of the device`() = runTest {
        val result = TimeZoneCountryLocalDataSourceImpl().getCountryCode()

        assertTrue(result is Answer.Success)
    }
}
