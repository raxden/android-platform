package com.raxdenstudios.platform.billing.data.datasource.local

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.test.TestDispatcherProvider
import com.raxdenstudios.commons.preferences.InMemoryKeyValueStore
import com.raxdenstudios.commons.preferences.KeyValueStore
import com.raxdenstudios.platform.billing.domain.model.PremiumEntitlement
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal class EntitlementLocalDataSourceImplTest {

    private val keyValueStore = InMemoryKeyValueStore()

    private fun dataSource(
        store: KeyValueStore = keyValueStore,
    ) = EntitlementLocalDataSourceImpl(store, TestDispatcherProvider())

    private val owned = PremiumEntitlement(
        status = PremiumEntitlement.Status.Owned,
        token = PurchaseToken("token"),
        updatedAtMillis = 42L,
        purchasedAtMillis = 21L,
    )

    @Test
    fun `Given nothing stored When the entitlement is read Then it is the default`() = runTest {
        assertEquals(Answer.Success(PremiumEntitlement.default), dataSource().getEntitlement())
    }

    @Test
    fun `Given an entitlement saved When it is read by a new data source Then it is loaded`() = runTest {
        assertEquals(Answer.Success(Unit), dataSource().saveEntitlement(owned))

        assertEquals(Answer.Success(owned), dataSource().getEntitlement())
    }

    @Test
    fun `Given an entitlement saved When it is observed Then the new value is emitted`() = runTest {
        val dataSource = dataSource()

        dataSource.observeEntitlement().test {
            assertEquals(Answer.Success(PremiumEntitlement.default), awaitItem())

            dataSource.saveEntitlement(owned)

            assertEquals(Answer.Success(owned), awaitItem())
        }
    }

    @Test
    fun `Given a pending entitlement without token When saved Then it is stored without token`() = runTest {
        val pending = PremiumEntitlement(PremiumEntitlement.Status.Pending, token = null, updatedAtMillis = 7L)

        dataSource().saveEntitlement(pending)

        assertEquals(Answer.Success(pending), dataSource().getEntitlement())
    }

    @Test
    fun `Given an unknown stored state When the entitlement is read Then it is the default NotOwned`() = runTest {
        keyValueStore.edit {
            putString("state", "Lifetime")
            putString("token", "token")
        }

        assertEquals(Answer.Success(PremiumEntitlement.default), dataSource().getEntitlement())
    }

    @Test
    fun `Given a commit that fails When saved Then it is a failure and the value is unchanged`() = runTest {
        val dataSource = dataSource()
        keyValueStore.failNextEdit()

        val result = dataSource.saveEntitlement(owned)

        assertTrue(result is Answer.Failure)
        assertEquals(Answer.Success(PremiumEntitlement.default), dataSource.getEntitlement())
    }

    @Test
    fun `Given an entitlement stored When the next write fails Then memory and file keep the old values`() = runTest {
        val dataSource = dataSource()
        dataSource.saveEntitlement(owned)
        keyValueStore.failNextEdit()

        val result = dataSource.saveEntitlement(
            PremiumEntitlement(PremiumEntitlement.Status.NotOwned, token = null, updatedAtMillis = 50L),
        )

        assertTrue(result is Answer.Failure)
        assertEquals(Answer.Success(owned), dataSource.getEntitlement())
        assertEquals(Answer.Success(owned), dataSource().getEntitlement())
    }

    @Test
    fun `Given an entitlement stored before the time of purchase was kept When it is read Then the time is unknown`() =
        runTest {
            keyValueStore.edit {
                putString("state", "Owned")
                putString("token", "token")
                putLong("updated_at", 42L)
            }

            assertEquals(Answer.Success(owned.copy(purchasedAtMillis = null)), dataSource().getEntitlement())
        }

    @Test
    fun `Given a stored time of purchase When an entitlement without one is saved Then it is gone`() = runTest {
        val dataSource = dataSource()
        dataSource.saveEntitlement(owned)

        dataSource.saveEntitlement(PremiumEntitlement(PremiumEntitlement.Status.NotOwned, null, updatedAtMillis = 50L))

        assertEquals(
            Answer.Success(PremiumEntitlement(PremiumEntitlement.Status.NotOwned, null, updatedAtMillis = 50L)),
            dataSource().getEntitlement(),
        )
    }
}
