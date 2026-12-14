import io.github.nahaichukplaton.blstats.buildlogic.configureRobolectricTests
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Юнит-тесты на Robolectric (JUnit 4 через vintage engine).
 * Порядок относительно android application/library плагина не важен.
 */
class AndroidRobolectricConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        configureRobolectricTests()
    }
}
