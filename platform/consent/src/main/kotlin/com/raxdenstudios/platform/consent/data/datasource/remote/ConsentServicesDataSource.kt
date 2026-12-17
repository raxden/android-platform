package com.raxdenstudios.platform.consent.data.datasource.remote

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.flatMap
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Switches of the services that collect data. Both are off in the library manifest, so nothing is collected until
 * [apply] turns them on; each service remembers the last value for the next start.
 */
internal interface ConsentServicesDataSource {

    /**
     * Turns each service on or off; one that fails does not stop the other. Reports waiting on the device are
     * deleted when crash reports are off.
     */
    suspend fun apply(
        consent: Consent,
    ): Answer<Unit, Failure>

    /** Forgets the analytics identifier and the data of this installation kept on the device. */
    suspend fun resetAnalytics(): Answer<Unit, Failure>
}

/** With [isCrashReportingAvailable] false (debug builds) crash reports stay off whatever the user chose. */
internal class ConsentServicesDataSourceImpl(
    private val firebaseAnalytics: () -> FirebaseAnalytics,
    private val firebaseCrashlytics: () -> FirebaseCrashlytics,
    private val isCrashReportingAvailable: Boolean,
) : ConsentServicesDataSource {

    override suspend fun apply(
        consent: Consent,
    ): Answer<Unit, Failure> {
        val analytics = applyAnalytics(consent.analytics)
        val crashReports = applyCrashReports(consent.crashReports && isCrashReportingAvailable)
        return analytics.flatMap { crashReports }
    }

    private suspend fun applyAnalytics(
        enabled: Boolean,
    ): Answer<Unit, Failure> = coRunCatching {
        firebaseAnalytics().setAnalyticsCollectionEnabled(enabled)
    }.thenFailure { error -> error.toUnknownError("Error applying the analytics consent") }

    // While it is off, Crashlytics keeps the reports on the device and would send them once turned on.
    private suspend fun applyCrashReports(
        enabled: Boolean,
    ): Answer<Unit, Failure> = coRunCatching {
        val crashlytics = firebaseCrashlytics()
        crashlytics.isCrashlyticsCollectionEnabled = enabled
        if (!enabled) crashlytics.deleteUnsentReports()
    }.thenFailure { error -> error.toUnknownError("Error applying the crash reports consent") }

    override suspend fun resetAnalytics(): Answer<Unit, Failure> = coRunCatching {
        firebaseAnalytics().resetAnalyticsData()
    }.thenFailure { error -> error.toUnknownError("Error resetting the analytics data") }
}
