package com.raxdenstudios.platform.consent.data.datasource.local

import android.icu.util.TimeZone
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure

/** Country the time zone of the device belongs to. */
internal interface TimeZoneCountryLocalDataSource {

    /**
     * Upper-case ISO 3166-1 alpha-2 code, for example "ES" for Europe/Madrid. Zones without a country, such as
     * UTC, give a code that is not a country ("001").
     */
    suspend fun getCountryCode(): Answer<String, Failure>
}

internal class TimeZoneCountryLocalDataSourceImpl(
    private val timeZoneId: () -> String = { java.util.TimeZone.getDefault().id },
) : TimeZoneCountryLocalDataSource {

    override suspend fun getCountryCode(): Answer<String, Failure> = coRunCatching {
        TimeZone.getRegion(timeZoneId())
    }.thenFailure { error -> error.toUnknownError("Error reading the country of the time zone") }
}
