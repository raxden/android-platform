package com.raxdenstudios.platform.consent.data.datasource.remote

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.domain.model.Consent
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class ConsentServicesDataSourceImplTest {

    private val firebaseAnalytics: FirebaseAnalytics = mockk(relaxed = true)
    private val firebaseCrashlytics: FirebaseCrashlytics = mockk(relaxed = true)

    private fun createDataSource(
        isCrashReportingAvailable: Boolean = true,
    ) = ConsentServicesDataSourceImpl(
        firebaseAnalytics = { firebaseAnalytics },
        firebaseCrashlytics = { firebaseCrashlytics },
        isCrashReportingAvailable = isCrashReportingAvailable,
    )

    @Test
    fun `Given everything allowed When applied Then both services are on and no report is deleted`() = runTest {
        val result = createDataSource().apply(Consent.granted)

        assertEquals(Answer.Success(Unit), result)
        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(true) }
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = true }
        verify(exactly = 0) { firebaseCrashlytics.deleteUnsentReports() }
    }

    @Test
    fun `Given only analytics allowed When applied Then crash reports are off and unsent reports deleted`() = runTest {
        createDataSource().apply(Consent(analytics = true, crashReports = false))

        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(true) }
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = false }
        verify(exactly = 1) { firebaseCrashlytics.deleteUnsentReports() }
    }

    @Test
    fun `Given only crash reports allowed When applied Then analytics is off and crash reports are on`() = runTest {
        createDataSource().apply(Consent(analytics = false, crashReports = true))

        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(false) }
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = true }
        verify(exactly = 0) { firebaseCrashlytics.deleteUnsentReports() }
    }

    @Test
    fun `Given nothing allowed When applied Then both services are off and unsent reports deleted`() = runTest {
        createDataSource().apply(Consent.denied)

        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(false) }
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = false }
        verify(exactly = 1) { firebaseCrashlytics.deleteUnsentReports() }
    }

    @Test
    fun `Given crash reporting is not available When crash reports are allowed Then they stay off`() = runTest {
        createDataSource(isCrashReportingAvailable = false).apply(Consent.granted)

        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(true) }
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = false }
        verify(exactly = 0) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = true }
        verify(exactly = 1) { firebaseCrashlytics.deleteUnsentReports() }
    }

    @Test
    fun `Given analytics throws When applied Then returns a failure`() = runTest {
        every { firebaseAnalytics.setAnalyticsCollectionEnabled(any()) } throws IllegalStateException("boom")

        val result = createDataSource().apply(Consent.granted)

        assertTrue(result is Answer.Failure)
    }

    @Test
    fun `Given analytics throws When applied Then crash reports are still applied`() = runTest {
        every { firebaseAnalytics.setAnalyticsCollectionEnabled(any()) } throws IllegalStateException("boom")

        val result = createDataSource().apply(Consent.denied)

        assertTrue(result is Answer.Failure)
        verify(exactly = 1) { firebaseCrashlytics.isCrashlyticsCollectionEnabled = false }
        verify(exactly = 1) { firebaseCrashlytics.deleteUnsentReports() }
    }

    @Test
    fun `Given crashlytics throws When applied Then analytics is still applied and it returns a failure`() = runTest {
        every { firebaseCrashlytics.deleteUnsentReports() } throws IllegalStateException("boom")

        val result = createDataSource().apply(Consent.denied)

        assertTrue(result is Answer.Failure)
        verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(false) }
    }

    @Test
    fun `Given the instance of a service cannot be got When applied Then it fails and the other one is applied`() =
        runTest {
            val dataSource = ConsentServicesDataSourceImpl(
                firebaseAnalytics = { firebaseAnalytics },
                firebaseCrashlytics = { throw IllegalStateException("not initialized") },
                isCrashReportingAvailable = true,
            )

            val result = dataSource.apply(Consent.granted)

            assertTrue(result is Answer.Failure)
            verify(exactly = 1) { firebaseAnalytics.setAnalyticsCollectionEnabled(true) }
        }

    @Test
    fun `Given a data source When analytics is reset Then the analytics data is reset`() = runTest {
        val result = createDataSource().resetAnalytics()

        assertEquals(Answer.Success(Unit), result)
        verify(exactly = 1) { firebaseAnalytics.resetAnalyticsData() }
    }

    @Test
    fun `Given resetting throws When analytics is reset Then returns a failure`() = runTest {
        every { firebaseAnalytics.resetAnalyticsData() } throws IllegalStateException("boom")

        assertTrue(createDataSource().resetAnalytics() is Answer.Failure)
    }
}
