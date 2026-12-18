package com.raxdenstudios.platform.whatsnew.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalog
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewRelease
import com.raxdenstudios.platform.whatsnew.test.testFailure
import com.raxdenstudios.platform.whatsnew.test.testRelease
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class GetPendingWhatsNewUseCaseImplTest {

    private val repository: WhatsNewRepository = mockk()

    private val release = testRelease("1.16.0")
    private var enabled = true
    private var isEnabledCalls = 0
    private var isEnabledError: Throwable? = null

    private fun useCase(
        releases: List<WhatsNewRelease> = listOf(release),
    ) = GetPendingWhatsNewUseCaseImpl(
        repository = repository,
        catalog = object : WhatsNewCatalog {
            override val releases: List<WhatsNewRelease> = releases
        },
        isEnabled = {
            isEnabledCalls++
            isEnabledError?.let { throw it }
            enabled
        },
    )

    @Before
    fun setUp() {
        coEvery { repository.saveLastSeen(any()) } returns Answer.Success(Unit)
    }

    private fun givenState(
        installed: AppVersion,
        lastSeen: AppVersion?,
        fresh: Boolean,
    ) {
        coEvery { repository.getInstalledApp() } returns Answer.Success(InstalledApp(installed, fresh))
        coEvery { repository.getLastSeen() } returns Answer.Success(lastSeen)
    }

    @Test
    fun `Given a fresh install When invoked Then returns null and saves the installed version`() = runTest {
        givenState(AppVersion(1, 16, 0), lastSeen = null, fresh = true)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Success(null), result)
        coVerify { repository.saveLastSeen(AppVersion(1, 16, 0)) }
        assertEquals(0, isEnabledCalls)
    }

    @Test
    fun `Given an update from a version never saved When invoked Then returns the release and saves nothing`() =
        runTest {
            givenState(AppVersion(1, 16, 0), lastSeen = null, fresh = false)

            val result = useCase()(GetPendingWhatsNewUseCase.Params)

            assertEquals(Answer.Success(release), result)
            coVerify(exactly = 0) { repository.saveLastSeen(any()) }
        }

    @Test
    fun `Given a patch update over a seen version When invoked Then returns the release and saves nothing`() = runTest {
        givenState(AppVersion(1, 16, 1), lastSeen = AppVersion(1, 15, 0), fresh = false)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Success(release), result)
        coVerify(exactly = 0) { repository.saveLastSeen(any()) }
    }

    @Test
    fun `Given the release already seen and a newer patch When invoked Then returns null and saves the installed`() =
        runTest {
            givenState(AppVersion(1, 16, 1), lastSeen = AppVersion(1, 16, 0), fresh = false)

            val result = useCase()(GetPendingWhatsNewUseCase.Params)

            assertEquals(Answer.Success(null), result)
            coVerify { repository.saveLastSeen(AppVersion(1, 16, 1)) }
            assertEquals(0, isEnabledCalls)
        }

    @Test
    fun `Given the sheet turned off When invoked Then returns null and saves the installed version`() = runTest {
        enabled = false
        givenState(AppVersion(1, 16, 0), lastSeen = AppVersion(1, 15, 0), fresh = false)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Success(null), result)
        coVerify { repository.saveLastSeen(AppVersion(1, 16, 0)) }
        assertEquals(1, isEnabledCalls)
    }

    @Test
    fun `Given the installed version already saved When invoked Then returns null and saves nothing`() = runTest {
        givenState(AppVersion(1, 16, 0), lastSeen = AppVersion(1, 16, 0), fresh = false)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Success(null), result)
        coVerify(exactly = 0) { repository.saveLastSeen(any()) }
        assertEquals(0, isEnabledCalls)
    }

    @Test
    fun `Given the installed read fails When invoked Then returns Failure and saves nothing`() = runTest {
        coEvery { repository.getInstalledApp() } returns Answer.Failure(testFailure)
        coEvery { repository.getLastSeen() } returns Answer.Success(null)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.saveLastSeen(any()) }
    }

    @Test
    fun `Given the last seen read fails When invoked Then returns Failure and saves nothing`() = runTest {
        coEvery { repository.getInstalledApp() } returns Answer.Success(InstalledApp(AppVersion(1, 16, 0), false))
        coEvery { repository.getLastSeen() } returns Answer.Failure(testFailure)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.saveLastSeen(any()) }
    }

    @Test
    fun `Given no release in range When invoked Then saves the installed version without reading the switch`() =
        runTest {
            givenState(AppVersion(1, 17, 0), lastSeen = AppVersion(1, 16, 0), fresh = false)

            val result = useCase()(GetPendingWhatsNewUseCase.Params)

            assertEquals(Answer.Success(null), result)
            coVerify { repository.saveLastSeen(AppVersion(1, 17, 0)) }
            assertEquals(0, isEnabledCalls)
        }

    @Test
    fun `Given a downgrade When invoked Then returns null and saves the installed version`() = runTest {
        givenState(AppVersion(1, 15, 0), lastSeen = AppVersion(1, 16, 0), fresh = false)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Success(null), result)
        coVerify { repository.saveLastSeen(AppVersion(1, 15, 0)) }
    }

    @Test
    fun `Given the switch throws When invoked Then returns Failure and saves nothing`() = runTest {
        isEnabledError = IllegalStateException("boom")
        givenState(AppVersion(1, 16, 0), lastSeen = AppVersion(1, 15, 0), fresh = false)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertTrue(result is Answer.Failure && result.value is Failure.Unknown)
        coVerify(exactly = 0) { repository.saveLastSeen(any()) }
    }

    @Test
    fun `Given saving fails When nothing has to be shown Then returns that Failure`() = runTest {
        givenState(AppVersion(1, 16, 0), lastSeen = null, fresh = true)
        coEvery { repository.saveLastSeen(any()) } returns Answer.Failure(testFailure)

        val result = useCase()(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
    }

    @Test
    fun `Given several releases in range When invoked Then returns the newest one`() = runTest {
        givenState(AppVersion(1, 17, 0), lastSeen = AppVersion(1, 14, 0), fresh = false)
        val newest = testRelease("1.16.0")

        val result = useCase(listOf(testRelease("1.15.0"), newest))(GetPendingWhatsNewUseCase.Params)

        assertEquals(Answer.Success(newest), result)
    }
}
