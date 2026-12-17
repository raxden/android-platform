package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.SharedPreferences
import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.consent.test.CONSENT_PREFERENCES_KEY
import com.raxdenstudios.platform.consent.test.newSharedPreferences
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentLocalDataSourceImplTest {

    private lateinit var sharedPreferences: SharedPreferences

    @Before
    fun setUp() {
        sharedPreferences = newSharedPreferences()
    }

    private fun createDataSource() = ConsentLocalDataSourceImpl(sharedPreferences = sharedPreferences)

    private fun store(
        raw: String,
    ) {
        sharedPreferences.edit().putString("data_collection_consent", raw).commit()
    }

    @Test
    fun `Given nothing stored When observed Then there is no answer`() = runTest {
        assertEquals(Answer.Success(null), createDataSource().observe().first())
    }

    @Test
    fun `Given the JSON of RadioSquare without a version When observed Then it is the first version`() = runTest {
        store("""{"analytics":true,"crashReports":false}""")

        val result = createDataSource().observe().first()

        assertEquals(Answer.Success(SavedConsent(analytics = true, crashReports = false, version = 1)), result)
    }

    @Test
    fun `Given a JSON with a version When observed Then the version is read`() = runTest {
        store("""{"analytics":false,"crashReports":true,"version":3}""")

        val result = createDataSource().observe().first()

        assertEquals(Answer.Success(SavedConsent(analytics = false, crashReports = true, version = 3)), result)
    }

    @Test
    fun `Given a JSON with a key the library does not know When observed Then it is ignored`() = runTest {
        store("""{"analytics":true,"crashReports":true,"theme":"dark"}""")

        val result = createDataSource().observe().first()

        assertEquals(Answer.Success(SavedConsent(analytics = true, crashReports = true, version = 1)), result)
    }

    @Test
    fun `Given text that is not JSON When observed Then there is no answer`() = runTest {
        store("not json")

        assertEquals(Answer.Success(null), createDataSource().observe().first())
    }

    @Test
    fun `Given a JSON that misses a field When observed Then there is no answer`() = runTest {
        store("""{"analytics":true}""")

        assertEquals(Answer.Success(null), createDataSource().observe().first())
    }

    @Test
    fun `Given the key of RadioSquare When read Then it is data_collection_consent`() = runTest {
        createDataSource().save(SavedConsent(analytics = true, crashReports = false, version = 2))

        assertTrue(sharedPreferences.contains(CONSENT_PREFERENCES_KEY))
    }

    @Test
    fun `Given an observer When an answer is saved Then it emits it`() = runTest {
        val dataSource = createDataSource()
        val saved = SavedConsent(analytics = true, crashReports = false, version = 2)

        dataSource.observe().test {
            assertEquals(Answer.Success(null), awaitItem())

            val result = dataSource.save(saved)

            assertEquals(Answer.Success(Unit), result)
            assertEquals(Answer.Success(saved), awaitItem())
        }
    }

    @Test
    fun `Given a saved answer When a new instance is created Then it reads it`() = runTest {
        val saved = SavedConsent(analytics = false, crashReports = true, version = 5)
        createDataSource().save(saved)

        assertEquals(Answer.Success(saved), createDataSource().observe().first())
    }

    @Test
    fun `Given a saved answer of the first version When a new instance is created Then it reads it`() = runTest {
        val saved = SavedConsent(analytics = true, crashReports = true)
        createDataSource().save(saved)

        assertEquals(Answer.Success(saved), createDataSource().observe().first())
    }

    @Test
    fun `Given an answer saved When a second observer starts Then it gets the answer at once`() = runTest {
        val dataSource = createDataSource()
        val saved = SavedConsent(analytics = true, crashReports = true)
        dataSource.save(saved)

        dataSource.observe().test {
            assertEquals(Answer.Success(saved), awaitItem())
        }
    }

    @Test
    fun `Given the preferences fail When an answer is saved Then it fails and nothing changes`() = runTest {
        val preferences: SharedPreferences = mockk()
        every { preferences.getString(any(), any()) } returns null
        every { preferences.edit() } throws IllegalStateException("disk full")
        val dataSource = ConsentLocalDataSourceImpl(sharedPreferences = preferences)

        val result = dataSource.save(SavedConsent(analytics = true, crashReports = true))

        assertTrue(result is Answer.Failure)
        assertEquals(Answer.Success(null), dataSource.observe().first())
    }
}
