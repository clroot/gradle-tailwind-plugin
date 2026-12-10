plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.clroot.gradle-tailwind")
}

description = "Server-rendered guestbook: Spring Boot, Thymeleaf and Tailwind CSS"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tailwind {
    version = "4.3.5"
    // @theme only. src/main/resources/templates and the Java sources are scanned by default.
    input = layout.projectDirectory.file("src/main/tailwind/tailwind.css")
}

dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")

    developmentOnly(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
