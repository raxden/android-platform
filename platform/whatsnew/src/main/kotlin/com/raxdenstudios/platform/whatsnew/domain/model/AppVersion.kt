package com.raxdenstudios.platform.whatsnew.domain.model

/**
 * A `major.minor.patch` version, compared number by number (`1.10.0` is newer than `1.9.9`).
 */
internal data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {

    override fun compareTo(
        other: AppVersion,
    ): Int = compareValuesBy(this, other, AppVersion::major, AppVersion::minor, AppVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {

        private const val VERSION_PARTS = 3
        private val VERSION_PATTERN = Regex("""^(\d+)\.(\d+)\.(\d+)""")

        /** The version before any release, used when the user has not seen any news yet. */
        val ZERO = AppVersion(major = 0, minor = 0, patch = 0)

        /**
         * Reads the first three numbers of [value] and ignores anything after them, so
         * `"1.16.0-debug"` gives `1.16.0`. Returns null when [value] does not start with
         * `x.y.z` (`"1.16"`, `"v1.16.0"`) or a number does not fit in an [Int].
         */
        fun parse(
            value: String,
        ): AppVersion? {
            val numbers = VERSION_PATTERN.find(value.trim())
                ?.groupValues
                ?.drop(1)
                ?.mapNotNull { it.toIntOrNull() }
            return numbers
                ?.takeIf { it.size == VERSION_PARTS }
                ?.let { (major, minor, patch) -> AppVersion(major, minor, patch) }
        }
    }
}
