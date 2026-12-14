package io.github.nahaichukplaton.blstats.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Холодный старт без профиля и с профилем: так видно, что профиль даёт на реальном телефоне.
 *
 * Запуск:
 * ```
 * ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
 * -Pandroid.testInstrumentationRunnerArguments.class=io.github.nahaichukplaton.blstats.baselineprofile.StartupBenchmark
 * ```
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupWithoutCompilation() = startup(CompilationMode.None())

    @Test
    fun startupWithBaselineProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun startup(compilationMode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilationMode,
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS,
    ) {
        val driver = AppDriver(this)
        driver.startApp()
        // startActivityAndWait возвращается с первым кадром (после системного сплэша). Без ожидания
        // трасса обрывается раньше reportFullyDrawn, и timeToFullDisplayMs не попадает в замер.
        driver.awaitFullyDrawn()
    }

    private companion object {
        const val ITERATIONS = 10
    }
}
