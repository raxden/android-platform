package com.raxdenstudios.platform.consent.domain.model

import kotlinx.serialization.Serializable

/**
 * The choice of the user as it is kept on the device.
 *
 * @property version version of the question the user answered, see [ConsentPolicy.version]. An answer saved without
 * one (by an app that asked before this library existed) is of the first version.
 */
@Serializable
internal data class SavedConsent(
    val analytics: Boolean,
    val crashReports: Boolean,
    val version: Int = ConsentPolicy.FIRST_VERSION,
) {

    constructor(
        consent: Consent,
        version: Int,
    ) : this(
        analytics = consent.analytics,
        crashReports = consent.crashReports,
        version = version,
    )

    fun toConsent(): Consent = Consent(
        analytics = analytics,
        crashReports = crashReports,
    )
}
