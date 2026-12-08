package com.raxdenstudios.platform.games.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.provider.GamesAchievementIdProvider
import com.raxdenstudios.platform.games.domain.model.GamesAchievementKey
import com.raxdenstudios.platform.games.domain.model.GamesAchievementsSync
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesSession
import timber.log.Timber

/**
 * The Play Games achievements of the signed-in player. Every call needs a [GamesSession.SignedIn] session and fails
 * with [GamesFailure.NotSignedIn] otherwise, without calling the SDK: once the app disables Play Games the session is
 * never signed in, so its kill switch covers achievements too. An achievement whose SDK call fails is reported in
 * [GamesAchievementsSync.failed], never as a failure of the whole call, except when no activity is attached
 * ([Failure.ResourceNotFound]), which fails the whole call so the caller can send it again once one is.
 *
 * A key with no Play Games id (a key the app did not map to an id in `GamesDILibrary`) is logged as an error and
 * skipped: it is in neither [GamesAchievementsSync.unlocked] nor [GamesAchievementsSync.failed], since no later call
 * can unlock it.
 */
internal interface GamesAchievementsRepository {

    /**
     * Unlocks in Play Games every achievement in [unlocked] that is still locked there, reading the achievements from
     * the server first; the ones already unlocked are not sent again. [GamesFailure.NotSignedIn] without a signed-in
     * session, [Failure.ResourceNotFound] without an attached activity; any other failure means Play Games could not
     * be read and nothing was sent.
     */
    suspend fun reconcile(
        unlocked: Set<GamesAchievementKey>,
    ): Answer<GamesAchievementsSync, Failure>

    /**
     * Unlocks in Play Games every achievement in [keys] without reading them first. Each one that fails is listed in
     * [GamesAchievementsSync.failed]. The whole call fails only with [GamesFailure.NotSignedIn], or with
     * [Failure.ResourceNotFound] when no activity is attached (some of [keys] may have been unlocked before it was
     * lost; sending them again is a no-op).
     */
    suspend fun unlock(
        keys: Set<GamesAchievementKey>,
    ): Answer<GamesAchievementsSync, Failure>
}

internal class GamesAchievementsRepositoryImpl(
    private val sessionLocalDataSource: GamesSessionLocalDataSource,
    private val playGamesDataSource: PlayGamesDataSource,
    private val achievementIdProvider: GamesAchievementIdProvider,
) : GamesAchievementsRepository {

    override suspend fun reconcile(
        unlocked: Set<GamesAchievementKey>,
    ): Answer<GamesAchievementsSync, Failure> = whenSignedIn {
        playGamesDataSource.loadUnlockedAchievementIds().coFlatMap { unlockedInPlayGames ->
            unlockEach(unlocked.toAchievementIds().lockedIn(unlockedInPlayGames))
        }
    }

    override suspend fun unlock(
        keys: Set<GamesAchievementKey>,
    ): Answer<GamesAchievementsSync, Failure> = whenSignedIn { unlockEach(keys.toAchievementIds()) }

    private suspend fun whenSignedIn(
        block: suspend () -> Answer<GamesAchievementsSync, Failure>,
    ): Answer<GamesAchievementsSync, Failure> = if (isSignedIn()) {
        block()
    } else {
        Answer.Failure(GamesFailure.NotSignedIn(NOT_SIGNED_IN))
    }

    /** The Play Games id of each key; the keys without one are logged as an error and left out. */
    private fun Set<GamesAchievementKey>.toAchievementIds(): Map<GamesAchievementKey, String> {
        val achievementIds = achievementIdProvider.getAchievementIds()
        val (mapped, unmapped) = partition { key -> key in achievementIds }
        unmapped.forEach { key -> Timber.e("No Play Games achievement id for the key ${key.value}") }
        return mapped.associateWith { key -> achievementIds.getValue(key) }
    }

    /** The achievements whose Play Games id is not in [unlockedIds]. */
    private fun Map<GamesAchievementKey, String>.lockedIn(
        unlockedIds: Set<String>,
    ): Map<GamesAchievementKey, String> = filterValues { achievementId -> achievementId !in unlockedIds }

    /**
     * Unlocks each achievement in turn. Losing the activity ([Failure.ResourceNotFound]) stops the loop and fails the
     * whole call, as every later call would fail the same way; any other failure only adds the key to `failed`.
     */
    private suspend fun unlockEach(
        achievementIds: Map<GamesAchievementKey, String>,
    ): Answer<GamesAchievementsSync, Failure> {
        val unlocked = mutableSetOf<GamesAchievementKey>()
        val failed = mutableSetOf<GamesAchievementKey>()
        for ((key, achievementId) in achievementIds) {
            when (val result = playGamesDataSource.unlockAchievement(achievementId)) {
                is Answer.Success -> unlocked += key

                is Answer.Failure -> if (result.value is Failure.ResourceNotFound) {
                    return Answer.Failure(result.value)
                } else {
                    failed += key
                }
            }
        }
        return Answer.Success(GamesAchievementsSync(unlocked = unlocked, failed = failed))
    }

    private suspend fun isSignedIn(): Boolean =
        sessionLocalDataSource.getSession().getValueOrDefault(GamesSession.Unknown) is GamesSession.SignedIn

    private companion object {
        const val NOT_SIGNED_IN = "No player is signed in to Play Games"
    }
}
