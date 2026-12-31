plugins {
    alias(libs.plugins.blstats.android.application)
    // Compose-тесты Главной идут на Robolectric (JUnit 4 через vintage engine).
    alias(libs.plugins.blstats.android.ui.test)
    alias(libs.plugins.blstats.android.compose)
    alias(libs.plugins.blstats.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

// Ключ подписи release (upload key для Play App Signing) приходит только из переменных окружения. Без них
// release собирается неподписанным, поэтому PR и CI обходятся без ключа. Как завести ключ: docs/release.md.
val releaseKeystoreFile: String? = providers.environmentVariable("BLSTATS_KEYSTORE_FILE").orNull

android {
    namespace = "io.github.nahaichukplaton.blstats"

    if (releaseKeystoreFile != null) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseKeystoreFile)
                storePassword = providers.environmentVariable("BLSTATS_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("BLSTATS_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("BLSTATS_KEY_PASSWORD").get()
            }
        }
    }

    defaultConfig {
        applicationId = "io.github.nahaichukplaton.blstats"
        versionCode = providers.gradleProperty("blstats.versionCode").get().toInt()
        versionName = providers.gradleProperty("blstats.versionName").get()
    }

    buildTypes {
        release {
            // R8 сжимает и переименовывает код, а заодно выбрасывает ресурсы, на которые никто не ссылается.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseKeystoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.feature.search)
    implementation(projects.feature.profile)
    implementation(projects.feature.scores)
    implementation(projects.feature.compare)
    implementation(projects.feature.highlights)
    implementation(projects.feature.settings)
    implementation(projects.feature.clans)
    implementation(projects.feature.maps)
    implementation(projects.feature.notifications)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    // Фоновые проверки подписок (WorkManager + Hilt), уведомления и виджет.
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.androidx.core.ktx)
    // Ставит baseline profile из APK при установке не через Google Play (sideload, adb).
    implementation(libs.androidx.profileinstaller)

    // Профиль снимает :baselineprofile на устройстве, готовый файл лежит в src/release/generated/baselineProfiles/.
    baselineProfile(projects.baselineprofile)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.test.core)
}
