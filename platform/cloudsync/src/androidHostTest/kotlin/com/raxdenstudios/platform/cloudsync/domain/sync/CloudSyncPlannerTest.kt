package com.raxdenstudios.platform.cloudsync.domain.sync

import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecision
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId
import com.raxdenstudios.platform.cloudsync.testutil.FakeCloudDocument
import org.junit.Assert.assertEquals
import org.junit.Test

internal class CloudSyncPlannerTest {

    @Test
    fun `Given the device belongs to the account When planning Then both merge`() {
        val step = CloudSyncPlanner.plan(ACCOUNT, ACCOUNT, withContent, withContent, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStep.Merge(withContent), step)
    }

    @Test
    fun `Given the device belongs to another account When planning Then the user is asked`() {
        val step = CloudSyncPlanner.plan(OTHER, ACCOUNT, withContent, withContent, CloudSyncMode.AUTOMATIC)

        assertEquals(
            CloudSyncStep.Ask(CloudSyncDecision.OtherAccount(cloud = withContent.summary)),
            step,
        )
    }

    @Test
    fun `Given another account whose cloud has no content When planning Then the decision has no cloud`() {
        val step = CloudSyncPlanner.plan(OTHER, ACCOUNT, withContent, empty, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStep.Ask(CloudSyncDecision.OtherAccount(cloud = null)), step)
    }

    @Test
    fun `Given a first sync with content on both sides When planning Then the user is asked`() {
        val step = CloudSyncPlanner.plan(null, ACCOUNT, withContent, withContent, CloudSyncMode.AUTOMATIC)

        val summary = withContent.summary
        assertEquals(CloudSyncStep.Ask(CloudSyncDecision.FirstSync(device = summary, cloud = summary)), step)
    }

    @Test
    fun `Given a first sync on a device without content When planning Then the cloud is merged in`() {
        val step = CloudSyncPlanner.plan(null, ACCOUNT, empty, withContent, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStep.Merge(withContent), step)
    }

    @Test
    fun `Given a first sync and no cloud save When planning Then the device merges with nothing`() {
        val step = CloudSyncPlanner.plan(null, ACCOUNT, withContent, null, CloudSyncMode.AUTOMATIC)

        assertEquals(CloudSyncStep.Merge(null), step)
    }

    @Test
    fun `Given the user chose to combine When planning Then both merge whoever owns the device`() {
        val step = CloudSyncPlanner.plan(OTHER, ACCOUNT, withContent, withContent, CloudSyncMode.COMBINE)

        assertEquals(CloudSyncStep.Merge(withContent), step)
    }

    @Test
    fun `Given the user chose the cloud When planning Then the device is replaced`() {
        val step = CloudSyncPlanner.plan(OTHER, ACCOUNT, withContent, withContent, CloudSyncMode.USE_CLOUD)

        assertEquals(CloudSyncStep.ReplaceDevice(withContent), step)
    }

    @Test
    fun `Given the user chose the cloud but there is none When planning Then the automatic rules apply`() {
        val step = CloudSyncPlanner.plan(null, ACCOUNT, withContent, null, CloudSyncMode.USE_CLOUD)

        assertEquals(CloudSyncStep.Merge(null), step)
    }

    @Test
    fun `Given the user chose this device When planning Then the cloud is replaced`() {
        val step = CloudSyncPlanner.plan(OTHER, ACCOUNT, withContent, withContent, CloudSyncMode.USE_DEVICE)

        assertEquals(CloudSyncStep.ReplaceCloud, step)
    }

    private companion object {
        val ACCOUNT = CloudUserId("uid-1")
        val OTHER = CloudUserId("uid-2")
        val withContent = FakeCloudDocument(notes = setOf("a"))
        val empty = FakeCloudDocument()
    }
}
