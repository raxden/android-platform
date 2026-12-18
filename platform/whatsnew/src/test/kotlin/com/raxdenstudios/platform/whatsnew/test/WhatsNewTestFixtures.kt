package com.raxdenstudios.platform.whatsnew.test

import android.content.Context
import android.content.SharedPreferences
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewItem
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.robolectric.RuntimeEnvironment
import java.util.UUID

/** A failure for the tests that make a collaborator fail. */
internal val testFailure: Failure = Failure.Unknown("boom")

/** Key under which the last seen version is saved. */
internal const val LAST_SEEN_PREFERENCES_KEY = "whatsnew_last_seen_version"

/** A release with one item, for the catalogs of the tests. */
internal fun testRelease(
    version: String,
): WhatsNewRelease = WhatsNewRelease(
    version = version,
    items = listOf(WhatsNewItem(icon = 1, title = 2, body = 3)),
)

/** Dispatchers that run everything on one unconfined test dispatcher. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun testDispatcherProvider(): DispatcherProvider = object : DispatcherProvider {
    private val dispatcher = UnconfinedTestDispatcher()
    override val main: CoroutineDispatcher = dispatcher
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
}

/** Real preferences of Robolectric, empty and different in each call. Needs a Robolectric test. */
internal fun newSharedPreferences(): SharedPreferences = RuntimeEnvironment.getApplication()
    .getSharedPreferences("whatsnew-test-${UUID.randomUUID()}", Context.MODE_PRIVATE)
