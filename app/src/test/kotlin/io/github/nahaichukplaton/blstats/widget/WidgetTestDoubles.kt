package io.github.nahaichukplaton.blstats.widget

import android.graphics.Bitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.background.CheckRequester
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Размеры для проверок размера: настоящий размер виджета даёт `SizeMode.Exact`. */
internal val COMPACT_SIZE = DpSize(110.dp, 60.dp)
internal val MEDIUM_SIZE = DpSize(180.dp, 110.dp)
internal val LARGE_SIZE = DpSize(250.dp, 190.dp)

class FakeCheckRequester : CheckRequester {
    var requests = 0
        private set

    /** Если задан, `checkNow` бросает его, как сбой WorkManager. */
    var failure: Throwable? = null

    override suspend fun checkNow() {
        failure?.let { throw it }
        requests++
    }
}

/** [WidgetPinner], который принимает или отклоняет запрос постановки. */
class FakePinner(var accepts: Boolean = true) : WidgetPinner {
    var requests = 0
        private set

    override val isSupported: Boolean = true

    override val pinRefused: StateFlow<Boolean> = MutableStateFlow(false)

    val kinds = mutableListOf<WidgetKind>()

    override fun startConfiguration(kind: WidgetKind) = Unit

    override fun requestPin(kind: WidgetKind): Boolean {
        requests++
        kinds += kind
        return accepts
    }
}

/**
 * Источник картинок, который считает загрузки и отдаёт пустую картинку по любому адресу. Пока [gate] задан, загрузка
 * ждёт его (медленная сеть); [finished] считает загрузки, дошедшие до конца, то есть не отменённые.
 */
class CountingImageSource : WidgetImageSource {
    val requests = mutableListOf<String?>()
    var finished = 0
        private set
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun load(url: String?, sizePx: Int): Bitmap? {
        requests += url
        gate?.await()
        finished++
        return url?.let { Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888) }
    }
}

class MutableTestClock(var now: Instant = Instant.parse("2026-12-01T10:00:00Z")) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now
}

internal fun testConfigStore(clock: Clock = MutableTestClock()) =
    DataStoreWidgetConfigStore(InMemoryPreferences(), clock)

internal fun testCompareConfigStore(clock: Clock = MutableTestClock()) =
    DataStoreCompareWidgetConfigStore(InMemoryPreferences(), clock)

/** [WidgetSizeSource] с заданными границами; нули — система размер не знает. */
class FakeWidgetSizeSource(
    var bounds: WidgetBounds = WidgetBounds(0, 0, 0, 0),
    var landscape: Boolean = false,
) : WidgetSizeSource {
    override fun boundsOf(widgetId: Int): WidgetBounds = bounds

    override fun isLandscape(): Boolean = landscape
}
