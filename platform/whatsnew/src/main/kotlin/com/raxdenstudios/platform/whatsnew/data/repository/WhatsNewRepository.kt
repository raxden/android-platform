package com.raxdenstudios.platform.whatsnew.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.whatsnew.data.datasource.local.InstalledAppLocalDataSource
import com.raxdenstudios.platform.whatsnew.data.datasource.local.WhatsNewLocalDataSource
import com.raxdenstudios.platform.whatsnew.domain.model.AppVersion
import com.raxdenstudios.platform.whatsnew.domain.model.InstalledApp

/** The last version whose news the user saw and the version installed now. */
internal interface WhatsNewRepository {

    /** The last seen version, see [WhatsNewLocalDataSource.getLastSeen]. */
    suspend fun getLastSeen(): Answer<AppVersion?, Failure>

    /** Saves [version] as the last seen one, see [WhatsNewLocalDataSource.saveLastSeen]. */
    suspend fun saveLastSeen(
        version: AppVersion,
    ): Answer<Unit, Failure>

    /** The installed app, see [InstalledAppLocalDataSource.get]. */
    suspend fun getInstalledApp(): Answer<InstalledApp, Failure>
}

internal class WhatsNewRepositoryImpl(
    private val whatsNewLocalDataSource: WhatsNewLocalDataSource,
    private val installedAppLocalDataSource: InstalledAppLocalDataSource,
) : WhatsNewRepository {

    override suspend fun getLastSeen(): Answer<AppVersion?, Failure> = whatsNewLocalDataSource.getLastSeen()

    override suspend fun saveLastSeen(
        version: AppVersion,
    ): Answer<Unit, Failure> = whatsNewLocalDataSource.saveLastSeen(version)

    override suspend fun getInstalledApp(): Answer<InstalledApp, Failure> = installedAppLocalDataSource.get()
}
