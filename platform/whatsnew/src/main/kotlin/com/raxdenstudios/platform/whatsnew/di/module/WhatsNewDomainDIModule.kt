package com.raxdenstudios.platform.whatsnew.di.module

import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.whatsnew.domain.GetPendingWhatsNewUseCase
import com.raxdenstudios.platform.whatsnew.domain.GetPendingWhatsNewUseCaseImpl
import com.raxdenstudios.platform.whatsnew.domain.LaunchWhatsNewUseCase
import com.raxdenstudios.platform.whatsnew.domain.LaunchWhatsNewUseCaseImpl
import com.raxdenstudios.platform.whatsnew.domain.SaveWhatsNewSeenUseCase
import com.raxdenstudios.platform.whatsnew.domain.SaveWhatsNewSeenUseCaseImpl
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalog
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class WhatsNewDomainDIModule(
    private val catalog: WhatsNewCatalog,
    private val isEnabled: suspend () -> Boolean,
) : DIModule {

    override fun get(): Module = module {
        factory<GetPendingWhatsNewUseCase> {
            GetPendingWhatsNewUseCaseImpl(repository = get(), catalog = catalog, isEnabled = isEnabled)
        }
        factoryOf(::SaveWhatsNewSeenUseCaseImpl) bind SaveWhatsNewSeenUseCase::class
        single<LaunchWhatsNewUseCase> {
            LaunchWhatsNewUseCaseImpl(
                getPendingWhatsNewUseCase = get(),
                saveWhatsNewSeenUseCase = get(),
                repository = get(),
                prompt = get(),
                tracker = get(),
            )
        }
    }
}
