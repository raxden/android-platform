package com.raxdenstudios.platform.announcement.data.datasource

import android.content.SharedPreferences
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementLog
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

internal class AnnouncementLogLocalDataSourceImplTest {

    private val sharedPreferences: SharedPreferences = mockk()
    private val editor: SharedPreferences.Editor = mockk(relaxed = true)

    private lateinit var dataSource: AnnouncementLogLocalDataSourceImpl

    private val day = LocalDate.of(2027, 1, 15)
    private val id = AnnouncementId("new_world_2027_01")

    @Before
    fun setUp() {
        every { sharedPreferences.edit() } returns editor
        every { editor.putLong(any(), any()) } returns editor
        every { editor.putString(any(), any()) } returns editor
        every { editor.commit() } returns true
        every { sharedPreferences.contains(any()) } returns false
        every { sharedPreferences.getString(any(), any()) } returns null
        dataSource = AnnouncementLogLocalDataSourceImpl(sharedPreferences)
    }

    private fun storeDay(
        value: LocalDate,
    ) {
        every { sharedPreferences.contains("last_broadcast_day") } returns true
        every { sharedPreferences.getLong("last_broadcast_day", any()) } returns value.toEpochDay()
    }

    private fun storeIds(
        value: String,
    ) {
        every { sharedPreferences.getString("shown_ids", any()) } returns value
    }

    private fun fiftyIds(): List<AnnouncementId> = (1..50).map { index -> AnnouncementId("id_$index") }

    @Test
    fun `Given nothing stored When read Then it is empty`() = runTest {
        assertEquals(Answer.Success(AnnouncementLog.Empty), dataSource.read())
    }

    @Test
    fun `Given a stored day and ids When read Then they are returned`() = runTest {
        storeDay(day)
        storeIds("a,b,c")

        val result = dataSource.read()

        assertEquals(
            Answer.Success(
                AnnouncementLog(
                    lastBroadcastDay = day,
                    shownIds = listOf(AnnouncementId("a"), AnnouncementId("b"), AnnouncementId("c")),
                ),
            ),
            result,
        )
    }

    @Test
    fun `Given a corrupt shown ids value of another type When read Then the ids are empty and the day is kept`() =
        runTest {
            storeDay(day)
            every { sharedPreferences.getString("shown_ids", any()) } throws ClassCastException("not a string")

            assertEquals(Answer.Success(AnnouncementLog(day, emptyList())), dataSource.read())
        }

    @Test
    fun `Given a shown ids value with an invalid id When read Then the ids are empty`() = runTest {
        storeIds("good_id,bad id!")

        assertEquals(Answer.Success(AnnouncementLog.Empty), dataSource.read())
    }

    @Test
    fun `Given a shown ids value with an empty item When read Then the ids are empty`() = runTest {
        storeIds("good_id,,other")

        assertEquals(Answer.Success(AnnouncementLog.Empty), dataSource.read())
    }

    @Test
    fun `Given an empty shown ids value When read Then the ids are empty`() = runTest {
        storeIds("")

        assertEquals(Answer.Success(AnnouncementLog.Empty), dataSource.read())
    }

    @Test
    fun `Given a corrupt day of another type When read Then the day is null and the ids are kept`() = runTest {
        every { sharedPreferences.contains("last_broadcast_day") } returns true
        every { sharedPreferences.getLong("last_broadcast_day", any()) } throws ClassCastException("not a long")
        storeIds("a")

        assertEquals(Answer.Success(AnnouncementLog(null, listOf(AnnouncementId("a")))), dataSource.read())
    }

    @Test
    fun `Given the preferences throw When read Then it is read as empty and never fails`() = runTest {
        every { sharedPreferences.contains(any()) } throws IllegalStateException("boom")
        every { sharedPreferences.getString(any(), any()) } throws IllegalStateException("boom")

        assertEquals(Answer.Success(AnnouncementLog.Empty), dataSource.read())
    }

    @Test
    fun `Given a broadcast shown When saved Then the day and the id are stored with commit`() = runTest {
        val result = dataSource.saveBroadcastShown(id, day)

        assertEquals(Answer.Success(Unit), result)
        verify(exactly = 1) { editor.putLong("last_broadcast_day", day.toEpochDay()) }
        verify(exactly = 1) { editor.putString("shown_ids", "new_world_2027_01") }
        verify(exactly = 1) { editor.commit() }
        verify(exactly = 0) { editor.apply() }
    }

    @Test
    fun `Given stored ids When another is saved Then it is appended at the end`() = runTest {
        storeIds("a,b")

        dataSource.saveBroadcastShown(id, day)

        verify(exactly = 1) { editor.putString("shown_ids", "a,b,new_world_2027_01") }
    }

    @Test
    fun `Given 50 ids When one more is saved Then the oldest is dropped`() = runTest {
        storeIds(fiftyIds().joinToString(",") { it.value })

        dataSource.saveBroadcastShown(id, day)

        val expected = (fiftyIds().drop(1) + id).joinToString(",") { it.value }
        verify(exactly = 1) { editor.putString("shown_ids", expected) }
    }

    @Test
    fun `Given a stored id When it is saved again Then it moves to the end without duplicates`() = runTest {
        storeIds("new_world_2027_01,b,c")

        dataSource.saveBroadcastShown(id, day)

        verify(exactly = 1) { editor.putString("shown_ids", "b,c,new_world_2027_01") }
    }

    @Test
    fun `Given a corrupt shown ids value When a broadcast is saved Then only the new id is stored`() = runTest {
        storeIds("bad id!")

        dataSource.saveBroadcastShown(id, day)

        verify(exactly = 1) { editor.putString("shown_ids", "new_world_2027_01") }
    }

    @Test
    fun `Given the commit fails When saved Then fails with Unknown`() = runTest {
        every { editor.commit() } returns false

        val failure = (dataSource.saveBroadcastShown(id, day) as Answer.Failure).value as Failure.Unknown

        assertTrue(failure.message.startsWith("Error saving an announcement shown"))
        assertTrue(failure.cause is IllegalStateException)
        assertEquals("SharedPreferences commit returned false", failure.cause?.message)
    }

    @Test
    fun `Given the editor throws When saved Then fails with Unknown`() = runTest {
        every { sharedPreferences.edit() } throws IllegalStateException("boom")

        assertTrue((dataSource.saveBroadcastShown(id, day) as Answer.Failure).value is Failure.Unknown)
    }
}
