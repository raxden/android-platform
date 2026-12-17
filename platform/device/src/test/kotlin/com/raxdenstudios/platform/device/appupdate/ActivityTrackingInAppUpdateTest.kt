package com.raxdenstudios.platform.device.appupdate

import androidx.activity.ComponentActivity
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.device.inapp.InAppUpdate
import com.raxdenstudios.platform.device.inapp.InAppUpdateLaunchResult
import com.raxdenstudios.platform.device.inapp.InAppUpdateState
import com.raxdenstudios.platform.device.inapp.InAppUpdateType
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

internal class ActivityTrackingInAppUpdateTest {

    private val delegate: InAppUpdate = mockk()
    private val activities: AppUpdateActivities = mockk()
    private val activity: ComponentActivity = mockk()
    private val inAppUpdate = ActivityTrackingInAppUpdate(delegate, activities)

    @Test
    fun `Given an activity When attach is called Then both the delegate and the tracker get it`() {
        every { delegate.attach(activity) } just Runs
        every { activities.attach(activity) } just Runs

        inAppUpdate.attach(activity)

        verify(exactly = 1) { delegate.attach(activity) }
        verify(exactly = 1) { activities.attach(activity) }
    }

    @Test
    fun `Given a delegate state When state is read Then it is the one of the delegate`() {
        val state = MutableStateFlow<InAppUpdateState>(InAppUpdateState.Downloaded)
        every { delegate.state } returns state

        assertThat(inAppUpdate.state).isSameInstanceAs(state)
    }

    @Test
    fun `Given a delegate When launch is called Then it is delegated with its answer`() = runTest {
        val answer = Answer.Success(InAppUpdateLaunchResult.Started)
        coEvery { delegate.launch(InAppUpdateType.FLEXIBLE) } returns answer

        assertThat(inAppUpdate.launch(InAppUpdateType.FLEXIBLE)).isEqualTo(answer)
    }
}
