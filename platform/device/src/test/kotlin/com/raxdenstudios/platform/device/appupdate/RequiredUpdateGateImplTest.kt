package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.model.AppUpdateRequirement
import com.raxdenstudios.platform.device.domain.usecase.GetAppUpdateRequirementUseCase
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateLaunchResult
import com.raxdenstudios.platform.device.inapp.InAppUpdateState
import com.raxdenstudios.platform.device.inapp.InAppUpdateTracker
import com.raxdenstudios.platform.device.inapp.InAppUpdateType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class RequiredUpdateGateImplTest {

    private val required = AppUpdateRequirement.Required(installedVersionCode = 1, minVersionCode = 5)
    private val optional = AppUpdateRequirement.Optional(installedVersionCode = 1, recommendedVersionCode = 5)

    private val resumed = MutableStateFlow<ComponentActivity?>(null)
    private val state = MutableStateFlow<InAppUpdateState>(InAppUpdateState.Idle)
    private val firstActivity: ComponentActivity = mockk()
    private val secondActivity: ComponentActivity = mockk()
    private val onUpdateClick = slot<() -> Unit>()
    private var isPromptCancelled = false

    private val getAppUpdateRequirementUseCase: GetAppUpdateRequirementUseCase = mockk()
    private val inAppUpdate: InAppUpdate = mockk {
        every { state } returns this@RequiredUpdateGateImplTest.state
        coEvery { launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.Started)
        coEvery { completeUpdate() } returns Answer.Success(Unit)
        every { openStoreListing() } returns Answer.Success(Unit)
    }
    private val activities: AppUpdateActivities = mockk {
        every { observeResumed() } returns resumed.filterNotNull()
        every { hasResumed() } answers { resumed.value != null }
        coEvery { awaitResumed() } coAnswers { resumed.filterNotNull().first() }
    }
    private val prompt: RequiredUpdatePrompt = mockk {
        coEvery { show(capture(onUpdateClick)) } coAnswers {
            try {
                awaitCancellation()
            } finally {
                isPromptCancelled = true
            }
        }
    }
    private val tracker: InAppUpdateTracker = mockk(relaxed = true)
    private val gate = RequiredUpdateGateImpl(
        getAppUpdateRequirementUseCase = getAppUpdateRequirementUseCase,
        inAppUpdate = inAppUpdate,
        activities = activities,
        prompt = prompt,
        tracker = tracker,
    )

    init {
        resumed.value = firstActivity
        coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Success(required)
    }

    @Test
    fun `Given a required update When block starts Then shown is tracked once with both version codes`() = runTest {
        val result = startBlocking()

        verify(exactly = 1) { tracker.requiredShown(1, 5) }
        assertThat(result.isCompleted).isFalse()
    }

    @Test
    fun `Given an activity on screen When block starts Then IMMEDIATE is launched once and not on a second resume`() =
        runTest {
            startBlocking()
            coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.IMMEDIATE) }

            resumed.value = secondActivity
            runCurrent()

            coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.IMMEDIATE) }
        }

    @Test
    fun `Given no activity on screen When block starts Then IMMEDIATE waits for one`() = runTest {
        resumed.value = null

        startBlocking()
        coVerify(exactly = 0) { inAppUpdate.launch(any()) }

        resumed.value = firstActivity
        runCurrent()

        coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.IMMEDIATE) }
    }

    @Test
    fun `Given Play returns NotAvailable When block starts Then the store is not opened by itself`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.NotAvailable)

        startBlocking()

        coVerify(exactly = 1) { inAppUpdate.launch(any()) }
        verify(exactly = 0) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given Play returns NotAllowed When block starts Then the store is not opened by itself`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.NotAllowed)

        startBlocking()

        verify(exactly = 0) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given Play fails When block starts Then the store is not opened by itself`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Failure(Failure.Unknown("play"))

        startBlocking()

        verify(exactly = 0) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given the screen is shown When Update is clicked Then it tracks the click and launches IMMEDIATE again`() =
        runTest {
            startBlocking()

            click()

            verify(exactly = 1) { tracker.requiredClicked() }
            coVerify(exactly = 2) { inAppUpdate.launch(InAppUpdateType.IMMEDIATE) }
            verify(exactly = 0) { inAppUpdate.openStoreListing() }
        }

    @Test
    fun `Given Play returns NotAvailable When Update is clicked Then the store is opened`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.NotAvailable)
        startBlocking()

        click()

        verify(exactly = 1) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given Play returns NotAllowed When Update is clicked Then the store is opened`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.NotAllowed)
        startBlocking()

        click()

        verify(exactly = 1) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given the launch fails When Update is clicked Then the store is opened`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Failure(Failure.Unknown("play"))
        startBlocking()

        click()

        verify(exactly = 1) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given the store cannot be opened When Update is clicked Then the screen stays`() = runTest {
        coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.NotAvailable)
        every { inAppUpdate.openStoreListing() } returns Answer.Failure(Failure.Unknown("store"))
        val result = startBlocking()

        click()

        assertThat(result.isCompleted).isFalse()
    }

    @Test
    fun `Given Play starts the flow When Update is clicked Then the store is not opened`() = runTest {
        startBlocking()

        click()

        verify(exactly = 0) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given a flow already in progress without a download When Update is clicked Then the store is not opened`() =
        runTest {
            coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.AlreadyInProgress)
            startBlocking()

            click()

            verify(exactly = 0) { inAppUpdate.openStoreListing() }
            coVerify(exactly = 0) { inAppUpdate.completeUpdate() }
        }

    @Test
    fun `Given the update is downloaded When block starts Then it is installed instead of launching Play`() = runTest {
        state.value = InAppUpdateState.Downloaded

        startBlocking()

        coVerify(exactly = 1) { inAppUpdate.completeUpdate() }
        coVerify(exactly = 0) { inAppUpdate.launch(any()) }
        verify(exactly = 0) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given Play says in progress and the download is ready When block starts Then it is installed`() = runTest {
        coEvery { inAppUpdate.launch(any()) } coAnswers {
            state.value = InAppUpdateState.Downloaded
            Answer.Success(InAppUpdateLaunchResult.AlreadyInProgress)
        }

        startBlocking()

        coVerify(exactly = 1) { inAppUpdate.completeUpdate() }
    }

    @Test
    fun `Given the install fails When Update is clicked Then the store is opened`() = runTest {
        state.value = InAppUpdateState.Downloaded
        coEvery { inAppUpdate.completeUpdate() } returns Answer.Failure(Failure.Unknown("install"))
        startBlocking()
        verify(exactly = 0) { inAppUpdate.openStoreListing() }

        click()

        coVerify(exactly = 2) { inAppUpdate.completeUpdate() }
        verify(exactly = 1) { inAppUpdate.openStoreListing() }
    }

    @Test
    fun `Given the policy is still Required When the app resumes Then it keeps blocking`() = runTest {
        val result = startBlocking()

        resumed.value = secondActivity
        runCurrent()

        coVerify(exactly = 1) { getAppUpdateRequirementUseCase(any()) }
        assertThat(result.isCompleted).isFalse()
        assertThat(isPromptCancelled).isFalse()
    }

    @Test
    fun `Given no activity on screen When block starts and then one resumes Then the policy is read on that resume`() =
        runTest {
            resumed.value = null
            coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Success(AppUpdateRequirement.None)
            val result = startBlocking()
            coVerify(exactly = 0) { getAppUpdateRequirementUseCase(any()) }

            resumed.value = firstActivity
            runCurrent()

            assertThat(result.await()).isEqualTo(Answer.Success(AppUpdateRequirement.None))
            coVerify(exactly = 1) { getAppUpdateRequirementUseCase(any()) }
        }

    @Test
    fun `Given the policy cannot be read When the app resumes Then it keeps blocking`() = runTest {
        coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Failure(Failure.Unknown("policy"))
        val result = startBlocking()

        resumed.value = secondActivity
        runCurrent()

        coVerify(exactly = 1) { getAppUpdateRequirementUseCase(any()) }
        assertThat(result.isCompleted).isFalse()
        assertThat(isPromptCancelled).isFalse()
    }

    @Test
    fun `Given the policy is None When the app resumes Then it returns None and the screen is cancelled`() = runTest {
        val result = startBlocking()
        coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Success(AppUpdateRequirement.None)

        resumed.value = secondActivity
        runCurrent()

        assertThat(result.await()).isEqualTo(Answer.Success(AppUpdateRequirement.None))
        assertThat(isPromptCancelled).isTrue()
    }

    @Test
    fun `Given the policy is Optional When the app resumes Then it returns Optional and the screen is cancelled`() =
        runTest {
            val result = startBlocking()
            coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Success(optional)

            resumed.value = secondActivity
            runCurrent()

            assertThat(result.await()).isEqualTo(Answer.Success(optional))
            assertThat(isPromptCancelled).isTrue()
        }

    @Test
    fun `Given the policy fails and then is lifted When the app resumes twice Then it returns the new requirement`() =
        runTest {
            val result = startBlocking()
            coEvery { getAppUpdateRequirementUseCase(any()) } returnsMany listOf(
                Answer.Failure(Failure.Unknown("policy")),
                Answer.Success(AppUpdateRequirement.None),
            )

            resumed.value = secondActivity
            runCurrent()
            assertThat(result.isCompleted).isFalse()
            resumed.value = firstActivity
            runCurrent()

            assertThat(result.await()).isEqualTo(Answer.Success(AppUpdateRequirement.None))
        }

    @Test
    fun `Given the screen cannot be shown When block starts Then the failure is returned`() = runTest {
        val failure = Failure.Unknown("prompt")
        coEvery { prompt.show(any()) } returns Answer.Failure(failure)

        val result = startBlocking()

        assertThat(result.await()).isEqualTo(Answer.Failure(failure))
    }

    private fun TestScope.startBlocking(): Deferred<Answer<AppUpdateRequirement, Failure>> {
        val result = backgroundScope.async { gate.block(required) }
        runCurrent()
        return result
    }

    private fun TestScope.click() {
        onUpdateClick.captured()
        runCurrent()
    }
}
