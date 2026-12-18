package com.raxdenstudios.platform.whatsnew.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.whatsnew.data.datasource.local.InstalledAppLocalDataSource
import com.raxdenstudios.platform.whatsnew.data.datasource.local.WhatsNewLocalDataSource
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import com.raxdenstudios.platform.whatsnew.test.testFailure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class WhatsNewRepositoryImplTest {

    private val whatsNewLocalDataSource: WhatsNewLocalDataSource = mockk()
    private val installedAppLocalDataSource: InstalledAppLocalDataSource = mockk()

    private val repository = WhatsNewRepositoryImpl(
        whatsNewLocalDataSource = whatsNewLocalDataSource,
        installedAppLocalDataSource = installedAppLocalDataSource,
    )

    @Test
    fun `Given a saved version When last seen is read Then returns the data source answer`() = runTest {
        coEvery { whatsNewLocalDataSource.getLastSeen() } returns Answer.Success(AppVersion(1, 15, 0))

        val result = repository.getLastSeen()

        assertEquals(Answer.Success<AppVersion?>(AppVersion(1, 15, 0)), result)
    }

    @Test
    fun `Given a version When it is saved Then delegates to the data source and returns its answer`() = runTest {
        coEvery { whatsNewLocalDataSource.saveLastSeen(any()) } returns Answer.Failure(testFailure)

        val result = repository.saveLastSeen(AppVersion(1, 16, 0))

        assertEquals(Answer.Failure(testFailure), result)
        coVerify { whatsNewLocalDataSource.saveLastSeen(AppVersion(1, 16, 0)) }
    }

    @Test
    fun `Given an installed app When it is read Then returns the data source answer`() = runTest {
        val installedApp = InstalledApp(AppVersion(1, 16, 0), isFreshInstall = false)
        coEvery { installedAppLocalDataSource.get() } returns Answer.Success(installedApp)

        val result = repository.getInstalledApp()

        assertEquals(Answer.Success(installedApp), result)
    }
}
