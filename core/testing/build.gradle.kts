plugins {
    alias(libs.plugins.blstats.android.library)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.core.testing"
}

dependencies {
    api(projects.core.data)

    testImplementation(libs.androidx.paging.testing)
}
