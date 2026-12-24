package io.github.nahaichukplaton.blstats.feature.profile

import android.os.Looper
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/**
 * После теста выполняет всё, что осталось в очереди главного потока. `AndroidUiDispatcher.Main` один на все тесты JVM:
 * если тест с остановленными часами закончился, пока задача диспетчера ещё в очереди, Robolectric очередь очищает, а
 * диспетчер считает задачу запланированной и больше ничего не запускает. Тогда у следующих тестов не доходят строки
 * Paging. Ставится снаружи правила Compose: `@get:Rule(order = 0)`.
 */
class DrainMainLooper : ExternalResource() {
    override fun after() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }
}
