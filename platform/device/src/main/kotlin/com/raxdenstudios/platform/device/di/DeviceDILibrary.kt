package com.raxdenstudios.platform.device.di

import androidx.compose.runtime.Composable
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.device.appupdate.AppUpdateIllustration
import com.raxdenstudios.platform.device.di.modules.DeviceDIAppUpdateModule
import com.raxdenstudios.platform.device.di.modules.DeviceDIDataModule

/**
 * DI entry point of `platform-device`. The app must also load `CoreDILibrary`.
 *
 * @param appUpdateIllustration picture above the title of the required update screen, shown by
 * [com.raxdenstudios.platform.device.domain.usecase.RequestAppUpdateUseCase]; a muted arrow by default.
 */
class DeviceDILibrary(
    private val appUpdateIllustration: @Composable () -> Unit = { AppUpdateIllustration() },
) : DILibrary {

    override fun initialize() {
        // empty block
    }

    override fun getModules(): List<DIModule> = listOf(
        DeviceDIDataModule(),
        DeviceDIAppUpdateModule(appUpdateIllustration),
    )
}
