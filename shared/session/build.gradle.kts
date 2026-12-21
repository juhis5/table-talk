plugins {
    id("tabletalk.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:protocol"))
            implementation(project(":shared:transport"))
        }
    }
}
