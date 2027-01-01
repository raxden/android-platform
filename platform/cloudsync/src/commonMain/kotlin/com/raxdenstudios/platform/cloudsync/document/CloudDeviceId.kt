package com.raxdenstudios.platform.cloudsync.document

import kotlin.jvm.JvmInline

/**
 * The installation of the app that writes a document: a random UUID created the first time it is needed and kept on the
 * device. It is never a hardware id, and a reinstall gets a new one. Use it to keep separate counters per device, so
 * two devices never overwrite each other's.
 */
@JvmInline
value class CloudDeviceId(
    val value: String,
)
