import org.gradle.plugin.compatibility.compatibility
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-gradle-plugin`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.plugin.publish)
    alias(libs.plugins.ktlint)
}

group = property("group") as String
version = property("version") as String

repositories {
    mavenCentral()
}

// The plugin targets Java 17 bytecode but builds on any newer JDK.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        freeCompilerArgs.add("-Xjdk-release=17")
    }
}

gradlePlugin {
    website = "https://github.com/clroot/gradle-tailwind-plugin"
    vcsUrl = "https://github.com/clroot/gradle-tailwind-plugin"

    plugins {
        create("tailwind") {
            id = "io.clroot.gradle-tailwind"
            displayName = "Gradle Tailwind Plugin"
            description = "Builds Tailwind CSS v4 with the standalone CLI for JVM server-rendered apps - no Node.js required"
            tags = listOf("tailwind", "tailwindcss", "css", "frontend")
            implementationClass = "io.clroot.gradle.tailwind.TailwindPlugin"
            compatibility {
                features {
                    configurationCache = true
                }
            }
        }
        create("tailwindSources") {
            id = "io.clroot.gradle-tailwind.sources"
            displayName = "Gradle Tailwind Sources Plugin"
            description = "Offers a module's sources to the project that compiles Tailwind CSS with io.clroot.gradle-tailwind"
            tags = listOf("tailwind", "tailwindcss", "css", "frontend")
            implementationClass = "io.clroot.gradle.tailwind.TailwindSourcesPlugin"
            compatibility {
                features {
                    configurationCache = true
                }
            }
        }
    }
}

val functionalTest: SourceSet = sourceSets.create("functionalTest")

// TestKit loads the plugin under test in a class loader of its own, which cannot see plugins
// that a test build resolves. The Kotlin plugin is therefore injected along with it, and
// test builds apply it without a version.
val kotlinPluginForTests: Configuration =
    configurations.create("kotlinPluginForTests") {
        isCanBeConsumed = false
    }

tasks.pluginUnderTestMetadata {
    pluginClasspath.from(kotlinPluginForTests)
}

configurations["functionalTestImplementation"].extendsFrom(configurations["testImplementation"])
configurations["functionalTestRuntimeOnly"].extendsFrom(configurations["testRuntimeOnly"])

val functionalTestTask =
    tasks.register<Test>("functionalTest") {
        group = "verification"
        description = "Runs functional tests."
        testClassesDirs = functionalTest.output.classesDirs
        classpath = functionalTest.runtimeClasspath
        useJUnitPlatform()
        // One Gradle user home for every functional test, so one TestKit daemon serves them
        // all. A home per test would leave a daemon writing into a directory JUnit deletes.
        systemProperty(
            "tailwind.testKitDir",
            layout.buildDirectory
                .dir("testkit")
                .get()
                .asFile.absolutePath,
        )
        // ./gradlew functionalTest -PtestGradleVersion=8.5 runs the test builds on that Gradle version.
        systemProperty("tailwind.testGradleVersion", providers.gradleProperty("testGradleVersion").getOrElse(""))
    }

gradlePlugin.testSourceSets(functionalTest)

tasks.check {
    dependsOn(functionalTestTask)
}

tasks.test {
    useJUnitPlatform()
}

dependencies {
    // Only used when a project applies the Kotlin Multiplatform plugin, which then provides it.
    compileOnly(libs.kotlin.gradle.plugin)
    kotlinPluginForTests(libs.kotlin.gradle.plugin)

    // java-gradle-plugin adds the Gradle API for compilation only.
    testImplementation(gradleApi())
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)

    // Functional tests reuse the plugin's own helpers, such as the platform's asset name.
    "functionalTestImplementation"(sourceSets.main.map { it.output })
}
