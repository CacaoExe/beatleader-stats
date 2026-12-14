package io.github.nahaichukplaton.blstats.core.network.beatsaver

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class BeatSaverDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: BeatSaverDataSource

    private val hash = "2dddd6672560cb2c1d4c689ff31b5ea58ef1641e"

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).beatSaver
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `map is mapped with preview, cover and download urls`() = runTest {
        server.enqueueFixture("beatsaver/map_by_hash.json")

        val map = dataSource.getMap(hash).assertSuccess()

        assertEquals("/maps/hash/$hash", server.takeRequest().url.encodedPath)
        assertEquals(
            MapInfo(
                hash = hash,
                name = "Falling",
                subName = "",
                author = "Dropgun x Asketa & Natan Chaim",
                mapper = "Teuflum",
                coverUrl = "https://cfcdn.beatsaver.com/$hash.jpg",
                bpm = 126.0,
                duration = 194.seconds,
                previewUrl = "https://cfcdn.beatsaver.com/$hash.mp3",
                downloadUrl = "https://r2cdn.beatsaver.com/$hash.zip",
            ),
            map,
        )
    }

    @Test
    fun `version is matched by hash ignoring case`() = runTest {
        server.enqueueFixture("beatsaver/map_by_hash.json")

        val result = dataSource.getMap(hash.uppercase())

        assertInstanceOf(DataResult.Success::class.java, result)
    }

    @Test
    fun `map without a version for the requested hash is NotFound`() = runTest {
        server.enqueueFixture("beatsaver/map_by_hash.json")

        val result = dataSource.getMap("ffffffffffffffffffffffffffffffffffffffff")

        assertEquals(DataResult.Failure(DataError.NotFound), result)
    }

    @Test
    fun `unknown map is NotFound`() = runTest {
        server.enqueueFixture("beatsaver/map_not_found.json", code = 404)

        assertEquals(DataResult.Failure(DataError.NotFound), dataSource.getMap(hash))
    }
}
