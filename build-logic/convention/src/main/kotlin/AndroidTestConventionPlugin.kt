import com.android.build.api.dsl.TestExtension
import io.github.nahaichukplaton.blstats.buildlogic.configureAndroidCommon
import io.github.nahaichukplaton.blstats.buildlogic.configureDetekt
import io.github.nahaichukplaton.blstats.buildlogic.configureKotlin
import io.github.nahaichukplaton.blstats.buildlogic.libs
import io.github.nahaichukplaton.blstats.buildlogic.pluginId
import io.github.nahaichukplaton.blstats.buildlogic.sdk
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Модуль `com.android.test`: инструментальные тесты, которые гоняют собранное приложение
 * на устройстве (генерация baseline profile, macrobenchmark). Юнит-тестов в таких модулях нет.
 */
class AndroidTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("android-test"))

        extensions.configure<TestExtension> {
            configureAndroidCommon(this, defaultConfig, compileOptions)
            defaultConfig {
                targetSdk = libs.sdk("targetSdk")
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
        }

        configureKotlin()
        configureDetekt()
    }
}
