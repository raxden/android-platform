package com.raxdenstudios.platform.whatsnew.di.module

import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.whatsnew.data.datasource.local.InstalledAppLocalDataSource
import com.raxdenstudios.platform.whatsnew.data.datasource.local.InstalledAppLocalDataSourceImpl
import com.raxdenstudios.platform.whatsnew.data.datasource.local.WhatsNewLocalDataSource
import com.raxdenstudios.platform.whatsnew.data.datasource.local.WhatsNewLocalDataSourceImpl
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepository
import com.raxdenstudios.platform.whatsnew.data.repository.WhatsNewRepositoryImpl
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The last seen version lives in the `SharedPreferences` the app binds; `DispatcherProvider` comes from
 * `CoreDILibrary`.
 */
internal class WhatsNewDataDIModule : DIModule {

    override fun get(): Module = module {
        factoryOf(::WhatsNewLocalDataSourceImpl) bind WhatsNewLocalDataSource::class
        factory<InstalledAppLocalDataSource> {
            InstalledAppLocalDataSourceImpl(context = androidContext(), dispatcherProvider = get())
        }
        factoryOf(::WhatsNewRepositoryImpl) bind WhatsNewRepository::class
    }
}
