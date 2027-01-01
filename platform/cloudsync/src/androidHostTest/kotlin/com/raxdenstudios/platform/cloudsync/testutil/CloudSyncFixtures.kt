package com.raxdenstudios.platform.cloudsync.testutil

import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDecision
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncDirection
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncOutcome
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSyncRecord
import com.raxdenstudios.platform.cloudsync.domain.model.CloudUserId

internal object CloudSyncFixtures {

    val record = CloudSyncRecord(
        ownerUid = CloudUserId("uid-1"),
        version = CloudSaveVersion(42L),
        lastSyncedAtMillis = 1_000L,
        isDirty = false,
    )

    val summary = FakeCloudSummary(notes = 2)

    val outcome = CloudSyncOutcome(direction = CloudSyncDirection.MERGE, retries = 0, sizeBytes = 2_048)

    val firstSync = CloudSyncDecision.FirstSync(device = summary, cloud = summary)

    val otherAccount = CloudSyncDecision.OtherAccount(cloud = summary)

    val dataRegression = CloudSyncDecision.DataRegression(device = summary, cloud = summary)
}
