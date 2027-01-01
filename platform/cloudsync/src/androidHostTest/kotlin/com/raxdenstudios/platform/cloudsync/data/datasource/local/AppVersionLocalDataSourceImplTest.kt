package com.raxdenstudios.platform.cloudsync.data.datasource.local

import android.content.Context
import android.content.pm.PackageInfo
import com.raxdenstudios.commons.core.Answer
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPackageManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class AppVersionLocalDataSourceImplTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `Given an installed version name When the version is read Then it is returned`() = runTest {
        install(versionName = "1.22.0")

        val result = AppVersionLocalDataSourceImpl(context).getAppVersion()

        assertEquals(Answer.Success("1.22.0"), result)
    }

    @Test
    @Config(sdk = [32])
    fun `Given an installed version name on a device before Tiramisu When read Then it is returned`() = runTest {
        install(versionName = "1.22.1")

        val result = AppVersionLocalDataSourceImpl(context).getAppVersion()

        assertEquals(Answer.Success("1.22.1"), result)
    }

    @Test
    fun `Given a package without version name When the version is read Then it is 0 0 0`() = runTest {
        install(versionName = null)

        val result = AppVersionLocalDataSourceImpl(context).getAppVersion()

        assertEquals(Answer.Success("0.0.0"), result)
    }

    @Test
    fun `Given a package manager that throws When the version is read Then it fails`() = runTest {
        val failingContext = mockk<Context>()
        every { failingContext.packageName } returns "com.example.app"
        every { failingContext.packageManager } throws IllegalStateException("boom")

        val result = AppVersionLocalDataSourceImpl(failingContext).getAppVersion()

        assertTrue(result is Answer.Failure)
    }

    private fun install(
        versionName: String?,
    ) {
        val packageManager: ShadowPackageManager = shadowOf(context.packageManager)
        val packageInfo = PackageInfo().apply {
            packageName = context.packageName
            this.versionName = versionName
        }
        packageManager.installPackage(packageInfo)
    }
}
