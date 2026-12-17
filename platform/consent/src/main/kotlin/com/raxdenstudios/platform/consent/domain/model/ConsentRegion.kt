package com.raxdenstudios.platform.consent.domain.model

/**
 * Countries where usage data may only be collected after the user agrees: the European Union (with the
 * territories that have their own ISO code), the rest of the European Economic Area, the United Kingdom and
 * Switzerland.
 */
internal object ConsentRegion {

    private val europeanUnion = setOf(
        "AT", "BE", "BG", "CY", "CZ", "DE", "DK", "EE", "ES", "FI", "FR", "GR", "HR", "HU",
        "IE", "IT", "LT", "LU", "LV", "MT", "NL", "PL", "PT", "RO", "SE", "SI", "SK",
    )
    private val europeanUnionTerritories = setOf("AX", "GF", "GP", "MF", "MQ", "RE", "YT")
    private val others = setOf("CH", "GB", "IS", "LI", "NO")

    private val countryCodes = europeanUnion + europeanUnionTerritories + others

    /** Whether [countryCode] (upper-case ISO 3166-1 alpha-2) is in the region. */
    operator fun contains(
        countryCode: String,
    ): Boolean = countryCode in countryCodes
}
