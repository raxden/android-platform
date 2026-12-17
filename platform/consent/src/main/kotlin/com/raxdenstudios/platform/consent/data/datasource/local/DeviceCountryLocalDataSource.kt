package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.Context
import android.telephony.TelephonyManager
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import java.util.Locale

/** Country of the device. */
internal interface DeviceCountryLocalDataSource {

    /**
     * The first known country of: the mobile network (the SIM instead while roaming, as the network
     * is then the visited country), the SIM, the region of the app locale; [DeviceCountry.fallback]
     * when none is known. Resolved once per process, so every reader gets the same country.
     */
    suspend fun getDeviceCountry(): Answer<DeviceCountry, Failure>
}

/**
 * Reading the network and SIM country needs no permission. Devices without telephony (tablets, Wi-Fi
 * only) report empty codes, which are skipped like any code that is not an ISO 3166-1 country.
 */
internal class DeviceCountryLocalDataSourceImpl(
    private val context: Context,
) : DeviceCountryLocalDataSource {

    private val deviceCountry: DeviceCountry by lazy { resolveDeviceCountry() }

    override suspend fun getDeviceCountry(): Answer<DeviceCountry, Failure> = coRunCatching {
        deviceCountry
    }.thenFailure { error -> error.toUnknownError("Error reading the device country") }

    private fun resolveDeviceCountry(): DeviceCountry {
        val telephonyManager = getTelephonyManager()
        return candidates(telephonyManager)
            .firstNotNullOfOrNull { (source, read) ->
                readCountryCode(read)?.let { code -> DeviceCountry(countryCode = code, source = source) }
            }
            ?: DeviceCountry.fallback
    }

    private fun candidates(
        telephonyManager: TelephonyManager?,
    ): Sequence<Pair<DeviceCountry.Source, () -> String?>> {
        val network = DeviceCountry.Source.NETWORK to { telephonyManager?.networkCountryIso }
        val sim = DeviceCountry.Source.SIM to { telephonyManager?.simCountryIso }
        val locale = DeviceCountry.Source.LOCALE to { context.resources.configuration.locales.get(0)?.country }
        val telephony = if (isRoaming(telephonyManager)) listOf(sim) else listOf(network, sim)
        return (telephony + locale).asSequence()
    }

    private fun getTelephonyManager(): TelephonyManager? = runCatching {
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }.getOrNull()

    private fun isRoaming(
        telephonyManager: TelephonyManager?,
    ): Boolean = runCatching { telephonyManager?.isNetworkRoaming == true }.getOrDefault(false)

    /** A failing source is skipped like an unknown one. */
    private fun readCountryCode(
        read: () -> String?,
    ): String? = runCatching(read).getOrNull()?.toSupportedCountryCodeOrNull()

    private fun String.toSupportedCountryCodeOrNull(): String? = trim().uppercase(Locale.ROOT)
        .takeIf { code -> code in isoCountryCodes }

    private companion object {
        // ISO 3166-1 alpha-2 codes, the ones the country list and the catalog use; drops "", "ZZ", "419"…
        val isoCountryCodes: Set<String> = Locale.getISOCountries().toSet()
    }
}
