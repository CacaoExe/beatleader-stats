import io.github.nahaichukplaton.blstats.buildlogic.configureRobolectricTests
import io.github.nahaichukplaton.blstats.buildlogic.library
import io.github.nahaichukplaton.blstats.buildlogic.libs
import io.github.nahaichukplaton.blstats.buildlogic.withAndroidPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Compose UI-тесты на Robolectric: Robolectric, JUnit 4 и compose-ui-test.
 * Порядок относительно android application/library плагина не важен.
 */
class AndroidUiTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        configureRobolectricTests()

        withAndroidPlugin {
            dependencies {
                add("testImplementation", platform(libs.library("compose-bom")))
                add("testImplementation", libs.library("compose-ui-test-junit4"))
                // Пустая activity, в которую createComposeRule() кладёт содержимое.
                add("debugImplementation", libs.library("compose-ui-test-manifest"))
            }
        }
    }
}
