package io.github.nahaichukplaton.blstats.core.database

import io.github.nahaichukplaton.blstats.core.database.entity.NotificationHistoryEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toClanEntities
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class RoomDatabaseCacheStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var database: BlStatsDatabase

    @Before
    fun setUp() {
        database = inMemoryDatabase()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `size is the sum of the database files that exist`() = runTest {
        val main = folder.newFile("blstats.db").apply { writeBytes(ByteArray(1000)) }
        val wal = folder.newFile("blstats.db-wal").apply { writeBytes(ByteArray(24)) }
        val missing = File(folder.root, "blstats.db-shm")
        val store = RoomDatabaseCacheStore(
            database = database,
            files = { listOf(main, wal, missing) },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        assertEquals(1024L, store.sizeBytes())
    }

    @Test
    fun `clearing keeps the notification history`() = runTest {
        val player = testPlayer()
        database.playerDao().upsertPlayer(player.toEntity(), player.toClanEntities())
        val entry = historyEntry(7)
        database.notificationHistoryDao().insertAll(listOf(entry))
        val store = RoomDatabaseCacheStore(database, { emptyList() }, StandardTestDispatcher(testScheduler))

        store.clear()

        assertNull(database.playerDao().observePlayer(player.id).first())
        assertEquals(listOf(entry), database.notificationHistoryDao().observeAll().first())
    }

    @Test
    fun `the history never emits an empty list while the cache is cleared`() = runTest {
        val entry = historyEntry(1)
        database.notificationHistoryDao().insertAll(listOf(entry))
        val emissions = mutableListOf<List<NotificationHistoryEntity>>()
        val job = launch(Dispatchers.IO) { database.notificationHistoryDao().observeAll().toList(emissions) }
        while (emissions.isEmpty()) delay(10)
        val store = RoomDatabaseCacheStore(database, { emptyList() }, Dispatchers.IO)

        store.clear()
        database.notificationHistoryDao().insertAll(listOf(entry.copy(id = 2, scoreId = 6)))
        withTimeout(5_000) { while (emissions.last().size < 2) delay(10) }
        job.cancel()

        assertTrue(emissions.none { it.isEmpty() })
    }

    @Test
    fun `every table except the history is cleared`() = runTest {
        val cleared = database.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name",
        ).use { c -> generateSequence { if (c.moveToNext()) c.getString(0) else null }.toList() }
        val store = RoomDatabaseCacheStore(database, { emptyList() }, StandardTestDispatcher(testScheduler))

        // Каждая пользовательская таблица, кроме истории, должна попасть под очистку.
        assertEquals(
            cleared.filterNot { it.startsWith("sqlite_") || it == "android_metadata" || it == "room_master_table" } -
                "notification_history",
            store.tablesToClear(),
        )
    }

    @Test
    fun `clearing succeeds with linked rows and keeps the history`() = runTest {
        // Проверка, что внешние ключи включены: иначе тест ничего не доказывает.
        val orphan = runCatching {
            database.openHelper.writableDatabase.execSQL(
                "INSERT INTO followed_scores (ownerId, scoreId) VALUES ('o', 999)",
            )
        }
        assertTrue(orphan.exceptionOrNull() is android.database.sqlite.SQLiteConstraintException)
        val following = FollowedPlayer("alice", "Alice", null, mutual = true)
        val feed = FollowedActivityStore(database)
        feed.replaceFollowing("owner", listOf(following))
        feed.replaceFeedOf("owner", "alice", listOf(testScore(1, "alice"), testScore(2, "alice")))
        val entry = historyEntry(7)
        database.notificationHistoryDao().insertAll(listOf(entry))
        val store = RoomDatabaseCacheStore(database, { emptyList() }, StandardTestDispatcher(testScheduler))

        store.clear()

        assertTrue(feed.observeScores("owner").first().isEmpty())
        assertEquals(listOf(entry), database.notificationHistoryDao().observeAll().first())
    }

    private fun historyEntry(id: Long) = NotificationHistoryEntity(
        id = id,
        type = "NewScore",
        scoreId = 5,
        playerId = "p",
        playerName = "Bob",
        avatarUrl = null,
        leaderboardId = "lb",
        mapName = "Song",
        coverUrl = null,
        difficulty = 9,
        mode = "Standard",
        accuracy = 0.9,
        pp = 300.0,
        mineAccuracy = null,
        minePp = null,
        scorePostedAt = 1_000,
        detectedAt = 2_000,
    )
}
