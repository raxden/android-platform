package com.raxdenstudios.platform.billing.activity

import androidx.activity.ComponentActivity
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

internal class BillingActivityBinderImplTest {

    private val binder = BillingActivityBinderImpl()
    private val activity: ComponentActivity = mockk()
    private val other: ComponentActivity = mockk()

    @Test
    fun `Given nothing attached When asked Then there is no activity`() {
        assertThat(binder.foregroundActivity()).isNull()
    }

    @Test
    fun `Given an activity attached When asked Then it is that one`() {
        binder.attach(activity)

        assertThat(binder.foregroundActivity()).isSameInstanceAs(activity)
    }

    @Test
    fun `Given an activity attached When it is detached Then there is no activity`() {
        binder.attach(activity)

        binder.detach(activity)

        assertThat(binder.foregroundActivity()).isNull()
    }

    @Test
    fun `Given a newer activity attached When the older one is detached Then the newer one stays`() {
        binder.attach(activity)
        binder.attach(other)

        binder.detach(activity)

        assertThat(binder.foregroundActivity()).isSameInstanceAs(other)
    }
}
