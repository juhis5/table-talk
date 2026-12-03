plugins {
    id("tabletalk.jvm-library")
}

dependencies {
    testImplementation(libs.konsist)
}

// Konsist reads the other modules' sources from disk, which Gradle can't see; declare them so the
// tests rerun when any of them changes.
tasks.test {
    inputs
        .files(
            fileTree(rootDir) {
                include("**/src/**/*.kt")
                exclude("**/build/**", "**/node_modules/**", ".claude/**")
            },
        ).withPropertyName("projectSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
