package com.raxdenstudios.platform.announcement.service

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class AppVersionCodeProviderImplTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private fun install(
        versionCode: Long,
    ) {
        val packageInfo = PackageInfo().apply {
            packageName = context.packageName
            longVersionCode = versionCode
        }
        shadowOf(context.packageManager).installPackage(packageInfo)
    }

    @Test
    fun `Given an installed version code When read Then it is returned`() {
        install(versionCode = 12_400_000L)

        assertEquals(12_400_000L, AppVersionCodeProviderImpl(context).versionCode())
    }

    @Test
    fun `Given a version code above the Int range When read Then it is not truncated`() {
        install(versionCode = 5_000_000_000L)

        assertEquals(5_000_000_000L, AppVersionCodeProviderImpl(context).versionCode())
    }

    @Test
    @Config(sdk = [32])
    fun `Given a device before Tiramisu When read Then the version code is returned`() {
        install(versionCode = 12_300_000L)

        assertEquals(12_300_000L, AppVersionCodeProviderImpl(context).versionCode())
    }

    @Test
    fun `Given a package that cannot be found When read Then the unknown version code is returned`() {
        val failingContext = mockk<Context>()
        every { failingContext.packageName } returns "com.raxdenstudios.app"
        every { failingContext.packageManager } returns mockk<PackageManager> {
            every { getPackageInfo(any<String>(), any<PackageManager.PackageInfoFlags>()) } throws
                PackageManager.NameNotFoundException("missing")
        }

        val versionCode = AppVersionCodeProviderImpl(failingContext).versionCode()

        assertNull(versionCode)
    }
}
