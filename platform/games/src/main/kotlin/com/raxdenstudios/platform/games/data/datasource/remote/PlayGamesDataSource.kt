package com.raxdenstudios.platform.games.data.datasource.remote

import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.games.GamesActivityResultCodes
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.google.android.gms.games.achievement.Achievement
import com.google.android.gms.games.achievement.AchievementBuffer
import com.google.android.gms.games.leaderboard.Leaderboard
import com.google.android.gms.games.leaderboard.LeaderboardVariant
import com.raxdenstudios.commons.android.ActivityHolder
import com.raxdenstudios.commons.android.resumedActivity
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.flatMap
import com.raxdenstudios.commons.core.ext.thenFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coRunCatching
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.activity.GamesActivityBinder
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesPlayer
import com.raxdenstudios.platform.games.domain.model.GamesPlayerId
import com.raxdenstudios.platform.games.domain.model.GamesTimeSpan
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** How a Play Games screen (achievements, leaderboards) was closed. */
internal enum class PlayGamesScreenResult {
    /** The player came back; the session is unchanged. */
    CLOSED,

    /** The player signed out of Play Games from that screen. */
    SIGNED_OUT,
}

/**
 * Play Games Services v2. Every client is created from the attached activity ([GamesActivityBinder]). The SDK
 * starts itself at process start from its `PlayGamesInitProvider` (merged from the AAR), which arms its automatic
 * sign-in for the first activity created; [initialize] checks that Play Games can be used before any other call.
 * Cancelling the caller cancels the SDK call: a `CancellationException` is rethrown, never returned as a [Failure].
 */
internal interface PlayGamesDataSource {

    /**
     * Makes sure the SDK can be used: Google Play services is checked on every call, and `PlayGamesSdk.initialize`
     * runs until it first succeeds (a no-op once the init provider has started the SDK; a failed start is retried on
     * the next call). [GamesFailure.Unavailable] when Google Play services cannot be used on the device; any other
     * failure means the SDK threw.
     */
    suspend fun initialize(): Answer<Unit, Failure>

    /**
     * Whether the player is signed in. Never starts a sign-in: while the automatic sign-in Play Games runs when the
     * first activity is created is still under way, it waits for its result. Fails when no sign-in was ever attempted
     * in the process (the SDK was initialised after the first activity was created).
     */
    suspend fun isAuthenticated(): Answer<Boolean, Failure>

    /** Starts the interactive sign-in on the resumed activity; `false` when the player did not sign in. */
    suspend fun signIn(): Answer<Boolean, Failure>

    /**
     * The id and display name of the current Play Games player (`currentPlayer`). Fails without an attached activity
     * ([Failure.ResourceNotFound]) or when the SDK cannot read the player.
     */
    suspend fun getCurrentPlayer(): Answer<GamesPlayer, Failure>

    /** Opens the Play Games achievements screen and suspends until it is closed. */
    suspend fun showAchievements(): Answer<PlayGamesScreenResult, Failure>

    /** Opens the Play Games screen with every leaderboard and suspends until it is closed. */
    suspend fun showLeaderboards(): Answer<PlayGamesScreenResult, Failure>

    /**
     * Opens the Play Games screen of the leaderboard [leaderboardId] on its [timeSpan] view (public scores) and
     * suspends until it is closed.
     */
    suspend fun showLeaderboard(
        leaderboardId: String,
        timeSpan: GamesTimeSpan,
    ): Answer<PlayGamesScreenResult, Failure>

    /**
     * Whether an activity is attached, which every SDK call needs (without one they fail with
     * [Failure.ResourceNotFound]). Emits the current value at once and again on every change: `false` from the moment
     * the attached activity is destroyed until the next one is attached (e.g. across a recreation).
     */
    fun observeActivityAttached(): Flow<Answer<Boolean, Failure>>

    /**
     * The Play Games ids of the achievements the signed-in player has unlocked, read from the server
     * (`load(forceReload = true)`), not from the cache of Play services. Fails when the SDK returns no achievement
     * buffer at all (an `AnnotatedData` without data), instead of reporting that nothing is unlocked: the caller would
     * otherwise send every achievement again.
     */
    suspend fun loadUnlockedAchievementIds(): Answer<Set<String>, Failure>

    /**
     * Unlocks [achievementId] for the signed-in player and waits for the server (`unlockImmediate`), so a failure (no
     * network) is reported instead of being queued by Play services. Unlocking an unlocked achievement is a no-op.
     */
    suspend fun unlockAchievement(
        achievementId: String,
    ): Answer<Unit, Failure>

