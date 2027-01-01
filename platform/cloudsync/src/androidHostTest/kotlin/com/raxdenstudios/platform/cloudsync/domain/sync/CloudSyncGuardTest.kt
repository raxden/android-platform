package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.CloudSyncSwitch
import com.raxdenstudios.platform.cloudsync.data.repository.CloudAccountRepository
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSession
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUser
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.core.domain.model.Failure
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class CloudSyncGuardTest {

    private val cloudSyncSwitch: CloudSyncSwitch = mockk()
    private val cloudAccountRepository: CloudAccountRepository = mockk()

    private val guard = CloudSyncGuard(
        cloudSyncSwitch = cloudSyncSwitch,
        cloudAccountRepository = cloudAccountRepository,
    )

    @Before
    fun setUp() {
        coEvery { cloudSyncSwitch.isEnabled() } returns Answer.Success(true)
        every { cloudAccountRepository.isAvailable() } returns Answer.Success(true)
        coEvery { cloudAccountRepository.getSession() } returns Answer.Success(CloudSession.SignedIn(user))
    }

    @Test
    fun `Given the switch is off When checked Then it is disabled and the session is not read`() = runTest {
        coEvery { cloudSyncSwitch.isEnabled() } returns Answer.Success(false)

        val result = guard.signedInUser()

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.Disabled)
        coVerify(exactly = 0) { cloudAccountRepository.getSession() }
    }

    @Test
    fun `Given the switch cannot be read When checked Then the switch counts as on`() = runTest {
        coEvery { cloudSyncSwitch.isEnabled() } returns Answer.Failure(Failure.Unknown("boom"))

        assertEquals(Answer.Success(Unit), guard.checkEnabled())
    }

    @Test
    fun `Given the build has no Google sign-in When checked Then the account is unavailable`() = runTest {
        every { cloudAccountRepository.isAvailable() } returns Answer.Success(false)

        val result = guard.checkEnabled()

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.AccountUnavailable)
    }

    @Test
    fun `Given nobody is signed in When the user is asked for Then it fails with not signed in`() = runTest {
        coEvery { cloudAccountRepository.getSession() } returns Answer.Success(CloudSession.SignedOut)

        val result = guard.signedInUser()

        assertTrue((result as Answer.Failure).value is CloudSyncFailure.NotSignedIn)
    }

    @Test
    fun `Given a signed-in account When the user is asked for Then it is returned`() = runTest {
        assertEquals(Answer.Success(user), guard.signedInUser())
    }

    private companion object {
        val user = CloudUser(uid = CloudUserId("uid-1"), email = null)
    }
}
