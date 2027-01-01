package com.raxdenstudios.platform.cloudsync.domain.model

import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * Business failures of the cloud sync and of the account API. Besides these, the platform failures:
 * `Failure.Unauthorized` (`401`, after one token refresh), `Failure.Network.Connection` (no connection),
 * `Failure.Network.Server` / `Client` / `Unknown` (any other HTTP error) and, on Android, the `AuthFailure`s of
 * platform-auth.
 */
sealed interface CloudSyncFailure : Failure {

    /** The `CloudSyncSwitch` of the app is off. Nothing was called. */
    data class Disabled(
        override val message: String,
    ) : CloudSyncFailure

    /** This build cannot sign in (`CloudSyncConfig.isAccountAvailable`). */
    data class AccountUnavailable(
        override val message: String,
    ) : CloudSyncFailure

    /**
     * The Google account picker ended with an error of Credential Manager that is neither the user closing it nor a
     * missing account, typically after the picker was left open for minutes. Trying again usually works.
     *
     * @property errorType The type of the Credential Manager error (for example
     * `android.credentials.GetCredentialException.TYPE_UNKNOWN`), for analytics; never shown.
     */
    data class SignInPickerFailed(
        val errorType: String,
        override val message: String,
    ) : CloudSyncFailure

    /** No account is signed in. Nothing was called. */
    data class NotSignedIn(
        override val message: String,
    ) : CloudSyncFailure

    /** The sync stopped to let the user choose ([decision]); nothing was written. */
    data class DecisionRequired(
        val decision: CloudSyncDecision,
        override val message: String,
    ) : CloudSyncFailure

    /** An automatic sync was skipped because a decision or a cancelled regression waits for the user. */
    data class WaitingForUser(
        override val message: String,
    ) : CloudSyncFailure

    /** `ResolveCloudSyncDecisionUseCase` was called with no pending decision, or with a choice it does not offer. */
    data class InvalidChoice(
        override val message: String,
    ) : CloudSyncFailure

    /** `412 version_conflict`: another device wrote since this one read. Read, merge and retry. */
    data class VersionConflict(
        override val message: String,
    ) : CloudSyncFailure

    /** Three `412` in a row: the sync gives up until the next one. */
    data class ConflictRetriesExhausted(
        override val message: String,
    ) : CloudSyncFailure

    /**
     * `409 newer_schema`, or a cloud save read with a newer `schemaVersion`: a newer app wrote it, so this one must
     * not upload. The user is asked to update.
     */
    data class NewerSchema(
        override val message: String,
    ) : CloudSyncFailure

    /**
     * This device had already synced with the account and its cloud save no longer exists (`404`): it was deleted from
     * another device. Nothing was uploaded and the device signs out. The data on the device stays, and signing in again
     * uploads it as a new cloud save.
     */
    data class SaveDeletedElsewhere(
        override val message: String,
    ) : CloudSyncFailure

    /**
     * The cloud holds the document, but the app could not keep it: `CloudDocumentStore.onSynced` failed with [reason].
     * The changes stay pending and the sync is tried again in the background, like after a connection failure.
     */
    data class SyncedDocumentNotKept(
        val reason: Failure,
    ) : CloudSyncFailure {

        override val message: String = reason.message

        override val cause: Throwable?
            get() = reason.cause
    }

    /** The cloud save cannot be read: its payload is not gzip. */
    data class MalformedPayload(
        override val message: String,
    ) : CloudSyncFailure

    /** `413 payload_too_large`: more bytes than the server accepts. */
    data class PayloadTooLarge(
        override val message: String,
    ) : CloudSyncFailure

    /** `422 progress_regression`: the summary is lower than the stored one. Not saved. */
    data class DataRegression(
        override val message: String,
    ) : CloudSyncFailure

    /** `428 precondition_required`: neither `If-Match` nor `If-None-Match` was sent (a client bug). */
    data class PreconditionRequired(
        override val message: String,
    ) : CloudSyncFailure

    /** `400 invalid_request`: a required header or field is missing or malformed (a client bug). */
    data class InvalidRequest(
        override val message: String,
    ) : CloudSyncFailure

    /** `429 rate_limited`. [retryAfterSeconds] comes from `Retry-After`, `null` without it. */
    data class RateLimited(
        val retryAfterSeconds: Long?,
        override val message: String,
    ) : CloudSyncFailure

    /** `503 unavailable`: the server cannot answer now. Retry later. */
    data class Unavailable(
        val retryAfterSeconds: Long?,
        override val message: String,
    ) : CloudSyncFailure
}
