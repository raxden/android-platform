package com.raxdenstudios.platform.device.permission

import androidx.activity.ComponentActivity
import com.raxdenstudios.commons.permissions.PermissionsManager
import com.raxdenstudios.commons.permissions.model.Permission
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.Test

internal class ActivityTrackingPermissionsManagerTest {

    private val delegate: PermissionsManager = mockk(relaxed = true)
    private val attachedActivities: AttachedActivities = mockk(relaxed = true)
    private val manager = ActivityTrackingPermissionsManager(delegate, attachedActivities)

    @Test
    fun `Given an activity When it is attached Then it is recorded and the delegate is attached`() {
        val activity: ComponentActivity = mockk()

        manager.attach(activity)

        verifyOrder {
            attachedActivities.attach(activity)
            delegate.attach(activity)
        }
    }

    @Test
    fun `Given a request after the rationale When it is made Then it reaches the delegate own override`() {
        val callbacks = PermissionsManager.Callbacks()

        manager.requestPermissionAfterRationale(callbacks, Permission.Camera)

        verify { delegate.requestPermissionAfterRationale(callbacks, Permission.Camera) }
    }
}
