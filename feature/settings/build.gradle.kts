plugins {
    alias(libs.plugins.blstats.android.feature)
    alias(libs.plugins.blstats.android.ui.test)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.feature.settings"
}

dependencies {
    implementation(projects.core.data)
    // Размер и очистка дискового кэша картинок.
    implementation(libs.coil.compose)
    // Запрос разрешения на уведомления (Android 13+).
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)

    testImplementation(projects.core.testing)
}
