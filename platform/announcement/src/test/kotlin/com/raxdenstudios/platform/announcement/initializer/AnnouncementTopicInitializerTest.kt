package com.raxdenstudios.platform.announcement.initializer

import android.content.Context
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.CoroutineScopeProvider
import com.raxdenstudios.commons.coroutines.test.TestCoroutineScopeProvider
import com.raxdenstudios.platform.announcement.domain.AnnouncementUserToggle
import com.raxdenstudios.platform.announcement.domain.SyncAnnouncementTopicUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.core.initializer.DIInitializer
import com.raxdenstudios.platform.device.initializer.CoroutineLoggerInitializer
import com.raxdenstudios.platform.device.initializer.TimberInitializer
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

@OptIn(ExperimentalCoroutinesApi::class)
internal class AnnouncementTopicInitializerTest {

    private val syncAnnouncementTopicUseCase: SyncAnnouncementTopicUseCase = mockk()
    private val userToggle: AnnouncementUserToggle = mockk()
    private val toggle = MutableStateFlow(true)

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun TestScope.createInitializer() {
        val scopeProvider: CoroutineScopeProvider = TestCoroutineScopeProvider(backgroundScope)
        coEvery { syncAnnouncementTopicUseCase(any()) } returns Answer.Success(Unit)
        every { userToggle.observe() } returns toggle
        startKoin {
            modules(
                module {
                    single { scopeProvider }
                    single { syncAnnouncementTopicUseCase }
                    single { userToggle }
                },
            )
        }
        AnnouncementTopicInitializer().create(mockk<Context>(relaxed = true))
        runCurrent()
    }

    private fun on() = SyncAnnouncementTopicUseCase.Params(isEnabled = true)

    private fun off() = SyncAnnouncementTopicUseCase.Params(isEnabled = false)

    @Test
    fun `Given the announcements are on When the process starts Then it subscribes once`() = runTest {
        createInitializer()

        coVerify(exactly = 1) { syncAnnouncementTopicUseCase(on()) }
        coVerify(exactly = 0) { syncAnnouncementTopicUseCase(off()) }
    }

    @Test
    fun `Given the announcements are off When the process starts Then it leaves the topic once`() = runTest {
        toggle.value = false

        createInitializer()

        coVerify(exactly = 1) { syncAnnouncementTopicUseCase(off()) }
        coVerify(exactly = 0) { syncAnnouncementTopicUseCase(on()) }
    }

    @Test
    fun `Given the initializer is running When the toggle goes off and on Then it leaves and subscribes again`() =
        runTest {
            createInitializer()

            toggle.value = false
            runCurrent()
            toggle.value = true
            runCurrent()

            coVerifyOrder {
                syncAnnouncementTopicUseCase(on())
                syncAnnouncementTopicUseCase(off())
                syncAnnouncementTopicUseCase(on())
            }
            coVerify(exactly = 3) { syncAnnouncementTopicUseCase(any()) }
        }

    @Test
    fun `Given the initializer is running When the toggle emits the same value Then it does not sync again`() =
        runTest {
            val repeated = flowOf(true, true, true)
            every { userToggle.observe() } returns repeated
            val scopeProvider: CoroutineScopeProvider = TestCoroutineScopeProvider(backgroundScope)
            coEvery { syncAnnouncementTopicUseCase(any()) } returns Answer.Success(Unit)
            startKoin {
                modules(
                    module {
                        single { scopeProvider }
                        single { syncAnnouncementTopicUseCase }
                        single { userToggle }
                    },
                )
            }

            AnnouncementTopicInitializer().create(mockk<Context>(relaxed = true))
            runCurrent()

            coVerify(exactly = 1) { syncAnnouncementTopicUseCase(any()) }
        }

    @Test
    fun `Given a sync fails When the toggle changes later Then it still syncs again`() = runTest {
        createInitializer()
        coEvery { syncAnnouncementTopicUseCase(any()) } returns Answer.Failure(Failure.Unknown("fcm"))

        toggle.value = false
        runCurrent()
        coEvery { syncAnnouncementTopicUseCase(any()) } returns Answer.Success(Unit)
        toggle.value = true
        runCurrent()

        coVerify(exactly = 3) { syncAnnouncementTopicUseCase(any()) }
    }

    @Test
    fun `When dependencies are requested Then they contain Koin, Timber and the coroutine logger`() {
        val dependencies = AnnouncementTopicInitializer().dependencies()

        assertTrue(DIInitializer::class.java in dependencies)
        assertTrue(TimberInitializer::class.java in dependencies)
        assertTrue(CoroutineLoggerInitializer::class.java in dependencies)
    }
}
