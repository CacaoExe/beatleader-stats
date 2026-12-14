package io.github.nahaichukplaton.blstats.buildlogic

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.CompileOptions
import com.android.build.api.dsl.DefaultConfig
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

internal val JAVA_VERSION = JavaVersion.VERSION_17
private val JVM_TARGET = JvmTarget.JVM_17

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String = findVersion(alias).get().requiredVersion

internal fun VersionCatalog.sdk(alias: String): Int = version(alias).toInt()

internal fun VersionCatalog.library(alias: String) = findLibrary(alias).get()

internal fun VersionCatalog.pluginId(alias: String): String = findPlugin(alias).get().get().pluginId

/** Общие настройки Kotlin для Android- и JVM-модулей. */
internal fun Project.configureKotlin() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JVM_TARGET)
        }
    }
}

/** Юнит-тесты на JUnit Platform (Jupiter) + общие тестовые зависимости. */
internal fun Project.configureUnitTests() {
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
    dependencies {
        add("testImplementation", platform(libs.library("junit-bom")))
        add("testImplementation", libs.library("junit-jupiter"))
        add("testRuntimeOnly", libs.library("junit-platform-launcher"))
        add("testImplementation", libs.library("kotlinx-coroutines-test"))
        add("testImplementation", libs.library("turbine"))
    }
}

/**
 * Выполняет [action], когда в модуле появится Android application или library плагин.
 * Конфигурации `testImplementation` и `debugImplementation` создаёт Android-плагин, поэтому порядок
 * плагинов в `plugins { }` модуля не важен: сработает ровно один из двух вариантов.
 */
internal fun Project.withAndroidPlugin(action: Project.() -> Unit) {
    pluginManager.withPlugin("com.android.application") { action() }
    pluginManager.withPlugin("com.android.library") { action() }
}

/** Robolectric-тесты: JUnit 4 запускается через vintage engine поверх JUnit Platform. */
internal fun Project.configureRobolectricTests() = withAndroidPlugin {
    dependencies {
        add("testImplementation", libs.library("robolectric"))
        add("testImplementation", libs.library("junit4"))
        add("testRuntimeOnly", libs.library("junit-vintage-engine"))
    }
}

/** compileSdk, minSdk и compileOptions, одинаковые для application, library и test модулей. */
internal fun Project.configureAndroidCommon(
    extension: CommonExtension,
    defaultConfig: DefaultConfig,
    compileOptions: CompileOptions,
) {
    extension.compileSdk = libs.sdk("compileSdk")
    defaultConfig.minSdk = libs.sdk("minSdk")
    compileOptions.sourceCompatibility = JAVA_VERSION
    compileOptions.targetCompatibility = JAVA_VERSION
}

/** Detekt с общим конфигом из config/detekt/detekt.yml и правилами форматирования (ktlint). */
internal fun Project.configureDetekt() {
    pluginManager.apply(libs.pluginId("detekt"))
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        parallel = true
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        source.setFrom(
            "src/main/kotlin",
            "src/test/kotlin",
            "src/androidTest/kotlin",
        )
    }
    tasks.withType<Detekt>().configureEach {
        jvmTarget = JVM_TARGET.target
    }
    dependencies {
        add("detektPlugins", libs.library("detekt-formatting"))
    }
}
