plugins {
    id("tabletalk.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:protocol"))
            api(project(":shared:transport"))
        }
    }
}
