pluginManagement {
    // Uses the plugin from this repository. A project of your own declares a version instead:
    // id("io.clroot.gradle-tailwind") version "0.1.0"
    includeBuild("../..")
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://packages.jetbrains.team/maven/p/cmp/dev") {
            content {
                includeGroupByRegex("org\\.jetbrains\\.compose\\.html.*")
            }
        }
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        maven("https://packages.jetbrains.team/maven/p/cmp/dev") {
            content {
                includeGroupByRegex("org\\.jetbrains\\.compose\\.html.*")
            }
        }
    }
}

rootProject.name = "compose-html-hydration-example"

include("shared", "frontend", "server")
