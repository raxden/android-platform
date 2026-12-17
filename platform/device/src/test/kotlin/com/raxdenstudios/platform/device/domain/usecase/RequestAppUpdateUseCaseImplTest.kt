package com.raxdenstudios.platform.device.domain.usecase

import androidx.activity.ComponentActivity
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.appupdate.AppUpdateActivities
import com.raxdenstudios.platform.device.appupdate.DownloadedUpdatePrompt
import com.raxdenstudios.platform.device.appupdate.RequiredUpdateGate
import com.raxdenstudios.platform.device.domain.model.AppUpdateRequirement
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateLaunchResult
import com.raxdenstudios.platform.device.inapp.InAppUpdateType
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class RequestAppUpdateUseCaseImplTest {

    private val params = RequestAppUpdateUseCase.Params
    private val required = AppUpdateRequirement.Required(installedVersionCode = 1, minVersionCode = 5)
    private val optional = AppUpdateRequirement.Optional(installedVersionCode = 1, recommendedVersionCode = 5)
    private val success = Answer.Success(Unit)

    private val testDispatcher = StandardTestDispatcher()
    private val getAppUpdateRequirementUseCase: GetAppUpdateRequirementUseCase = mockk()
    private val requiredUpdateGate: RequiredUpdateGate = mockk()
    private val downloadedUpdatePrompt: DownloadedUpdatePrompt = mockk {
        every { start() } just Runs
        every { stop() } just Runs
    }
    private val inAppUpdate: InAppUpdate = mockk()
    private val activities: AppUpdateActivities = mockk()
    private val resumedActivity = CompletableDeferred<ComponentActivity>()
    private val useCase = RequestAppUpdateUseCaseImpl(
        getAppUpdateRequirementUseCase = getAppUpdateRequirementUseCase,
        requiredUpdateGate = requiredUpdateGate,
        downloadedUpdatePrompt = downloadedUpdatePrompt,
        inAppUpdate = inAppUpdate,
        activities = activities,
        mainDispatcher = testDispatcher,
    )

    init {
        coEvery { activities.awaitResumed() } coAnswers { resumedActivity.await() }
        coEvery { inAppUpdate.launch(any()) } returns Answer.Success(InAppUpdateLaunchResult.Started)
    }

    @Test
    fun `Given no update is needed When invoked Then returns Success and only waits for downloads`() =
        runTest(testDispatcher) {
            givenRequirement(AppUpdateRequirement.None)

            assertThat(useCase(params)).isEqualTo(success)

            verify(exactly = 1) { downloadedUpdatePrompt.start() }
            verify(exactly = 0) { downloadedUpdatePrompt.stop() }
            coVerify(exactly = 0) { inAppUpdate.launch(any()) }
            coVerify(exactly = 0) { requiredUpdateGate.block(any()) }
            coVerify(exactly = 0) { activities.awaitResumed() }
        }

    @Test
    fun `Given an optional update When invoked several times Then FLEXIBLE is launched once`() =
        runTest(testDispatcher) {
            givenRequirement(optional)
            resumedActivity.complete(mockk())

            repeat(3) { assertThat(useCase(params)).isEqualTo(success) }

            coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.FLEXIBLE) }
            verify(exactly = 3) { downloadedUpdatePrompt.start() }
        }

    @Test
    fun `Given an optional update and no activity When invoked Then waits for a resumed one before launching`() =
        runTest(testDispatcher) {
            givenRequirement(optional)

            val call = async { useCase(params) }
            runCurrent()

            assertThat(call.isCompleted).isFalse()
            coVerify(exactly = 0) { inAppUpdate.launch(any()) }

            resumedActivity.complete(mockk())
            runCurrent()

            assertThat(call.await()).isEqualTo(success)
            coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.FLEXIBLE) }
        }

    @Test
    fun `Given an optional update When Play fails to launch Then returns Success`() = runTest(testDispatcher) {
        givenRequirement(optional)
        resumedActivity.complete(mockk())
        coEvery { inAppUpdate.launch(any()) } returns Answer.Failure(Failure.Unknown("play"))

        assertThat(useCase(params)).isEqualTo(success)
        assertThat(useCase(params)).isEqualTo(success)

        coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.FLEXIBLE) }
    }

    @Test
    fun `Given a required update When the gate lifts it to None Then stops the prompt and returns Success`() =
        runTest(testDispatcher) {
            givenRequirement(required)
            val gateEnds = CompletableDeferred<Answer<AppUpdateRequirement, Failure>>()
            coEvery { requiredUpdateGate.block(required) } coAnswers { gateEnds.await() }

            val call = async { useCase(params) }
            runCurrent()

            verify(exactly = 1) { downloadedUpdatePrompt.stop() }
            coVerify(exactly = 1) { requiredUpdateGate.block(required) }
            assertThat(call.isCompleted).isFalse()
            verify(exactly = 0) { downloadedUpdatePrompt.start() }

            gateEnds.complete(Answer.Success(AppUpdateRequirement.None))
            runCurrent()

            assertThat(call.await()).isEqualTo(success)
            verify(exactly = 1) { downloadedUpdatePrompt.start() }
            coVerify(exactly = 0) { inAppUpdate.launch(any()) }
        }

    @Test
    fun `Given a required update When the gate lifts it to Optional Then offers the optional update`() =
        runTest(testDispatcher) {
            givenRequirement(required)
            resumedActivity.complete(mockk())
            coEvery { requiredUpdateGate.block(required) } returns Answer.Success(optional)

            assertThat(useCase(params)).isEqualTo(success)

            coVerify(exactly = 1) { inAppUpdate.launch(InAppUpdateType.FLEXIBLE) }
            verify(exactly = 1) { downloadedUpdatePrompt.start() }
        }

    @Test
    fun `Given a required update When the gate fails Then the failure is returned`() = runTest(testDispatcher) {
        val failure = Failure.Unknown("gate")
        givenRequirement(required)
        coEvery { requiredUpdateGate.block(required) } returns Answer.Failure(failure)

        assertThat(useCase(params)).isEqualTo(Answer.Failure(failure))

        verify(exactly = 0) { downloadedUpdatePrompt.start() }
        coVerify(exactly = 0) { inAppUpdate.launch(any()) }
    }

    @Test
    fun `Given the policy cannot be read When invoked Then the failure is returned and nothing is shown`() =
        runTest(testDispatcher) {
            val failure = Failure.Unknown("policy")
            coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Failure(failure)

            assertThat(useCase(params)).isEqualTo(Answer.Failure(failure))

            verify(exactly = 0) { downloadedUpdatePrompt.start() }
            verify(exactly = 0) { downloadedUpdatePrompt.stop() }
            coVerify(exactly = 0) { requiredUpdateGate.block(any()) }
        }

    @Test
    fun `Given two simultaneous calls When the first is in the gate Then the second waits for it to end`() =
        runTest(testDispatcher) {
            val gateEnds = CompletableDeferred<Answer<AppUpdateRequirement, Failure>>()
            coEvery { getAppUpdateRequirementUseCase(any()) } returnsMany listOf(
                Answer.Success(required),
                Answer.Success(AppUpdateRequirement.None),
            )
            coEvery { requiredUpdateGate.block(required) } coAnswers { gateEnds.await() }

            val first = async { useCase(params) }
            runCurrent()
            val second = async { useCase(params) }
            runCurrent()

            coVerify(exactly = 1) { getAppUpdateRequirementUseCase(any()) }
            coVerify(exactly = 1) { requiredUpdateGate.block(any()) }
            assertThat(second.isCompleted).isFalse()

            gateEnds.complete(Answer.Success(AppUpdateRequirement.None))
            runCurrent()

            assertThat(first.await()).isEqualTo(success)
            assertThat(second.await()).isEqualTo(success)
            coVerify(exactly = 2) { getAppUpdateRequirementUseCase(any()) }
            coVerify(exactly = 1) { requiredUpdateGate.block(any()) }
        }

    @Test
    fun `Given two simultaneous calls When the first is cancelled Then the second goes on`() = runTest(testDispatcher) {
        coEvery { getAppUpdateRequirementUseCase(any()) } returnsMany listOf(
            Answer.Success(required),
            Answer.Success(AppUpdateRequirement.None),
        )
        coEvery { requiredUpdateGate.block(required) } coAnswers { awaitCancellationAnswer() }

        val first = launch { useCase(params) }
        runCurrent()
        val second = async { useCase(params) }
        runCurrent()
        assertThat(second.isCompleted).isFalse()

        first.cancel()
        runCurrent()

        assertThat(second.await()).isEqualTo(success)
        coVerify(exactly = 2) { getAppUpdateRequirementUseCase(any()) }
    }

    private suspend fun awaitCancellationAnswer(): Answer<AppUpdateRequirement, Failure> =
        CompletableDeferred<Answer<AppUpdateRequirement, Failure>>().await()

    private fun givenRequirement(
        requirement: AppUpdateRequirement,
    ) {
        coEvery { getAppUpdateRequirementUseCase(any()) } returns Answer.Success(requirement)
    }
}
