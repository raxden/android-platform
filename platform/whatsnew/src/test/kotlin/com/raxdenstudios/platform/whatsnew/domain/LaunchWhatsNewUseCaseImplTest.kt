package com.raxdenstudios.platform.whatsnew.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewResult
import com.raxdenstudios.platform.whatsnew.test.testFailure
import com.raxdenstudios.platform.whatsnew.test.testRelease
import com.raxdenstudios.platform.whatsnew.ui.WhatsNewTracker
import com.raxdenstudios.platform.whatsnew.ui.prompt.WhatsNewPrompt
import com.raxdenstudios.platform.whatsnew.ui.sheet.WhatsNewCloseMethod
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class LaunchWhatsNewUseCaseImplTest {

    private val getPendingWhatsNewUseCase: GetPendingWhatsNewUseCase = mockk()
    private val saveWhatsNewSeenUseCase: SaveWhatsNewSeenUseCase = mockk()
    private val repository: WhatsNewRepository = mockk()
    private val prompt: WhatsNewPrompt = mockk()
    private val tracker: WhatsNewTracker = mockk()

    private val release = testRelease("1.16.0")

    @Before
    fun setUp() {
        coEvery { getPendingWhatsNewUseCase(any()) } returns Answer.Success(release)
        coEvery { repository.getInstalledApp() } returns Answer.Success(installedApp(AppVersion(1, 16, 0)))
        coEvery { prompt.show(any(), any()) } coAnswers {
            secondArg<() -> Unit>().invoke()
            Answer.Success(WhatsNewCloseMethod.BUTTON)
        }
        coEvery { saveWhatsNewSeenUseCase(any()) } returns Answer.Success(Unit)
        every { tracker.shown(any()) } just runs
        every { tracker.closed(any(), any()) } just runs
    }

    private fun TestScope.createUseCase() = LaunchWhatsNewUseCaseImpl(
        getPendingWhatsNewUseCase = getPendingWhatsNewUseCase,
        saveWhatsNewSeenUseCase = saveWhatsNewSeenUseCase,
        repository = repository,
        prompt = prompt,
        tracker = tracker,
        mainDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `Given nothing is pending When invoked Then returns not shown and never prompts or tracks`() = runTest {
        coEvery { getPendingWhatsNewUseCase(any()) } returns Answer.Success(null)

        val result = createUseCase()(LaunchWhatsNewUseCase.Params)

        assertEquals(Answer.Success(WhatsNewResult(isShown = false, version = null)), result)
        coVerify(exactly = 0) { prompt.show(any(), any()) }
        coVerify(exactly = 0) { saveWhatsNewSeenUseCase(any()) }
        confirmVerified(tracker)
    }

    @Test
    fun `Given reading the pending release fails When invoked Then returns that failure`() = runTest {
        coEvery { getPendingWhatsNewUseCase(any()) } returns Answer.Failure(testFailure)

        val result = createUseCase()(LaunchWhatsNewUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { prompt.show(any(), any()) }
        confirmVerified(tracker)
    }

    @Test
    fun `Given a pending release closed with the button When invoked Then returns shown and saves it as seen`() =
        runTest {
            val result = createUseCase()(LaunchWhatsNewUseCase.Params)

            assertEquals(Answer.Success(WhatsNewResult(isShown = true, version = "1.16.0")), result)
            coVerify(exactly = 1) { saveWhatsNewSeenUseCase(SaveWhatsNewSeenUseCase.Params("1.16.0")) }
        }

    @Test
    fun `Given a pending release When invoked Then tracks shown once and then closed with the method`() = runTest {
        createUseCase()(LaunchWhatsNewUseCase.Params)

        coVerifyOrder {
            prompt.show(release, any())
            tracker.shown("1.16.0")
            tracker.closed("1.16.0", WhatsNewCloseMethod.BUTTON)
        }
        verify(exactly = 1) { tracker.shown(any()) }
        verify(exactly = 1) { tracker.closed(any(), any()) }
    }

    @Test
    fun `Given the installed version is newer than the release When invoked Then saves the installed one`() = runTest {
        coEvery { repository.getInstalledApp() } returns Answer.Success(installedApp(AppVersion(1, 16, 1)))

        val result = createUseCase()(LaunchWhatsNewUseCase.Params)

        assertEquals(Answer.Success(WhatsNewResult(isShown = true, version = "1.16.0")), result)
        coVerify(exactly = 1) { saveWhatsNewSeenUseCase(SaveWhatsNewSeenUseCase.Params("1.16.1")) }
    }

    @Test
    fun `Given the prompt fails When invoked Then returns that failure and saves nothing nor tracks closed`() =
        runTest {
            coEvery { prompt.show(any(), any()) } returns Answer.Failure(testFailure)

            val result = createUseCase()(LaunchWhatsNewUseCase.Params)

            assertEquals(Answer.Failure(testFailure), result)
            coVerify(exactly = 0) { saveWhatsNewSeenUseCase(any()) }
            verify(exactly = 0) { tracker.closed(any(), any()) }
        }

    @Test
    fun `Given the prompt fails without calling onShown When invoked Then tracker shown is not sent`() = runTest {
        coEvery { prompt.show(any(), any()) } returns Answer.Failure(testFailure)

        createUseCase()(LaunchWhatsNewUseCase.Params)

        verify(exactly = 0) { tracker.shown(any()) }
    }

    @Test
    fun `Given the prompt returns without calling onShown When invoked Then tracker shown is not sent`() = runTest {
        coEvery { prompt.show(any(), any()) } returns Answer.Success(WhatsNewCloseMethod.BUTTON)

        createUseCase()(LaunchWhatsNewUseCase.Params)

        verify(exactly = 0) { tracker.shown(any()) }
    }

    @Test
    fun `Given the installed version cannot be read When invoked Then returns failure and shows nothing`() = runTest {
        coEvery { repository.getInstalledApp() } returns Answer.Failure(testFailure)

        val result = createUseCase()(LaunchWhatsNewUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { prompt.show(any(), any()) }
        coVerify(exactly = 0) { saveWhatsNewSeenUseCase(any()) }
        confirmVerified(tracker)
    }

    @Test
    fun `Given saving fails after the sheet closed When invoked Then returns that failure`() = runTest {
        coEvery { saveWhatsNewSeenUseCase(any()) } returns Answer.Failure(testFailure)

        val result = createUseCase()(LaunchWhatsNewUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        verify(exactly = 1) { tracker.closed("1.16.0", WhatsNewCloseMethod.BUTTON) }
    }

    @Test
    fun `Given two concurrent invocations When both run Then the sheet is shown only once`() = runTest {
        var saved = false
        coEvery { getPendingWhatsNewUseCase(any()) } coAnswers {
            Answer.Success(if (saved) null else release)
        }
        coEvery { prompt.show(any(), any()) } coAnswers {
            delay(PROMPT_DELAY_MS)
            Answer.Success(WhatsNewCloseMethod.BUTTON)
        }
        coEvery { saveWhatsNewSeenUseCase(any()) } coAnswers {
            saved = true
            Answer.Success(Unit)
        }
        val useCase = createUseCase()

        val results = listOf(
            async { useCase(LaunchWhatsNewUseCase.Params) },
            async { useCase(LaunchWhatsNewUseCase.Params) },
        )
        advanceUntilIdle()

        assertEquals(
            listOf(
                Answer.Success(WhatsNewResult(isShown = true, version = "1.16.0")),
                Answer.Success(WhatsNewResult(isShown = false, version = null)),
            ),
            results.awaitAll(),
        )
        coVerify(exactly = 1) { prompt.show(any(), any()) }
    }

    private fun installedApp(
        version: AppVersion,
    ) = InstalledApp(version = version, isFreshInstall = false)

    private companion object {
        const val PROMPT_DELAY_MS = 100L
    }
}
