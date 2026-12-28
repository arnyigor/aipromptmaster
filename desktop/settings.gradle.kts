enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.google.com/")
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven ("https://jitpack.io")
    }
}

rootProject.name = "aiprompts-kmp"
include(":shared")
include(":desktopApp")
include(":prompt-contract")
project(":prompt-contract").projectDir = file("../prompt-contract")
include(":shared-ui")
project(":shared-ui").projectDir = file("../shared-ui")
project(":shared-ui").buildFileName = "build-desktop.gradle.kts"
