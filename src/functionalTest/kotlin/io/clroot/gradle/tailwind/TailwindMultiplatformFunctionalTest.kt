package io.clroot.gradle.tailwind

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class TailwindMultiplatformFunctionalTest {
    @field:TempDir
    lateinit var projectDir: File

    private fun runner(vararg args: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withTestKitDir(testKitDir)
            .withPluginClasspath()
            .withArguments(*args, "--configuration-cache")
            .forwardOutput()

    private fun write(
        path: String,
        content: String,
    ) = projectDir.resolve(path).apply {
        parentFile.mkdirs()
        writeText(content)
    }

    private fun writeComponent(
        path: String,
        name: String,
        classes: String,
    ) = write("$path/example/$name.kt", "package example\n\nval $name = \"<p class='$classes'>\"\n")

    private fun multiplatformBuild(
        targets: String,
        tailwind: String = "version = \"4.3.5\"",
        plugin: String = "io.clroot.gradle-tailwind",
    ) = """
        |plugins {
        |    kotlin("multiplatform")
        |    id("$plugin")
        |}
        |repositories {
        |    mavenCentral()
        |}
        |kotlin {
        |${targets.prependIndent("    ")}
        |}
        |tailwind {
        |${tailwind.prependIndent("    ")}
        |}
        """.trimMargin()

    @Test
    fun `scans every main source set and adds the CSS to the JVM resources`() {
        write("settings.gradle.kts", "")
        write("build.gradle.kts", multiplatformBuild("jvm()\njs { browser() }"))
        writeComponent("src/commonMain/kotlin", "card", "columns-2")
        writeComponent("src/jvmMain/kotlin", "page", "italic")
        writeComponent("src/jsMain/kotlin", "menu", "underline")
        writeComponent("src/commonTest/kotlin", "fixture", "line-through")
        write("src/jvmMain/resources/templates/index.html", "<p class=\"uppercase\">")

        val result = runner("jvmProcessResources").build()

        assertThat(result.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(projectDir.resolve("build/processedResources/jvm/main/static/tailwind.css"))
            .content()
            .contains(".columns-2{", ".italic{", ".underline{", ".uppercase{")
            .doesNotContain("line-through")

        val second = runner("jvmProcessResources").build()

        assertThat(second.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
        assertThat(second.output).contains("Reusing configuration cache")
    }

    @Test
    fun `asks for the source set when there is more than one JVM target`() {
        write("settings.gradle.kts", "")
        write("build.gradle.kts", multiplatformBuild("jvm(\"server\")\njvm(\"desktop\")"))

        val result = runner("help").buildAndFail()

        assertThat(result.output)
            .contains("The project has 2 JVM targets (")
            .contains("Set tailwind.resourceSourceSet")
    }

    @Test
    fun `asks for the source set when there is no JVM target`() {
        write("settings.gradle.kts", "")
        write("build.gradle.kts", multiplatformBuild("js { browser() }"))

        val result = runner("help").buildAndFail()

        assertThat(result.output).contains("The project has no JVM target").contains("Set tailwind.resourceSourceSet")
    }

    @Test
    fun `adds the CSS to the source set that was named`() {
        write("settings.gradle.kts", "")
        write(
            "build.gradle.kts",
            multiplatformBuild(
                targets = "jvm(\"server\")\njvm(\"desktop\")",
                tailwind = "version = \"4.3.5\"\nresourceSourceSet = \"serverMain\"",
            ),
        )
        writeComponent("src/commonMain/kotlin", "card", "columns-2")

        runner("serverProcessResources").build()

        assertThat(projectDir.resolve("build/processedResources/server/main/static/tailwind.css"))
            .content()
            .contains(".columns-2{")
    }

    @Test
    fun `a source set that does not exist fails with the ones that do`() {
        write("settings.gradle.kts", "")
        write(
            "build.gradle.kts",
            multiplatformBuild(targets = "jvm()", tailwind = "version = \"4.3.5\"\nresourceSourceSet = \"serverMain\""),
        )

        val result = runner("help").buildAndFail()

        assertThat(result.output).contains("has no such Kotlin source set").contains("jvmMain")
    }

    @Test
    fun `a JVM server scans the components of a multiplatform module`() {
        write("settings.gradle.kts", "include(\"shared\", \"server\")\n")
        write(
            "shared/build.gradle.kts",
            multiplatformBuild(
                targets = "jvm()\njs { browser() }",
                tailwind = "",
                plugin = "io.clroot.gradle-tailwind.sources",
            ),
        )
        write(
            "server/build.gradle.kts",
            """
            plugins {
                java
                id("io.clroot.gradle-tailwind")
            }
            tailwind {
                version = "4.3.5"
            }
            dependencies {
                tailwindSources(project(":shared"))
            }
            """.trimIndent(),
        )
        writeComponent("shared/src/commonMain/kotlin", "card", "columns-2")
        writeComponent("shared/src/jsMain/kotlin", "menu", "underline")

        runner(":server:processResources").build()

        assertThat(projectDir.resolve("server/build/resources/main/static/tailwind.css"))
            .content()
            .contains(".columns-2{", ".underline{")
    }
}
