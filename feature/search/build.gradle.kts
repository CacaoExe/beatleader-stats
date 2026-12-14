plugins {
    alias(libs.plugins.blstats.android.feature)
    alias(libs.plugins.blstats.android.ui.test)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.feature.search"
}

dependencies {
    implementation(projects.core.data)

    testImplementation(projects.core.testing)
}
