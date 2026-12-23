package com.raxdenstudios.platform.announcement.domain

/**
 * Port: the remote switch of announcements. While it says no, every announcement shows nothing
 * (`disabled_remotely`), whatever the user chose; the topic subscription is left as it is, so turning it back on works
 * with the next message.
 *
 * Optional: when the app binds none, announcements are always on. An app usually wraps platform-featureflag's
 * `IsFeatureFlagEnabledUseCase`, which already waits at most 2 s for the first fetch:
 *
 * ```kotlin
 * factory<AnnouncementsEnabledProvider> {
 *     val isFeatureFlagEnabledUseCase: IsFeatureFlagEnabledUseCase = get()
 *     object : AnnouncementsEnabledProvider {
 *         override suspend fun isEnabled(): Boolean =
 *             isFeatureFlagEnabledUseCase(IsFeatureFlagEnabledUseCase.Params(AppFlag.Announcements))
 *                 .getValueOrDefault(true)
 *     }
 * }
 * ```
 */
interface AnnouncementsEnabledProvider {

    /** Whether announcements may be shown; must not throw and should answer quickly (it runs on the FCM thread). */
    suspend fun isEnabled(): Boolean
}

/** Announcements always on: used when the app binds no [AnnouncementsEnabledProvider]. */
internal class AnnouncementsEnabledProviderImpl : AnnouncementsEnabledProvider {

    override suspend fun isEnabled(): Boolean = true
}
