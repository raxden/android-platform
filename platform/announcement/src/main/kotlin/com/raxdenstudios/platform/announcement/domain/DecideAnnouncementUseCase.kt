package com.raxdenstudios.platform.announcement.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.coroutines.ext.coThen
import com.raxdenstudios.platform.announcement.data.repository.AnnouncementLogRepository
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementCheck
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementDecision
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementLog
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementMessage
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementOrigin
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementSkipReason
import com.raxdenstudios.platform.announcement.domain.rules.AnnouncementRules
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.notification.domain.AreNotificationsEnabledUseCase
import java.time.LocalDateTime

/**
 * Decides whether an announcement is shown, in this order: the notification permission
 * ([AnnouncementSkipReason.PermissionDenied]), then [AnnouncementRules] on the remote switch, the user toggle and the
 * log of broadcasts shown, then the app's [AnnouncementExtraRule], only when the rules would show it. Fails only when
 * the log cannot be read.
 */
internal interface DecideAnnouncementUseCase :
    SuspendUseCase<DecideAnnouncementUseCase.Params, AnnouncementDecision> {

    /**
     * @property languageTags The app languages, preferred first.
     * @property appVersionCode The installed version code; `null` when it cannot be read.
     * @property now The local date and time the message arrived.
     */
    data class Params(
        val message: AnnouncementMessage,
        val origin: AnnouncementOrigin,
        val languageTags: List<String>,
        val appVersionCode: Long?,
        val now: LocalDateTime,
    )
}

internal class DecideAnnouncementUseCaseImpl(
    private val areNotificationsEnabledUseCase: AreNotificationsEnabledUseCase,
    private val announcementsEnabledProvider: AnnouncementsEnabledProvider,
    private val userToggle: AnnouncementUserToggle,
    private val logRepository: AnnouncementLogRepository,
    private val extraRule: AnnouncementExtraRule?,
) : DecideAnnouncementUseCase {

    override suspend fun invoke(
        params: DecideAnnouncementUseCase.Params,
    ): Answer<AnnouncementDecision, Failure> {
        if (!hasNotificationPermission()) return Answer.Success(skip(AnnouncementSkipReason.PermissionDenied))
        val isRemotelyEnabled = announcementsEnabledProvider.isEnabled()
        val isUserEnabled = userToggle.isEnabled()
        return logRepository.read()
            .coThen { log -> AnnouncementRules.decide(toCheck(params, isRemotelyEnabled, isUserEnabled, log)) }
            .coThen { decision -> applyExtraRule(params, decision) }
    }

    // Read from the application context: a message usually wakes the app with no activity alive.
    private suspend fun hasNotificationPermission(): Boolean =
        areNotificationsEnabledUseCase(AreNotificationsEnabledUseCase.Params).getValueOrDefault(false)

    private suspend fun applyExtraRule(
        params: DecideAnnouncementUseCase.Params,
        decision: AnnouncementDecision,
    ): AnnouncementDecision {
        if (decision !is AnnouncementDecision.Show || extraRule == null) return decision
        return extraRule.check(params.message, params.origin)?.let(::skip) ?: decision
    }

    private fun toCheck(
        params: DecideAnnouncementUseCase.Params,
        isRemotelyEnabled: Boolean,
        isUserEnabled: Boolean,
        log: AnnouncementLog,
    ): AnnouncementCheck = AnnouncementCheck(
        message = params.message,
        origin = params.origin,
        languageTags = params.languageTags,
        appVersionCode = params.appVersionCode,
        isRemotelyEnabled = isRemotelyEnabled,
        isUserEnabled = isUserEnabled,
        now = params.now,
        lastBroadcastDay = log.lastBroadcastDay,
        shownIds = log.shownIds,
    )

    private fun skip(
        reason: AnnouncementSkipReason,
    ): AnnouncementDecision = AnnouncementDecision.Skip(reason)
}
