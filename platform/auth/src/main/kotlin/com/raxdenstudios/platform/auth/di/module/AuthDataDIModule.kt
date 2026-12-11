package com.raxdenstudios.platform.auth.di.module

import androidx.credentials.CredentialManager
import com.google.firebase.auth.FirebaseAuth
import com.raxdenstudios.platform.auth.activity.AuthActivityBinder
import com.raxdenstudios.platform.auth.client.AuthClient
import com.raxdenstudios.platform.auth.client.AuthClientImpl
import com.raxdenstudios.platform.auth.data.datasource.remote.FirebaseAuthDataSource
import com.raxdenstudios.platform.auth.data.datasource.remote.FirebaseAuthDataSourceImpl
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialDataSource
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialDataSourceImpl
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialRequestFactory
import com.raxdenstudios.platform.auth.data.datasource.remote.GoogleCredentialRequestFactoryImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The Google credential data source is a single: it holds the attached activity, which the binder (attached by
 * `AuthActivityInitializer`) and the sign-in must share. `FirebaseAuth` and `CredentialManager` are not bound in
 * Koin, so the library never clashes with an app binding of them; `FirebaseAuth.getInstance()` runs only when the
 * data source is first resolved.
 * `DispatcherProvider` comes from platform-core's `CoreDILibrary`.
 */
internal class AuthDataDIModule(
    private val googleServerClientId: String,
) : DIModule {

    override fun get(): Module = module {
        factory<GoogleCredentialRequestFactory> {
            GoogleCredentialRequestFactoryImpl(
                serverClientId = googleServerClientId,
            )
        }
        single {
            GoogleCredentialDataSourceImpl(
                context = androidContext(),
                credentialManager = CredentialManager.create(androidContext()),
                requestFactory = get(),
                dispatcherProvider = get(),
            )
        }
        single<GoogleCredentialDataSource> { get<GoogleCredentialDataSourceImpl>() }
        single<AuthActivityBinder> { get<GoogleCredentialDataSourceImpl>() }
        factory<FirebaseAuthDataSource> { FirebaseAuthDataSourceImpl(firebaseAuth = FirebaseAuth.getInstance()) }
        factoryOf(::AuthClientImpl) bind AuthClient::class
    }
}
