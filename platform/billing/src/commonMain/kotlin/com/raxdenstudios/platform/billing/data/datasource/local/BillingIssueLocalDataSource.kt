package com.raxdenstudios.platform.billing.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.billing.domain.model.BillingIssue
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map

/**
 * The [BillingIssue]s of this process, handed to whoever is listening. Nothing is replayed, so an issue reported before
 * the first collector subscribes is lost. Bound as a single instance: reporter and listeners share the stream.
 */
internal interface BillingIssueLocalDataSource {

    /** Emits only while collected; never a [Failure]. */
    fun observeIssues(): Flow<Answer<BillingIssue, Failure>>

    /** Hands [issue] over without waiting for the collectors. */
    suspend fun reportIssue(
        issue: BillingIssue,
    ): Answer<Unit, Failure>
}

internal class BillingIssueLocalDataSourceImpl : BillingIssueLocalDataSource {

    private val issues = MutableSharedFlow<BillingIssue>(extraBufferCapacity = ISSUES_BUFFER)

    override fun observeIssues(): Flow<Answer<BillingIssue, Failure>> = issues.map { issue -> Answer.Success(issue) }

    // tryEmit: a slow listener must never hold a sync back.
    override suspend fun reportIssue(
        issue: BillingIssue,
    ): Answer<Unit, Failure> {
        issues.tryEmit(issue)
        return Answer.Success(Unit)
    }

    private companion object {
        const val ISSUES_BUFFER = 8
    }
}
