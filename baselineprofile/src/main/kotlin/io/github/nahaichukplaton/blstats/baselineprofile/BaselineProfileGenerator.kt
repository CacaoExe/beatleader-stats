package io.github.nahaichukplaton.blstats.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Снимает baseline profile: какие классы и методы нужны при старте и на основных экранах.
 *
 * Запуск на подключённом телефоне (Android 13+ без root):
 * `./gradlew :app:generateReleaseBaselineProfile`. Результат попадает в
 * `app/src/release/generated/baselineProfiles/` и коммитится вместе с кодом.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /**
     * Только запуск до первого экрана. Попадает и в baseline profile, и в startup profile: по нему
     * R8 кладёт код старта в первый DEX-файл. Остальные экраны туда не добавляем, иначе раскладка
     * перестаёт помогать старту.
     */
    @Test
    fun startup() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true,
    ) {
        AppDriver(this).startApp()
    }

    /** Основные экраны: только в baseline profile. */
    @Test
    fun userJourney() = rule.collect(
        packageName = TARGET_PACKAGE,
        // Сценарий ходит в живой API: меньше прогонов — меньше запросов к BeatLeader.
        maxIterations = MAX_ITERATIONS,
    ) {
        val driver = AppDriver(this)
        driver.startApp()
        driver.browsePlayer()
        driver.compare()
        driver.followedActivity()
        driver.clans()
        driver.notifications()
    }

    private companion object {
        const val MAX_ITERATIONS = 5
    }
}
