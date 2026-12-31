package com.raxdenstudios.platform.billing.data.datasource.local

import app.cash.turbine.test
import com.raxdenstudios.commons.core.Answer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

internal class PurchaseProgressLocalDataSourceImplTest {

    private val dataSource = PurchaseProgressLocalDataSourceImpl()

    @Test
    fun `Given a new data source When observed Then no purchase is in progress`() = runTest {
        dataSource.observePurchaseInProgress().test {
            assertEquals(Answer.Success(false), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given a purchase starts When observed Then it is in progress`() = runTest {
        dataSource.startPurchase()

        dataSource.observePurchaseInProgress().test {
            assertEquals(Answer.Success(true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given a purchase starts and finishes When observed Then it emits true then false`() = runTest {
        dataSource.observePurchaseInProgress().test {
            assertEquals(Answer.Success(false), awaitItem())

            assertEquals(Answer.Success(Unit), dataSource.startPurchase())
            assertEquals(Answer.Success(true), awaitItem())

            assertEquals(Answer.Success(Unit), dataSource.finishPurchase())
            assertEquals(Answer.Success(false), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given two purchases start When only one finishes Then it stays in progress`() = runTest {
        dataSource.startPurchase()
        dataSource.startPurchase()
        dataSource.finishPurchase()

        dataSource.observePurchaseInProgress().test {
            assertEquals(Answer.Success(true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given a finish without a start When a purchase starts Then it is in progress`() = runTest {
        dataSource.finishPurchase()
        dataSource.finishPurchase()
        dataSource.startPurchase()

        dataSource.observePurchaseInProgress().test {
            assertEquals(Answer.Success(true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Given the count changes without changing the state When observed Then it does not emit again`() = runTest {
        dataSource.observePurchaseInProgress().test {
            assertEquals(Answer.Success(false), awaitItem())

            dataSource.startPurchase()
            assertEquals(Answer.Success(true), awaitItem())

            dataSource.startPurchase()
            dataSource.finishPurchase()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
