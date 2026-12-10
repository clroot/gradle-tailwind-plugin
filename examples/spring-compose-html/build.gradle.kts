import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.compose") version "2.4.21"
    kotlin("plugin.spring") version "2.4.21"
    id("org.jetbrains.compose.html.lowering") version "0.0.2+dev8" // optional, faster rendering
    id("org.springframework.boot") version "4.2.0"
    id("io.clroot.gradle-tailwind")
}

description = "Server-rendered TODO application: Spring Boot, Compose HTML and Tailwind CSS"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        javaParameters = true
    }
}

tailwind {
    version = "4.3.5"
    // @theme and base styles. The Kotlin sources are scanned by default.
    input = layout.projectDirectory.file("src/main/tailwind/tailwind.css")
}

dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    // Compose HTML itself. The Spring MVC view that renders it is in
    // src/main/kotlin/org/springframework/experimental, copied from spring-compose-html.
    implementation("androidx.compose.runtime:runtime:1.12.0")
    implementation("org.jetbrains.compose.html.eap:html-core-eap:0.0.2+dev8")
    implementation("org.jetbrains.compose.html:kotlinx-browser-common-subset:0.0.1+dev2")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jdbc")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    runtimeOnly("com.h2database:h2")

    developmentOnly(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // ./gradlew test -PstrictHtml runs the tests with Compose HTML's strict validation
    if (providers.gradleProperty("strictHtml").isPresent) {
        environment("COMPOSE_HTML_VALIDATE_STRICTLY", "true")
    }
}
