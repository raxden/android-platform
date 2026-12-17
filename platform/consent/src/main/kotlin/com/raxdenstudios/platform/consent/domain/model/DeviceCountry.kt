package com.raxdenstudios.platform.consent.domain.model

/**
 * Country of the device, used to know whether the law asks for consent there.
 *
 * @property countryCode upper-case ISO 3166-1 alpha-2 code, never blank.
 * @property source where [countryCode] was read from.
 */
internal data class DeviceCountry(
    val countryCode: String,
    val source: Source,
) {

    /** Device sources, in the order they are tried. */
    enum class Source {
        /** Country of the mobile network the device is registered on (skipped while roaming). */
        NETWORK,

        /** Country of the SIM operator. */
        SIM,

        /** Region of the app locale. */
        LOCALE,

        /** None of the above gave a known country: [DeviceCountry.FALLBACK_COUNTRY_CODE]. */
        FALLBACK,
    }

    companion object {

        const val FALLBACK_COUNTRY_CODE = "US"

        val fallback = DeviceCountry(
            countryCode = FALLBACK_COUNTRY_CODE,
            source = Source.FALLBACK,
        )
    }
}
