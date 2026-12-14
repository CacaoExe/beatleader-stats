// Генерация baseline profile и замер холодного старта. Оба теста гоняют :app на подключённом
// устройстве, в CI не запускаются. Как обновить профиль: docs/release.md.
plugins {
    alias(libs.plugins.blstats.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "io.github.nahaichukplaton.blstats.baselineprofile"
    targetProjectPath = ":app"
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
