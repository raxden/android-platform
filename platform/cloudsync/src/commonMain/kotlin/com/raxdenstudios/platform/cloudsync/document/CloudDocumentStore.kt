package com.raxdenstudios.platform.cloudsync.document

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure

/**
 * The data of the app as a [CloudDocument]: read, written, and converted to bytes. The app implements it and binds it
 * in Koin; the merge rules live behind it. The library calls it under its sync lock, never twice at the same time, but
 * the app may change its data while a sync runs.
 *
 * **Errors.** Return an `Answer.Failure`: it ends the sync and leaves the cloud save as it was. An exception ends it
 * the same way: it becomes `CloudSyncFailure.MalformedPayload` in [decode] and `Failure.Unknown` in the rest. Never
 * swallow a `CancellationException`: the library lets it through, so the sync can be cancelled.
 *
 * **Threads.** [encode] and [decode] are called on `DispatcherProvider.default`. The other functions
 * are called on the dispatcher of whoever started the sync, which can be the main thread: change to another one to use
 * the disk.
 *
 * ## Usage
 *
 * ```kotlin
 * internal class NotesDocumentStore(
 *     private val notesRepository: NotesRepository,
 *     private val serializer: NotesDocumentSerializer,
 * ) : CloudDocumentStore {
 *
 *     override suspend fun merge(
 *         document: CloudDocument,
 *         stamp: CloudDocumentStamp,
 *     ): Answer<CloudDocument, Failure> = notesRepository
 *         .updateInTransaction { local -> NotesMerger.merge(local, (document as NotesDocument).notes) }
 *         .then { merged -> NotesDocument(notes = merged, stamp = stamp) }
 *
 *     // ...
 * }
 * ```
 */
interface CloudDocumentStore {

    /** The data on the device now, signed with [stamp]. It writes nothing. */
    suspend fun export(
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure>

    /**
     * The data on the device now, signed with [stamp], to upload in place of [cloud]: the user chose the device
     * (`CloudSyncChoice.USE_DEVICE`). It writes nothing. By default it is [export].
     *
     * Override it if the document has an id of its cloud save, and keep the id of [cloud]. It is still the same save,
     * so the other devices compare with the document they kept and also remove what this one does not have. With a new
     * id they would add both sides, and everything would come back.
     */
    suspend fun exportOver(
        cloud: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> = export(stamp)

    /**
     * Merges [document], read from the cloud, into the data on the device and returns the result as it was written,
     * signed with [stamp]: it is what is uploaded next.
     *
     * Merge with what the device holds at that moment, inside the transaction that writes it: the data may have
     * changed since [export]. Merging the same document again must change nothing, because a sync may repeat it.
     */
    suspend fun merge(
        document: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure>

    /**
     * Replaces the data on the device with [document], because the user chose it, and returns the result as it was
     * written, signed with [stamp]. The library has already saved a backup of what the device held.
     */
    suspend fun replace(
        document: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure>

    /** [document] as bytes, without compression: the library compresses them with gzip. */
    suspend fun encode(
        document: CloudDocument,
    ): Answer<ByteArray, Failure>

    /**
     * The document in [bytes], already decompressed. It must read every format an older version of the app wrote, and a
     * newer one as far as it understands it ([CloudDocument.isNewerThanSupported]).
     */
    suspend fun decode(
        bytes: ByteArray,
    ): Answer<CloudDocument, Failure>

    /**
     * The cloud holds [document]: the server accepted its upload, or it already had the same content. Keep it if the
     * app needs the last document that the device and the cloud had in common, for example for a three-way merge. It
     * does nothing by default.
     *
     * [document] is the one that was uploaded (from [export], [exportOver], [merge] or [replace]), or the result of
     * [merge] or [replace] when nothing had to be uploaded. The data on the device may have changed since then. It is
     * not called when the sync fails, stops to ask the user or finds a cloud save of a newer format, nor when a cloud
     * save is deleted.
     *
     * The cloud save can also be deleted and created again while this device does not sync, or the user can move to
     * another account. Then the kept document belongs to another save, and what the new one does not have would look
     * deleted. So an app that compares with the kept document must put a random id in its own document, created with
     * each new save and never changed, and must ignore the kept document when its id is not the one of the document
     * that [merge] receives. The README shows how.
     *
     * It is called before the library records the sync. A failure ends the sync with
     * `CloudSyncFailure.SyncedDocumentNotKept`, although the cloud already holds [document]: the changes stay pending
     * and a background sync, tried a limited number of times, calls it again. Keeping the same document twice must
     * change nothing.
     */
    suspend fun onSynced(
        document: CloudDocument,
    ): Answer<Unit, Failure> = Answer.Success(Unit)
}

/**
 * Who writes a document, and when.
 *
 * @property deviceId This installation.
 * @property appVersion Version name of the installed app (`1.22.0`).
 * @property savedAtMillis Now, in epoch milliseconds.
 */
data class CloudDocumentStamp(
    val deviceId: CloudDeviceId,
    val appVersion: String,
    val savedAtMillis: Long,
)