    /**
     * Submits [score] to the leaderboard [leaderboardId] for the signed-in player and waits for the server
     * (`submitScoreImmediate`), so a failure (no network) is reported instead of being queued by Play services. Play
     * Games keeps the best score of each view, so sending a worse or equal score changes nothing.
     */
    suspend fun submitScore(
        leaderboardId: String,
        score: Long,
    ): Answer<Unit, Failure>

    /**
     * The rank of the signed-in player on the public daily view of [leaderboardId]
     * (`loadCurrentPlayerLeaderboardScore`); `null` when the player has no score in that view or Play Games does not
     * know the rank.
     */
    suspend fun loadPlayerDailyRank(
        leaderboardId: String,
    ): Answer<Long?, Failure>

    /**
     * How many players have a score on the public daily view of [leaderboardId] (`loadLeaderboardMetadata`, read from
     * the server); `null` when Play Games does not know it.
     */
    suspend fun loadDailyScoreCount(
        leaderboardId: String,
    ): Answer<Long?, Failure>
}

/**
 * Activity callbacks and SDK calls run on the main thread ([DispatcherProvider.main]), so the attached activity, the
 * launcher and the screen in flight need no synchronisation; the once-per-process start is an [AtomicBoolean] all
 * the same, so the guard does not depend on that dispatcher. Bind it as a single instance.
 *
 * It holds one activity at a time and a new one replaces the previous: it assumes a single-activity app (the Play
 * Games, Google API and Play Core activities merged from libraries are plain `Activity`s, which the app does not
 * attach), so the replaced one is only ever the instance a recreation leaves behind.
 *
 * The Play Games screens are opened through an activity result launcher (`startActivityForResult`), because they
 * identify the game by the calling activity and report a sign-out with
 * [GamesActivityResultCodes.RESULT_RECONNECT_REQUIRED].
 */
