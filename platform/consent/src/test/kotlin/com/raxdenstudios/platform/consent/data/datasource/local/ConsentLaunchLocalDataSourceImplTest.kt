package com.raxdenstudios.platform.consent.data.datasource.local

import android.content.SharedPreferences
import com.raxdenstudios.commons.core.Answer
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
internal class ConsentLaunchLocalDataSourceImplTest {

    private lateinit var sharedPreferences: SharedPreferences

    @Before
    fun setUp() {
        sharedPreferences = newSharedPreferences()
    }

    private fun createDataSource() = ConsentLaunchLocalDataSourceImpl(sharedPreferences = sharedPreferences)

    @Test
    fun `Given nothing counted When the number is read Then it is the first launch`() = runTest {
        assertEquals(Answer.Success(1), createDataSource().getNumber())
    }

    @Test
    fun `Given four launches counted When the number is read Then it is the fifth`() = runTest {
        sharedPreferences.edit().putInt("consent_launch_count", 4).commit()

        assertEquals(Answer.Success(5), createDataSource().getNumber())
    }

    @Test
    fun `Given a launch When it is registered Then the number of this process does not change`() = runTest {
        val dataSource = createDataSource()

        val result = dataSource.register()

        assertEquals(Answer.Success(Unit), result)
        assertEquals(Answer.Success(1), dataSource.getNumber())
    }

    @Test
    fun `Given a launch registered When a new instance is created Then it is the next launch`() = runTest {
        createDataSource().register()

        assertEquals(Answer.Success(2), createDataSource().getNumber())
    }

    @Test
    fun `Given a launch registered twice in a process When a new instance is created Then it counts once`() = runTest {
        val dataSource = createDataSource()
        dataSource.register()
        dataSource.register()

        assertEquals(Answer.Success(2), createDataSource().getNumber())
    }

    @Test
    fun `Given a process that does not register When a new instance is created Then the number is the same`() =
        runTest {
            createDataSource().getNumber()

            assertEquals(Answer.Success(1), createDataSource().getNumber())
        }

    @Test
    fun `Given three processes that register When the next one starts Then it is the fourth launch`() = runTest {
        repeat(3) { createDataSource().register() }

        assertEquals(Answer.Success(4), createDataSource().getNumber())
    }

    @Test
    fun `Given the preferences fail When a launch is registered Then it fails`() = runTest {
        val preferences: SharedPreferences = mockk()
        every { preferences.getInt(any(), any()) } returns 0
        every { preferences.edit() } throws IllegalStateException("disk full")

        val result = ConsentLaunchLocalDataSourceImpl(sharedPreferences = preferences).register()

        assertTrue(result is Answer.Failure)
    }

    @Test
    fun `Given the preferences cannot be read When the number is read Then it fails`() = runTest {
        val preferences: SharedPreferences = mockk()
        every { preferences.getInt(any(), any()) } throws IllegalStateException("corrupt")

        val result = ConsentLaunchLocalDataSourceImpl(sharedPreferences = preferences).getNumber()

        assertTrue(result is Answer.Failure)
    }
}
