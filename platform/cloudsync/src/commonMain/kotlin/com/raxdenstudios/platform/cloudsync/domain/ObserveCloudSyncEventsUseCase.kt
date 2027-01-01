package com.raxdenstudios.platform.cloudsync.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncEvent
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Every [CloudSyncEvent] from now on (sync completed or failed, cloud save restored, a decision shown or made, a merge
 * anomaly, the cloud save deleted from another device), each once, whoever started the sync. None is
 * replayed to a late collector. Never fails.
 */
interface ObserveCloudSyncEventsUseCase : FlowUseCase<ObserveCloudSyncEventsUseCase.Params, CloudSyncEvent> {

    data object Params
}

internal class ObserveCloudSyncEventsUseCaseImpl(
    private val cloudSyncStateRepository: CloudSyncStateRepository,
) : ObserveCloudSyncEventsUseCase {

    override fun invoke(
        params: ObserveCloudSyncEventsUseCase.Params,
    ): Flow<Answer<CloudSyncEvent, Failure>> = cloudSyncStateRepository.observeEvents()
        .map { event -> Answer.Success(event) }
}
