package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.SharedPreferences
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.test.POLICY_PREFERENCES_KEY
import com.raxdenstudios.platform.consent.test.newSharedPreferences
import io.mockk.every
import io.mockk.mockk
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
internal class ConsentPolicyLocalDataSourceImplTest {

    private lateinit var sharedPreferences: SharedPreferences

    private val policy = ConsentPolicy(mode = ConsentMode.OFF, extraCountries = setOf("BR", "CA"), version = 4)

    @Before
    fun setUp() {
        sharedPreferences = newSharedPreferences()
    }

    private fun createDataSource() = ConsentPolicyLocalDataSourceImpl(sharedPreferences = sharedPreferences)

    @Test
    fun `Given nothing saved When the policy is read Then it is the default one and nobody is asked`() = runTest {
        assertEquals(Answer.Success(ConsentPolicy()), createDataSource().get())
        assertEquals(ConsentMode.OFF, (createDataSource().get() as Answer.Success).value.mode)
    }

    @Test
    fun `Given garbage saved When the policy is read Then it is the default one`() = runTest {
        sharedPreferences.edit().putString(POLICY_PREFERENCES_KEY, "not json").commit()

        assertEquals(Answer.Success(ConsentPolicy()), createDataSource().get())
    }

    @Test
    fun `Given JSON of another shape saved When the policy is read Then it is the default one`() = runTest {
        sharedPreferences.edit().putString(POLICY_PREFERENCES_KEY, """{"mode":"SOMETIMES"}""").commit()

        assertEquals(Answer.Success(ConsentPolicy()), createDataSource().get())
    }

    @Test
    fun `Given a policy saved before showOnLaunch existed When read Then the launch is the first one`() = runTest {
        sharedPreferences.edit().putString(POLICY_PREFERENCES_KEY, """{"mode":"OFF","version":3}""").commit()

        assertEquals(
            Answer.Success(ConsentPolicy(mode = ConsentMode.OFF, version = 3, showOnLaunch = 1)),
            createDataSource().get(),
        )
    }

    @Test
    fun `Given a policy with a launch When saved Then a new instance reads the launch`() = runTest {
        createDataSource().save(policy.copy(showOnLaunch = 6))

        assertEquals(Answer.Success(policy.copy(showOnLaunch = 6)), createDataSource().get())
    }

    @Test
    fun `Given a policy saved before the defaults existed When read Then the options are all on`() = runTest {
        sharedPreferences.edit().putString(POLICY_PREFERENCES_KEY, """{"mode":"OFF","version":3}""").commit()

        val policy = (createDataSource().get() as Answer.Success).value

        assertEquals(ConsentOptions(), policy.options)
    }

    @Test
    fun `Given a policy with a switch off When saved Then a new instance reads it`() = runTest {
        val saved = policy.copy(options = ConsentOptions(canChooseSeparately = false, isAnalyticsOn = false))
        createDataSource().save(saved)

        assertEquals(Answer.Success(saved), createDataSource().get())
    }

    @Test
    fun `Given a policy When it is saved Then the same instance keeps answering what it loaded`() = runTest {
        val dataSource = createDataSource()

        val result = dataSource.save(policy)

        assertEquals(Answer.Success(Unit), result)
        assertEquals(Answer.Success(ConsentPolicy()), dataSource.get())
    }

    @Test
    fun `Given a saved policy When a new instance is created Then it answers the saved one`() = runTest {
        createDataSource().save(policy)

        assertEquals(Answer.Success(policy), createDataSource().get())
    }

    @Test
    fun `Given a default policy saved When a new instance is created Then it answers the default one`() = runTest {
        createDataSource().save(ConsentPolicy())

        assertEquals(Answer.Success(ConsentPolicy()), createDataSource().get())
    }

    @Test
    fun `Given the default policy When it is saved Then the stored text has every field`() = runTest {
        createDataSource().save(ConsentPolicy())

        val stored = sharedPreferences.getString(POLICY_PREFERENCES_KEY, null).orEmpty()

        listOf(
            "\"mode\":\"OFF\"",
            "\"extraCountries\":[]",
            "\"version\":1",
            "\"showOnLaunch\":1",
            "\"options\":{",
            "\"canChooseSeparately\":true",
            "\"isAnalyticsOn\":true",
            "\"isCrashReportsOn\":true",
        ).forEach { field -> assertTrue("$field in $stored", stored.contains(field)) }
    }

    @Test
    fun `Given a policy saved twice When a new instance is created Then it answers the last one`() = runTest {
        val dataSource = createDataSource()
        dataSource.save(policy)
        dataSource.save(policy.copy(version = 9))

        assertEquals(Answer.Success(policy.copy(version = 9)), createDataSource().get())
    }

    @Test
    fun `Given the preferences fail When the policy is saved Then it fails`() = runTest {
        val preferences: SharedPreferences = mockk()
        every { preferences.getString(any(), any()) } returns null
        every { preferences.edit() } throws IllegalStateException("disk full")
        val dataSource = ConsentPolicyLocalDataSourceImpl(sharedPreferences = preferences)

        assertTrue(dataSource.save(policy) is Answer.Failure)
        assertEquals(Answer.Success(ConsentPolicy()), dataSource.get())
    }
}
