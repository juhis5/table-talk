plugins {
    id("tabletalk.quality")
    alias(libs.plugins.module.graph.assert)
}

// The only allowed module edges (ADR 0017). Nothing depends on the app, and shared code never
// depends on Android modules. Add an edge here when a module genuinely needs it.
moduleGraphAssert {
    // KMP modules declare project dependencies on their source sets, not on `implementation`.
    configurations =
        setOf("implementation", "api") +
        listOf("common", "jvm", "android", "ios").flatMap { setOf("${it}MainImplementation", "${it}MainApi") }
    allowed =
        arrayOf(
            ":android:app -> :shared:diagnostics",
            ":android:app -> :shared:table",
            ":shared:jitter -> :shared:protocol",
            ":shared:session -> :shared:audio",
            ":shared:session -> :shared:jitter",
            ":shared:session -> :shared:protocol",
            ":shared:session -> :shared:roster",
            ":shared:session -> :shared:transport",
            ":shared:table -> :shared:audio",
            ":shared:table -> :shared:diagnostics",
            ":shared:table -> :shared:roster",
            ":shared:table -> :shared:session",
            ":shared:table -> :shared:transport",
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
