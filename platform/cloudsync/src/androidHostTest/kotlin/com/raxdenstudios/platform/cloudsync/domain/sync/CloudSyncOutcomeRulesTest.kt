package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDirection
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class CloudSyncOutcomeRulesTest {

    @Test
    fun `Given each case When the direction is asked Then it is down, up or merge`() {
        assertEquals(
            CloudSyncDirection.DOWN,
            CloudSyncOutcomeRules.directionOf(replacedDevice = true, device = save, cloud = save, merged = save),
        )
        assertEquals(
            CloudSyncDirection.UP,
            CloudSyncOutcomeRules.directionOf(replacedDevice = false, device = save, cloud = null, merged = save),
        )
        assertEquals(
            CloudSyncDirection.UP,
            CloudSyncOutcomeRules.directionOf(replacedDevice = false, device = save, cloud = empty, merged = save),
        )
        assertEquals(
            CloudSyncDirection.MERGE,
            CloudSyncOutcomeRules.directionOf(replacedDevice = false, device = empty, cloud = save, merged = save),
        )
    }

    @Test
    fun `Given a device without content When the cloud had some Then it is a restore`() {
        assertEquals(save.summary, CloudSyncOutcomeRules.restoredOf(device = empty, cloud = save))
        assertNull(CloudSyncOutcomeRules.restoredOf(device = save, cloud = save))
        assertNull(CloudSyncOutcomeRules.restoredOf(device = empty, cloud = null))
    }

    private companion object {
        val save = FakeCloudDocument(notes = setOf("a"))
        val empty = FakeCloudDocument()
    }
}
