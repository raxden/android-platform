package com.raxdenstudios.platform.cloudsync.testutil

import com.raxdenstudios.platform.cloudsync.document.CloudDeviceId
import com.raxdenstudios.platform.cloudsync.document.CloudDocument
import com.raxdenstudios.platform.cloudsync.document.CloudSummary
import com.raxdenstudios.platform.cloudsync.document.CloudSyncAnomaly

/** The document of a small app of notes: a set of texts. A merge is the union. */
internal data class FakeCloudDocument(
    val notes: Set<String> = emptySet(),
    override val schemaVersion: Int = SCHEMA_VERSION,
    val writer: CloudDeviceId = CloudDeviceId("device-a"),
    val savedAtMillis: Long = 0L,
    val saveId: String? = null,
) : CloudDocument {

    override val isNewerThanSupported: Boolean = schemaVersion > SCHEMA_VERSION

    override val summary: CloudSummary = FakeCloudSummary(notes = notes.size)

    override fun hasSameContentAs(
        other: CloudDocument,
    ): Boolean = notes == (other as FakeCloudDocument).notes

    override fun mergeAnomaliesSince(
        before: CloudDocument,
    ): Set<CloudSyncAnomaly> = if (notes.size > MAX_NOTES && (before as FakeCloudDocument).notes.size <= MAX_NOTES) {
        setOf(FakeCloudSyncAnomaly.TOO_MANY_NOTES)
    } else {
        emptySet()
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val MAX_NOTES = 3
    }
}

internal data class FakeCloudSummary(
    val notes: Int,
) : CloudSummary {

    override val hasContent: Boolean = notes > 0

    override fun toHeaderValue(): String = """{"notes":$notes}"""
}

internal enum class FakeCloudSyncAnomaly : CloudSyncAnomaly {
    TOO_MANY_NOTES,
}
