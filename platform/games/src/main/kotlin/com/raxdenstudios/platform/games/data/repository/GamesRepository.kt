package com.raxdenstudios.platform.games.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.data.datasource.local.GamesSessionLocalDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesDataSource
import com.raxdenstudios.platform.games.data.datasource.remote.PlayGamesScreenResult
import com.raxdenstudios.platform.games.data.provider.GamesLeaderboardIdProvider
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesLeaderboard
import com.raxdenstudios.platform.games.domain.model.GamesSession
import kotlinx.coroutines.flow.Flow

/**
 * The Play Games session and the Play Games screens. [GamesSessionLocalDataSource] holds the session of the process;
 * every SDK call goes through [PlayGamesDataSource].
 */
internal interface GamesRepository {

    /** The session of [GamesSessionLocalDataSource]: emits the current one at once and again after every change. */
    fun observeSession(): Flow<Answer<GamesSession, Failure>>

    /** Whether an activity is attached to Play Games, which every SDK call needs; emits at once and on each change. */
    fun observeActivityAttached(): Flow<Answer<Boolean, Failure>>

    /**
     * Checks that the SDK can be used and reads whether the player is signed in (waiting for the automatic sign-in
     * of Play Games when it is still under way), storing and returning the session: unavailable
     * when Play services is missing or the SDK fails to start, signed out when the check fails (the player can still
     * sign in with `signIn`). A failure means the player could not be read after a successful sign-in check, or there
     * was no activity; the stored session is then left as it was.
     */
    suspend fun refreshSession(): Answer<GamesSession, Failure>

    /** Stores the session as [GamesSession.Unavailable] with [GamesSession.Unavailable.Reason.DISABLED]. */
    suspend fun disable(): Answer<GamesSession, Failure>

    /**
     * Runs the interactive sign-in and stores the resulting session. [GamesFailure.Unavailable] while Play Games
     * cannot be used and while the session is [GamesSession.Unknown] (no refresh has run yet, so Google Play services
     * has not been checked); a signed-in player is returned as is.
     */
    suspend fun signIn(): Answer<GamesSession, Failure>

    /** Opens the achievements screen; [GamesFailure.NotSignedIn] without a signed-in player. */
    suspend fun showAchievements(): Answer<Unit, Failure>

    /** Opens the leaderboards screen; [GamesFailure.NotSignedIn] without a signed-in player. */
    suspend fun showLeaderboards(): Answer<Unit, Failure>

    /**
     * Opens the screen of [leaderboard] on the view of its [GamesLeaderboard.timeSpan]; [GamesFailure.NotSignedIn]
     * without a signed-in player.
     */
    suspend fun showLeaderboard(
        leaderboard: GamesLeaderboard,
    ): Answer<Unit, Failure>
}

internal class GamesRepositoryImpl(
    private val sessionLocalDataSource: GamesSessionLocalDataSource,
    private val playGamesDataSource: PlayGamesDataSource,
    private val leaderboardIdProvider: GamesLeaderboardIdProvider,
) : GamesRepository {

    override fun observeSession(): Flow<Answer<GamesSession, Failure>> = sessionLocalDataSource.observeSession()

    override fun observeActivityAttached(): Flow<Answer<Boolean, Failure>> =
        playGamesDataSource.observeActivityAttached()

    override suspend fun refreshSession(): Answer<GamesSession, Failure> =
        when (val initialized = playGamesDataSource.initialize()) {
            is Answer.Failure -> store(GamesSession.Unavailable(initialized.value.toUnavailableReason()))
            is Answer.Success -> readSession(isAuthenticated = playGamesDataSource.isAuthenticated())
        }

    override suspend fun disable(): Answer<GamesSession, Failure> =
        store(GamesSession.Unavailable(GamesSession.Unavailable.Reason.DISABLED))

    override suspend fun signIn(): Answer<GamesSession, Failure> = when (val session = currentSession()) {
        is GamesSession.SignedIn -> Answer.Success(session)

        GamesSession.Unknown -> Answer.Failure(GamesFailure.Unavailable(PLAY_GAMES_NOT_CHECKED))

        is GamesSession.Unavailable -> Answer.Failure(GamesFailure.Unavailable(PLAY_GAMES_UNAVAILABLE))

        GamesSession.SignedOut ->
            playGamesDataSource.signIn().coFlatMap { isAuthenticated -> toSession(isAuthenticated) }
    }

    override suspend fun showAchievements(): Answer<Unit, Failure> =
        showScreen { playGamesDataSource.showAchievements() }

    override suspend fun showLeaderboards(): Answer<Unit, Failure> =
        showScreen { playGamesDataSource.showLeaderboards() }

    override suspend fun showLeaderboard(
        leaderboard: GamesLeaderboard,
    ): Answer<Unit, Failure> = showScreen {
        playGamesDataSource.showLeaderboard(
            leaderboardId = leaderboardIdProvider.getLeaderboardId(leaderboard),
            timeSpan = leaderboard.timeSpan,
        )
    }

    /** A failed check is not fatal: the player is taken as signed out and can sign in with `signIn`. */
    private suspend fun readSession(
        isAuthenticated: Answer<Boolean, Failure>,
    ): Answer<GamesSession, Failure> = when (isAuthenticated) {
        is Answer.Failure -> if (isAuthenticated.value is Failure.ResourceNotFound) {
            isAuthenticated
        } else {
            store(GamesSession.SignedOut)
        }

        is Answer.Success -> toSession(isAuthenticated.value)
    }

    private suspend fun toSession(
        isAuthenticated: Boolean,
    ): Answer<GamesSession, Failure> = if (isAuthenticated) {
        playGamesDataSource.getCurrentPlayer().coFlatMap { player -> store(GamesSession.SignedIn(player)) }
    } else {
        store(GamesSession.SignedOut)
    }

    /** A screen closed with a sign-out (from the Play Games screen itself) leaves the session signed out. */
    private suspend fun showScreen(
        show: suspend () -> Answer<PlayGamesScreenResult, Failure>,
    ): Answer<Unit, Failure> {
        if (currentSession() !is GamesSession.SignedIn) {
            return Answer.Failure(GamesFailure.NotSignedIn(NOT_SIGNED_IN))
        }
        return show().coFlatMap { result ->
            if (result == PlayGamesScreenResult.SIGNED_OUT) {
                sessionLocalDataSource.updateSession(GamesSession.SignedOut)
            } else {
                Answer.Success(Unit)
            }
        }
    }

    private suspend fun currentSession(): GamesSession =
        sessionLocalDataSource.getSession().getValueOrDefault(GamesSession.Unknown)

    private suspend fun store(
        session: GamesSession,
    ): Answer<GamesSession, Failure> =
        sessionLocalDataSource.updateSession(session).coFlatMap { Answer.Success(session) }

    private fun Failure.toUnavailableReason(): GamesSession.Unavailable.Reason = when (this) {
        is GamesFailure.Unavailable -> GamesSession.Unavailable.Reason.NO_PLAY_SERVICES
        else -> GamesSession.Unavailable.Reason.ERROR
    }

    private companion object {
        const val PLAY_GAMES_UNAVAILABLE = "Play Games is not available"
        const val PLAY_GAMES_NOT_CHECKED = "Play Games has not been checked in this process yet"
        const val NOT_SIGNED_IN = "No player is signed in to Play Games"
    }
}
