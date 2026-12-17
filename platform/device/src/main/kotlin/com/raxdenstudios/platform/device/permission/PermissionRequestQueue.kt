package com.raxdenstudios.platform.device.permission

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs permission requests one after another. Two at once would stack two modals, and the commons
 * `PermissionsManager` ends a pending system request with a denial when another one starts.
 *
 * It must be a singleton, shared by every instance of the use case.
 */
internal class PermissionRequestQueue {

    private val mutex = Mutex()

    /**
     * Waits for the requests before this one and runs [request]. A request that fails or is cancelled,
     * while waiting or running, lets the next one go on.
     */
    suspend fun <T> enqueue(
        request: suspend () -> T,
    ): T = mutex.withLock { request() }
}
