plugins {
    alias(libs.plugins.blstats.android.feature)
    alias(libs.plugins.blstats.android.ui.test)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.feature.compare"
}

dependencies {
    implementation(projects.core.data)

    testImplementation(projects.core.testing)
}
