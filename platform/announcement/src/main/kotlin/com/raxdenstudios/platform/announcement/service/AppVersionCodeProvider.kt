package com.raxdenstudios.platform.announcement.service

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import timber.log.Timber

/**
 * The version code of the installed app, read from the package manager so the module never reads the app's
 * `BuildConfig`. The announcement audience is matched against it.
 */
internal interface AppVersionCodeProvider {

    /**
     * The version code of the installed app; `null` when it cannot be read, so the device is outside any audience that
     * sets a version bound (`min_version_code` or `max_version_code`).
     */
    fun versionCode(): Long?
}

internal class AppVersionCodeProviderImpl(
    private val context: Context,
) : AppVersionCodeProvider {

    override fun versionCode(): Long? = try {
        PackageInfoCompat.getLongVersionCode(readPackageInfo())
    } catch (error: PackageManager.NameNotFoundException) {
        Timber.w(error, "Unable to read the app version code")
        null
    }

    private fun readPackageInfo(): PackageInfo {
        val packageManager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(context.packageName, 0)
        }
    }
}
