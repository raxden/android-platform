package com.raxdenstudios.platform.cloudsync.testutil

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStamp
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore
import com.raxdenstudios.platform.core.domain.model.Failure

/** The notes of the device in memory, written as `schemaVersion|note,note`. Records every stamp it was given. */
internal class FakeCloudDocumentStore(
    var notes: Set<String> = emptySet(),
) : CloudDocumentStore {

    val stamps = mutableListOf<CloudDocumentStamp>()
    val synced = mutableListOf<CloudDocument>()

    override suspend fun export(
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> = signed(stamp)

    override suspend fun merge(
        document: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> {
        notes = notes + (document as FakeCloudDocument).notes
        return signed(stamp)
    }

    override suspend fun replace(
        document: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> {
        notes = (document as FakeCloudDocument).notes
        return signed(stamp)
    }

    override suspend fun encode(
        document: CloudDocument,
    ): Answer<ByteArray, Failure> {
        val notes = (document as FakeCloudDocument).notes
        return Answer.Success("${document.schemaVersion}|${notes.sorted().joinToString(",")}".encodeToByteArray())
    }

    override suspend fun decode(
        bytes: ByteArray,
    ): Answer<CloudDocument, Failure> {
        val (schemaVersion, notes) = bytes.decodeToString().split("|")
        return Answer.Success(
            FakeCloudDocument(
                notes = notes.split(",").filter { note -> note.isNotEmpty() }.toSet(),
                schemaVersion = schemaVersion.toInt(),
            ),
        )
    }

    override suspend fun onSynced(
        document: CloudDocument,
    ): Answer<Unit, Failure> {
        synced += document
        return Answer.Success(Unit)
    }

    private fun signed(
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> {
        stamps += stamp
        return Answer.Success(
            FakeCloudDocument(notes = notes, writer = stamp.deviceId, savedAtMillis = stamp.savedAtMillis),
        )
    }
}
