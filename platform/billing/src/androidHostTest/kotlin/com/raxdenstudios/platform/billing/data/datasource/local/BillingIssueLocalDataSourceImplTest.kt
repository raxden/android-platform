package com.raxdenstudios.platform.billing.data.datasource.local

import app.cash.turbine.test
import app.cash.turbine.turbineScope
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.billing.testing.premium
import com.raxdenstudios.platform.billing.testing.premiumEarly
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class BillingIssueLocalDataSourceImplTest {

    private val dataSource = BillingIssueLocalDataSourceImpl()

    private val rejection = BillingIssue.PurchaseRejected(premium)

    @Test
    fun `Given a listener When an issue is reported Then it receives it`() = runTest {
        dataSource.observeIssues().test {
            assertThat(dataSource.reportIssue(rejection)).isEqualTo(Answer.Success(Unit))

            assertThat(awaitItem()).isEqualTo(Answer.Success(rejection))
        }
    }

    @Test
    fun `Given two listeners When an issue is reported Then both receive it`() = runTest {
        turbineScope {
            val first = dataSource.observeIssues().testIn(backgroundScope)
            val second = dataSource.observeIssues().testIn(backgroundScope)

            dataSource.reportIssue(rejection)

            assertThat(first.awaitItem()).isEqualTo(Answer.Success(rejection))
            assertThat(second.awaitItem()).isEqualTo(Answer.Success(rejection))
        }
    }

    @Test
    fun `Given an issue reported before anybody listens When observed Then it is not replayed`() = runTest {
        assertThat(dataSource.reportIssue(rejection)).isEqualTo(Answer.Success(Unit))

        dataSource.observeIssues().test { expectNoEvents() }
    }

    @Test
    fun `Given a listener that never ends When many issues are reported Then reporting does not wait for it`() =
        runTest {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                dataSource.observeIssues().collect { awaitCancellation() }
            }

            val answers = List(100) { dataSource.reportIssue(BillingIssue.PurchaseRejected(premiumEarly)) }

            assertThat(answers.toSet()).containsExactly(Answer.Success(Unit))
        }
}
