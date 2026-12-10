@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    // Offers this module's sources to the server, which compiles the CSS
    id("io.clroot.gradle-tailwind.sources")
}

description = "Counter UI shared by the server (JVM) and the frontend (Wasm)"

kotlin {
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    wasmJs {
        browser()
    }

    sourceSets {
        commonMain.dependencies {
            implementation("androidx.compose.runtime:runtime:1.12.0")
            implementation("org.jetbrains.compose.html.eap:html-core-eap:0.0.2+dev8")
            implementation("org.jetbrains.compose.html:kotlinx-browser-common-subset:0.0.1+dev2")
        }
    }
}
