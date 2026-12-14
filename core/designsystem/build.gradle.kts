plugins {
    alias(libs.plugins.blstats.android.library)
    alias(libs.plugins.blstats.android.ui.test)
    alias(libs.plugins.blstats.android.compose)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.core.designsystem"
}

dependencies {
    // Компоненты принимают доменные модели (Score, DataError), поэтому модуль отдаётся наружу.
    api(projects.core.model)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
}
