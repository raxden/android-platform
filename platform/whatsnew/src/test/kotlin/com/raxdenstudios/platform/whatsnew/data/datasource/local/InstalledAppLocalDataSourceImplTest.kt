package com.raxdenstudios.platform.whatsnew.data.datasource.local

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import com.raxdenstudios.platform.whatsnew.test.testDispatcherProvider
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
internal class InstalledAppLocalDataSourceImplTest {

    private val packageManager: PackageManager = mockk()
    private val context: Context = mockk {
        every { packageManager } returns this@InstalledAppLocalDataSourceImplTest.packageManager
        every { packageName } returns "com.example.app"
    }

    private val dataSource = InstalledAppLocalDataSourceImpl(
        context = context,
        dispatcherProvider = testDispatcherProvider(),
    )

    private fun givenPackageInfo(
        name: String?,
        firstInstall: Long,
        lastUpdate: Long,
    ) {
        val packageInfo = PackageInfo().apply {
            versionName = name
            firstInstallTime = firstInstall
            lastUpdateTime = lastUpdate
        }
        every {
            packageManager.getPackageInfo("com.example.app", any<PackageManager.PackageInfoFlags>())
        } returns packageInfo
    }

    @Test
    fun `Given equal install and update times When read Then the install is fresh`() = runTest {
        givenPackageInfo("1.16.0", firstInstall = 100L, lastUpdate = 100L)

        val result = dataSource.get()

        assertEquals(Answer.Success(InstalledApp(AppVersion(1, 16, 0), isFreshInstall = true)), result)
    }

    @Test
    fun `Given different install and update times When read Then the install is not fresh`() = runTest {
        givenPackageInfo("1.16.0", firstInstall = 100L, lastUpdate = 200L)

        val result = dataSource.get()

        assertEquals(Answer.Success(InstalledApp(AppVersion(1, 16, 0), isFreshInstall = false)), result)
    }

    @Test
    fun `Given a version name with a suffix When read Then the suffix is ignored`() = runTest {
        givenPackageInfo("1.16.0-debug", firstInstall = 100L, lastUpdate = 200L)

        val result = dataSource.get()

        assertEquals(Answer.Success(InstalledApp(AppVersion(1, 16, 0), isFreshInstall = false)), result)
    }

    @Test
    fun `Given a null version name When read Then returns Failure`() = runTest {
        givenPackageInfo(null, firstInstall = 100L, lastUpdate = 100L)

        val result = dataSource.get()

        assertTrue(result is Answer.Failure)
    }

    @Test
    fun `Given a version name that is not x y z When read Then returns Failure`() = runTest {
        givenPackageInfo("1.16", firstInstall = 100L, lastUpdate = 100L)

        val result = dataSource.get()

        assertTrue(result is Answer.Failure)
    }

    @Test
    fun `Given a PackageManager that throws When read Then returns Failure`() = runTest {
        every {
            packageManager.getPackageInfo(any<String>(), any<PackageManager.PackageInfoFlags>())
        } throws PackageManager.NameNotFoundException("boom")

        val result = dataSource.get()

        assertTrue(result is Answer.Failure && result.value is Failure.Unknown)
    }
}
