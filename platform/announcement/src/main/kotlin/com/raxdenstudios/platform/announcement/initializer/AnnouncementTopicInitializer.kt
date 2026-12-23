package com.raxdenstudios.platform.announcement.initializer

import android.content.Context
import androidx.startup.Initializer
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.coroutines.CoroutineScopeProvider
import com.raxdenstudios.commons.coroutines.ext.safeLaunch
import com.raxdenstudios.platform.announcement.domain.AnnouncementUserToggle
import com.raxdenstudios.platform.announcement.domain.SyncAnnouncementTopicUseCase
import com.raxdenstudios.platform.core.initializer.DIInitializer
import com.raxdenstudios.platform.device.initializer.CoroutineLoggerInitializer
import com.raxdenstudios.platform.device.initializer.TimberInitializer
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

/**
 * androidx.startup initializer that keeps the device's subscription to the announcements topic in line with the
 * app's [AnnouncementUserToggle]: subscribed while it is on, left while it is off ([SyncAnnouncementTopicUseCase]).
 * It syncs once at every process start, which restores a subscription FCM lost, then again whenever the toggle
 * changes, for the life of the process. It subscribes whatever the notification permission, so a user who grants it
 * later gets the next announcement. A failed sync is logged and retried on the next start or toggle change.
 *
 * ## Setup
 *
 * Opt-in: the library manifest does not declare it. Enable it from the app manifest, inside the androidx.startup
 * provider. It starts Koin first ([DIInitializer]), so the app must load `CoreDILibrary` and `AnnouncementDILibrary`
 * and bind its `AnnouncementUserToggle`:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.announcement.initializer.AnnouncementTopicInitializer"
 *     android:value="androidx.startup" />
 * ```
 */
class AnnouncementTopicInitializer :
    Initializer<Unit>,
    KoinComponent {

    private val coroutineScopeProvider: CoroutineScopeProvider by inject()
    private val syncAnnouncementTopicUseCase: SyncAnnouncementTopicUseCase by inject()
    private val userToggle: AnnouncementUserToggle by inject()

    override fun create(
        context: Context,
    ) {
        // safeLaunch: a failure reading the toggle is logged, never a crash at process start.
        coroutineScopeProvider.io.safeLaunch {
            userToggle.observe()
                .distinctUntilChanged()
                .collect { isEnabled -> sync(isEnabled) }
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        DIInitializer::class.java,
        // safeLaunch reports a failure through the installed CoroutineLogger, which writes to Timber.
        TimberInitializer::class.java,
        CoroutineLoggerInitializer::class.java,
    )

    private suspend fun sync(
        isEnabled: Boolean,
    ) {
        syncAnnouncementTopicUseCase(SyncAnnouncementTopicUseCase.Params(isEnabled))
            .onFailure { failure -> Timber.w("Announcement topic sync failed: ${failure.message}") }
    }
}
