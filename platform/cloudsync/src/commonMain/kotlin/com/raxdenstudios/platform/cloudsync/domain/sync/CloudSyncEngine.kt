package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.commons.coroutines.ext.coThen
import com.raxdenstudios.platform.cloudsync.data.repository.CloudDocumentRepository
import com.raxdenstudios.platform.cloudsync.data.repository.CloudSyncStateRepository
import com.raxdenstudios.platform.cloudsync.data.repository.RemoteCloudSaveRepository
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveWrite
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecision
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDirection
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncFailure
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncOutcome
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.domain.model.RemoteCloudSave
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlin.time.Clock

/**
 * One sync of the signed-in account: read the cloud save, export the device's data, decide
 * with [CloudSyncPlanner], merge (or replace) into the device, then write the result with `If-Match` (or
 * `If-None-Match: *`) unless the cloud already holds it. When another device wrote in between (`412`), everything is
 * read and merged again, at most [MAX_ATTEMPTS] times.
 *
 * - Before the device's data is replaced (the user took the cloud's, or another account's), it is saved in the
 *   local backup ([CloudSyncStateRepository.writeBackup], two copies kept). A merge only adds, so it needs none, and
 *   a replace that changes nothing writes none.
 * - A cloud save of a newer format is merged as far as it is understood, but never uploaded
 *   ([CloudSyncFailure.NewerSchema]).
 * - A write the server refuses as a loss of data (`422`) becomes [CloudSyncDecision.DataRegression]: nothing is
 *   overwritten until the user chooses.
 * - A device that already synced with the account (it owns the data and there is a recorded version) and finds no cloud
 *   save stops with [CloudSyncFailure.SaveDeletedElsewhere]: it was deleted from another device, so it is not uploaded
 *   again.
 * - Once the cloud holds the document, the store is told ([CloudDocumentRepository.onSynced]) before anything is
 *   recorded. If that fails, the sync fails with [CloudSyncFailure.SyncedDocumentNotKept] and only the owner and the
 *   version are recorded: the next sync merges with the account, without asking, and tells the store again.
 * - A sync that ends well stores the account as the owner of the device's data, the new version and the time. It
 *   clears the dirty flag only when nothing changed on the device since the export (the change generation read at
 *   the start of the pass is still the current one).
 *
 * Holds no state; the caller takes the sync lock and reports the result.
 */
