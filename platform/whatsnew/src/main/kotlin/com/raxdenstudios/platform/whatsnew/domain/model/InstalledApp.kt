package com.raxdenstudios.platform.whatsnew.domain.model

/**
 * The app as it is installed on the device now.
 *
 * @property version The installed `versionName`, without any suffix (`"1.16.0-debug"` gives `1.16.0`).
 * @property isFreshInstall True when the package was never updated: its first install time equals its last
 * update time. A user who saw no news yet on such an install has nothing new to see.
 */
internal data class InstalledApp(
    val version: AppVersion,
    val isFreshInstall: Boolean,
)
