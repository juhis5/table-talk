package app.tabletalk.opus

import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.konan.target.KonanTarget
import javax.inject.Inject

// The app's deployment target in ios/project.yml.
private const val MIN_IOS = "17.0"

/** Builds libopus as a static library for one iOS target, with Xcode's clang. Needs macOS. */
@CacheableTask
abstract class BuildOpusForIos
    @Inject
    constructor(
        private val processes: ExecOperations,
        private val files: FileSystemOperations,
    ) : DefaultTask() {
        @get:InputDirectory
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val sourceDir: DirectoryProperty

        /** The `xcrun` SDK name: `iphoneos` or `iphonesimulator`. */
        @get:Input
        abstract val sdk: Property<String>

        @get:Input
        abstract val minVersionFlag: Property<String>

        /** Rebuilds, and keeps cached libraries apart, when Xcode changes. */
        @get:Input
        abstract val xcodeVersion: Property<String>

        /** Holds `include/opus` and `lib/libopus.a` afterwards. */
        @get:OutputDirectory
        abstract val installDir: DirectoryProperty

        @TaskAction
        fun build() {
            // Objects built with other compiler flags would otherwise be kept.
            files.delete { delete(temporaryDir) }
            temporaryDir.mkdirs()
            // configure takes the compiler as one string, so the target flags ride along in CC.
            val clang = "xcrun --sdk ${sdk.get()} clang -arch arm64 ${minVersionFlag.get()}"
            run(
                sourceDir
                    .file("configure")
                    .get()
                    .asFile.path,
                "--prefix=${installDir.get().asFile}",
                "--host=aarch64-apple-darwin",
                "--enable-static",
                "--disable-shared",
                "--disable-doc",
                "--disable-extra-programs",
                "--quiet",
                // Unpacking gives every file a new time, which would make `make` rerun automake.
                "--disable-maintainer-mode",
                "CC=$clang",
                "CFLAGS=-O2",
            )
            run("make", "--silent", "-j${Runtime.getRuntime().availableProcessors()}", "install")
        }

        private fun run(vararg command: String) {
            processes.exec {
                workingDir = temporaryDir
                commandLine(*command)
            }
        }
    }

/** Registers the task that builds libopus for [target] from the source that [source] unpacks. */
fun Project.registerBuildOpusForIos(
    target: KotlinNativeTarget,
    source: TaskProvider<UnpackOpusSource>,
): TaskProvider<BuildOpusForIos> {
    val isDevice = target.konanTarget == KonanTarget.IOS_ARM64
    return tasks.register<BuildOpusForIos>("buildOpusFor${target.name.replaceFirstChar(Char::uppercase)}") {
        sourceDir.set(source.flatMap { it.sourceDir })
        sdk.set(if (isDevice) "iphoneos" else "iphonesimulator")
        minVersionFlag.set("-m${if (isDevice) "iphoneos" else "ios-simulator"}-version-min=$MIN_IOS")
        xcodeVersion.set(providers.exec { commandLine("xcodebuild", "-version") }.standardOutput.asText)
        installDir.set(layout.buildDirectory.dir("opus/${target.name}"))
    }
}
