// A shared Kotlin Multiplatform module: JVM, Android and iOS targets over one commonMain.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlinx.kover")
    id("tabletalk.quality")
}

extensions.configure<KotlinMultiplatformExtension> {
    compilerOptions.allWarningsAsErrors = true

    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }
    android {
        namespace = "app.tabletalk.${project.name}"
        compileSdk = COMPILE_SDK
        minSdk = MIN_SDK
        withHostTest {}
        compilations.configureEach {
            compileTaskProvider.configure { compilerOptions.jvmTarget = JvmTarget.JVM_17 }
        }
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets.commonTest.dependencies {
        implementation(kotlin("test"))
    }
    sourceSets.jvmTest.dependencies {
        runtimeOnly(library("junit-platform-launcher"))
    }
}

// After the targets exist: the Pitest plugin reads the JVM compilations.
apply(plugin = "tabletalk.pitest")

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

kover {
    reports.verify.rule {
        minBound(90)
    }
}
