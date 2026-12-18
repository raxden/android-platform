package com.raxdenstudios.platform.whatsnew.domain.model

/**
 * The news of each app version, given by the app to the what's new module.
 *
 * The module shows only the newest release whose version is newer than the last one the
 * user saw and not newer than the installed one. Entries must use an `x.y.z` version and
 * have from 1 to 4 items: a catalog that breaks these rules fails when the module starts.
 * The order of [releases] does not matter.
 */
interface WhatsNewCatalog {

    /** The releases that have news, one per version. */
    val releases: List<WhatsNewRelease>
}
