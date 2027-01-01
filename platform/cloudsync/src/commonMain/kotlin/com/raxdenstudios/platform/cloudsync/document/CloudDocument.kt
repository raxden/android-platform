package com.raxdenstudios.platform.cloudsync.document

/**
 * All the data of the app that travels to the cloud: one document per account. The library never looks inside; it only
 * asks what it needs to decide what to do. The app implements it, normally with a data class, next to its
 * [CloudDocumentStore].
 *
 * The library only passes to a document, or to the store, other documents created by the same store. So the
 * implementation can cast them to its own type.
 */
interface CloudDocument {

    /** Version of the format of the document, sent to the server with it. */
    val schemaVersion: Int

    /**
     * Whether a newer version of the app wrote the document, in a format this one does not fully understand. Such a
     * document is merged into the device as far as it is understood, but nothing is uploaded over it.
     */
    val isNewerThanSupported: Boolean

    /** The few facts that describe the document to the user and to the server. */
    val summary: CloudSummary

    /**
     * Whether both documents hold the same data. Who wrote them, when, and with which version of the app does not
     * count: otherwise every sync would upload the document again.
     */
    fun hasSameContentAs(
        other: CloudDocument,
    ): Boolean

    /**
     * What is worth measuring in this document, the result of a merge, compared with [before], what the device held.
     * Empty when there is nothing to report. The library only publishes them (`CloudSyncEvent.MergeAnomaly`).
     */
    fun mergeAnomaliesSince(
        before: CloudDocument,
    ): Set<CloudSyncAnomaly>
}

/**
 * Something unusual but valid that a merge produced, for the analytics of the app. An enum of the app can implement it
 * directly: its constants already have a [name].
 */
interface CloudSyncAnomaly {

    val name: String
}
