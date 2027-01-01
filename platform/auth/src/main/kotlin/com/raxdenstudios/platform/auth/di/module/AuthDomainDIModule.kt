package com.raxdenstudios.platform.auth.di.module

import com.raxdenstudios.platform.auth.domain.DeleteAccountUseCase
import com.raxdenstudios.platform.auth.domain.DeleteAccountUseCaseImpl
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCase
import com.raxdenstudios.platform.auth.domain.GetIdTokenUseCaseImpl
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCase
import com.raxdenstudios.platform.auth.domain.ObserveAuthSessionUseCaseImpl
import com.raxdenstudios.platform.auth.domain.ReauthenticateWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.ReauthenticateWithGoogleUseCaseImpl
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInReturningUserWithGoogleUseCaseImpl
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCase
import com.raxdenstudios.platform.auth.domain.SignInWithGoogleUseCaseImpl
import com.raxdenstudios.platform.auth.domain.SignOutUseCase
import com.raxdenstudios.platform.auth.domain.SignOutUseCaseImpl
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Binds every account use case to its `*Impl` as a factory; none keeps state of its own. */
internal class AuthDomainDIModule : DIModule {

    override fun get(): Module = module {
        factoryOf(::ObserveAuthSessionUseCaseImpl) bind ObserveAuthSessionUseCase::class
        factoryOf(::SignInWithGoogleUseCaseImpl) bind SignInWithGoogleUseCase::class
        factoryOf(::SignInReturningUserWithGoogleUseCaseImpl) bind SignInReturningUserWithGoogleUseCase::class
        factoryOf(::ReauthenticateWithGoogleUseCaseImpl) bind ReauthenticateWithGoogleUseCase::class
        factoryOf(::GetIdTokenUseCaseImpl) bind GetIdTokenUseCase::class
        factoryOf(::SignOutUseCaseImpl) bind SignOutUseCase::class
        factoryOf(::DeleteAccountUseCaseImpl) bind DeleteAccountUseCase::class
    }
}
