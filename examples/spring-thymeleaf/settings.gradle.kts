pluginManagement {
    // Uses the plugin from this repository. A project of your own declares a version instead:
    // id("io.clroot.gradle-tailwind") version "0.1.0"
    includeBuild("../..")
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "spring-thymeleaf-example"
