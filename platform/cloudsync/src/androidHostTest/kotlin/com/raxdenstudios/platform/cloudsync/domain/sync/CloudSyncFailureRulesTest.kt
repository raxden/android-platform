package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncErrorReason
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

internal class CloudSyncFailureRulesTest {

    @Test
    fun `Given each failure When asked if it is retryable Then only transient ones are`() {
        val retryable = listOf(
            Failure.Network.Connection("x"),
            Failure.Network.Server("x"),
            Failure.Network.Unknown("x"),
            CloudSyncFailure.RateLimited(retryAfterSeconds = 10L, message = "x"),
            CloudSyncFailure.Unavailable(retryAfterSeconds = null, message = "x"),
            CloudSyncFailure.ConflictRetriesExhausted("x"),
            CloudSyncFailure.SyncedDocumentNotKept(Failure.Unknown("x")),
        )
        val final = listOf(
            Failure.Unauthorized("x"),
            CloudSyncFailure.PayloadTooLarge("x"),
            CloudSyncFailure.NewerSchema("x"),
            CloudSyncFailure.DataRegression("x"),
            CloudSyncFailure.InvalidRequest("x"),
            CloudSyncFailure.SaveDeletedElsewhere("x"),
            Failure.Unknown("x"),
        )

        retryable.forEach { failure ->
            assertEquals(failure.toString(), true, CloudSyncFailureRules.isRetryable(failure))
        }
        final.forEach { failure ->
            assertEquals(failure.toString(), false, CloudSyncFailureRules.isRetryable(failure))
        }
    }

    @Test
    fun `Given each failure When its reason is asked Then it maps to its reason`() {
        val expected = mapOf(
            Failure.Network.Connection("x") to CloudSyncErrorReason.NO_NETWORK,
            Failure.Unauthorized("x") to CloudSyncErrorReason.AUTH,
            CloudSyncFailure.SaveDeletedElsewhere("x") to CloudSyncErrorReason.AUTH,
            CloudSyncFailure.MalformedPayload("x") to CloudSyncErrorReason.MERGE_ERROR,
            CloudSyncFailure.SyncedDocumentNotKept(Failure.Unknown("x")) to CloudSyncErrorReason.MERGE_ERROR,
            CloudSyncFailure.ConflictRetriesExhausted("x") to CloudSyncErrorReason.CONFLICT_RETRIES,
            CloudSyncFailure.PayloadTooLarge("x") to CloudSyncErrorReason.TOO_LARGE,
            CloudSyncFailure.NewerSchema("x") to CloudSyncErrorReason.NEWER_SCHEMA,
            CloudSyncFailure.DataRegression("x") to CloudSyncErrorReason.DATA_REGRESSION,
            Failure.Network.Server("x") to CloudSyncErrorReason.SERVER,
            CloudSyncFailure.Unavailable(retryAfterSeconds = null, message = "x") to CloudSyncErrorReason.SERVER,
            Failure.Unknown("x") to CloudSyncErrorReason.MERGE_ERROR,
        )

        expected.forEach { (failure, reason) ->
            assertEquals(failure.toString(), reason, CloudSyncFailureRules.reasonOf(failure))
        }
    }

    @Test
    fun `Given a rate limited or unavailable failure with seconds When retryAfterOf is asked Then it returns them`() {
        assertEquals(
            30.seconds,
            CloudSyncFailureRules.retryAfterOf(CloudSyncFailure.RateLimited(retryAfterSeconds = 30L, message = "x")),
        )
        assertEquals(
            45.seconds,
            CloudSyncFailureRules.retryAfterOf(CloudSyncFailure.Unavailable(retryAfterSeconds = 45L, message = "x")),
        )
    }

    @Test
    fun `Given no seconds or a non positive value When retryAfterOf is asked Then it returns null`() {
        val failures = listOf(
            CloudSyncFailure.RateLimited(retryAfterSeconds = null, message = "x"),
            CloudSyncFailure.RateLimited(retryAfterSeconds = 0L, message = "x"),
            CloudSyncFailure.Unavailable(retryAfterSeconds = -5L, message = "x"),
        )

        failures.forEach { failure ->
            assertNull(failure.toString(), CloudSyncFailureRules.retryAfterOf(failure))
        }
    }

    @Test
    fun `Given a failure without Retry-After When retryAfterOf is asked Then it returns null`() {
        assertNull(CloudSyncFailureRules.retryAfterOf(Failure.Network.Connection("x")))
        assertNull(CloudSyncFailureRules.retryAfterOf(CloudSyncFailure.ConflictRetriesExhausted("x")))
    }

    @Test
    fun `Given a Retry-After above the cap When retryAfterOf is asked Then it is capped at one hour`() {
        assertEquals(
            1.hours,
            CloudSyncFailureRules.retryAfterOf(CloudSyncFailure.RateLimited(retryAfterSeconds = 7_200L, message = "x")),
        )
    }
}
