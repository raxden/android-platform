package com.raxdenstudios.platform.device.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.android.compose.model.StringResource
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.permissions.model.Permission
import com.raxdenstudios.commons.permissions.model.PermissionResult
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.data.repository.PermissionRepository
import com.raxdenstudios.platform.device.domain.model.PermissionRationale
import com.raxdenstudios.platform.device.inapp.isNoResumedActivity
import com.raxdenstudios.platform.device.permission.PermissionRationalePrompt
import com.raxdenstudios.platform.device.permission.PermissionRequestQueue
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class RequestPermissionWithRationaleUseCaseImplTest {

    private val permission = Permission.Camera
    private val rationale = PermissionRationale(
        title = StringResource.PlainText("title"),
        message = StringResource.PlainText("message"),
        confirmLabel = StringResource.PlainText("confirm"),
        dismissLabel = StringResource.PlainText("dismiss"),
    )
    private val params = RequestPermissionWithRationaleUseCase.Params(permission, rationale)
    private val granted = Answer.Success(RequestPermissionWithRationaleUseCase.Result.Granted)
    private val denied = Answer.Success(RequestPermissionWithRationaleUseCase.Result.Denied)

    private val testDispatcher = StandardTestDispatcher()
    private val permissionRepository: PermissionRepository = mockk()
    private val rationalePrompt: PermissionRationalePrompt = mockk()
    private val requestQueue = PermissionRequestQueue()
    private val useCase = createUseCase()

    @Test
    fun `Given the permission is already granted When invoked Then returns Granted without requesting nor modal`() =
        runTest(testDispatcher) {
            coEvery { permissionRepository.hasPermission(permission) } returns Answer.Success(true)

            val result = useCase(params)

            assertThat(result).isEqualTo(granted)
            coVerify(exactly = 0) { permissionRepository.requestPermission(any()) }
            coVerify(exactly = 0) { rationalePrompt.show(any()) }
        }

    @Test
    fun `Given no attached activity When invoked Then fails with no resumed activity and does not request`() = runTest(
        testDispatcher,
    ) {
        coEvery { permissionRepository.hasPermission(permission) } returns Answer.Success(false)
        every { rationalePrompt.hasActivity() } returns false

        val result = useCase(params)

        assertThat(result).isInstanceOf(Answer.Failure::class.java)
        assertThat((result as Answer.Failure).value.isNoResumedActivity()).isTrue()
        coVerify(exactly = 0) { permissionRepository.requestPermission(any()) }
    }

    @Test
    fun `Given the system grants When invoked Then returns Granted`() = runTest(testDispatcher) {
        givenRequest(PermissionResult.Granted(permission))

        assertThat(useCase(params)).isEqualTo(granted)
        coVerify(exactly = 0) { rationalePrompt.show(any()) }
    }

    @Test
    fun `Given the system denies When invoked Then returns Denied`() = runTest(testDispatcher) {
        givenRequest(PermissionResult.Denied(permission))

        assertThat(useCase(params)).isEqualTo(denied)
        coVerify(exactly = 0) { rationalePrompt.show(any()) }
    }

    @Test
    fun `Given rationale and the user confirms When the second request is granted Then returns Granted`() = runTest(
        testDispatcher,
    ) {
        givenRequest(PermissionResult.Rationale(permission))
        coEvery { rationalePrompt.show(rationale) } returns Answer.Success(true)
        coEvery { permissionRepository.requestPermissionAfterRationale(permission) } returns
            Answer.Success(PermissionResult.Granted(permission))

        assertThat(useCase(params)).isEqualTo(granted)
        coVerify(exactly = 1) { permissionRepository.requestPermissionAfterRationale(permission) }
    }

    @Test
    fun `Given rationale and the user confirms When the second request is denied Then returns Denied`() = runTest(
        testDispatcher,
    ) {
        givenRequest(PermissionResult.Rationale(permission))
        coEvery { rationalePrompt.show(rationale) } returns Answer.Success(true)
        coEvery { permissionRepository.requestPermissionAfterRationale(permission) } returns
            Answer.Success(PermissionResult.Denied(permission))

        assertThat(useCase(params)).isEqualTo(denied)
    }

    @Test
    fun `Given rationale and the user dismisses When invoked Then returns Denied without a second request`() = runTest(
        testDispatcher,
    ) {
        givenRequest(PermissionResult.Rationale(permission))
        coEvery { rationalePrompt.show(rationale) } returns Answer.Success(false)

        assertThat(useCase(params)).isEqualTo(denied)
        coVerify(exactly = 0) { permissionRepository.requestPermissionAfterRationale(any()) }
    }

    @Test
    fun `Given hasPermission fails When invoked Then the failure is passed on`() = runTest(testDispatcher) {
        val failure = Failure.Unknown("has")
        coEvery { permissionRepository.hasPermission(permission) } returns Answer.Failure(failure)

        assertThat(useCase(params)).isEqualTo(Answer.Failure(failure))
        coVerify(exactly = 0) { permissionRepository.requestPermission(any()) }
    }

    @Test
    fun `Given the first request fails When invoked Then the failure is passed on`() = runTest(testDispatcher) {
        val failure = Failure.Unknown("request")
        coEvery { permissionRepository.hasPermission(permission) } returns Answer.Success(false)
        every { rationalePrompt.hasActivity() } returns true
        coEvery { permissionRepository.requestPermission(permission) } returns Answer.Failure(failure)

        assertThat(useCase(params)).isEqualTo(Answer.Failure(failure))
    }

    @Test
    fun `Given the prompt fails When invoked Then the failure is passed on without a second request`() = runTest(
        testDispatcher,
    ) {
        val failure = Failure.Unknown("prompt")
        givenRequest(PermissionResult.Rationale(permission))
        coEvery { rationalePrompt.show(rationale) } returns Answer.Failure(failure)

        assertThat(useCase(params)).isEqualTo(Answer.Failure(failure))
        coVerify(exactly = 0) { permissionRepository.requestPermissionAfterRationale(any()) }
    }

    @Test
    fun `Given the second request fails When invoked Then the failure is passed on`() = runTest(testDispatcher) {
        val failure = Failure.Unknown("second")
        givenRequest(PermissionResult.Rationale(permission))
        coEvery { rationalePrompt.show(rationale) } returns Answer.Success(true)
        coEvery { permissionRepository.requestPermissionAfterRationale(permission) } returns Answer.Failure(failure)

        assertThat(useCase(params)).isEqualTo(Answer.Failure(failure))
    }

    @Test
    fun `Given a request in progress When another instance is invoked Then it waits and reuses the grant`() = runTest(
        testDispatcher,
    ) {
        val systemAnswer = CompletableDeferred<PermissionResult>()
        var isGranted = false
        coEvery { permissionRepository.hasPermission(permission) } answers { Answer.Success(isGranted) }
        every { rationalePrompt.hasActivity() } returns true
        coEvery { permissionRepository.requestPermission(permission) } coAnswers {
            Answer.Success(systemAnswer.await())
        }

        val first = async { useCase(params) }
        val second = async { createUseCase()(params) }
        runCurrent()
        coVerify(exactly = 1) { permissionRepository.hasPermission(permission) }

        isGranted = true
        systemAnswer.complete(PermissionResult.Granted(permission))

        assertThat(first.await()).isEqualTo(granted)
        assertThat(second.await()).isEqualTo(granted)
        coVerify(exactly = 1) { permissionRepository.requestPermission(permission) }
    }

    @Test
    fun `Given a running and a waiting request When both are cancelled Then the next one goes on`() = runTest(
        testDispatcher,
    ) {
        givenRequest(PermissionResult.Rationale(permission))
        coEvery { rationalePrompt.show(rationale) } coAnswers { awaitCancellation() }
        val running = launch { useCase(params) }
        val waiting = launch { useCase(params) }
        runCurrent()

        waiting.cancel()
        running.cancel()
        runCurrent()
        givenRequest(PermissionResult.Denied(permission))

        assertThat(useCase(params)).isEqualTo(denied)
        coVerify(exactly = 1) { rationalePrompt.show(rationale) }
    }

    private fun createUseCase() = RequestPermissionWithRationaleUseCaseImpl(
        permissionRepository = permissionRepository,
        rationalePrompt = rationalePrompt,
        requestQueue = requestQueue,
        mainDispatcher = testDispatcher,
    )

    private fun givenRequest(
        result: PermissionResult,
    ) {
        coEvery { permissionRepository.hasPermission(permission) } returns Answer.Success(false)
        every { rationalePrompt.hasActivity() } returns true
        coEvery { permissionRepository.requestPermission(permission) } returns Answer.Success(result)
    }
}
