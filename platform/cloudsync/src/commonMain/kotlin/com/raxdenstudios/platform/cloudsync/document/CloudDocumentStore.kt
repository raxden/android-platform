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
 * **Threads.** [encode] and [decode] are called on `DispatcherProvider.default`. [export], [merge] and [replace] are
 * called on the dispatcher of whoever started the sync, which can be the main thread: change to another one to use the
 * disk.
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
