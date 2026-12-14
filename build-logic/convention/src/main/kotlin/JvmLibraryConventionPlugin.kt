import io.github.nahaichukplaton.blstats.buildlogic.JAVA_VERSION
import io.github.nahaichukplaton.blstats.buildlogic.configureDetekt
import io.github.nahaichukplaton.blstats.buildlogic.configureKotlin
import io.github.nahaichukplaton.blstats.buildlogic.configureUnitTests
import io.github.nahaichukplaton.blstats.buildlogic.libs
import io.github.nahaichukplaton.blstats.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure

/** Чистый Kotlin/JVM-модуль без Android (например, :core:model). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("kotlin-jvm"))

        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
        }

        configureKotlin()
        configureUnitTests()
        configureDetekt()
    }
}
