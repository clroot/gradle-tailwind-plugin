import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    kotlin("plugin.spring")
    id("org.jetbrains.compose.html.lowering") // optional, faster rendering
    id("org.springframework.boot")
    id("io.clroot.gradle-tailwind")
}

description = "Spring Boot server rendering the counter page"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

tailwind {
    version = "4.3.5"
    input = layout.projectDirectory.file("src/main/tailwind/tailwind.css")
}

// Browser bundle built by the frontend module, served from the "static" resources directory
val browserDistribution = configurations.dependencyScope("browserDistribution")
val browserDistributionFiles = configurations.resolvable("browserDistributionFiles") {
    extendsFrom(browserDistribution.get())
}

dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    implementation(project(":shared"))
    // Compose HTML itself. The Spring MVC view that renders it is in
    // src/main/kotlin/org/springframework/experimental, copied from spring-compose-html.
    implementation("androidx.compose.runtime:runtime:1.12.0")
    implementation("org.jetbrains.compose.html.eap:html-core-eap:0.0.2+dev8")
    implementation("org.jetbrains.compose.html:kotlinx-browser-common-subset:0.0.1+dev2")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // The counter's classes are written in the shared module, so its sources are scanned too
    tailwindSources(project(":shared"))

    browserDistribution.name(project(path = ":frontend", configuration = "browserDistribution"))

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    from(browserDistributionFiles) {
        into("static")
    }
}

tasks.test {
    useJUnitPlatform()
}
