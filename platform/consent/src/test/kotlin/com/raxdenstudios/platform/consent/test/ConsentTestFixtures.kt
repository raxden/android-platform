package com.raxdenstudios.platform.consent.test

import android.content.Context
import android.content.SharedPreferences
import com.raxdenstudios.platform.core.domain.model.Failure
import org.robolectric.RuntimeEnvironment
import java.util.UUID

/** A failure for the tests that make a collaborator fail. */
internal val testFailure: Failure = Failure.Unknown("boom")

/** Key under which RadioSquare saved its answers before the library existed. */
internal const val CONSENT_PREFERENCES_KEY = "data_collection_consent"

/** Key under which the policy is saved. */
internal const val POLICY_PREFERENCES_KEY = "consent_policy"

/** Real preferences of Robolectric, empty and different in each call. Needs a Robolectric test. */
internal fun newSharedPreferences(): SharedPreferences = RuntimeEnvironment.getApplication()
    .getSharedPreferences("consent-test-${UUID.randomUUID()}", Context.MODE_PRIVATE)
