// Formatting, static analysis and the warnings-as-errors rule shared by every Kotlin module.
import dev.detekt.gradle.extensions.DetektExtension

plugins {
    id("com.diffplug.spotless")
    id("dev.detekt")
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(version("ktlint")).setEditorConfigPath(rootProject.file(".editorconfig"))
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(version("ktlint")).setEditorConfigPath(rootProject.file(".editorconfig"))
    }
}

extensions.configure<DetektExtension> {
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    // One task over every source set; KMP modules have no src/main for detekt's default to find.
    source.setFrom(layout.projectDirectory.dir("src"))
}
