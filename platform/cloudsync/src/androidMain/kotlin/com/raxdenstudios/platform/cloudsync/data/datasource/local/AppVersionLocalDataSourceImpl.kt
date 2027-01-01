package com.raxdenstudios.platform.cloudsync.data.datasource.local

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure

internal class AppVersionLocalDataSourceImpl(
    private val context: Context,
) : AppVersionLocalDataSource {

    override suspend fun getAppVersion(): Answer<String, Failure> = coRunCatching {
        readPackageVersionName() ?: UNKNOWN_VERSION
    }.thenFailure { error -> error.toUnknownError("Error reading the app version") }

    private fun readPackageVersionName(): String? {
        val packageManager = context.packageManager
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(context.packageName, 0)
        }
        return packageInfo.versionName
    }

    private companion object {
        const val UNKNOWN_VERSION = "0.0.0"
    }
}
