package io.github.nahaichukplaton.blstats.core.database

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        BlStatsDatabase::class.java,
    )

    @Test
    fun `migration 1 to 2 adds the followed tables and keeps the old data`() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO players (id, name, avatarUrl, country, pp, rank, countryRank) " +
                    "VALUES ('p1', 'Alice', NULL, 'UA', 100.5, 7, 2)",
            )
        }

        val db = helper.runMigrationsAndValidate(dbName, 2, true)

        db.query("SELECT name, pp FROM players WHERE id = 'p1'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals("Alice", it.getString(0))
            assertEquals(100.5, it.getDouble(1), 0.0)
        }
        db.execSQL("INSERT INTO followed_players VALUES ('o', 'p1', 0, 'Alice', NULL, 1)")
        db.query("SELECT COUNT(*) FROM followed_players").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM followed_scores").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun `migration 2 to 3 adds the cache tables and keeps the old data`() {
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO players (id, name, avatarUrl, country, pp, rank, countryRank) " +
                    "VALUES ('p1', 'Alice', NULL, 'UA', 100.5, 7, 2)",
            )
            db.execSQL("INSERT INTO followed_players VALUES ('o', 'p1', 0, 'Alice', NULL, 1)")
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true)

        db.query("SELECT name FROM players WHERE id = 'p1'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals("Alice", it.getString(0))
        }
        db.query("SELECT COUNT(*) FROM followed_players").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.execSQL("INSERT INTO cache_stamps (`key`, loadedAt, empty) VALUES ('player:p1', 1000, 0)")
        db.query("SELECT loadedAt, empty FROM cache_stamps WHERE `key` = 'player:p1'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals(1000L, it.getLong(0))
            assertEquals(0, it.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM top_score_entries").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun `migration 3 to 4 adds the awards tables and keeps the old data`() {
        helper.createDatabase(dbName, 3).use { db ->
            db.execSQL(
                "INSERT INTO players (id, name, avatarUrl, country, pp, rank, countryRank) " +
                    "VALUES ('p1', 'Alice', NULL, 'UA', 100.5, 7, 2)",
            )
            db.execSQL("INSERT INTO cache_stamps (`key`, loadedAt, empty) VALUES ('player:p1', 1000, 0)")
        }

        val db = helper.runMigrationsAndValidate(dbName, 4, true)

        db.query("SELECT name FROM players WHERE id = 'p1'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals("Alice", it.getString(0))
        }
        db.query("SELECT COUNT(*) FROM cache_stamps").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.execSQL("INSERT INTO player_badges VALUES ('p1', 1, 'Badge', 'https://x/1.png', NULL, 100, 0)")
        db.execSQL(
            "INSERT INTO player_achievements VALUES ('p1', 1, 'Name', 'Description', NULL, 1, 2, 'Level', 100, 0)",
        )
        db.query("SELECT COUNT(*) FROM player_badges").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.query("SELECT maxLevel FROM player_achievements").use {
            it.moveToFirst()
            assertEquals(2, it.getInt(0))
        }
    }

    @Test
    fun `migration 4 to 5 adds the notification history and keeps the old data`() {
        helper.createDatabase(dbName, 4).use { db ->
            db.execSQL(
                "INSERT INTO players (id, name, avatarUrl, country, pp, rank, countryRank) " +
                    "VALUES ('p1', 'Alice', NULL, 'UA', 100.5, 7, 2)",
            )
        }

        val db = helper.runMigrationsAndValidate(dbName, 5, true)

        db.query("SELECT name FROM players WHERE id = 'p1'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals("Alice", it.getString(0))
        }
        db.query("SELECT COUNT(*) FROM notification_history").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
        val insert = "INSERT INTO notification_history (type, scoreId, playerId, playerName, avatarUrl, " +
            "leaderboardId, mapName, coverUrl, difficulty, mode, accuracy, pp, mineAccuracy, minePp, " +
            "scorePostedAt, detectedAt) VALUES ('NewScore', 5, 'p2', 'Bob', NULL, 'lb', 'Song', NULL, 9, " +
            "'Standard', 0.9, 300.0, NULL, NULL, 1000, 2000)"
        db.execSQL(insert)
        val duplicate = runCatching { db.execSQL(insert) }
        assertEquals(true, duplicate.isFailure)
    }

    @Test
    fun `migration 1 to 5 runs the whole chain`() {
        helper.createDatabase(dbName, 1).close()

        helper.runMigrationsAndValidate(dbName, 5, true).close()
    }

    private val dbName: String = ApplicationProvider.getApplicationContext<Context>().getDatabasePath(DB_NAME).path

    private companion object {
        const val DB_NAME = "migration-test"
    }
}
