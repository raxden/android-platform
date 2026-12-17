package com.raxdenstudios.platform.consent.domain.model

import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * Who is asked for consent, as set in Remote Config. Until a remote one is received the default one asks nobody, so
 * a question that is turned off in the console never appears, not even on the first launch.
 *
 * @property extraCountries upper-case ISO 3166-1 alpha-2 codes treated like the region of the law. They can only add
 * countries to [ConsentRegion], never remove one.
 * @property version version of the question. An answer to an older one does not count any more.
 * @property showOnLaunch number of the first launch in which the question may appear.
 * @property options what "Choose separately" offers in the question.
 */
@Serializable
internal data class ConsentPolicy(
    val mode: ConsentMode = ConsentMode.OFF,
    val extraCountries: Set<String> = emptySet(),
    val version: Int = FIRST_VERSION,
    val showOnLaunch: Int = FIRST_LAUNCH,
    val options: ConsentOptions = ConsentOptions(),
) {

    /** Whether [countryCode] (upper-case ISO 3166-1 alpha-2) needs consent before collecting. */
    fun isInRegion(
        countryCode: String,
    ): Boolean = countryCode in ConsentRegion || countryCode in extraCountries

    companion object {

        const val FIRST_VERSION = 1
        const val FIRST_LAUNCH = 1
        private const val SEPARATOR = ','
        private val isoCountries: Set<String> = Locale.getISOCountries().toSet()

        /** The policy of the raw Remote Config values. What cannot be understood counts as its default. */
        fun from(
            mode: String,
            extraCountries: String,
            version: Long,
            showOnLaunch: Long,
            options: ConsentOptions,
        ): ConsentPolicy = ConsentPolicy(
            mode = ConsentMode.from(mode),
            extraCountries = extraCountries.toCountryCodes(),
            version = version.toIntFrom(FIRST_VERSION),
            showOnLaunch = showOnLaunch.toIntFrom(FIRST_LAUNCH),
            options = options,
        )

        private fun Long.toIntFrom(
            minimum: Int,
        ): Int = coerceIn(minimum.toLong(), Int.MAX_VALUE.toLong()).toInt()

        private fun String.toCountryCodes(): Set<String> = split(SEPARATOR)
            .map { code -> code.trim().uppercase() }
            .filter { code -> code in isoCountries }
            .toSet()
    }
}
