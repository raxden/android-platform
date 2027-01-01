package com.raxdenstudios.platform.cloudsync.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.CloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow

/** The Google account of the device ([CloudAuthDataSource]). */
internal interface CloudAccountRepository {

    fun isAvailable(): Answer<Boolean, Failure>

    fun observeSession(): Flow<Answer<CloudSession, Failure>>

    suspend fun getSession(): Answer<CloudSession, Failure>

    suspend fun signIn(): Answer<CloudUser, Failure>

    /** See [CloudAuthDataSource.signInReturning]. */
    suspend fun signInReturning(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure>

    suspend fun signOut(): Answer<Unit, Failure>
}

internal class CloudAccountRepositoryImpl(
    private val cloudAuthDataSource: CloudAuthDataSource,
) : CloudAccountRepository {

    override fun isAvailable(): Answer<Boolean, Failure> = cloudAuthDataSource.isAvailable()

    override fun observeSession(): Flow<Answer<CloudSession, Failure>> = cloudAuthDataSource.observeSession()

    override suspend fun getSession(): Answer<CloudSession, Failure> = cloudAuthDataSource.getSession()

    override suspend fun signIn(): Answer<CloudUser, Failure> = cloudAuthDataSource.signIn()

    override suspend fun signInReturning(
        onAccountSelected: () -> Unit,
    ): Answer<CloudUser, Failure> = cloudAuthDataSource.signInReturning(onAccountSelected)

    override suspend fun signOut(): Answer<Unit, Failure> = cloudAuthDataSource.signOut()
}
