package io.github.nahaichukplaton.blstats.background

import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationDetector
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeFollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.notification.AlertNotifier
import io.github.nahaichukplaton.blstats.widget.CompareWidgetConfig
import io.github.nahaichukplaton.blstats.widget.InMemoryPreferences
import io.github.nahaichukplaton.blstats.widget.MAX_WIDGET_PLAYERS
import io.github.nahaichukplaton.blstats.widget.MutableTestClock
import io.github.nahaichukplaton.blstats.widget.WidgetConfig
import io.github.nahaichukplaton.blstats.widget.compareRefreshKey
import io.github.nahaichukplaton.blstats.widget.testCompareConfigStore
import io.github.nahaichukplaton.blstats.widget.testConfigStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundCheckTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val myProfile = FakeMyProfileRepository(alice.id)
    private val players = FakePlayerRepository()
    private val followed = FakeFollowedActivityRepository()
    private val settings = FakeNotificationSettingsRepository(NotificationSettings(enabled = true))
    private val notifier = FakeAlertNotifier()
    private val history = FakeNotificationHistory()
    private val log = RecordingBackgroundLog()
    private val widget = FakeWidgetController()
    private val scores = RecordingScores()
    private val clock = MutableTestClock()
    private val configs = testConfigStore(clock)
    private val compareConfigs = testCompareConfigStore(clock)
    private val pins = FakePinnedComparisonRepository(PinnedComparison(alice.id, bob.id))
    private val checkLog = DataStoreBackgroundCheckLog(InMemoryPreferences())
    private val reminder = testProfileReminder(myProfile, notifier, clock)

    private fun TestScope.check() = BackgroundCheck(
        myProfile = myProfile,
        players = players,
        followed = followed,
        scores = scores,
        notificationSettings = settings,
        baselines = settings,
        detector = NotificationDetector(),
        notifier = notifier,
        history = history,
        widget = widget,
        widgetConfigs = configs,
        compareWidgets = CompareWidgetBackground(pins, compareConfigs, players, scores, configs, clock),
        profileReminder = reminder,
        checkLog = checkLog,
        log = log,
        clock = clock,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `no time is stored when the check itself throws`() = runTest {
        followed.scoresRefresh = { error("boom") }

        val failure = runCatching { check().run() }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertNull(checkLog.lastCheckAt.first())
    }

    @Test
    fun `the time of the run is stored after it`() = runTest {
        clock.now = Instant.parse("2026-12-05T08:30:00Z")

        check().run()

        assertEquals(Instant.parse("2026-12-05T08:30:00Z"), checkLog.lastCheckAt.first())
    }

    @Test
    fun `the time is stored even when the network failed`() = runTest {
        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0, error = DataError.Network)) }
        clock.now = Instant.parse("2026-12-05T09:00:00Z")

        assertTrue(check().run())

        assertEquals(Instant.parse("2026-12-05T09:00:00Z"), checkLog.lastCheckAt.first())
    }

    @Test
    fun `a later run moves the stored time`() = runTest {
        check().run()
        clock.now = clock.now.plusSeconds(3_600)

        check().run()

        assertEquals(clock.now, checkLog.lastCheckAt.first())
    }

    private fun bobScore(id: Long, from: Score, pp: Double, daysLater: Long, modifiedScore: Int = from.modifiedScore) =
        FollowedScore(
            score = from.copy(
                id = id,
                playerId = bob.id,
                pp = pp,
                modifiedScore = modifiedScore,
                postedAt = from.postedAt.plusSeconds(daysLater * DAY),
            ),
            player = FollowedPlayer(bob.id, bob.name, avatarUrl = null, mutual = false),
        )

    private val oldBobScore get() = bobScore(100, SampleData.scores[3], pp = 100.0, daysLater = 0)

    @Test
    fun `the first run only remembers what is already there`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))

        val retry = check().run()

        assertFalse(retry)
        assertTrue(notifier.shown.isEmpty())
        assertEquals(listOf(alice.id), followed.scoresRefreshRequests)
        assertEquals(setOf(bob.id), settings.load().keys)
    }

    @Test
    fun `a new score after the first run is shown`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))
        check().run()
        val newer = bobScore(101, SampleData.scores[4], pp = 0.0, daysLater = 6, modifiedScore = 1_000)
        followed.setScores(alice.id, listOf(newer, oldBobScore))

        check().run()

        val (alerts, overflow) = notifier.shown.single()
        assertEquals(listOf(NotificationType.NewScore), alerts.map { it.type })
        assertEquals(101L, alerts.single().followed.score.id)
        assertEquals(0, overflow)
    }

    private suspend fun TestScope.firstRunThenNewScores(count: Int): List<Long> {
        followed.setScores(alice.id, listOf(oldBobScore))
        check().run()
        val ids = (1..count).map { 200L + it }
        val newer = ids.map { bobScore(it, SampleData.scores[4], pp = 0.0, daysLater = 5L + it, modifiedScore = 1_000) }
        followed.setScores(alice.id, newer + oldBobScore)
        return ids.reversed()
    }

    @Test
    fun `history gets every alert, also those over the limit of what is shown`() = runTest {
        val newestFirst = firstRunThenNewScores(count = 7)
        clock.now = Instant.parse("2026-12-10T12:00:00Z")

        check().run()

        val (recorded, at) = history.recorded.single()
        assertEquals(newestFirst, recorded.map { it.followed.score.id })
        assertEquals(Instant.parse("2026-12-10T12:00:00Z"), at)
        val (shown, overflow) = notifier.shown.single()
        assertEquals(5, shown.size)
        assertEquals(2, overflow)
        assertEquals(recorded.take(5), shown)
    }

    @Test
    fun `history is written before the notification is shown`() = runTest {
        firstRunThenNewScores(count = 1)
        var recordedWhenShown = -1
        val order = object : AlertNotifier by notifier {
            override fun show(alerts: List<NotificationAlert>, overflow: Int) {
                recordedWhenShown = history.recorded.size
            }
        }

        BackgroundCheck(
            myProfile = myProfile,
            players = players,
            followed = followed,
            scores = scores,
            notificationSettings = settings,
            baselines = settings,
            detector = NotificationDetector(),
            notifier = order,
            history = history,
            widget = widget,
            widgetConfigs = configs,
            compareWidgets = CompareWidgetBackground(pins, compareConfigs, players, scores, configs, clock),
            profileReminder = reminder,
            checkLog = checkLog,
            log = log,
            clock = clock,
            dispatcher = StandardTestDispatcher(testScheduler),
        ).run()

        assertEquals(1, recordedWhenShown)
    }

    @Test
    fun `a failing history does not stop the notification or the baselines`() = runTest {
        history.failure = IllegalStateException("disk is full")
        val newestFirst = firstRunThenNewScores(count = 2)

        val retry = check().run()

        assertFalse(retry)
        assertEquals(newestFirst, notifier.shown.single().first.map { it.followed.score.id })
        assertEquals(newestFirst.first(), settings.load().getValue(bob.id).lastScoreId)
        assertEquals(listOf("Could not record the notification history"), log.warnings.map { it.first })
    }

    @Test
    fun `nothing is recorded when there are no new scores`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))

        check().run()
        check().run()

        assertTrue(history.recorded.isEmpty())
    }

    @Test
    fun `a followed player beating my score on the same map is a beaten alert`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))
        check().run()
        // Alice играла Moonlight Run (скор 2, 301.7 pp); Bob выложил на той же карте 350 pp.
        val beat = bobScore(102, SampleData.scores[1], pp = 350.0, daysLater = 3)
        followed.setScores(alice.id, listOf(beat, oldBobScore))

        check().run()

        assertEquals(listOf(NotificationType.BeatenScore), notifier.shown.single().first.map { it.type })
    }

    @Test
    fun `nothing is checked while notifications are off`() = runTest {
        settings.setEnabled(false)
        followed.setScores(alice.id, listOf(oldBobScore))

        check().run()

        assertTrue(followed.scoresRefreshRequests.isEmpty())
        assertTrue(notifier.shown.isEmpty())
        assertEquals(1, widget.updates)
    }

    @Test
    fun `the profile is refreshed only when a widget needs it`() = runTest {
        settings.setEnabled(false)
        check().run()
        assertTrue(players.refreshRequests.isEmpty())

        widget.present = true
        check().run()

        assertEquals(listOf(alice.id), players.refreshRequests)
        assertEquals(2, widget.updates)
    }

    @Test
    fun `without a pinned profile there is nothing to check but the widget is redrawn`() = runTest {
        myProfile.setMyPlayerId(null)
        widget.present = true

        check().run()

        assertTrue(followed.scoresRefreshRequests.isEmpty())
        assertTrue(players.refreshRequests.isEmpty())
        assertEquals(1, widget.updates)
    }

    @Test
    fun `without a pinned profile the check reminds a day later and records nothing in the history`() = runTest {
        myProfile.setMyPlayerId(null)
        val check = check()
        check.run()
        assertEquals(0, notifier.remindersShown)

        clock.now = clock.now.plusSeconds(DAY)
        check.run()

        assertEquals(1, notifier.remindersShown)
        assertTrue(history.recorded.isEmpty())
    }

    @Test
    fun `there is no reminder while notifications are off`() = runTest {
        myProfile.setMyPlayerId(null)
        settings.setEnabled(false)
        widget.present = true
        val check = check()
        check.run()
        clock.now = clock.now.plusSeconds(DAY)

        check.run()

        assertEquals(0, notifier.remindersShown)
    }

    @Test
    fun `a check that finds a profile takes the reminder away even with notifications off`() = runTest {
        myProfile.setMyPlayerId(null)
        val check = check()
        check.run()
        clock.now = clock.now.plusSeconds(DAY)
        check.run()
        assertTrue(notifier.reminderVisible)

        settings.setEnabled(false)
        myProfile.setMyPlayerId(alice.id)
        check.run()

        assertFalse(notifier.reminderVisible)
    }

    @Test
    fun `a failed refresh asks for a retry`() = runTest {
        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0, error = DataError.Network)) }

        assertTrue(check().run())
    }

    @Test
    fun `an old score does not alert twice`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))
        check().run()

        check().run()

        assertTrue(notifier.shown.isEmpty())
        assertEquals(Instant.parse("2026-10-30T00:00:00Z"), settings.load().getValue(bob.id).lastPostedAt)
    }

    @Test
    fun `a failed scores refresh neither moves nor resets the baselines`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))
        val check = check()
        check.run()
        val before = settings.load()
        val newer = bobScore(101, SampleData.scores[4], pp = 0.0, daysLater = 6, modifiedScore = 1_000)
        followed.setScores(alice.id, listOf(newer, oldBobScore))
        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0, error = DataError.Network)) }

        assertTrue(check.run())

        assertEquals(before, settings.load())
        assertTrue(notifier.shown.isEmpty())
        // Когда сеть вернётся, пропущенный скор всё ещё новый.
        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0)) }
        check.run()
        assertEquals(101L, notifier.shown.single().first.single().followed.score.id)
    }

    @Test
    fun `switching notifications off during a run keeps the baselines cleared`() = runTest {
        followed.setScores(alice.id, listOf(oldBobScore))
        followed.scoresRefresh = {
            flow {
                settings.setEnabled(false)
                emit(FollowedLoadProgress(0, 0, 0))
            }
        }

        check().run()

        assertTrue(settings.load().isEmpty())
    }

    @Test
    fun `two runs at the same time are serialized`() = runTest {
        var active = 0
        var maxActive = 0
        followed.scoresRefresh = {
            flow {
                active++
                maxActive = maxOf(maxActive, active)
                delay(REFRESH_MILLIS)
                active--
                emit(FollowedLoadProgress(0, 0, 0))
            }
        }
        val check = check()

        listOf(async { check.run() }, async { check.run() }).awaitAll()

        assertEquals(2, followed.scoresRefreshRequests.size)
        assertEquals(1, maxActive)
    }

    private companion object {
        const val DAY = 86_400L
        const val REFRESH_MILLIS = 1_000L
    }

    // region Игроки виджетов

    private class RecordingScores(private val fake: FakeScoreRepository = FakeScoreRepository()) :
        ScoreRepository by fake {
        val latestRequests = mutableListOf<String>()
        val onMapRequests = mutableListOf<Pair<String, LeaderboardKey>>()

        /** Что делать в момент запроса скора (тест смотрит, что уже записано). */
        var onLatest: suspend (String) -> Unit = {}

        override suspend fun getScoreOnMap(
            playerId: String,
            key: LeaderboardKey,
            force: Boolean,
        ): DataResult<Score?> {
            onMapRequests += playerId to key
            return fake.getScoreOnMap(playerId, key, force)
        }

        override suspend fun refreshLatestScore(playerId: String): DataResult<Unit> {
            latestRequests += playerId
            onLatest(playerId)
            return DataResult.Success(Unit)
        }
    }

    private val comparePin = PinnedComparison(alice.id, bob.id)

    // Последний скор Боба в образцах: скор 4.
    private val bobsLatest = SampleData.scores.first { it.id == 4L }

    @Test
    fun `a compare widget alone refreshes the pair, the opponent score and my score on that map`() = runTest {
        settings.setEnabled(false)
        widget.compareIds = listOf(3)
        clock.now = Instant.parse("2026-12-02T08:00:00Z")

        check().run()

        assertEquals(listOf(alice.id, bob.id), players.refreshRequests)
        assertEquals(listOf(bob.id), scores.latestRequests)
        assertEquals(listOf(alice.id to bobsLatest.key), scores.onMapRequests)
        assertEquals(clock.now, configs.refreshedAt(compareRefreshKey(comparePin)))
    }

    @Test
    fun `the pair is marked refreshed only after the scores are requested`() = runTest {
        settings.setEnabled(false)
        widget.compareIds = listOf(3)
        var markedWhenRequested: Boolean? = null
        scores.onLatest = { markedWhenRequested = configs.refreshedAt(compareRefreshKey(comparePin)) != null }

        check().run()

        assertEquals(false, markedWhenRequested)
        assertTrue(configs.refreshedAt(compareRefreshKey(comparePin)) != null)
    }

    @Test
    fun `a failed request leaves the pair unmarked and asks for a retry`() = runTest {
        settings.setEnabled(false)
        widget.compareIds = listOf(3)
        players.error = DataError.Network

        assertTrue(check().run())

        assertNull(configs.refreshedAt(compareRefreshKey(comparePin)))
    }

    @Test
    fun `a profile widget and a compare widget share the request for the same player`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        widget.compareIds = listOf(3)

        check().run()

        assertEquals(listOf(alice.id, bob.id), players.refreshRequests)
    }

    @Test
    fun `the opponent latest score is not requested twice when a profile widget already did it`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        configs.save(1, WidgetConfig(playerId = bob.id, showLastScore = true))
        widget.compareIds = listOf(3)

        check().run()

        assertEquals(listOf(bob.id), scores.latestRequests)
        // Мой скор на карте соперника всё равно запрашивается.
        assertTrue(scores.onMapRequests.isNotEmpty())
    }

    @Test
    fun `the pair counts toward the player limit`() = runTest {
        settings.setEnabled(false)
        val others = (1..MAX_WIDGET_PLAYERS).map { "10$it" }
        widget.ids = others.indices.map { it + 1 }
        others.forEachIndexed { i, id -> configs.save(i + 1, WidgetConfig(playerId = id)) }
        widget.compareIds = listOf(99)

        check().run()

        assertEquals(others, players.refreshRequests)
        assertTrue(scores.latestRequests.isEmpty())
    }

    @Test
    fun `the opponent score is skipped when no compare widget shows it`() = runTest {
        settings.setEnabled(false)
        widget.compareIds = listOf(3)
        compareConfigs.save(3, CompareWidgetConfig(showLastScore = false))

        check().run()

        assertEquals(listOf(alice.id, bob.id), players.refreshRequests)
        assertTrue(scores.latestRequests.isEmpty())
        assertTrue(scores.onMapRequests.isEmpty())
    }

    @Test
    fun `with nothing pinned a compare widget refreshes nothing and its stale config goes`() = runTest {
        settings.setEnabled(false)
        pins.unpin()
        widget.compareIds = listOf(3)
        compareConfigs.save(3, CompareWidgetConfig())
        compareConfigs.save(8, CompareWidgetConfig())

        check().run()

        assertTrue(players.refreshRequests.isEmpty())
        assertEquals(setOf(3), compareConfigs.all().keys)
    }

    @Test
    fun `saved configs of both kinds stay when no widget is listed, pending ones too`() = runTest {
        // An empty widget list (e.g. right after an update) must not wipe the settings of placed widgets.
        settings.setEnabled(false)
        configs.save(1, WidgetConfig())
        compareConfigs.save(3, CompareWidgetConfig())
        compareConfigs.savePending(CompareWidgetConfig(showWins = false))

        check().run()

        assertEquals(setOf(1), configs.all().keys)
        assertEquals(setOf(3), compareConfigs.all().keys)
        assertEquals(CompareWidgetConfig(showWins = false), compareConfigs.pending())
        assertTrue(players.refreshRequests.isEmpty())
    }

    @Test
    fun `a widget that shows another player refreshes that player and remembers when`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(7)
        configs.save(7, WidgetConfig(playerId = bob.id))
        clock.now = Instant.parse("2026-12-02T08:00:00Z")

        check().run()

        // Not my profile: nothing but the chosen player is requested.
        assertEquals(listOf(bob.id), players.refreshRequests)
        assertEquals(clock.now, configs.refreshedAt(bob.id))
        assertEquals(null, configs.refreshedAt(alice.id))
    }

    @Test
    fun `widgets share one request per player and a widget without a config shows my profile`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1, 2, 3)
        configs.save(2, WidgetConfig(playerId = bob.id))
        configs.save(3, WidgetConfig(playerId = bob.id))

        check().run()

        assertEquals(listOf(alice.id, bob.id), players.refreshRequests)
    }

    @Test
    fun `the last score is requested only for players whose widget shows it`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1, 2)
        configs.save(1, WidgetConfig(showLastScore = true))
        configs.save(2, WidgetConfig(playerId = bob.id))

        check().run()

        assertEquals(listOf(alice.id), scores.latestRequests)
    }

    @Test
    fun `the refresh time is written after the last score so an open widget rereads the fresh score`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        configs.save(1, WidgetConfig(showLastScore = true))
        val seen = mutableListOf<Instant?>()
        scores.onLatest = { seen += configs.refreshedAt(it) }

        check().run()

        assertEquals(listOf<Instant?>(null), seen)
        assertEquals(clock.now, configs.refreshedAt(alice.id))
    }

    @Test
    fun `the number of players per check is capped`() = runTest {
        settings.setEnabled(false)
        val ids = (1..MAX_WIDGET_PLAYERS + 5).toList()
        widget.ids = ids
        ids.forEach { configs.save(it, WidgetConfig(playerId = "10$it", showLastScore = true)) }

        check().run()

        assertEquals(MAX_WIDGET_PLAYERS, players.refreshRequests.size)
        assertEquals(MAX_WIDGET_PLAYERS, scores.latestRequests.size)
    }

    @Test
    fun `configs of widgets that no longer exist are removed`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        configs.save(1, WidgetConfig())
        configs.save(99, WidgetConfig(playerId = bob.id))

        check().run()

        assertEquals(setOf(1), configs.all().keys)
        assertEquals(listOf(alice.id), players.refreshRequests)
    }

    @Test
    fun `a chosen player who does not exist does not ask for a retry`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        configs.save(1, WidgetConfig(playerId = "unknown"))

        assertFalse(check().run())
        assertEquals(null, configs.refreshedAt("unknown"))
    }

    @Test
    fun `a network failure for a widget player asks for a retry`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        configs.save(1, WidgetConfig(playerId = bob.id))
        players.error = DataError.Network

        assertTrue(check().run())
        assertEquals(null, configs.refreshedAt(bob.id))
    }

    @Test
    fun `a widget bound during the check is not treated as stale`() = runTest {
        settings.setEnabled(false)
        widget.ids = listOf(1)
        configs.save(1, WidgetConfig())
        // The launcher binds widget 5 and its config is written right after the id list was read.
        widget.afterWidgetIds = { configs.save(5, WidgetConfig(playerId = bob.id)) }

        check().run()

        assertEquals(setOf(1, 5), configs.all().keys)
    }

    // endregion
}
