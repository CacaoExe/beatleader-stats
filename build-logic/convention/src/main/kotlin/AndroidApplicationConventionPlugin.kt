import com.android.build.api.dsl.ApplicationExtension
import io.github.nahaichukplaton.blstats.buildlogic.configureAndroidCommon
import io.github.nahaichukplaton.blstats.buildlogic.configureDetekt
import io.github.nahaichukplaton.blstats.buildlogic.configureKotlin
import io.github.nahaichukplaton.blstats.buildlogic.configureUnitTests
import io.github.nahaichukplaton.blstats.buildlogic.libs
import io.github.nahaichukplaton.blstats.buildlogic.pluginId
import io.github.nahaichukplaton.blstats.buildlogic.sdk
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("android-application"))

        extensions.configure<ApplicationExtension> {
            configureAndroidCommon(this, defaultConfig, compileOptions)
            defaultConfig {
                targetSdk = libs.sdk("targetSdk")
            }
            testOptions {
                // Нужно Robolectric (Compose-тесты) для запуска на JVM.
                unitTests.isIncludeAndroidResources = true
            }
            lint {
                warningsAsErrors = false
                abortOnError = true
                checkDependencies = true
            }
        }

        configureKotlin()
        configureUnitTests()
        configureDetekt()
    }
}
