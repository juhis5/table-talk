import app.tabletalk.opus.registerUnpackOpusSource
import javax.inject.Inject

plugins {
    id("tabletalk.android-app")
}

// The libopus source that both native builds compile.
val unpackOpusSource = registerUnpackOpusSource()
val nativeCmakeVersion = "4.1.2"

// The DSN is not a secret but stays out of the repo, so debug and release builds can report to
// different projects. Blank means the app never sends anything.
val sentryDsn: String =
    providers
        .gradleProperty("tabletalk.sentryDsn")
        .orElse(providers.environmentVariable("SENTRY_DSN_ANDROID"))
        .orElse("")
        .get()

android {
    namespace = "app.tabletalk.android"

    ndkVersion = "29.0.14206865"

    buildFeatures.buildConfig = true
    // Oboe's native library and headers come from its AAR.
    buildFeatures.prefab = true

    defaultConfig {
        applicationId = "app.tabletalk"
        buildConfigField("String", "SENTRY_DSN", "\"$sentryDsn\"")
        ndk.abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        // AGP takes plain strings here; the configureCMake tasks below depend on the unpacking.
        val opusSourcePath =
            unpackOpusSource
                .get()
                .sourceDir.asFile
                .get()
                .path
        // Oboe's prefab package is built against the shared C++ runtime.
        externalNativeBuild.cmake.arguments += listOf("-DOPUS_SOURCE_DIR=$opusSourcePath", "-DANDROID_STL=c++_shared")
    }

    externalNativeBuild.cmake {
        path = file("src/main/cpp/CMakeLists.txt")
        version = nativeCmakeVersion
    }

    sourceSets
        .getByName("main")
        .kotlin.directories
        .add("../../design/generated/kotlin")
}

/** Builds libtabletalk for this machine with the SDK's CMake, so JVM unit tests can load it. */
abstract class HostNativeBuild
    @Inject
    constructor(
        private val processes: ExecOperations,
    ) : DefaultTask() {
        @get:InputDirectory
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val sourceDir: DirectoryProperty

        @get:InputDirectory
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val opusDir: DirectoryProperty

        @get:Input
        abstract val javaHome: Property<String>

        @get:Input
        abstract val cmakeVersion: Property<String>

        @get:Internal
        abstract val sdkDir: DirectoryProperty

        @get:LocalState
        abstract val workDir: DirectoryProperty

        @get:OutputDirectory
        abstract val libraryDir: DirectoryProperty

        @TaskAction
        fun build() {
            val bin = sdkDir.get().dir("cmake/${cmakeVersion.get()}/bin")
            val cmake = bin.file("cmake").asFile.path
            check(File(cmake).exists()) { "Install CMake first: sdkmanager \"cmake;${cmakeVersion.get()}\"" }
            val work = workDir.get().asFile.path
            processes.exec {
                commandLine(
                    cmake,
                    "-S",
                    sourceDir.get().asFile.path,
                    "-B",
                    work,
                    "-G",
                    "Ninja",
                    "-DCMAKE_MAKE_PROGRAM=${bin.file("ninja").asFile.path}",
                    "-DCMAKE_BUILD_TYPE=Release",
                    "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY=${libraryDir.get().asFile.path}",
                    "-DOPUS_SOURCE_DIR=${opusDir.get().asFile.path}",
                    "-DJAVA_HOME=${javaHome.get()}",
                )
            }
            processes.exec { commandLine(cmake, "--build", work) }
        }
    }

/** Points a test JVM's `System.loadLibrary` at the host build, and reruns the tests when it changes. */
class NativeLibraryPath(
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    val libraryDir: Provider<Directory>,
) : CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Djava.library.path=${libraryDir.get().asFile.path}")
}

val buildHostNative =
    tasks.register<HostNativeBuild>("buildHostNative") {
        sourceDir = layout.projectDirectory.dir("src/main/cpp")
        opusDir = unpackOpusSource.flatMap { it.sourceDir }
        javaHome = providers.systemProperty("java.home")
        cmakeVersion = nativeCmakeVersion
        sdkDir = androidComponents.sdkComponents.sdkDirectory
        workDir = layout.buildDirectory.dir("host-native/cmake")
        libraryDir = layout.buildDirectory.dir("host-native/lib")
    }

tasks.configureEach {
    if (name.startsWith("configureCMake")) dependsOn(unpackOpusSource)
}

// The unit tests only build for this machine, so also compile for the phones' ABIs.
tasks.named("check") {
    dependsOn("externalNativeBuildDebug")
}

tasks.withType<Test>().configureEach {
    jvmArgumentProviders.add(NativeLibraryPath(buildHostNative.flatMap { it.libraryDir }))
}

roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/snapshots"))
}

dependencies {
    implementation(project(":shared:diagnostics"))
    implementation(project(":shared:table"))
    implementation(libs.oboe)
    implementation(libs.sentry.android)
    implementation(libs.zxing.core)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}
