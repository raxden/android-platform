package com.raxdenstudios.platform.cloudsync.document

/**
 * The few facts that tell two documents apart. The library passes it on to the screens in `CloudSyncDecision`,
 * `CloudSyncOutcome` and `CloudSyncEvent`, where the app casts it to its own type to show it. Implement it with a data
 * class: the state of the account is compared by value, so a summary without `equals` would repeat emissions.
 */
interface CloudSummary {

    /**
     * Whether there is something the user would miss. It decides the first sync: when only one side has content nobody
     * is asked, when both have it the user chooses. Leave out what a fresh install also has, such as settings.
     */
    val hasContent: Boolean

    /**
     * The value of the `X-Save-Summary` header, which the server uses to refuse a write that loses data. Only
     * characters that are valid in an HTTP header (ASCII, one line).
     */
    fun toHeaderValue(): String
}
