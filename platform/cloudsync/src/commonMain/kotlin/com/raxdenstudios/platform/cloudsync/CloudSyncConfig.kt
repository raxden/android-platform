package com.raxdenstudios.platform.cloudsync

import kotlin.time.Clock

/**
 * What the library needs to know about the app.
 *
 * @property baseUrl The API that keeps the cloud saves of the app, ending in `/` (`https://api.example.com/`). It must
 * follow the contract described in the README of the module: `v1/save` and `v1/account` hang from it.
 * @property isAccountAvailable Whether this build can sign in with Google, that is, whether the app also loads
 * `AuthDILibrary` of platform-auth. With `false` nobody is ever signed in, nothing syncs and
 * `ObserveCloudAccountUseCase` answers `CloudAccount.Unavailable`.
 * @property clock The time written in the documents (`CloudDocumentStamp.savedAtMillis`) and kept as the last sync.
 * Only an app that can change its own time, in debug builds for example, needs to pass one. It is never bound in Koin.
 * @throws IllegalArgumentException if [baseUrl] is blank or does not end in `/`.
 */
class CloudSyncConfig(
    val baseUrl: String,
    val isAccountAvailable: Boolean,
    val clock: Clock = Clock.System,
) {

    init {
        require(baseUrl.isNotBlank()) { "baseUrl is blank" }
        require(baseUrl.endsWith("/")) { "baseUrl must end in /: $baseUrl" }
    }
}
