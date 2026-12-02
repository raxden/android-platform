package com.raxdenstudios.platform.ui.composable

import android.content.res.Configuration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class EdgeToEdgeAlertDialogTest {

    @Test
    fun `Given smallest width 600 and small size When platformDialogWidth Then returns 580dp`() {
        val result = platformDialogWidth(600, Configuration.SCREENLAYOUT_SIZE_SMALL)

        assertThat(result).isEqualTo(580.dp)
    }

    @Test
    fun `Given smallest width 600 and normal size When platformDialogWidth Then returns 580dp`() {
        val result = platformDialogWidth(600, Configuration.SCREENLAYOUT_SIZE_NORMAL)

        assertThat(result).isEqualTo(580.dp)
    }

    @Test
    fun `Given smallest width 720 and xlarge size When platformDialogWidth Then returns 580dp`() {
        val result = platformDialogWidth(720, Configuration.SCREENLAYOUT_SIZE_XLARGE)

        assertThat(result).isEqualTo(580.dp)
    }

    @Test
    fun `Given smallest width 599 and large size When platformDialogWidth Then returns 440dp`() {
        val result = platformDialogWidth(599, Configuration.SCREENLAYOUT_SIZE_LARGE)

        assertThat(result).isEqualTo(440.dp)
    }

    @Test
    fun `Given smallest width 599 and xlarge size When platformDialogWidth Then returns 440dp`() {
        val result = platformDialogWidth(599, Configuration.SCREENLAYOUT_SIZE_XLARGE)

        assertThat(result).isEqualTo(440.dp)
    }

    @Test
    fun `Given smallest width 599 and normal size When platformDialogWidth Then returns 320dp`() {
        val result = platformDialogWidth(599, Configuration.SCREENLAYOUT_SIZE_NORMAL)

        assertThat(result).isEqualTo(320.dp)
    }

    @Test
    fun `Given smallest width 320 and small size When platformDialogWidth Then returns 320dp`() {
        val result = platformDialogWidth(320, Configuration.SCREENLAYOUT_SIZE_SMALL)

        assertThat(result).isEqualTo(320.dp)
    }

    @Test
    fun `Given smallest width 360 and undefined size When platformDialogWidth Then returns 320dp`() {
        val result = platformDialogWidth(360, Configuration.SCREENLAYOUT_SIZE_UNDEFINED)

        assertThat(result).isEqualTo(320.dp)
    }

    @Test
    fun `Given room for the content When dialogContentConstraints Then width is window minus insets`() {
        val result = dialogContentConstraints(
            constraints = Constraints(maxWidth = 1000, maxHeight = 2000),
            horizontalInset = 50,
            verticalInset = 100,
            maxContentWidth = 900,
        )

        assertThat(result.maxWidth).isEqualTo(900)
        assertThat(result.maxHeight).isEqualTo(1800)
    }

    @Test
    fun `Given window wider than the platform width When dialogContentConstraints Then width is capped`() {
        val result = dialogContentConstraints(
            constraints = Constraints(maxWidth = 2000, maxHeight = 2000),
            horizontalInset = 10,
            verticalInset = 0,
            maxContentWidth = 500,
        )

        assertThat(result.maxWidth).isEqualTo(500)
    }

    @Test
    fun `Given insets larger than the window When dialogContentConstraints Then maxima are zero`() {
        val result = dialogContentConstraints(
            constraints = Constraints(maxWidth = 100, maxHeight = 100),
            horizontalInset = 80,
            verticalInset = 80,
            maxContentWidth = 500,
        )

        assertThat(result.maxWidth).isEqualTo(0)
        assertThat(result.maxHeight).isEqualTo(0)
    }

    @Test
    fun `Given infinite maxima When dialogContentConstraints Then height stays infinite and width is capped`() {
        val result = dialogContentConstraints(
            constraints = Constraints(),
            horizontalInset = 50,
            verticalInset = 100,
            maxContentWidth = 500,
        )

        assertThat(result.maxWidth).isEqualTo(500)
        assertThat(result.maxHeight).isEqualTo(Constraints.Infinity)
    }

    @Test
    fun `Given fixed window constraints When dialogContentConstraints Then minimums shrink to the maxima`() {
        val result = dialogContentConstraints(
            constraints = Constraints.fixed(width = 1000, height = 2000),
            horizontalInset = 50,
            verticalInset = 100,
            maxContentWidth = 600,
        )

        assertThat(result.minWidth).isEqualTo(600)
        assertThat(result.maxWidth).isEqualTo(600)
        assertThat(result.minHeight).isEqualTo(1800)
        assertThat(result.maxHeight).isEqualTo(1800)
    }

    @Test
    fun `Given minimums below the new maxima When dialogContentConstraints Then minimums are kept`() {
        val result = dialogContentConstraints(
            constraints = Constraints(minWidth = 10, maxWidth = 1000, minHeight = 20, maxHeight = 2000),
            horizontalInset = 0,
            verticalInset = 0,
            maxContentWidth = 600,
        )

        assertThat(result.minWidth).isEqualTo(10)
        assertThat(result.minHeight).isEqualTo(20)
    }

    @Test
    fun `Given zero insets When dialogContentConstraints Then height is unchanged`() {
        val result = dialogContentConstraints(
            constraints = Constraints(maxWidth = 300, maxHeight = 700),
            horizontalInset = 0,
            verticalInset = 0,
            maxContentWidth = 600,
        )

        assertThat(result.maxWidth).isEqualTo(300)
        assertThat(result.maxHeight).isEqualTo(700)
    }
}
