pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // JitPack används bara för Astronomy Engine (finns inte på Maven Central).
        maven("https://jitpack.io") {
            content { includeGroup("io.github.cosinekitty") }
        }
    }
}

rootProject.name = "Stellidex"

include(":app")
include(":baselineprofile")
include(":core-astro")
include(":core-catalog")
include(":core-sensors")
include(":core-render")
include(":core-data")
include(":feature-photo")
include(":tools-catalogbuilder")
