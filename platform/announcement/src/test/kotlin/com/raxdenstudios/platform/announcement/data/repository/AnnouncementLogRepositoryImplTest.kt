package com.raxdenstudios.platform.announcement.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.announcement.data.datasource.AnnouncementLogLocalDataSource
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementLog
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

internal class AnnouncementLogRepositoryImplTest {

    private val localDataSource: AnnouncementLogLocalDataSource = mockk()

    private lateinit var repository: AnnouncementLogRepositoryImpl

    private val id = AnnouncementId("new_world_2027_01")
    private val day = LocalDate.of(2027, 1, 15)

    @Before
    fun setUp() {
        coEvery { localDataSource.read() } returns Answer.Success(AnnouncementLog.Empty)
        coEvery { localDataSource.saveBroadcastShown(any(), any()) } returns Answer.Success(Unit)
        repository = AnnouncementLogRepositoryImpl(localDataSource)
    }

    @Test
    fun `Given a stored log When read Then the data source log is returned`() = runTest {
        val log = AnnouncementLog(day, listOf(id))
        coEvery { localDataSource.read() } returns Answer.Success(log)

        assertEquals(Answer.Success(log), repository.read())
    }

    @Test
    fun `Given the data source fails When read Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("prefs"))
        coEvery { localDataSource.read() } returns failure

        assertEquals(failure, repository.read())
    }

    @Test
    fun `Given a broadcast When saved as shown Then it is delegated to the data source`() = runTest {
        val result = repository.saveShown(id, day, AnnouncementOrigin.Broadcast)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) { localDataSource.saveBroadcastShown(id, day) }
    }

    @Test
    fun `Given a broadcast and the data source fails When saved as shown Then the failure is returned`() = runTest {
        val failure = Answer.Failure(Failure.Unknown("prefs"))
        coEvery { localDataSource.saveBroadcastShown(any(), any()) } returns failure

        assertEquals(failure, repository.saveShown(id, day, AnnouncementOrigin.Broadcast))
    }

    @Test
    fun `Given a direct show When saved as shown Then nothing is stored`() = runTest {
        val result = repository.saveShown(id, day, AnnouncementOrigin.Direct)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 0) { localDataSource.saveBroadcastShown(any(), any()) }
    }
}
