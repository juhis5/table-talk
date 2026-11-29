// Mutation testing of a KMP module's JVM target, run only in the release tier (just check --all).
// gradle-pitest-plugin needs the `java` plugin, which Kotlin Multiplatform rejects, so this runs
// Pitest's command-line entry point directly.
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

val pitestRuntime =
    configurations.create("pitestRuntime") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

dependencies {
    pitestRuntime(library("pitest-command-line"))
    pitestRuntime(library("pitest-junit5"))
}

// Minimum percentage of mutants the tests must kill; each module sets `extra["mutationThreshold"]`.
val mutationThreshold = provider { extra["mutationThreshold"] as Int }

class PitestArguments(
    @get:Classpath val codeUnderTest: FileCollection,
    @get:Classpath val testRuntime: FileCollection,
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) val sourceDirs: FileCollection,
    @get:Input val packageName: String,
    @get:Input val threshold: Provider<Int>,
    @get:OutputDirectory val reportDir: Provider<Directory>,
) : CommandLineArgumentProvider {
    override fun asArguments() =
        listOf(
            "--reportDir",
            reportDir.get().asFile.path,
            "--targetClasses",
            "$packageName.*",
            "--targetTests",
            "$packageName.*",
            "--excludedClasses",
            "*Test,*Test\$*",
            "--sourceDirs",
            sourceDirs.files.joinToString(","),
            "--classPath",
            (codeUnderTest + testRuntime).files.joinToString(","),
            "--mutationThreshold",
            threshold.get().toString(),
            "--outputFormats",
            "HTML,XML",
            "--timestampedReports",
            "false",
            "--threads",
            "2",
        )
}

val jvmCompilations =
    extensions
        .getByType<KotlinMultiplatformExtension>()
        .targets
        .getByName("jvm")
        .compilations
val mainCompilation = jvmCompilations.getByName("main")
val testCompilation = jvmCompilations.getByName("test")

tasks.register<JavaExec>("pitest") {
    group = "verification"
    description = "Mutation tests the JVM target; fails below the module's mutationThreshold."
    classpath = pitestRuntime
    mainClass = "org.pitest.mutationtest.commandline.MutationCoverageReport"
    dependsOn("jvmTestClasses")
    argumentProviders.add(
        PitestArguments(
            codeUnderTest = mainCompilation.output.allOutputs + testCompilation.output.allOutputs,
            testRuntime = requireNotNull(testCompilation.runtimeDependencyFiles),
            sourceDirs = files(mainCompilation.defaultSourceSet.kotlin.sourceDirectories),
            packageName = "app.tabletalk.${project.name}",
            threshold = mutationThreshold,
            reportDir = layout.buildDirectory.dir("reports/pitest"),
        ),
    )
}
