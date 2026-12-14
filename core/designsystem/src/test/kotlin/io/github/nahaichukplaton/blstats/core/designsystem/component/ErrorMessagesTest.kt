package io.github.nahaichukplaton.blstats.core.designsystem.component

import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.model.DataError
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class ErrorMessagesTest {
    @Test
    fun `each error kind has its own message`() {
        assertEquals(R.string.ds_error_network, DataError.Network.messageRes())
        assertEquals(R.string.ds_error_not_found, DataError.NotFound.messageRes())
        assertEquals(R.string.ds_error_rate_limited, DataError.RateLimited().messageRes())
        assertEquals(R.string.ds_error_rate_limited, DataError.RateLimited(retryAfter = 30.seconds).messageRes())
        assertEquals(R.string.ds_error_unknown, DataError.Unknown().messageRes())
        assertEquals(R.string.ds_error_unknown, DataError.Unknown("HTTP 500").messageRes())
    }
}
