package com.raxdenstudios.platform.consent.di.module

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLaunchLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLaunchLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentPolicyLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.ConsentPolicyLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.DeviceCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.DeviceCountryLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.local.TimeZoneCountryLocalDataSource
import com.raxdenstudios.platform.consent.data.datasource.local.TimeZoneCountryLocalDataSourceImpl
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSource
import com.raxdenstudios.platform.consent.data.datasource.remote.ConsentServicesDataSourceImpl
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.data.repository.ConsentRepositoryImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The consent, policy and launch data sources are singles: the first keeps the answer every observer sees, the others
 * the policy and the launch number of the process. `FirebaseAnalytics` and `FirebaseCrashlytics` are not bound in
 * Koin, so the library never clashes with an app binding of them.
 */
internal class ConsentDataDIModule(
    private val isCrashReportingAvailable: Boolean,
) : DIModule {

    override fun get(): Module = module {
        singleOf(::ConsentLocalDataSourceImpl) bind ConsentLocalDataSource::class
        singleOf(::ConsentPolicyLocalDataSourceImpl) bind ConsentPolicyLocalDataSource::class
        singleOf(::ConsentLaunchLocalDataSourceImpl) bind ConsentLaunchLocalDataSource::class
        // Single: the country is resolved once per process, so every reader gets the same one.
        singleOf(::DeviceCountryLocalDataSourceImpl) bind DeviceCountryLocalDataSource::class
        factory<TimeZoneCountryLocalDataSource> { TimeZoneCountryLocalDataSourceImpl() }
        factory<ConsentServicesDataSource> {
            val context = androidContext()
            ConsentServicesDataSourceImpl(
                firebaseAnalytics = { FirebaseAnalytics.getInstance(context) },
                firebaseCrashlytics = { FirebaseCrashlytics.getInstance() },
                isCrashReportingAvailable = isCrashReportingAvailable,
            )
        }
        factoryOf(::ConsentRepositoryImpl) bind ConsentRepository::class
    }
}
