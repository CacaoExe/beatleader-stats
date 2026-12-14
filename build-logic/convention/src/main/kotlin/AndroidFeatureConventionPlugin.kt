import io.github.nahaichukplaton.blstats.buildlogic.library
import io.github.nahaichukplaton.blstats.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Feature-модуль: Android library + Compose + Hilt + общие зависимости экранов. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("blstats.android.library")
        pluginManager.apply("blstats.android.compose")
        pluginManager.apply("blstats.hilt")

        dependencies {
            add("implementation", project(":core:model"))
            add("implementation", project(":core:designsystem"))

            add("implementation", libs.library("androidx-lifecycle-runtime-compose"))
            add("implementation", libs.library("androidx-lifecycle-viewmodel-compose"))
            add("implementation", libs.library("androidx-hilt-navigation-compose"))
            add("implementation", libs.library("kotlinx-coroutines-android"))
        }
    }
}
