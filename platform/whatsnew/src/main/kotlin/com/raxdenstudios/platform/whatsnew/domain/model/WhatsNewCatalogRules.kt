package com.raxdenstudios.platform.whatsnew.domain.model

/**
 * The rules a [WhatsNewCatalog] must follow and the choice of the release to show.
 */
internal object WhatsNewCatalogRules {

    private val ITEMS_RANGE = 1..4

    /**
     * Checks every release of [catalog]: its version must be exactly `x.y.z` (no suffix), it
     * must have from 1 to 4 items, and no other release may have the same version.
     *
     * Throws [IllegalArgumentException] with a message that names the version of the first entry
     * that breaks a rule, so a wrong catalog fails at app start and is easy to find.
     */
    fun validate(
        catalog: WhatsNewCatalog,
    ) {
        catalog.releases.forEach { release ->
            val parsed = AppVersion.parse(release.version)
            require(parsed != null && parsed.toString() == release.version) {
                "What's new entry \"${release.version}\": the version must be x.y.z, such as 1.16.0"
            }
            require(release.items.size in ITEMS_RANGE) {
                "What's new entry \"${release.version}\": it has ${release.items.size} items, " +
                    "it must have from ${ITEMS_RANGE.first} to ${ITEMS_RANGE.last}"
            }
        }
        val duplicate = catalog.releases.groupBy { release -> release.version }
            .entries
            .firstOrNull { (_, releases) -> releases.size > 1 }
            ?.key
        require(duplicate == null) {
            "What's new entry \"$duplicate\": the version appears more than once, it must have one entry"
        }
    }

    /**
     * Returns the newest release with [lastSeen] < version <= [installed], or null when there is
     * none. Older releases in the range are not returned: the user only sees the newest news.
     * Releases whose version cannot be read are skipped.
     */
    fun newestInRange(
        catalog: WhatsNewCatalog,
        lastSeen: AppVersion,
        installed: AppVersion,
    ): WhatsNewRelease? = catalog.releases
        .mapNotNull { release -> AppVersion.parse(release.version)?.let { version -> version to release } }
        .filter { (version, _) -> version > lastSeen && version <= installed }
        .maxByOrNull { (version, _) -> version }
        ?.second
}
