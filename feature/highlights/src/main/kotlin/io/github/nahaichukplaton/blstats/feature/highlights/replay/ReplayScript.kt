package io.github.nahaichukplaton.blstats.feature.highlights.replay

import io.github.nahaichukplaton.blstats.feature.highlights.ReplayPhase
import kotlin.time.Duration
import kotlin.time.DurationUnit

/**
 * JavaScript для страницы веб-просмотрщика реплеев BeatLeader.
 *
 * У просмотрщика нет публичного JS API, поэтому скрипты опираются на его внутреннее устройство
 * (исходники: https://github.com/BeatLeader/BeatSaber-Web-Replays, `src/components/song.js` и
 * `song-controls.js`):
 * - с параметром `time` реплей открывается на паузе, запускает его пара событий сцены
 *   `usergesturereceive` + `gamemenuresume`;
 * - на паузу ставит событие сцены `pausegame`;
 * - время песни отдаёт `scene.components.song.getCurrentTime()` в секундах.
 *
 * Если просмотрщик поменяется, скрипты тихо перестанут работать: реплей откроется на паузе на
 * точке превью, и управлять им придётся кнопками самого просмотрщика.
 */
internal object ReplayScript {
    /** Имя объекта, через который страница сообщает приложению о старте и конце фрагмента. */
    const val BRIDGE_NAME = "BlStatsHost"

    private const val FIND_SCENE = "var scene = document.querySelector('a-scene');"
    private const val RESUME =
        "scene.emit('usergesturereceive', null, false); scene.emit('gamemenuresume', null, false);"

    /** Скрипт для загруженной страницы: в фазе [ReplayPhase.Full] без остановки в конце фрагмента. */
    fun forPhase(phase: ReplayPhase, stopAt: Duration): String =
        control(stopAt.takeUnless { phase == ReplayPhase.Full })

    /**
     * Запускает реплей, как только он загрузился, и ставит его на паузу в конце фрагмента.
     *
     * @param stopAt время песни, на котором фрагмент заканчивается; `null` — не останавливать.
     */
    fun control(stopAt: Duration?): String = """
        (function () {
            if (window.__blstatsTimer) { clearInterval(window.__blstatsTimer); }
            var stopAt = ${stopAt?.toDouble(DurationUnit.SECONDS)};
            var started = false;
            var ticks = 0;
            window.__blstatsStarted = false;
            window.__blstatsStopAt = stopAt;
            window.__blstatsTimer = setInterval(function () {
                $FIND_SCENE
                var song = scene && scene.components && scene.components.song;
                if (!song) { return; }
                if (!started) {
                    if (song.data.isPlaying) {
                        started = true;
                        window.__blstatsStarted = true;
                        $BRIDGE_NAME.onStarted();
                    } else if (!song.data.isReplayLoading && ticks++ % 10 === 0) {
                        $RESUME
                    }
                    return;
                }
                // Остановка не нужна (или уже сработала): таймер больше не тикает.
                if (window.__blstatsStopAt === null) {
                    clearInterval(window.__blstatsTimer);
                } else if (song.getCurrentTime() >= window.__blstatsStopAt) {
                    window.__blstatsStopAt = null;
                    clearInterval(window.__blstatsTimer);
                    scene.emit('pausegame', null, false);
                    $BRIDGE_NAME.onWindowEnded();
                }
            }, 100);
        })();
    """.trimIndent()

    /** Продолжает реплей и отменяет остановку в конце фрагмента. */
    val watchFull: String = """
        (function () {
            window.__blstatsStopAt = null;
            // До старта таймер нужен: он сообщит о старте и сам погаснет, раз остановки уже нет.
            if (window.__blstatsStarted && window.__blstatsTimer) { clearInterval(window.__blstatsTimer); }
            $FIND_SCENE
            if (scene) { $RESUME }
        })();
    """.trimIndent()

    /** Снимает паузу, например после возврата из фона. */
    val resume: String = """
        (function () {
            $FIND_SCENE
            if (scene) { $RESUME }
        })();
    """.trimIndent()

    /** Ставит реплей на паузу. */
    val pause: String = """
        (function () {
            $FIND_SCENE
            if (scene) { scene.emit('pausegame', null, false); }
        })();
    """.trimIndent()
}
