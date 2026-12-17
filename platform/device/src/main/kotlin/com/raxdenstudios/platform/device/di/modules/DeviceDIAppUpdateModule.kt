package com.raxdenstudios.platform.device.di.modules

import androidx.compose.runtime.Composable
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.device.appupdate.DownloadedUpdatePrompt
import com.raxdenstudios.platform.device.appupdate.DownloadedUpdatePromptImpl
import com.raxdenstudios.platform.device.appupdate.RequiredUpdateGate
import com.raxdenstudios.platform.device.appupdate.RequiredUpdateGateImpl
import com.raxdenstudios.platform.device.appupdate.RequiredUpdatePrompt
import com.raxdenstudios.platform.device.appupdate.RequiredUpdatePromptImpl
import com.raxdenstudios.platform.device.domain.usecase.RequestAppUpdateUseCase
import com.raxdenstudios.platform.device.domain.usecase.RequestAppUpdateUseCaseImpl
import com.raxdenstudios.platform.ui.theme.DefaultThemeProvider
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** The update use case with its screens. What it shares with the rest of the module is in [DeviceDIDataModule]. */
internal class DeviceDIAppUpdateModule(
    private val illustration: @Composable () -> Unit,
) : DIModule {

    override fun get(): Module = module {
        factory<RequiredUpdatePrompt> {
            RequiredUpdatePromptImpl(
                activities = get(),
                illustration = illustration,
                themeProvider = getOrNull() ?: DefaultThemeProvider(),
            )
        }
        factoryOf(::RequiredUpdateGateImpl) bind RequiredUpdateGate::class
        single<DownloadedUpdatePrompt> {
            DownloadedUpdatePromptImpl(
                inAppUpdate = get(),
                activities = get(),
                tracker = get(),
                scopeProvider = get(),
                themeProvider = getOrNull() ?: DefaultThemeProvider(),
            )
        }
        single<RequestAppUpdateUseCase> {
            RequestAppUpdateUseCaseImpl(
                getAppUpdateRequirementUseCase = get(),
                requiredUpdateGate = get(),
                downloadedUpdatePrompt = get(),
                inAppUpdate = get(),
                activities = get(),
            )
        }
    }
}
