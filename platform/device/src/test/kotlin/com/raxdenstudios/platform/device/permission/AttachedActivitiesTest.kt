package com.raxdenstudios.platform.device.permission

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

internal class AttachedActivitiesTest {

    private val attachedActivities = AttachedActivities()

    @Test
    fun `Given no attached activity When queried Then there is none alive and none resumed`() {
        assertThat(attachedActivities.hasAlive()).isFalse()
        assertThat(attachedActivities.resumed()).isNull()
    }

    @Test
    fun `Given a destroyed activity When queried Then it is neither alive nor resumed`() {
        attachedActivities.attach(activity(Lifecycle.State.DESTROYED))

        assertThat(attachedActivities.hasAlive()).isFalse()
        assertThat(attachedActivities.resumed()).isNull()
    }

    @Test
    fun `Given an activity started but not resumed When queried Then it is alive but not resumed`() {
        attachedActivities.attach(activity(Lifecycle.State.STARTED))

        assertThat(attachedActivities.hasAlive()).isTrue()
        assertThat(attachedActivities.resumed()).isNull()
    }

    @Test
    fun `Given a resumed activity When queried Then it is returned as resumed`() {
        val activity = activity(Lifecycle.State.RESUMED)
        attachedActivities.attach(activity)

        assertThat(attachedActivities.hasAlive()).isTrue()
        assertThat(attachedActivities.resumed()).isSameInstanceAs(activity)
    }

    @Test
    fun `Given two activities When the top one is destroyed Then the lower one resumed is returned`() {
        var lowerState = Lifecycle.State.STARTED
        var topState = Lifecycle.State.RESUMED
        val lower = activity { lowerState }
        val top = activity { topState }
        attachedActivities.attach(lower)
        attachedActivities.attach(top)

        assertThat(attachedActivities.resumed()).isSameInstanceAs(top)

        topState = Lifecycle.State.DESTROYED
        lowerState = Lifecycle.State.RESUMED

        assertThat(attachedActivities.hasAlive()).isTrue()
        assertThat(attachedActivities.resumed()).isSameInstanceAs(lower)
    }

    @Test
    fun `Given two resumed activities When queried Then the most recently attached is returned`() {
        val first = activity(Lifecycle.State.RESUMED)
        val last = activity(Lifecycle.State.RESUMED)
        attachedActivities.attach(first)
        attachedActivities.attach(last)

        assertThat(attachedActivities.resumed()).isSameInstanceAs(last)
    }

    private fun activity(
        state: Lifecycle.State,
    ): ComponentActivity = activity { state }

    private fun activity(
        state: () -> Lifecycle.State,
    ): ComponentActivity {
        val lifecycle: Lifecycle = mockk { every { currentState } answers { state() } }
        return mockk { every { this@mockk.lifecycle } returns lifecycle }
    }
}
