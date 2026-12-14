plugins {
    alias(libs.plugins.blstats.android.library)
    alias(libs.plugins.blstats.android.robolectric)
    alias(libs.plugins.blstats.hilt)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.core.data"
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.network)
    implementation(projects.core.database)

    // Типы из интерфейсов репозиториев: Flow и PagingData.
    api(libs.kotlinx.coroutines.core)
    api(libs.androidx.paging.common)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.room.runtime)
    testImplementation(libs.androidx.paging.testing)
    testImplementation(libs.androidx.test.core)
}
