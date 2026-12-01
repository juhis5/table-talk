plugins {
    id("tabletalk.android-app")
}

// The DSN is not a secret but stays out of the repo, so debug and release builds can report to
// different projects. Blank means the app never sends anything.
val sentryDsn: String =
    providers
        .gradleProperty("tabletalk.sentryDsn")
        .orElse(providers.environmentVariable("SENTRY_DSN_ANDROID"))
        .orElse("")
        .get()

android {
    namespace = "app.tabletalk.android"

    buildFeatures.buildConfig = true

    defaultConfig {
        applicationId = "app.tabletalk"
        buildConfigField("String", "SENTRY_DSN", "\"$sentryDsn\"")
    }

    sourceSets
        .getByName("main")
        .kotlin.directories
        .add("../../design/generated/kotlin")
}

roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/snapshots"))
}

dependencies {
    implementation(project(":shared:diagnostics"))
    implementation(project(":shared:table"))
    implementation(libs.sentry.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}
