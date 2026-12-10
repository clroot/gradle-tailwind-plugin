// Declared here once, so the Tailwind plugin and the Kotlin plugins share a class loader
// in every module. The Tailwind plugin needs that to read a multiplatform project.
plugins {
    kotlin("multiplatform") version "2.4.21" apply false
    kotlin("jvm") version "2.4.21" apply false
    kotlin("plugin.compose") version "2.4.21" apply false
    kotlin("plugin.spring") version "2.4.21" apply false
    id("org.jetbrains.compose.html.lowering") version "0.0.2+dev8" apply false
    id("org.springframework.boot") version "4.2.0" apply false
    id("io.clroot.gradle-tailwind") apply false
    id("io.clroot.gradle-tailwind.sources") apply false
}
