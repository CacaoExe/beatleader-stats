plugins {
    `kotlin-dsl`
}

group = "io.github.nahaichukplaton.blstats.buildlogic"

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.detekt.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "blstats.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "blstats.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidFeature") {
            id = "blstats.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("androidCompose") {
            id = "blstats.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("hilt") {
            id = "blstats.hilt"
            implementationClass = "HiltConventionPlugin"
        }
        register("androidTest") {
            id = "blstats.android.test"
            implementationClass = "AndroidTestConventionPlugin"
        }
        register("androidRobolectric") {
            id = "blstats.android.robolectric"
            implementationClass = "AndroidRobolectricConventionPlugin"
        }
        register("androidUiTest") {
            id = "blstats.android.ui.test"
            implementationClass = "AndroidUiTestConventionPlugin"
        }
        register("jvmLibrary") {
            id = "blstats.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
    }
}
