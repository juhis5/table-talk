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

// Tests and the classes the compiler generates for inlined flow operators (`map`, `stateIn`): their
// mutants (removed coroutine bookkeeping calls) can't be told apart by any behaviour test.
val excludedClasses = "*Test,*Test\$*,*\$special\$*"

/** Minimum percentage of mutants the tests must kill. Raise it as tests improve; never lower it. */
val mutationThreshold = 90

class PitestArguments(
    @get:Classpath val codeUnderTest: FileCollection,
    @get:Classpath val testRuntime: FileCollection,
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) val sourceDirs: FileCollection,
    @get:Input val packageName: String,
    @get:Input val excludedClasses: String,
    @get:Input val threshold: Int,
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
            excludedClasses,
            "--sourceDirs",
            sourceDirs.files.joinToString(","),
            "--classPath",
            (codeUnderTest + testRuntime).files.joinToString(","),
            "--mutationThreshold",
            threshold.toString(),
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
    argumentProviders.add(
        PitestArguments(
            codeUnderTest = mainCompilation.output.allOutputs + testCompilation.output.allOutputs,
            testRuntime = requireNotNull(testCompilation.runtimeDependencyFiles),
            sourceDirs = files(mainCompilation.allKotlinSourceSets.map { it.kotlin.sourceDirectories }),
            packageName = "app.tabletalk.${project.name}",
            excludedClasses = excludedClasses,
            threshold = mutationThreshold,
            reportDir = layout.buildDirectory.dir("reports/pitest"),
        ),
    )
}
