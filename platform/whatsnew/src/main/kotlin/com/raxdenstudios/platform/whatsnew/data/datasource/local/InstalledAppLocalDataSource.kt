package com.raxdenstudios.platform.whatsnew.data.datasource.local

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.flatMap
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp
import kotlinx.coroutines.withContext

/** The installed version of the app and whether it was ever updated, read from the `PackageManager`. */
internal interface InstalledAppLocalDataSource {

    /**
     * The installed app. Fails when the `PackageManager` throws or the `versionName` is null or does not start
     * with `x.y.z`.
     */
    suspend fun get(): Answer<InstalledApp, Failure>
}

internal class InstalledAppLocalDataSourceImpl(
    private val context: Context,
    private val dispatcherProvider: DispatcherProvider,
) : InstalledAppLocalDataSource {

    override suspend fun get(): Answer<InstalledApp, Failure> = withContext(dispatcherProvider.io) {
        coRunCatching { getPackageInfo() }
            .thenFailure { error -> error.toUnknownError("Error reading the installed app") }
            .flatMap { packageInfo -> toInstalledApp(packageInfo) }
    }

    private fun getPackageInfo(): PackageInfo {
        val packageManager = context.packageManager
        val packageName = context.packageName
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
    }

    private fun toInstalledApp(
        packageInfo: PackageInfo,
    ): Answer<InstalledApp, Failure> {
        val versionName = packageInfo.versionName
        val version = versionName?.let(AppVersion::parse)
            ?: return Answer.Failure(Failure.Unknown("The installed versionName \"$versionName\" is null or not x.y.z"))
        return Answer.Success(
            InstalledApp(
                version = version,
                isFreshInstall = packageInfo.firstInstallTime == packageInfo.lastUpdateTime,
            ),
        )
    }
}
