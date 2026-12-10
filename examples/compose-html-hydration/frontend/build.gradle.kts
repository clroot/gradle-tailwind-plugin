@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("org.jetbrains.compose.html.lowering") // optional, faster rendering
}

description = "Browser application hydrating the counter rendered by the server"

kotlin {
    wasmJs {
        browser {
            commonWebpackConfig {
                outputFileName = "counter.js"
            }
        }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":shared"))
            implementation("androidx.compose.runtime:runtime:1.12.0")
            implementation("org.jetbrains.compose.html.eap:html-core-eap:0.0.2+dev8")
            implementation("org.jetbrains.compose.html:kotlinx-browser-common-subset:0.0.1+dev2")
        }
    }
}

// Expose the browser bundle (counter.js and Wasm binaries) so the server can serve it as static resources
val wasmJsBrowserDistribution = tasks.named("wasmJsBrowserDistribution")
val browserDistribution = configurations.consumable("browserDistribution")
artifacts {
    add(browserDistribution.name, layout.buildDirectory.dir("dist/wasmJs/productionExecutable")) {
        builtBy(wasmJsBrowserDistribution)
    }
}
