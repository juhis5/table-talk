plugins {
    id("tabletalk.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared:jitter"))
            implementation(project(":shared:protocol"))
            api(project(":shared:audio"))
            api(project(":shared:roster"))
            api(project(":shared:transport"))
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
