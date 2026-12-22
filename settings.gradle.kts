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
