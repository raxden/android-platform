package com.raxdenstudios.platform.games.data.datasource.remote

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import app.cash.turbine.test
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.games.AchievementsClient
import com.google.android.gms.games.AnnotatedData
import com.google.android.gms.games.GamesActivityResultCodes
import com.google.android.gms.games.LeaderboardsClient
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.google.android.gms.games.achievement.Achievement
import com.google.android.gms.games.achievement.AchievementBuffer
import com.google.android.gms.games.leaderboard.Leaderboard
import com.google.android.gms.games.leaderboard.LeaderboardScore
import com.google.android.gms.games.leaderboard.LeaderboardVariant
import com.google.android.gms.tasks.Task
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.games.domain.model.GamesFailure
import com.raxdenstudios.platform.games.domain.model.GamesTimeSpan
import io.mockk.CapturingSlot
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class PlayGamesDataSourceImplTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val dispatcherProvider: DispatcherProvider = mockk {
        every { io } returns dispatcher
        every { main } returns dispatcher
        every { default } returns dispatcher
    }
    private val appContext: Context = mockk()
    private val context: Context = mockk {
        every { applicationContext } returns appContext
    }
    private val googleApiAvailability: GoogleApiAvailability = mockk()

    private lateinit var dataSource: PlayGamesDataSourceImpl

    @Before
    fun setUp() {
        mockkStatic(PlayGamesSdk::class)
        mockkStatic(GoogleApiAvailability::class)
        every { GoogleApiAvailability.getInstance() } returns googleApiAvailability
        every { PlayGamesSdk.initialize(any<Context>()) } returns Unit
        givenPlayServices(ConnectionResult.SUCCESS)
        dataSource = PlayGamesDataSourceImpl(context, dispatcherProvider)
    }

    @After
    fun tearDown() {
        unmockkStatic(PlayGamesSdk::class)
        unmockkStatic(GoogleApiAvailability::class)
    }

    private fun givenPlayServices(
        result: Int,
    ) {
        every { googleApiAvailability.isGooglePlayServicesAvailable(appContext) } returns result
    }

    @Test
    fun `Given Play services is available When initialized twice Then the SDK starts once and both succeed`() =
        runTest {
            assertEquals(Answer.Success(Unit), dataSource.initialize())
            assertEquals(Answer.Success(Unit), dataSource.initialize())

            verify(exactly = 1) { PlayGamesSdk.initialize(appContext) }
        }

    @Test
    fun `Given the SDK throws on the first start When initialized again Then the first fails and the next retries`() =
        runTest {
            every { PlayGamesSdk.initialize(any<Context>()) } throws IllegalStateException("boom") andThen Unit

            assertTrue(dataSource.initialize() is Answer.Failure)
            assertEquals(Answer.Success(Unit), dataSource.initialize())

            verify(exactly = 2) { PlayGamesSdk.initialize(appContext) }
        }

    @Test
    fun `Given Play services is unavailable When initialized Then it fails with Unavailable and skips the SDK`() =
        runTest {
            givenPlayServices(ConnectionResult.SERVICE_MISSING)

            val result = dataSource.initialize()

            assertTrue((result as Answer.Failure).value is GamesFailure.Unavailable)
            verify(exactly = 0) { PlayGamesSdk.initialize(any<Context>()) }
        }

    @Test
    fun `Given the SDK already started When Play services becomes unavailable Then it fails with Unavailable`() =
        runTest {
            assertEquals(Answer.Success(Unit), dataSource.initialize())
            givenPlayServices(ConnectionResult.SERVICE_DISABLED)

            val result = dataSource.initialize()

            assertTrue((result as Answer.Failure).value is GamesFailure.Unavailable)
            verify(exactly = 1) { PlayGamesSdk.initialize(appContext) }
        }

    @Test
    fun `Given no attached activity When unlocked achievements are loaded Then it fails with ResourceNotFound`() =
        runTest {
            val result = dataSource.loadUnlockedAchievementIds()

            assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
        }

    @Test
    fun `Given no attached activity When an achievement is unlocked Then it fails with ResourceNotFound`() = runTest {
        val result = dataSource.unlockAchievement("CgkI-id")

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
    }

    @Test
    fun `Given no attached activity When a score is submitted Then it fails with ResourceNotFound`() = runTest {
        val result = dataSource.submitScore("CgkI-board", 10_000L)

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
    }

    @Test
    fun `Given no attached activity When the player rank is loaded Then it fails with ResourceNotFound`() = runTest {
        val result = dataSource.loadPlayerDailyRank("CgkI-board")

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
    }

    @Test
    fun `Given no attached activity When the score count is loaded Then it fails with ResourceNotFound`() = runTest {
        val result = dataSource.loadDailyScoreCount("CgkI-board")

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
    }

    @Test
    fun `Given no attached activity When a leaderboard is shown Then it fails with ResourceNotFound`() = runTest {
        val result = dataSource.showLeaderboard("CgkI-board", GamesTimeSpan.DAILY)

        assertTrue((result as Answer.Failure).value is Failure.ResourceNotFound)
    }

    private fun activity(): ComponentActivity = mockk(relaxed = true)

    @Test
    fun `Given an activity When it is attached Then the screen launcher is registered with the library key`() {
        val registry: ActivityResultRegistry = mockk(relaxed = true)
        val activity: ComponentActivity = mockk(relaxed = true) {
            every { activityResultRegistry } returns registry
        }

        dataSource.attach(activity)

        verify(exactly = 1) {
            registry.register<Intent, ActivityResult>(
                "com.raxdenstudios.platform.games.screen",
                any<LifecycleOwner>(),
                any(),
                any(),
            )
        }
    }

    @Test
    fun `Given no activity was attached When the activity is observed Then it emits false`() = runTest {
        dataSource.observeActivityAttached().test {
            assertEquals(Answer.Success(false), awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `Given an activity When it is attached Then the observer emits true`() = runTest {
        dataSource.observeActivityAttached().test {
            assertEquals(Answer.Success(false), awaitItem())

            dataSource.attach(activity())

            assertEquals(Answer.Success(true), awaitItem())
        }
    }

    @Test
    fun `Given an attached activity When it is destroyed Then the observer emits false`() = runTest {
        val activity = activity()
        dataSource.attach(activity)

        dataSource.observeActivityAttached().test {
            assertEquals(Answer.Success(true), awaitItem())

            dataSource.onDestroy(activity)

            assertEquals(Answer.Success(false), awaitItem())
        }
    }

    @Test
    fun `Given an attached activity When another one is destroyed Then it stays attached`() = runTest {
        dataSource.attach(activity())

        dataSource.observeActivityAttached().test {
            assertEquals(Answer.Success(true), awaitItem())

            dataSource.onDestroy(activity())

            expectNoEvents()
        }
    }

    @Test
    fun `Given an attached activity When the same one is attached twice Then it stays true without a gap`() = runTest {
        val activity = activity()
        dataSource.attach(activity)

        dataSource.observeActivityAttached().test {
            assertEquals(Answer.Success(true), awaitItem())

            dataSource.attach(activity)

            expectNoEvents()
        }
    }

    @Test
    fun `Given the SDK returns no achievement buffer When unlocked achievements are loaded Then it fails`() = runTest {
        val activity = activity()
        val annotatedData: AnnotatedData<AchievementBuffer> = mockk { every { get() } returns null }
        val task: Task<AnnotatedData<AchievementBuffer>> = mockk {
            every { isComplete } returns true
            every { isCanceled } returns false
            every { exception } returns null
            every { result } returns annotatedData
        }
        val achievementsClient: AchievementsClient = mockk { every { load(true) } returns task }
        mockkStatic(PlayGames::class)
        try {
            every { PlayGames.getAchievementsClient(activity) } returns achievementsClient
            dataSource.attach(activity)

            val result = dataSource.loadUnlockedAchievementIds()

            assertTrue((result as Answer.Failure).value is Failure.Unknown)
        } finally {
            unmockkStatic(PlayGames::class)
        }
    }

    // region Play Games screens

    private class ScreenHarness(
        val activity: ComponentActivity,
        val launcher: ActivityResultLauncher<Intent>,
        val callback: CapturingSlot<ActivityResultCallback<ActivityResult>>,
    ) {
        fun deliver(
            resultCode: Int,
        ) = callback.captured.onActivityResult(ActivityResult(resultCode, null))
    }

    private fun resumedActivity(): ScreenHarness {
        val launcher: ActivityResultLauncher<Intent> = mockk(relaxed = true)
        val captured = slot<ActivityResultCallback<ActivityResult>>()
        val registry: ActivityResultRegistry = mockk {
            every {
                register<Intent, ActivityResult>(any(), any<LifecycleOwner>(), any(), capture(captured))
            } returns launcher
        }
        val lifecycle: Lifecycle = mockk(relaxed = true) {
            every { currentState } returns Lifecycle.State.RESUMED
        }
        val activity: ComponentActivity = mockk(relaxed = true) {
            every { activityResultRegistry } returns registry
            every { this@mockk.lifecycle } returns lifecycle
        }
        return ScreenHarness(activity, launcher, captured)
    }

    private fun <T> completedTask(
        value: T,
    ): Task<T> = mockk {
        every { isComplete } returns true
        every { isCanceled } returns false
        every { exception } returns null
        every { result } returns value
    }

    private fun <T> annotated(
        value: T?,
    ): AnnotatedData<T> = mockk { every { get() } returns value }

    private fun withPlayGames(
        block: suspend TestScope.() -> Unit,
    ) = runTest {
        mockkStatic(PlayGames::class)
        try {
            block()
        } finally {
            unmockkStatic(PlayGames::class)
        }
    }

    private fun givenAchievementsIntent(
        activity: ComponentActivity,
        intent: Intent,
    ) {
        val client: AchievementsClient = mockk {
            every { achievementsIntent } returns completedTask(intent)
        }
        every { PlayGames.getAchievementsClient(activity) } returns client
    }

    @Test
    fun `Given a resumed activity When the achievements screen returns RECONNECT_REQUIRED Then it is SIGNED_OUT`() =
        withPlayGames {
            val harness = resumedActivity()
            givenAchievementsIntent(harness.activity, mockk())
            dataSource.attach(harness.activity)

            val result = async(start = CoroutineStart.UNDISPATCHED) { dataSource.showAchievements() }
            harness.deliver(GamesActivityResultCodes.RESULT_RECONNECT_REQUIRED)

            assertEquals(Answer.Success(PlayGamesScreenResult.SIGNED_OUT), result.await())
        }

    @Test
    fun `Given a resumed activity When the achievements screen returns another code Then it is CLOSED`() =
        withPlayGames {
            val harness = resumedActivity()
            givenAchievementsIntent(harness.activity, mockk())
            dataSource.attach(harness.activity)

            val result = async(start = CoroutineStart.UNDISPATCHED) { dataSource.showAchievements() }
            harness.deliver(Activity.RESULT_CANCELED)

            assertEquals(Answer.Success(PlayGamesScreenResult.CLOSED), result.await())
        }

    @Test
    fun `Given a resumed activity When the leaderboards screen closes Then the intent is launched and it is CLOSED`() =
        withPlayGames {
            val harness = resumedActivity()
            val intent: Intent = mockk()
            val client: LeaderboardsClient = mockk {
                every { allLeaderboardsIntent } returns completedTask(intent)
            }
            every { PlayGames.getLeaderboardsClient(harness.activity) } returns client
            dataSource.attach(harness.activity)

            val result = async(start = CoroutineStart.UNDISPATCHED) { dataSource.showLeaderboards() }
            verify(exactly = 1) { harness.launcher.launch(intent) }
            harness.deliver(Activity.RESULT_OK)

            assertEquals(Answer.Success(PlayGamesScreenResult.CLOSED), result.await())
        }

    @Test
    fun `Given a screen is pending When another screen is requested Then it fails with Unknown`() = withPlayGames {
        val harness = resumedActivity()
        givenAchievementsIntent(harness.activity, mockk())
        dataSource.attach(harness.activity)
        val first = async(start = CoroutineStart.UNDISPATCHED) { dataSource.showAchievements() }

        val second = dataSource.showAchievements()

        assertTrue((second as Answer.Failure).value is Failure.Unknown)
        harness.deliver(Activity.RESULT_OK)
        assertEquals(Answer.Success(PlayGamesScreenResult.CLOSED), first.await())
    }

    @Test
    fun `Given a screen is pending When the activity is destroyed Then the screen completes as CLOSED`() =
        withPlayGames {
            val harness = resumedActivity()
            givenAchievementsIntent(harness.activity, mockk())
            dataSource.attach(harness.activity)
            val result = async(start = CoroutineStart.UNDISPATCHED) { dataSource.showAchievements() }

            dataSource.onDestroy(harness.activity)

            assertEquals(Answer.Success(PlayGamesScreenResult.CLOSED), result.await())
        }

    @Test
    fun `Given a daily time span When a leaderboard is shown Then the daily public intent is requested`() =
        withPlayGames {
            val harness = resumedActivity()
            val intent: Intent = mockk()
            val client = givenLeaderboardIntent(harness.activity, intent)
            dataSource.attach(harness.activity)

            val result = async(start = CoroutineStart.UNDISPATCHED) {
                dataSource.showLeaderboard("CgkI-board", GamesTimeSpan.DAILY)
            }
            harness.deliver(Activity.RESULT_OK)
            result.await()

            verify(exactly = 1) {
                client.getLeaderboardIntent(
                    "CgkI-board",
                    LeaderboardVariant.TIME_SPAN_DAILY,
                    LeaderboardVariant.COLLECTION_PUBLIC,
                )
            }
        }

    @Test
    fun `Given an all time span When a leaderboard is shown Then the all time public intent is requested`() =
        withPlayGames {
            val harness = resumedActivity()
            val intent: Intent = mockk()
            val client = givenLeaderboardIntent(harness.activity, intent)
            dataSource.attach(harness.activity)

            val result = async(start = CoroutineStart.UNDISPATCHED) {
                dataSource.showLeaderboard("CgkI-board", GamesTimeSpan.ALL_TIME)
            }
            harness.deliver(Activity.RESULT_OK)
            result.await()

            verify(exactly = 1) {
                client.getLeaderboardIntent(
                    "CgkI-board",
                    LeaderboardVariant.TIME_SPAN_ALL_TIME,
                    LeaderboardVariant.COLLECTION_PUBLIC,
                )
            }
        }

    private fun givenLeaderboardIntent(
        activity: ComponentActivity,
        intent: Intent,
    ): LeaderboardsClient {
        val client: LeaderboardsClient = mockk {
            every { getLeaderboardIntent(any<String>(), any<Int>(), any<Int>()) } returns completedTask(intent)
        }
        every { PlayGames.getLeaderboardsClient(activity) } returns client
        return client
    }

    // endregion

    // region Leaderboard and achievement reads

    private fun attachedActivity(): ComponentActivity = activity().also { dataSource.attach(it) }

    private fun givenRank(
        activity: ComponentActivity,
        rank: Long?,
    ) {
        val score: LeaderboardScore? = rank?.let { value -> mockk { every { this@mockk.rank } returns value } }
        val client: LeaderboardsClient = mockk {
            every {
                loadCurrentPlayerLeaderboardScore(
                    "CgkI-board",
                    LeaderboardVariant.TIME_SPAN_DAILY,
                    LeaderboardVariant.COLLECTION_PUBLIC,
                )
            } returns completedTask(annotated(score))
        }
        every { PlayGames.getLeaderboardsClient(activity) } returns client
    }

    private fun givenAchievements(
        activity: ComponentActivity,
        buffer: AchievementBuffer,
    ) {
        val client: AchievementsClient = mockk {
            every { load(true) } returns completedTask(annotated(buffer))
        }
        every { PlayGames.getAchievementsClient(activity) } returns client
    }

    private fun achievement(
        id: String,
        state: Int,
    ): Achievement = mockk {
        every { achievementId } returns id
        every { this@mockk.state } returns state
    }

    @Test
    fun `Given a positive rank When the player rank is loaded Then it returns the rank`() = withPlayGames {
        val activity = attachedActivity()
        givenRank(activity, 7L)

        assertEquals(Answer.Success<Long?>(7L), dataSource.loadPlayerDailyRank("CgkI-board"))
    }

    @Test
    fun `Given a zero rank When the player rank is loaded Then it returns null`() = withPlayGames {
        val activity = attachedActivity()
        givenRank(activity, 0L)

        assertEquals(Answer.Success<Long?>(null), dataSource.loadPlayerDailyRank("CgkI-board"))
    }

    @Test
    fun `Given a negative rank When the player rank is loaded Then it returns null`() = withPlayGames {
        val activity = attachedActivity()
        givenRank(activity, -1L)

        assertEquals(Answer.Success<Long?>(null), dataSource.loadPlayerDailyRank("CgkI-board"))
    }

    @Test
    fun `Given no player score When the player rank is loaded Then it returns null`() = withPlayGames {
        val activity = attachedActivity()
        givenRank(activity, null)

        assertEquals(Answer.Success<Long?>(null), dataSource.loadPlayerDailyRank("CgkI-board"))
    }

    private fun variant(
        timeSpan: Int,
        collection: Int,
        scores: Long,
    ): LeaderboardVariant = mockk {
        every { this@mockk.timeSpan } returns timeSpan
        every { this@mockk.collection } returns collection
        every { numScores } returns scores
    }

    private fun givenMetadata(
        activity: ComponentActivity,
        leaderboard: Leaderboard?,
    ) {
        val client: LeaderboardsClient = mockk {
            every { loadLeaderboardMetadata("CgkI-board", true) } returns completedTask(annotated(leaderboard))
        }
        every { PlayGames.getLeaderboardsClient(activity) } returns client
    }

    private fun leaderboardOf(
        vararg variants: LeaderboardVariant,
    ): Leaderboard = mockk { every { this@mockk.variants } returns arrayListOf(*variants) }

    @Test
    fun `Given several variants When the score count is loaded Then it picks the daily public one`() = withPlayGames {
        val activity = attachedActivity()
        givenMetadata(
            activity,
            leaderboardOf(
                variant(LeaderboardVariant.TIME_SPAN_ALL_TIME, LeaderboardVariant.COLLECTION_PUBLIC, 99L),
                variant(LeaderboardVariant.TIME_SPAN_DAILY, LeaderboardVariant.COLLECTION_FRIENDS, 55L),
                variant(LeaderboardVariant.TIME_SPAN_DAILY, LeaderboardVariant.COLLECTION_PUBLIC, 42L),
            ),
        )

        assertEquals(Answer.Success<Long?>(42L), dataSource.loadDailyScoreCount("CgkI-board"))
    }

    @Test
    fun `Given a daily public variant without scores When the score count is loaded Then it returns null`() =
        withPlayGames {
            val activity = attachedActivity()
            givenMetadata(
                activity,
                leaderboardOf(
                    variant(LeaderboardVariant.TIME_SPAN_DAILY, LeaderboardVariant.COLLECTION_PUBLIC, 0L),
                ),
            )

            assertEquals(Answer.Success<Long?>(null), dataSource.loadDailyScoreCount("CgkI-board"))
        }

    @Test
    fun `Given a count Play Games does not know When the score count is loaded Then it returns null`() = withPlayGames {
        val activity = attachedActivity()
        givenMetadata(
            activity,
            leaderboardOf(
                variant(LeaderboardVariant.TIME_SPAN_DAILY, LeaderboardVariant.COLLECTION_PUBLIC, -1L),
            ),
        )

        assertEquals(Answer.Success<Long?>(null), dataSource.loadDailyScoreCount("CgkI-board"))
    }

    @Test
    fun `Given no daily public variant When the score count is loaded Then it returns null`() = withPlayGames {
        val activity = attachedActivity()
        givenMetadata(
            activity,
            leaderboardOf(variant(LeaderboardVariant.TIME_SPAN_ALL_TIME, LeaderboardVariant.COLLECTION_PUBLIC, 10L)),
        )

        assertEquals(Answer.Success<Long?>(null), dataSource.loadDailyScoreCount("CgkI-board"))
    }

    @Test
    fun `Given no leaderboard metadata When the score count is loaded Then it returns null`() = withPlayGames {
        val activity = attachedActivity()
        givenMetadata(activity, null)

        assertEquals(Answer.Success<Long?>(null), dataSource.loadDailyScoreCount("CgkI-board"))
    }

    @Test
    fun `Given locked and unlocked achievements When they are loaded Then only unlocked ids are returned`() =
        withPlayGames {
            val activity = attachedActivity()
            val achievements = listOf(
                achievement("A", Achievement.STATE_UNLOCKED),
                achievement("B", Achievement.STATE_REVEALED),
                achievement("C", Achievement.STATE_HIDDEN),
                achievement("D", Achievement.STATE_UNLOCKED),
            )
            val buffer: AchievementBuffer = mockk(relaxed = true) {
                every { iterator() } answers { achievements.iterator() as MutableIterator<Achievement> }
            }
            givenAchievements(activity, buffer)

            val result = dataSource.loadUnlockedAchievementIds()

            assertEquals(Answer.Success(setOf("A", "D")), result)
            verify(exactly = 1) { buffer.release() }
        }

    // endregion
}
