package com.raxdenstudios.platform.consent.domain.model

/**
 * What the app may collect about its use.
 *
 * @property analytics usage statistics (Firebase Analytics).
 * @property crashReports crash and error reports (Firebase Crashlytics).
 */
data class Consent(
    val analytics: Boolean,
    val crashReports: Boolean,
) {

    companion object {

        val granted = Consent(analytics = true, crashReports = true)

        val denied = Consent(analytics = false, crashReports = false)
    }
}
