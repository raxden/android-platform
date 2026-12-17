package com.raxdenstudios.platform.consent.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

internal class SavedConsentTest {

    @Test
    fun `Given no version When created Then it is the first version`() {
        assertEquals(1, SavedConsent(analytics = true, crashReports = false).version)
    }

    @Test
    fun `Given a consent and a version When created Then it keeps both`() {
        val saved = SavedConsent(consent = Consent(analytics = false, crashReports = true), version = 4)

        assertEquals(SavedConsent(analytics = false, crashReports = true, version = 4), saved)
    }

    @Test
    fun `Given a saved consent When converted Then the version is dropped`() {
        val consent = SavedConsent(analytics = true, crashReports = false, version = 9).toConsent()

        assertEquals(Consent(analytics = true, crashReports = false), consent)
    }

    @Test
    fun `Given the granted and denied consents When read Then they are all yes and all no`() {
        assertEquals(Consent(analytics = true, crashReports = true), Consent.granted)
        assertEquals(Consent(analytics = false, crashReports = false), Consent.denied)
    }
}