// One wrapper of the SDK: every call needs the single attached activity this class holds, so it is not split.
@Suppress("TooManyFunctions")
internal class PlayGamesDataSourceImpl(
    context: Context,
    private val dispatcherProvider: DispatcherProvider,
) : PlayGamesDataSource,
    GamesActivityBinder,
    DefaultLifecycleObserver {

    private val appContext = context.applicationContext
    private val activityHolder = ActivityHolder()
    private var launcher: ActivityResultLauncher<Intent>? = null
    private var pendingScreen: CompletableDeferred<PlayGamesScreenResult>? = null
    private val sdkInitialized = AtomicBoolean(false)
    private val activityAttached = MutableStateFlow(false)

    override fun attach(
        activity: ComponentActivity,
    ) {
        if (activityHolder.activity === activity) return

        detach()
        activityHolder.attach(activity)
        launcher = registerPlayGamesLauncher(activity)
        activity.lifecycle.addObserver(this)
        activityAttached.value = true
    }

    override fun onDestroy(
        owner: LifecycleOwner,
    ) {
        if (activityHolder.activity === owner) detach()
    }

    override suspend fun initialize(): Answer<Unit, Failure> = withContext(dispatcherProvider.main) {
        when {
            !isPlayServicesAvailable() -> Answer.Failure(GamesFailure.Unavailable(NO_PLAY_SERVICES))

            sdkInitialized.get() -> Answer.Success(Unit)

            else -> coRunCatching { initializeSdk() }
                .thenFailure { error -> error.toUnknownError("Play Games could not be initialised") }
        }
    }

    override suspend fun isAuthenticated(): Answer<Boolean, Failure> =
        withAttachedActivity("Play Games session could not be checked") { activity ->
            PlayGames.getGamesSignInClient(activity).isAuthenticated().await().isAuthenticated
        }

    override suspend fun signIn(): Answer<Boolean, Failure> =
        withResumedActivity("Play Games sign-in failed") { activity ->
            PlayGames.getGamesSignInClient(activity).signIn().await().isAuthenticated
        }

    override suspend fun getCurrentPlayer(): Answer<GamesPlayer, Failure> =
        withAttachedActivity("Play Games player could not be read") { activity ->
            val player = PlayGames.getPlayersClient(activity).currentPlayer.await()
            GamesPlayer(id = GamesPlayerId(player.playerId), displayName = player.displayName)
        }

    override suspend fun showAchievements(): Answer<PlayGamesScreenResult, Failure> =
        showScreen("Play Games achievements could not be opened") { activity ->
            PlayGames.getAchievementsClient(activity).achievementsIntent.await()
        }

    override suspend fun showLeaderboards(): Answer<PlayGamesScreenResult, Failure> =
        showScreen("Play Games leaderboards could not be opened") { activity ->
            PlayGames.getLeaderboardsClient(activity).allLeaderboardsIntent.await()
        }

    override suspend fun showLeaderboard(
        leaderboardId: String,
        timeSpan: GamesTimeSpan,
    ): Answer<PlayGamesScreenResult, Failure> = showScreen("Play Games leaderboard could not be opened") { activity ->
        PlayGames.getLeaderboardsClient(activity)
            .getLeaderboardIntent(leaderboardId, timeSpan.toSdkTimeSpan(), LeaderboardVariant.COLLECTION_PUBLIC)
            .await()
    }

    override fun observeActivityAttached(): Flow<Answer<Boolean, Failure>> =
        activityAttached.map { attached -> Answer.Success(attached) }

    override suspend fun loadUnlockedAchievementIds(): Answer<Set<String>, Failure> =
        withAttachedActivity("Play Games achievements could not be loaded") { activity ->
            PlayGames.getAchievementsClient(activity).load(FORCE_RELOAD).await().get()?.toUnlockedIds()
        }.flatMap { unlockedIds -> unlockedIds.toAnswer(NO_ACHIEVEMENTS_LOADED) }

    override suspend fun unlockAchievement(
        achievementId: String,
    ): Answer<Unit, Failure> = withAttachedActivity("Play Games achievement could not be unlocked") { activity ->
        PlayGames.getAchievementsClient(activity).unlockImmediate(achievementId).await()
    }

    override suspend fun submitScore(
        leaderboardId: String,
        score: Long,
    ): Answer<Unit, Failure> = withAttachedActivity("Play Games score could not be submitted") { activity ->
        PlayGames.getLeaderboardsClient(activity).submitScoreImmediate(leaderboardId, score).await()
        Unit
    }

    override suspend fun loadPlayerDailyRank(
        leaderboardId: String,
    ): Answer<Long?, Failure> = withAttachedActivity("Play Games player rank could not be loaded") { activity ->
        PlayGames.getLeaderboardsClient(activity)
            .loadCurrentPlayerLeaderboardScore(
                leaderboardId,
                LeaderboardVariant.TIME_SPAN_DAILY,
                LeaderboardVariant.COLLECTION_PUBLIC,
            )
            .await()
            .get()
            ?.rank
            ?.takeIf { rank -> rank > 0 }
    }

    override suspend fun loadDailyScoreCount(
        leaderboardId: String,
    ): Answer<Long?, Failure> = withAttachedActivity("Play Games leaderboard could not be loaded") { activity ->
        PlayGames.getLeaderboardsClient(activity)
            .loadLeaderboardMetadata(leaderboardId, FORCE_RELOAD)
            .await()
            .get()
            ?.toDailyScoreCount()
    }

    /** Players with a score on the public daily view; `null` when Play Games does not know how many. */
    private fun Leaderboard.toDailyScoreCount(): Long? = variants
        .firstOrNull { variant ->
            variant.timeSpan == LeaderboardVariant.TIME_SPAN_DAILY &&
                variant.collection == LeaderboardVariant.COLLECTION_PUBLIC
        }
        ?.numScores
        ?.takeIf { count -> count > 0 }

    private fun GamesTimeSpan.toSdkTimeSpan(): Int = when (this) {
        GamesTimeSpan.DAILY -> LeaderboardVariant.TIME_SPAN_DAILY
        GamesTimeSpan.ALL_TIME -> LeaderboardVariant.TIME_SPAN_ALL_TIME
    }

    /** Reads the unlocked ids and releases the buffer, which holds a cursor of Play services. */
    private fun AchievementBuffer.toUnlockedIds(): Set<String> = try {
        filter { achievement -> achievement.state == Achievement.STATE_UNLOCKED }
            .map { achievement -> achievement.achievementId }
            .toSet()
    } finally {
        release()
    }

    /** `null` (no data returned by the SDK) is a failure, never an empty set. */
    private fun Set<String>?.toAnswer(
        failureMessage: String,
    ): Answer<Set<String>, Failure> = if (this == null) {
        Answer.Failure(Failure.Unknown(failureMessage))
    } else {
        Answer.Success(this)
    }

    /**
     * Marks the SDK as started only when `PlayGamesSdk.initialize` returns, so a failed start is retried. The call is
     * idempotent: after the init provider it only confirms the SDK is up.
     */
    private fun initializeSdk() {
        PlayGamesSdk.initialize(appContext)
        sdkInitialized.set(true)
    }

    private fun isPlayServicesAvailable(): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS

    /** Builds the screen's intent and launches it; one screen at a time. Waits for it to close outside the catch. */
    private suspend fun showScreen(
        errorMessage: String,
        buildIntent: suspend (ComponentActivity) -> Intent,
    ): Answer<PlayGamesScreenResult, Failure> = withContext(dispatcherProvider.main) {
        val currentLauncher = launcher
        when {
            pendingScreen != null -> Answer.Failure(Failure.Unknown(SCREEN_ALREADY_OPEN))

            currentLauncher == null -> Answer.Failure(Failure.ResourceNotFound(NO_RESUMED_ACTIVITY))

            else -> when (val intent = withResumedActivity(errorMessage, buildIntent)) {
                is Answer.Failure -> intent
                is Answer.Success -> Answer.Success(launchScreen(currentLauncher, intent.value))
            }
        }
    }

    private suspend fun launchScreen(
        launcher: ActivityResultLauncher<Intent>,
        intent: Intent,
    ): PlayGamesScreenResult {
        val screen = CompletableDeferred<PlayGamesScreenResult>().also { pendingScreen = it }
        try {
            launcher.launch(intent)
            return screen.await()
        } finally {
            pendingScreen = null
        }
    }

    private suspend fun <T> withAttachedActivity(
        errorMessage: String,
        block: suspend (ComponentActivity) -> T,
    ): Answer<T, Failure> = withContext(dispatcherProvider.main) {
        runWithActivity(activityHolder.activity, NO_ATTACHED_ACTIVITY, errorMessage, block)
    }

    private suspend fun <T> withResumedActivity(
        errorMessage: String,
        block: suspend (ComponentActivity) -> T,
    ): Answer<T, Failure> = withContext(dispatcherProvider.main) {
        runWithActivity(activityHolder.resumedActivity(), NO_RESUMED_ACTIVITY, errorMessage, block)
    }

    private suspend fun <T> runWithActivity(
        activity: ComponentActivity?,
        noActivityMessage: String,
        errorMessage: String,
        block: suspend (ComponentActivity) -> T,
    ): Answer<T, Failure> = if (activity == null) {
        Answer.Failure(Failure.ResourceNotFound(noActivityMessage))
    } else {
        coRunCatching { block(activity) }.thenFailure { error -> error.toUnknownError(errorMessage) }
    }

    private fun registerPlayGamesLauncher(
        activity: ComponentActivity,
    ): ActivityResultLauncher<Intent> = activity.activityResultRegistry.register(
        LAUNCHER_KEY,
        activity,
        ActivityResultContracts.StartActivityForResult(),
    ) { result -> pendingScreen?.complete(result.toScreenResult()) }

    private fun ActivityResult.toScreenResult(): PlayGamesScreenResult =
        if (resultCode == GamesActivityResultCodes.RESULT_RECONNECT_REQUIRED) {
            PlayGamesScreenResult.SIGNED_OUT
        } else {
            PlayGamesScreenResult.CLOSED
        }

    /** Releases the activity and its launcher; a screen still open is reported as closed. */
    private fun detach() {
        activityHolder.activity?.let { activity ->
            activity.lifecycle.removeObserver(this)
            activityHolder.detach(activity)
        }
        launcher?.unregister()
        launcher = null
        activityAttached.value = false
        pendingScreen?.complete(PlayGamesScreenResult.CLOSED)
    }

    private companion object {
        const val FORCE_RELOAD = true
        const val LAUNCHER_KEY = "com.raxdenstudios.platform.games.screen"
        const val NO_PLAY_SERVICES = "Google Play services is not available"
        const val NO_ATTACHED_ACTIVITY = "No activity attached to Play Games"
        const val NO_ACHIEVEMENTS_LOADED = "Play Games returned no achievements"
        const val NO_RESUMED_ACTIVITY = "No resumed activity to show Play Games"
        const val SCREEN_ALREADY_OPEN = "A Play Games screen is already open"
    }
}
