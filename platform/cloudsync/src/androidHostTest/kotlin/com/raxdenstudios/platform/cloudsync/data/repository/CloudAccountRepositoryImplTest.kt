package com.raxdenstudios.platform.cloudsync.data.repository

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.data.datasource.auth.CloudAuthDataSource
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class CloudAccountRepositoryImplTest {

    private val cloudAuthDataSource: CloudAuthDataSource = mockk()
    private val repository = CloudAccountRepositoryImpl(cloudAuthDataSource)

    @Test
    fun `Given the data source is available When isAvailable is called Then its answer is returned`() {
        every { cloudAuthDataSource.isAvailable() } returns Answer.Success(true)

        assertEquals(Answer.Success(true), repository.isAvailable())
    }

    @Test
    fun `Given a session flow When observeSession is called Then the data source flow is emitted`() = runTest {
        every { cloudAuthDataSource.observeSession() } returns flowOf(Answer.Success(CloudSession.SignedOut))

        repository.observeSession().test {
            assertEquals(Answer.Success(CloudSession.SignedOut), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `Given a session When getSession is called Then it is returned`() = runTest {
        coEvery { cloudAuthDataSource.getSession() } returns Answer.Success(CloudSession.SignedOut)

        assertEquals(Answer.Success(CloudSession.SignedOut), repository.getSession())
    }

    @Test
    fun `Given a signed-in user When signIn is called Then the user is returned`() = runTest {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
        coEvery { cloudAuthDataSource.signIn() } returns Answer.Success(user)

        assertEquals(Answer.Success(user), repository.signIn())
    }

    @Test
    fun `Given a failing sign-in When signIn is called Then the failure is returned`() = runTest {
        val failure = Failure.Network.Connection("offline")
        coEvery { cloudAuthDataSource.signIn() } returns Answer.Failure(failure)

        assertEquals(Answer.Failure(failure), repository.signIn())
    }

    @Test
    fun `Given a returning user When signInReturning is called Then the data source answer is returned`() = runTest {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
        val onAccountSelected: () -> Unit = {}
        coEvery { cloudAuthDataSource.signInReturning(onAccountSelected) } returns Answer.Success(user)

        assertEquals(Answer.Success(user), repository.signInReturning(onAccountSelected))
    }

    @Test
    fun `Given nobody to offer it to When signInReturning is called Then the failure is returned`() = runTest {
        val failure = Failure.ResourceNotFound("none")
        val onAccountSelected: () -> Unit = {}
        coEvery { cloudAuthDataSource.signInReturning(onAccountSelected) } returns Answer.Failure(failure)

        assertEquals(Answer.Failure(failure), repository.signInReturning(onAccountSelected))
    }

    @Test
    fun `Given a sign-out When signOut is called Then the data source answer is returned`() = runTest {
        coEvery { cloudAuthDataSource.signOut() } returns Answer.Success(Unit)

        assertEquals(Answer.Success(Unit), repository.signOut())
    }
}
