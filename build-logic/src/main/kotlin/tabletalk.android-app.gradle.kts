// The Android application: Compose UI, Android Lint as errors, Roborazzi snapshots on the JVM.
import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
    id("tabletalk.quality")
}

extensions.configure<ApplicationExtension> {
    compileSdk = COMPILE_SDK
    defaultConfig {
        minSdk = MIN_SDK
        targetSdk = COMPILE_SDK
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        warningsAsErrors = true
        checkDependencies = true
        abortOnError = true
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

extensions.configure<KotlinAndroidProjectExtension> {
    compilerOptions {
        allWarningsAsErrors = true
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    add("detektPlugins", library("detekt-compose-rules"))
}

// Roborazzi's verify task compares the screens to the checked-in PNGs; `check` should fail on a diff.
tasks.named("check") {
    dependsOn("verifyRoborazziDebug")
}
