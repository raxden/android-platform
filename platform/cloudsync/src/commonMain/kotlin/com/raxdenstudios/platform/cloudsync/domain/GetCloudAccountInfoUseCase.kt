package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.sync.CloudSyncGuard
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure

/** What the server holds for the signed-in account (`GET /v1/account`): providers, creation time and its save. */
interface GetCloudAccountInfoUseCase : SuspendUseCase<GetCloudAccountInfoUseCase.Params, CloudAccountInfo> {

    data object Params
}

internal class GetCloudAccountInfoUseCaseImpl(
    private val cloudSyncGuard: CloudSyncGuard,
    private val remoteCloudSaveRepository: RemoteCloudSaveRepository,
) : GetCloudAccountInfoUseCase {

    override suspend fun invoke(
        params: GetCloudAccountInfoUseCase.Params,
    ): Answer<CloudAccountInfo, Failure> = cloudSyncGuard.signedInUser()
        .coFlatMap { remoteCloudSaveRepository.getAccount() }
}
