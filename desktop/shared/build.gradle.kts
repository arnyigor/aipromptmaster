// shared/build.gradle.kts
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
    alias(libs.plugins.kotlinx.serialization)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
    alias(libs.plugins.buildconfig)
}

kotlin {
    // Desktop target only
    jvm("desktop") {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                api(project(":prompt-contract"))
                api(project(":shared-ui"))
                // Compose
                api(libs.compose.runtime)
                api(libs.compose.foundation)
                api(libs.compose.material3)
                api(libs.compose.ui)
                api(libs.compose.material.icons.extended)
                api(libs.compose.components.resources)
                api("com.arkivanov.decompose:decompose:${libs.versions.decompose.get()}")
                api("com.arkivanov.decompose:extensions-compose:${libs.versions.decompose.get()}")
                api("com.arkivanov.essenty:lifecycle-coroutines:${libs.versions.lifecycle.coroutines.get()}")
                api("androidx.room:room-runtime:${libs.versions.room.get()}") {
                    exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-android")
                }
                api("androidx.room:room-ktx:${libs.versions.room.get()}") {
                    exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-android")
                }
                api("io.insert-koin:koin-compose:${libs.versions.koin.get()}")
                api(libs.kotlinx.datetime)
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.serialization.json)
                api(project.dependencies.platform(libs.ktor.bom))
                api(libs.ktor.client.core)
                api(libs.ktor.client.content.negotiation)
                api(libs.ktor.client.logging)
                api(libs.ktor.serialization.kotlinx.json)
                api(libs.sqlite.bundled)
                api(libs.koin.core)
                api(libs.uuid)
                api(libs.jsoup)
                implementation(libs.selenium.java)
                implementation(libs.compose.markdown.render)
                implementation(libs.compose.markdown.render.coil)
                implementation(libs.russhwolf.settings)
                implementation(libs.russhwolf.settings.datastore)
                implementation(libs.russhwolf.settings.coroutines)
                implementation(libs.ui.tooling.preview)
            }
        }

        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.client.cio)
                implementation(libs.keytar.java)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(compose.desktop.currentOs)
                implementation(libs.ui.tooling.preview)
                implementation(libs.webdrivermanager)
            }
        }

        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.junit.jupiter)
                implementation(libs.junit.jupiter.params)
                implementation(libs.truth)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.selenium.java)
                implementation(libs.kotlinx.datetime)
            }
        }

        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.junit.jupiter)
                implementation(libs.junit.jupiter.params)
                implementation(libs.truth)
                implementation(libs.mockk.common)
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }

    room {
        schemaDirectory("$projectDir/schemas")
    }
}

val desktopBuildType = providers.gradleProperty("desktopBuildType").orElse("release").get()
require(desktopBuildType in setOf("debug", "release")) { "desktopBuildType must be debug or release" }
val isDebug = desktopBuildType == "debug"

buildConfig {
    packageName("com.arny.aiprompts")

    buildConfigField("Boolean", "DEBUG", isDebug.toString())
    buildConfigField("Boolean", "IS_IMPORT_ENABLED", isDebug.toString())

    buildConfigField("String", "VERSION", "\"${project.version}\"")
}

dependencies {
    add("kspCommonMainMetadata", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    systemProperty("expected.desktopBuildType", desktopBuildType)
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showExceptions = true
        showCauses = true
        showStackTraces = true
    }
    // Lets the crash regression launch a genuine second JVM without Gradle worker internals.
    doFirst {
        val classpathFile = File(temporaryDir, "fork-classpath.txt")
        classpathFile.writeText(classpath.asPath)
        systemProperty("aiprompts.test.classpathFile", classpathFile.absolutePath)
    }
}
