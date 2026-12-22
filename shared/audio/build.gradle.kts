import app.tabletalk.opus.registerBuildOpusForIos
import app.tabletalk.opus.registerUnpackOpusSource
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    id("tabletalk.kmp-library")
}

val unpackOpusSource = registerUnpackOpusSource()

// The iOS codec (OpusEncoder, OpusDecoder) calls libopus through cinterop, which puts libopus.a in
// this module's klib, so everything that links the module gets it.
kotlin.targets.withType<KotlinNativeTarget>().configureEach {
    val buildOpus = registerBuildOpusForIos(this, unpackOpusSource)
    val opusDir = buildOpus.flatMap { it.installDir.locationOnly }
    compilations.named("main") {
        cinterops.create("opus") {
            includeDirs(opusDir.map { it.dir("include/opus") })
            extraOpts(
                "-libraryPath",
                opusDir
                    .get()
                    .dir("lib")
                    .asFile.path,
            )
            // The interop task tracks the headers but not the library it embeds.
            tasks.named(interopProcessingTaskName) { inputs.files(buildOpus) }
        }
    }
}
