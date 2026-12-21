plugins {
    id("tabletalk.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":shared:protocol"))
            api(project(":shared:transport"))
        }
    }
}