internal class CloudSyncEngine(
    private val remoteCloudSaveRepository: RemoteCloudSaveRepository,
    private val cloudSyncStateRepository: CloudSyncStateRepository,
    private val cloudDocumentRepository: CloudDocumentRepository,
    private val clock: Clock,
) {

    suspend fun run(
        account: CloudUserId,
        mode: CloudSyncMode,
    ): Answer<CloudSyncOutcome, Failure> {
        var retries = 0
        var result = attempt(account, mode, retries)
        while (result.isVersionConflict() && retries < MAX_ATTEMPTS - 1) {
            retries++
            result = attempt(account, mode, retries)
        }
        return if (result.isVersionConflict()) {
            Answer.Failure(CloudSyncFailure.ConflictRetriesExhausted("$MAX_ATTEMPTS version conflicts in a row"))
        } else {
            result
        }
    }

    private suspend fun attempt(
        account: CloudUserId,
        mode: CloudSyncMode,
        retries: Int,
    ): Answer<CloudSyncOutcome, Failure> = load(account, mode, retries).coFlatMap { pass ->
        if (pass.isSaveDeletedElsewhere) {
            Answer.Failure(CloudSyncFailure.SaveDeletedElsewhere(SAVE_DELETED_ELSEWHERE))
        } else {
            execute(pass)
        }
    }

    private suspend fun load(
        account: CloudUserId,
        mode: CloudSyncMode,
        retries: Int,
    ): Answer<SyncPass, Failure> = cloudSyncStateRepository.getAppVersion()
        .coFlatMap { appVersion -> readCloud().coThen { cloud -> appVersion to cloud } }
        .coFlatMap { (appVersion, cloud) ->
            // Read before the export: a change written after it bumps the generation, so it stays dirty.
            val changeGeneration = cloudSyncStateRepository.getChangeGeneration()
            exportDevice(appVersion).coThen { device ->
                SyncPass(account, mode, retries, appVersion, cloud, device, CloudSyncRecord.empty, changeGeneration)
            }
        }
        .coFlatMap { pass ->
            cloudSyncStateRepository.getRecord().coThen { record -> pass.copy(record = record) }
        }

    private suspend fun readCloud(): Answer<CloudSnapshot?, Failure> = remoteCloudSaveRepository.read()
        .coFlatMap { remote ->
            if (remote == null) {
                Answer.Success(null)
            } else {
                cloudDocumentRepository.decode(remote.payload)
                    .coThen { document -> CloudSnapshot(remote, document) }
            }
        }

    private suspend fun exportDevice(
        appVersion: String,
    ): Answer<CloudDocument, Failure> = cloudDocumentRepository.export(
        appVersion = appVersion,
        savedAtMillis = nowMillis(),
    )

    private suspend fun execute(
        pass: SyncPass,
    ): Answer<CloudSyncOutcome, Failure> = when (val step = planOf(pass)) {
        is CloudSyncStep.Ask -> Answer.Failure(CloudSyncFailure.DecisionRequired(step.decision, DECISION_REQUIRED))

        is CloudSyncStep.Merge -> mergeIntoDevice(pass, step.cloud)
            .coFlatMap { merged -> finish(pass, step, merged) }

        is CloudSyncStep.ReplaceDevice -> replaceDevice(pass, step.cloud)
            .coFlatMap { merged -> finish(pass, step, merged) }

        CloudSyncStep.ReplaceCloud -> replaceCloud(pass)
    }

    private fun planOf(
        pass: SyncPass,
    ): CloudSyncStep = CloudSyncPlanner.plan(
        owner = pass.record.ownerUid,
        account = pass.account,
        device = pass.device,
        cloud = pass.cloud?.document,
        mode = pass.mode,
    )

    private suspend fun mergeIntoDevice(
        pass: SyncPass,
        cloud: CloudDocument?,
    ): Answer<CloudDocument, Failure> = if (cloud == null) {
        Answer.Success(pass.device)
    } else {
        cloudDocumentRepository.merge(cloud, pass.appVersion, nowMillis())
    }

    /** Saves the device's data first, unless the cloud's is the same, then replaces it with [cloud]. */
    private suspend fun replaceDevice(
        pass: SyncPass,
        cloud: CloudDocument,
    ): Answer<CloudDocument, Failure> {
        val backup = if (pass.device.hasSameContentAs(cloud)) {
            Answer.Success(Unit)
        } else {
            cloudDocumentRepository.encode(pass.device)
                .coFlatMap { payload -> cloudSyncStateRepository.writeBackup(payload) }
        }
        return backup.coFlatMap { cloudDocumentRepository.replace(cloud, pass.appVersion, nowMillis()) }
    }

    /** After the device was written: stop on a newer format, skip the upload when the cloud holds it, or upload. */
    private suspend fun finish(
        pass: SyncPass,
        step: CloudSyncStep,
        merged: CloudDocument,
    ): Answer<CloudSyncOutcome, Failure> {
        val cloud = pass.cloud
        return when {
            cloud != null && cloud.document.isNewerThanSupported -> recordOwner(pass.account, cloud.remote.version)
                .coFlatMap { Answer.Failure(CloudSyncFailure.NewerSchema(NEWER_SCHEMA)) }

            cloud != null && merged.hasSameContentAs(cloud.document) ->
                recordSynced(pass, merged, cloud.remote.version)
                    .coThen { outcomeOf(pass, step, merged, CloudSyncDirection.DOWN, cloud.remote.payload.size) }

            else -> upload(pass, merged, replace = false).coThen { sizeBytes ->
                val direction = CloudSyncOutcomeRules.directionOf(
                    replacedDevice = step is CloudSyncStep.ReplaceDevice,
                    device = pass.device,
                    cloud = cloud?.document,
                    merged = merged,
                )
                outcomeOf(pass, step, merged, direction, sizeBytes)
            }
        }
    }

    /**
     * Over a cloud save, the device is exported again knowing which one it replaces, so the store can keep its id. A
     * change made since the start of the pass is uploaded too, and the record stays dirty because of it.
     */
    private suspend fun replaceCloud(
        pass: SyncPass,
    ): Answer<CloudSyncOutcome, Failure> {
        val cloud = pass.cloud?.document
        val document = when {
            cloud == null -> Answer.Success(pass.device)
            cloud.isNewerThanSupported -> Answer.Failure(CloudSyncFailure.NewerSchema(NEWER_SCHEMA))
            else -> cloudDocumentRepository.exportOver(cloud, pass.appVersion, nowMillis())
        }
        return document
            .coFlatMap { device -> upload(pass, device, replace = true) }
            .coThen { sizeBytes -> CloudSyncOutcome(CloudSyncDirection.UP, pass.retries, sizeBytes) }
    }

    /** Uploads [document] over the version read; returns the size written. */
    private suspend fun upload(
        pass: SyncPass,
        document: CloudDocument,
        replace: Boolean,
    ): Answer<Int, Failure> = cloudDocumentRepository.encode(document)
        .coThen { payload ->
            CloudSaveWrite(
                payload = payload,
                schemaVersion = document.schemaVersion,
                summaryHeader = document.summary.toHeaderValue(),
                expectedVersion = pass.cloud?.remote?.version,
                replace = replace,
                appVersion = pass.appVersion,
            )
        }
        .coFlatMap { write ->
            remoteCloudSaveRepository.write(write)
                .coFlatMap { version -> recordSynced(pass, document, version) }
                .coThen { write.payload.size }
        }
        .thenFailure { failure -> regressionAsDecision(failure, pass, document) }

    /** `422`: nothing was written; the user chooses between the two. */
    private fun regressionAsDecision(
        failure: Failure,
        pass: SyncPass,
        document: CloudDocument,
    ): Failure = if (failure is CloudSyncFailure.DataRegression) {
        CloudSyncFailure.DecisionRequired(
            decision = CloudSyncDecision.DataRegression(
                device = document.summary,
                cloud = pass.cloud?.document?.summary,
            ),
            message = failure.message,
        )
    } else {
        failure
    }

    /** The cloud holds [document] as [version]: the store is told first, then the sync is recorded. */
    private suspend fun recordSynced(
        pass: SyncPass,
        document: CloudDocument,
        version: CloudSaveVersion,
    ): Answer<Unit, Failure> = when (val kept = cloudDocumentRepository.onSynced(document)) {
        is Answer.Failure -> {
            recordOwner(pass.account, version)
            Answer.Failure(CloudSyncFailure.SyncedDocumentNotKept(kept.value))
        }

        is Answer.Success -> cloudSyncStateRepository.markSynced(
            owner = pass.account,
            version = version,
            atMillis = nowMillis(),
            changeGeneration = pass.changeGeneration,
        )
    }

    /**
     * The device now holds the account's data, but the sync did not end well: the cloud save is of a newer format, or
     * the store could not keep the document.
     */
    private suspend fun recordOwner(
        account: CloudUserId,
        version: CloudSaveVersion,
    ): Answer<Unit, Failure> = cloudSyncStateRepository.updateRecord { record ->
        record.copy(ownerUid = account, version = version)
    }.coThen { }

    private fun outcomeOf(
        pass: SyncPass,
        step: CloudSyncStep,
        merged: CloudDocument,
        direction: CloudSyncDirection,
        sizeBytes: Int,
    ): CloudSyncOutcome = CloudSyncOutcome(
        direction = direction,
        retries = pass.retries,
        sizeBytes = sizeBytes,
        restored = CloudSyncOutcomeRules.restoredOf(pass.device, pass.cloud?.document),
        anomalies = if (step is CloudSyncStep.Merge) {
            merged.mergeAnomaliesSince(pass.device)
        } else {
            emptySet()
        },
    )

    private fun nowMillis(): Long = clock.now().toEpochMilliseconds()

    private fun Answer<CloudSyncOutcome, Failure>.isVersionConflict(): Boolean =
        this is Answer.Failure && value is CloudSyncFailure.VersionConflict

    /** The cloud save as read: its version on the server and its decoded content. */
    private data class CloudSnapshot(
        val remote: RemoteCloudSave,
        val document: CloudDocument,
    )

    /** Everything one attempt works with, read at its start. */
    private data class SyncPass(
        val account: CloudUserId,
        val mode: CloudSyncMode,
        val retries: Int,
        val appVersion: String,
        val cloud: CloudSnapshot?,
        val device: CloudDocument,
        val record: CloudSyncRecord,
        val changeGeneration: Long,
    ) {

        /** The device synced with this account before, and its cloud save is gone. */
        val isSaveDeletedElsewhere: Boolean
            get() = cloud == null && record.ownerUid == account && record.version != null
    }

    private companion object {
        /** Attempts of one sync when other devices keep writing first (`412`). */
        const val MAX_ATTEMPTS = 3
        const val DECISION_REQUIRED = "The user must choose before the sync goes on"
        const val NEWER_SCHEMA = "The cloud save comes from a newer app: nothing is uploaded"
        const val SAVE_DELETED_ELSEWHERE = "The cloud save was deleted from another device: nothing is uploaded"
    }
}
