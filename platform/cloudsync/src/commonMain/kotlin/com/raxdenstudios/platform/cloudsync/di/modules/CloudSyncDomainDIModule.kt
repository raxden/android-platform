package com.raxdenstudios.platform.cloudsync.di.modules

import com.raxdenstudios.platform.cloudsync.CloudSyncConfig
import com.raxdenstudios.platform.cloudsync.domain.DeleteCloudAccountUseCase
import com.raxdenstudios.platform.cloudsync.domain.DeleteCloudAccountUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.DeleteCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.DeleteCloudSaveUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.GetCloudAccountInfoUseCase
import com.raxdenstudios.platform.cloudsync.domain.GetCloudAccountInfoUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.IsCloudSaveEnabledUseCase
import com.raxdenstudios.platform.cloudsync.domain.IsCloudSaveEnabledUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.MarkCloudSaveDirtyUseCase
import com.raxdenstudios.platform.cloudsync.domain.MarkCloudSaveDirtyUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudAccountUseCase
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudAccountUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudSyncEventsUseCase
import com.raxdenstudios.platform.cloudsync.domain.ObserveCloudSyncEventsUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.ResolveCloudSyncDecisionUseCase
import com.raxdenstudios.platform.cloudsync.domain.ResolveCloudSyncDecisionUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.RestoreReturningUserUseCase
import com.raxdenstudios.platform.cloudsync.domain.RestoreReturningUserUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.ScheduleCloudSaveUploadUseCase
import com.raxdenstudios.platform.cloudsync.domain.ScheduleCloudSaveUploadUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.SignInToCloudUseCase
import com.raxdenstudios.platform.cloudsync.domain.SignInToCloudUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.SignOutOfCloudUseCase
import com.raxdenstudios.platform.cloudsync.domain.SignOutOfCloudUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.SyncCloudSaveUseCase
import com.raxdenstudios.platform.cloudsync.domain.SyncCloudSaveUseCaseImpl
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSignInHandler
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncEngine
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncRunner
import com.raxdenstudios.platform.cloudsync.domain.sync.DeletedCloudSaveHandler
import com.raxdenstudios.platform.core.di.DIModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal class CloudSyncDomainDIModule(
    private val config: CloudSyncConfig,
) : DIModule {

    override fun get(): Module = module {
        factoryOf(::CloudSyncGuard)
        // The clock comes from the config and is never bound: another module would take it for its own.
        factory {
            CloudSyncEngine(
                remoteCloudSaveRepository = get(),
                cloudSyncStateRepository = get(),
                cloudDocumentRepository = get(),
                clock = config.clock,
            )
        }
        factoryOf(::DeletedCloudSaveHandler)
        factoryOf(::CloudSyncRunner)
        factoryOf(::CloudSignInHandler)
        factoryOf(::IsCloudSaveEnabledUseCaseImpl) bind IsCloudSaveEnabledUseCase::class
        factoryOf(::ObserveCloudAccountUseCaseImpl) bind ObserveCloudAccountUseCase::class
        factoryOf(::ObserveCloudSyncEventsUseCaseImpl) bind ObserveCloudSyncEventsUseCase::class
        factoryOf(::SyncCloudSaveUseCaseImpl) bind SyncCloudSaveUseCase::class
        factoryOf(::ResolveCloudSyncDecisionUseCaseImpl) bind ResolveCloudSyncDecisionUseCase::class
        factoryOf(::SignInToCloudUseCaseImpl) bind SignInToCloudUseCase::class
        factory<RestoreReturningUserUseCase> {
            RestoreReturningUserUseCaseImpl(
                cloudSyncGuard = get(),
                cloudAccountRepository = get(),
                cloudSyncStateRepository = get(),
                cloudDocumentRepository = get(),
                cloudSyncRunner = get(),
                cloudSignInHandler = get(),
                clock = config.clock,
            )
        }
        factoryOf(::SignOutOfCloudUseCaseImpl) bind SignOutOfCloudUseCase::class
        factoryOf(::DeleteCloudSaveUseCaseImpl) bind DeleteCloudSaveUseCase::class
        factoryOf(::DeleteCloudAccountUseCaseImpl) bind DeleteCloudAccountUseCase::class
        factoryOf(::MarkCloudSaveDirtyUseCaseImpl) bind MarkCloudSaveDirtyUseCase::class
        factoryOf(::ScheduleCloudSaveUploadUseCaseImpl) bind ScheduleCloudSaveUploadUseCase::class
        factoryOf(::GetCloudAccountInfoUseCaseImpl) bind GetCloudAccountInfoUseCase::class
    }
}
