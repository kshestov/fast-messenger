plugins {
    alias(libs.plugins.fast.android.feature)
    alias(libs.plugins.fast.android.library.compose)
}

android {
    namespace = "dev.meloda.fast.music"

    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.ui)

    implementation(platform(libs.compose.bom))
    implementation(libs.bundles.compose)

    implementation(libs.coil.compose)

    // Also brings the version of activity-compose, which the BOM does not know
    implementation(libs.androidx.navigation.compose)

    implementation(libs.media3.exoplayer)
    // Music of VK comes as HLS. The player finds the module on its own
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
