package app.tabletalk.opus

import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RelativePath
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.security.MessageDigest
import javax.inject.Inject

// From https://downloads.xiph.org/releases/opus/SHA256SUMS.txt, for the version in libs.versions.toml.
private const val OPUS_SHA256 = "6ffcb593207be92584df15b32466ed64bbec99109f007c82205f0194572411a1"

/** Checks the libopus source release against its published checksum and unpacks it. */
@DisableCachingByDefault(because = "Unpacking is faster than fetching the unpacked files from a cache")
abstract class UnpackOpusSource
    @Inject
    constructor(
        private val archives: ArchiveOperations,
        private val files: FileSystemOperations,
    ) : DefaultTask() {
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.NONE)
        abstract val archive: ConfigurableFileCollection

        /** The source tree itself: `configure` and `CMakeLists.txt` are directly inside. */
        @get:OutputDirectory
        abstract val sourceDir: DirectoryProperty

        @TaskAction
        fun unpack() {
            val tarball = archive.singleFile
            val digest = MessageDigest.getInstance("SHA-256").digest(tarball.readBytes())
            val sha256 = digest.joinToString("") { "%02x".format(it) }
            check(sha256 == OPUS_SHA256) { "${tarball.name} has sha256 $sha256, expected $OPUS_SHA256" }
            files.sync {
                from(archives.tarTree(tarball))
                into(sourceDir)
                // Drops the archive's opus-<version>/ folder.
                eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
                includeEmptyDirs = false
            }
        }
    }

/** Registers the task that puts the libopus source in this module's build directory. */
fun Project.registerUnpackOpusSource(): TaskProvider<UnpackOpusSource> {
    val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
    val opusVersion = catalog.findVersion("opus").get().requiredVersion
    val opusSource =
        configurations.create("opusSource") {
            isCanBeConsumed = false
            defaultDependencies { add(project.dependencies.create("org.xiph:opus:$opusVersion@tar.gz")) }
        }
    return tasks.register<UnpackOpusSource>("unpackOpusSource") {
        archive.from(opusSource)
        sourceDir.set(layout.buildDirectory.dir("opus/source"))
    }
}
