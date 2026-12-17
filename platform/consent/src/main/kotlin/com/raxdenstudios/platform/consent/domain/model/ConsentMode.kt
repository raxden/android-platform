package com.raxdenstudios.platform.consent.domain.model

/**
 * Who is asked for consent.
 *
 * @property key text of the mode in Remote Config.
 */
internal enum class ConsentMode(
    val key: String,
) {
    /** Only where the law asks for it. */
    REGION(key = "region"),

    /** In every country. */
    EVERYONE(key = "everyone"),

    /** Nobody. Where the law asks for consent, collection stays off. */
    OFF(key = "off"),
    ;

    companion object {

        /** The mode named [key], ignoring case and outer spaces; [REGION] when there is no such mode. */
        fun from(
            key: String,
        ): ConsentMode = key.trim().lowercase()
            .let { name -> entries.firstOrNull { mode -> mode.key == name } }
            ?: REGION
    }
}
