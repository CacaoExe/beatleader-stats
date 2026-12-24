plugins {
    alias(libs.plugins.blstats.android.feature)
    alias(libs.plugins.blstats.android.ui.test)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.feature.clans"
}

dependencies {
    implementation(projects.core.data)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.paging.compose)
    implementation(libs.coil.compose)
    implementation(libs.vico.compose.m3)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.paging.testing)
}
