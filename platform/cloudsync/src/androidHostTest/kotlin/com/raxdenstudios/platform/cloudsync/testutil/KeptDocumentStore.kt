package com.raxdenstudios.platform.cloudsync.testutil

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStamp
import com.raxdenstudios.platform.cloudsync.document.CloudDocumentStore
import com.raxdenstudios.platform.core.domain.model.Failure
import java.util.UUID

/**
 * The store of the README, "Keep the last synced document": a three-way merge with the last synced document, used only
 * when it belongs to the same cloud save. Written as `saveId|note,note`.
 */
internal class KeptDocumentStore(
    var notes: Set<String>,
) : CloudDocumentStore {

    private var kept: FakeCloudDocument? = null

    override suspend fun export(
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> = Answer.Success(documentOf(saveId = UUID.randomUUID().toString()))

    override suspend fun exportOver(
        cloud: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> = Answer.Success(documentOf((cloud as FakeCloudDocument).saveId))

    override suspend fun merge(
        document: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> {
        val cloud = document as FakeCloudDocument
        val base = kept?.takeIf { kept -> kept.saveId == cloud.saveId }?.notes.orEmpty()
        notes = (notes intersect cloud.notes) + (notes - base) + (cloud.notes - base)
        return Answer.Success(documentOf(cloud.saveId))
    }

    override suspend fun replace(
        document: CloudDocument,
        stamp: CloudDocumentStamp,
    ): Answer<CloudDocument, Failure> {
        notes = (document as FakeCloudDocument).notes
        return Answer.Success(documentOf(document.saveId))
    }

    override suspend fun encode(
        document: CloudDocument,
    ): Answer<ByteArray, Failure> {
        val content = document as FakeCloudDocument
        return Answer.Success("${content.saveId}|${content.notes.joinToString(",")}".encodeToByteArray())
    }

    override suspend fun decode(
        bytes: ByteArray,
    ): Answer<CloudDocument, Failure> {
        val (saveId, notes) = bytes.decodeToString().split("|")
        return Answer.Success(FakeCloudDocument(notes = notes.split(",").toSet(), saveId = saveId))
    }

    override suspend fun onSynced(
        document: CloudDocument,
    ): Answer<Unit, Failure> {
        kept = document as FakeCloudDocument
        return Answer.Success(Unit)
    }

    private fun documentOf(
        saveId: String?,
    ): FakeCloudDocument = FakeCloudDocument(notes = notes, saveId = saveId)
}
