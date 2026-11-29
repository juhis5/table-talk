plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.plugin.android)
    implementation(libs.plugin.kotlin)
    implementation(libs.plugin.compose)
    implementation(libs.plugin.spotless)
    implementation(libs.plugin.detekt)
    implementation(libs.plugin.kover)
    implementation(libs.plugin.pitest)
    implementation(libs.plugin.roborazzi)
}
