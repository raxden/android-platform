package com.raxdenstudios.platform.consent.domain.model

import com.raxdenstudios.platform.featureflag.domain.model.LongRemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam
import com.raxdenstudios.platform.featureflag.domain.model.StringRemoteParam

/**
 * Remote Config parameters that control who is asked for consent:
 *
 * - `consent_screen_enabled` (boolean, default `false`): the question only appears when it is `true`. With `false` it
 *   never does, whatever the other parameters say: it is the same as the mode `off`.
 * - `consent_mode` (text, default `region`): `region` asks where the law says, `everyone` asks in every country and
 *   `off` asks nobody. With `off`, collection stays off where the law asks for consent, unless the app sets
 *   `collectsWhenNotAsked`.
 * - `consent_extra_countries` (text, default empty): country codes such as `BR,CA` to treat like the region of the
 *   law.
 * - `consent_version` (number, default `1`): when it goes up, everyone with an older answer is asked again.
 * - `consent_show_on_launch` (number, default `1`): launch of the app on which the question appears, or the first one
 *   after it while there is no answer. Until then, whoever has to be asked is not asked and nothing is collected.
 * - `consent_choose_separately` (boolean, default `true`): whether the question offers "Choose separately", with its
 *   two switches. Without it the user can only say yes or no to both.
 * - `consent_analytics_default` and `consent_crash_reports_default` (boolean, default `true`): how each switch of
 *   "Choose separately" starts. Nothing is collected until the user saves the choice.
 *
 * A new value is saved when it is received and used from the next start of the app.
 *
 * Pass [all] to the `params` of `FeatureFlagDILibrary`:
 *
 * ```kotlin
 * FeatureFlagDILibrary(
 *     flags = AppFeatureFlag.entries,
 *     minimumFetchInterval = 12.hours,
 *     params = AppParam.entries + ConsentRemoteParams.all,
 * )
 * ```
 */
object ConsentRemoteParams {

    /** Every parameter of the library, with its default value. */
    val all: List<RemoteParam<*>>
        get() = listOf(
            ScreenEnabled,
            Mode,
            ExtraCountries,
            Version,
            ShowOnLaunch,
            ChooseSeparately,
            AnalyticsDefault,
            CrashReportsDefault,
        )

    internal data object Mode : StringRemoteParam {
        override val key: String = "consent_mode"
        override val defaultValue: String = ConsentMode.REGION.key
    }

    internal data object ExtraCountries : StringRemoteParam {
        override val key: String = "consent_extra_countries"
        override val defaultValue: String = ""
    }

    internal data object Version : LongRemoteParam {
        override val key: String = "consent_version"
        override val defaultValue: Long = ConsentPolicy.FIRST_VERSION.toLong()
    }

    internal data object ShowOnLaunch : LongRemoteParam {
        override val key: String = "consent_show_on_launch"
        override val defaultValue: Long = ConsentPolicy.FIRST_LAUNCH.toLong()
    }

    // This and the other booleans are read as text ("true" or "false"), as there is no boolean RemoteParam.
    internal data object ScreenEnabled : StringRemoteParam {
        override val key: String = "consent_screen_enabled"
        override val defaultValue: String = false.toString()
    }

    internal data object ChooseSeparately : StringRemoteParam {
        override val key: String = "consent_choose_separately"
        override val defaultValue: String = true.toString()
    }

    internal data object AnalyticsDefault : StringRemoteParam {
        override val key: String = "consent_analytics_default"
        override val defaultValue: String = true.toString()
    }

    internal data object CrashReportsDefault : StringRemoteParam {
        override val key: String = "consent_crash_reports_default"
        override val defaultValue: String = true.toString()
    }
}

/** Reads the text of a boolean parameter. What cannot be understood counts as [default]. */
internal fun String.toRemoteBoolean(
    default: Boolean,
): Boolean = trim().lowercase().toBooleanStrictOrNull() ?: default
