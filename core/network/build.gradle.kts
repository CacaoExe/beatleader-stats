plugins {
    alias(libs.plugins.blstats.android.library)
    alias(libs.plugins.blstats.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.core.network"

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        // Версия для User-Agent: BeatLeaderStatsAndroid/<version>.
        val versionName = providers.gradleProperty("blstats.versionName").get()
        buildConfigField("String", "VERSION_NAME", "\"$versionName\"")
    }
}

dependencies {
    implementation(projects.core.model)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    testImplementation(libs.okhttp.mockwebserver)
}
