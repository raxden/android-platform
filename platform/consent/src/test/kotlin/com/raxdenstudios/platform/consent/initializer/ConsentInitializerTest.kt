package com.raxdenstudios.platform.consent.initializer

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.CoroutineScopeProvider
import com.raxdenstudios.commons.coroutines.test.TestCoroutineScopeProvider
import com.raxdenstudios.platform.consent.domain.ApplyConsentUseCase
import com.raxdenstudios.platform.consent.domain.RefreshConsentPolicyUseCase
import com.raxdenstudios.platform.consent.domain.RegisterConsentLaunchUseCase
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.consent.ui.prompt.ConsentActivities
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.core.initializer.DIInitializer
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class ConsentInitializerTest {

    private val applyConsentUseCase: ApplyConsentUseCase = mockk()
    private val refreshConsentPolicyUseCase: RefreshConsentPolicyUseCase = mockk()
    private val registerConsentLaunchUseCase: RegisterConsentLaunchUseCase = mockk()
    private val consentActivities: ConsentActivities = mockk(relaxed = true)
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        stopKoin()
        coEvery { applyConsentUseCase(any()) } returns Answer.Success(Unit)
        coEvery { refreshConsentPolicyUseCase(any()) } returns Answer.Success(Unit)
        coEvery { registerConsentLaunchUseCase(any()) } returns Answer.Success(Unit)
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `Given the initializer When it is created Then the consent is applied once`() = runTest {
        createInitializer()

        coVerify(exactly = 1) { applyConsentUseCase(ApplyConsentUseCase.Params) }
    }

    @Test
    fun `Given applying takes a while When it is created Then apply has finished when create returns`() = runTest {
        var isApplied = false
        coEvery { applyConsentUseCase(any()) } coAnswers {
            delay(APPLY_DELAY_MS)
            isApplied = true
            Answer.Success(Unit)
        }

        createInitializer(runPending = false)

        assertTrue(isApplied)
    }

    @Test
    fun `Given the initializer When it is created Then the policy is refreshed after the consent is applied`() =
        runTest {
            createInitializer()

            coVerifyOrder {
                applyConsentUseCase(ApplyConsentUseCase.Params)
                refreshConsentPolicyUseCase(RefreshConsentPolicyUseCase.Params)
            }
            coVerify(exactly = 1) { refreshConsentPolicyUseCase(any()) }
        }

    @Test
    fun `Given a refresh that never finishes When it is created Then create returns`() = runTest {
        val never = CompletableDeferred<Answer<Unit, Failure>>()
        var isStarted = false
        coEvery { refreshConsentPolicyUseCase(any()) } coAnswers {
            isStarted = true
            never.await()
        }

        createInitializer(runPending = false)

        assertFalse(isStarted)
        runCurrent()
        assertTrue(isStarted)
        coVerify(exactly = 1) { applyConsentUseCase(any()) }
    }

    @Test
    fun `Given applying fails When it is created Then nothing throws and the policy is still refreshed`() = runTest {
        coEvery { applyConsentUseCase(any()) } returns Answer.Failure(testFailure)

        createInitializer()

        coVerify(exactly = 1) { applyConsentUseCase(any()) }
        coVerify(exactly = 1) { refreshConsentPolicyUseCase(any()) }
    }

    @Test
    fun `Given the refresh fails When it is created Then nothing throws`() = runTest {
        coEvery { refreshConsentPolicyUseCase(any()) } returns Answer.Failure(testFailure)

        createInitializer()

        coVerify(exactly = 1) { refreshConsentPolicyUseCase(any()) }
    }

    @Test
    fun `Given the initializer When it is created without an activity Then no launch is registered`() = runTest {
        createInitializer()

        coVerify(exactly = 0) { registerConsentLaunchUseCase(any()) }
    }

    @Test
    fun `Given the initializer When the first activity is created Then the launch is registered once`() = runTest {
        createInitializer()

        Robolectric.buildActivity(ComponentActivity::class.java).create()
        runCurrent()

        coVerify(exactly = 1) { registerConsentLaunchUseCase(RegisterConsentLaunchUseCase.Params) }
    }

    @Test
    fun `Given a registered launch When a second activity is created Then it is not registered again`() = runTest {
        createInitializer()
        Robolectric.buildActivity(ComponentActivity::class.java).create()
        runCurrent()

        Robolectric.buildActivity(ComponentActivity::class.java).create()
        runCurrent()

        coVerify(exactly = 1) { registerConsentLaunchUseCase(any()) }
    }

    @Test
    fun `Given registering the launch fails When an activity is created Then nothing throws`() = runTest {
        coEvery { registerConsentLaunchUseCase(any()) } returns Answer.Failure(testFailure)
        createInitializer()

        Robolectric.buildActivity(ComponentActivity::class.java).create()
        runCurrent()

        coVerify(exactly = 1) { registerConsentLaunchUseCase(any()) }
    }

    @Test
    fun `Given the initializer When it is created Then the activities start being tracked`() = runTest {
        createInitializer()

        verify(exactly = 1) { consentActivities.startTracking() }
    }

    @Test
    fun `Given the initializer When a ComponentActivity resumes Then it is reported as resumed`() = runTest {
        createInitializer()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()

        verify(exactly = 1) { consentActivities.onResumed(controller.get()) }
        verify(exactly = 0) { consentActivities.onPaused(any()) }
    }

    @Test
    fun `Given a resumed ComponentActivity When it pauses Then it is reported as paused`() = runTest {
        createInitializer()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()

        controller.pause()

        verify(exactly = 1) { consentActivities.onPaused(controller.get()) }
    }

    @Test
    fun `Given the initializer When a plain Activity resumes and pauses Then it is ignored`() = runTest {
        createInitializer()

        Robolectric.buildActivity(Activity::class.java).setup().pause()

        verify(exactly = 0) { consentActivities.onResumed(any()) }
        verify(exactly = 0) { consentActivities.onPaused(any()) }
    }

    @Test
    fun `When dependencies are requested Then DIInitializer is the only one`() {
        assertEquals(listOf(DIInitializer::class.java), ConsentInitializer().dependencies())
    }

    private fun TestScope.createInitializer(
        runPending: Boolean = true,
    ) {
        val scopeProvider: CoroutineScopeProvider = TestCoroutineScopeProvider(backgroundScope)
        startKoin {
            modules(
                module {
                    single { scopeProvider }
                    single { applyConsentUseCase }
                    single { refreshConsentPolicyUseCase }
                    single { registerConsentLaunchUseCase }
                    single { consentActivities }
                },
            )
        }
        ConsentInitializer().create(context)
        if (runPending) runCurrent()
    }

    private companion object {
        const val APPLY_DELAY_MS = 50L
    }
}
