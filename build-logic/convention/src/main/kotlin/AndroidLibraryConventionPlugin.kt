import com.android.build.api.dsl.LibraryExtension
import io.github.nahaichukplaton.blstats.buildlogic.configureAndroidCommon
import io.github.nahaichukplaton.blstats.buildlogic.configureDetekt
import io.github.nahaichukplaton.blstats.buildlogic.configureKotlin
import io.github.nahaichukplaton.blstats.buildlogic.configureUnitTests
import io.github.nahaichukplaton.blstats.buildlogic.libs
import io.github.nahaichukplaton.blstats.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("android-library"))

        extensions.configure<LibraryExtension> {
            configureAndroidCommon(this, defaultConfig, compileOptions)
            testOptions {
                // Нужно Robolectric (Room, Compose-тесты) для запуска на JVM.
                unitTests.isIncludeAndroidResources = true
            }
        }

        configureKotlin()
        configureUnitTests()
        configureDetekt()
    }
}
