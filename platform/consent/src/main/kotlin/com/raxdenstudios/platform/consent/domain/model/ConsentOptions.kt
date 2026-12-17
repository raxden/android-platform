package com.raxdenstudios.platform.consent.domain.model

import kotlinx.serialization.Serializable

/**
 * What "Choose separately" offers in the question, as set in Remote Config. It never collects anything by itself: that
 * needs the answer of the user.
 *
 * @property canChooseSeparately whether the question offers one switch for each kind of data.
 * @property isAnalyticsOn how the switch of the usage statistics starts.
 * @property isCrashReportsOn how the switch of the crash reports starts.
 */
@Serializable
internal data class ConsentOptions(
    val canChooseSeparately: Boolean = true,
    val isAnalyticsOn: Boolean = true,
    val isCrashReportsOn: Boolean = true,
) {

    companion object {

        /** The options of the raw Remote Config values. What cannot be understood counts as `true`. */
        fun from(
            chooseSeparately: String,
            analyticsDefault: String,
            crashReportsDefault: String,
        ): ConsentOptions = ConsentOptions(
            canChooseSeparately = chooseSeparately.toOption(),
            isAnalyticsOn = analyticsDefault.toOption(),
            isCrashReportsOn = crashReportsDefault.toOption(),
        )

        private fun String.toOption(): Boolean = trim().lowercase().toBooleanStrictOrNull() ?: true
    }
}
