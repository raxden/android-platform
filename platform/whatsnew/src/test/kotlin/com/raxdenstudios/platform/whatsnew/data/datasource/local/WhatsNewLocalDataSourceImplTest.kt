package com.raxdenstudios.platform.whatsnew.data.datasource.local

import android.content.SharedPreferences
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.test.LAST_SEEN_PREFERENCES_KEY
import com.raxdenstudios.platform.whatsnew.test.newSharedPreferences
import com.raxdenstudios.platform.whatsnew.test.testDispatcherProvider
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class WhatsNewLocalDataSourceImplTest {

    private val sharedPreferences = newSharedPreferences()

    private val dataSource = WhatsNewLocalDataSourceImpl(
        sharedPreferences = sharedPreferences,
        dispatcherProvider = testDispatcherProvider(),
    )

    @Test
    fun `Given a saved version When last seen is read Then returns the parsed version`() = runTest {
        sharedPreferences.edit().putString(LAST_SEEN_PREFERENCES_KEY, "1.16.0").commit()

        val result = dataSource.getLastSeen()

        assertEquals(Answer.Success(AppVersion(1, 16, 0)), result)
    }

    @Test
    fun `Given a saved value that is not a version When last seen is read Then returns null`() = runTest {
        sharedPreferences.edit().putString(LAST_SEEN_PREFERENCES_KEY, "garbage").commit()

        val result = dataSource.getLastSeen()

        assertEquals(Answer.Success(null), result)
    }

    @Test
    fun `Given nothing saved When last seen is read Then returns null`() = runTest {
        val result = dataSource.getLastSeen()

        assertEquals(Answer.Success(null), result)
    }

    @Test
    fun `Given a version When it is saved Then writes it as a string under the key`() = runTest {
        val result = dataSource.saveLastSeen(AppVersion(1, 16, 0))

        assertEquals(Answer.Success(Unit), result)
        assertEquals("1.16.0", sharedPreferences.getString(LAST_SEEN_PREFERENCES_KEY, null))
    }

    @Test
    fun `Given preferences that throw When last seen is read Then returns Failure`() = runTest {
        val failingPreferences: SharedPreferences = mockk()
        every { failingPreferences.getString(any(), any()) } throws IllegalStateException("boom")
        val failingDataSource = WhatsNewLocalDataSourceImpl(failingPreferences, testDispatcherProvider())

        val result = failingDataSource.getLastSeen()

        assertTrue(result is Answer.Failure && result.value is Failure.Unknown)
    }

    @Test
    fun `Given preferences that throw When a version is saved Then returns Failure`() = runTest {
        val failingPreferences: SharedPreferences = mockk()
        every { failingPreferences.edit() } throws IllegalStateException("boom")
        val failingDataSource = WhatsNewLocalDataSourceImpl(failingPreferences, testDispatcherProvider())

        val result = failingDataSource.saveLastSeen(AppVersion(1, 16, 0))

        assertTrue(result is Answer.Failure && result.value is Failure.Unknown)
    }
}
