plugins {
    id("tabletalk.quality")
    alias(libs.plugins.module.graph.assert)
}

// The only allowed module edges (ADR 0017). Nothing depends on the app, and shared code never
// depends on Android modules. Add an edge here when a module genuinely needs it.
moduleGraphAssert {
    // KMP modules declare project dependencies on their commonMain source set, not on `implementation`.
    configurations = setOf("implementation", "api", "commonMainImplementation", "commonMainApi")
    allowed =
        arrayOf(
            ":android:app -> :shared:table",
            ":shared:table -> :shared:roster",
        )
}

// The root project owns the build's own scripts; modules format their own sources.
spotless {
    kotlin {
        target("build-logic/src/**/*.kt")
    }
    kotlinGradle {
        target("*.gradle.kts", "build-logic/**/*.gradle.kts")
        targetExclude("build-logic/build/**", "build-logic/.gradle/**")
    }
}
