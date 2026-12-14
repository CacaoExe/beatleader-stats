plugins {
    alias(libs.plugins.blstats.android.feature)
    alias(libs.plugins.blstats.android.ui.test)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.feature.scores"
}

dependencies {
    implementation(projects.core.data)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.paging.compose)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.paging.testing)
}
