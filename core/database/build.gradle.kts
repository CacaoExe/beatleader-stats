plugins {
    alias(libs.plugins.blstats.android.library)
    // Room требует Android-контекст, поэтому тесты базы — на Robolectric (JUnit 4 через vintage engine).
    alias(libs.plugins.blstats.android.robolectric)
    alias(libs.plugins.blstats.hilt)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.core.database"

    // JSON схем нужен MigrationTestHelper в юнит-тестах.
    sourceSets.getByName("test").assets.directories.add("schemas")
}

ksp {
    // JSON схемы каждой версии базы коммитится: по нему проверяются миграции.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(projects.core.model)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.room.paging)
    // PagingSource — часть публичного API DAO.
    api(libs.androidx.paging.common)
    ksp(libs.room.compiler)

    testImplementation(libs.androidx.test.core)
    testImplementation(libs.room.testing)
}
