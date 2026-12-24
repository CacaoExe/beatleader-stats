plugins {
    alias(libs.plugins.blstats.android.feature)
    alias(libs.plugins.blstats.android.ui.test)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.feature.highlights"
}

dependencies {
    implementation(projects.core.data)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(projects.core.testing)
}
