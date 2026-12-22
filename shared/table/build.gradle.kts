plugins {
    id("tabletalk.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.androidx.lifecycle.viewmodel)
            api(project(":shared:audio"))
            api(project(":shared:diagnostics"))
            api(project(":shared:roster"))
            api(project(":shared:session"))
            api(project(":shared:transport"))
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// The framework the SwiftUI app links. It exports the audio, roster, diagnostics, session and transport
// too, so Swift sees their types.
kotlin.targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
    binaries.framework {
        baseName = "Shared"
        export(project(":shared:audio"))
        export(project(":shared:diagnostics"))
        export(project(":shared:roster"))
        export(project(":shared:session"))
        export(project(":shared:transport"))
    }
}
