pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
        // The libopus source release, which OpusSource.kt in build-logic checks and unpacks.
        exclusiveContent {
            forRepository {
                ivy("https://downloads.xiph.org/releases/opus") {
                    patternLayout { artifact("[artifact]-[revision].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("org.xiph") }
        }
    }
}

rootProject.name = "table-talk"

include(":shared:protocol")
include(":shared:roster")
include(":shared:session")
include(":shared:audio")
include(":shared:jitter")
include(":shared:transport")
include(":shared:diagnostics")
include(":shared:table")
include(":android:app")
include(":architecture")
