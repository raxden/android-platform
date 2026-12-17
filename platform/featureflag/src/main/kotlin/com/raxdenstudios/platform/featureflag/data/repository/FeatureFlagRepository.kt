package com.raxdenstudios.platform.featureflag.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.data.datasource.remote.FeatureFlagRemoteDataSource
import com.raxdenstudios.platform.featureflag.domain.model.Experiment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentAssignment
import com.raxdenstudios.platform.featureflag.domain.model.ExperimentVariant
import com.raxdenstudios.platform.featureflag.domain.model.FeatureFlag
import com.raxdenstudios.platform.featureflag.domain.model.RemoteParam

internal interface FeatureFlagRepository {

    suspend fun fetch(): Answer<Unit, Failure>

    suspend fun isEnabled(
        flag: FeatureFlag,
    ): Answer<Boolean, Failure>

    suspend fun <T : Any> getParam(
        param: RemoteParam<T>,
    ): Answer<T, Failure>

    suspend fun <V : ExperimentVariant> getExperimentAssignment(
        experiment: Experiment<V>,
    ): Answer<ExperimentAssignment<V>, Failure>
}

internal class FeatureFlagRepositoryImpl(
    private val remoteDataSource: FeatureFlagRemoteDataSource,
) : FeatureFlagRepository {

    override suspend fun fetch(): Answer<Unit, Failure> = remoteDataSource.fetchAndActivate()

    override suspend fun isEnabled(
        flag: FeatureFlag,
    ): Answer<Boolean, Failure> = remoteDataSource.isEnabled(flag)

    override suspend fun <T : Any> getParam(
        param: RemoteParam<T>,
    ): Answer<T, Failure> = remoteDataSource.getParam(param)

    override suspend fun <V : ExperimentVariant> getExperimentAssignment(
        experiment: Experiment<V>,
    ): Answer<ExperimentAssignment<V>, Failure> = remoteDataSource.getExperimentAssignment(experiment)
}
