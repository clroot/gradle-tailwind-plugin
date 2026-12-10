package io.clroot.gradle.tailwind

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * `app` compiles the CSS, `shared` holds components and takes more from `kit`.
 */
class TailwindMultiModuleFunctionalTest {
    @field:TempDir
    lateinit var projectDir: File

    private val css get() = projectDir.resolve("app/build/resources/main/static/tailwind.css")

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
        module: String,
        name: String,
        classes: String,
    ) = write("$module/src/main/java/example/$name.java", "package example;\nclass $name { String html = \"<p class='$classes'>\"; }\n")

    @BeforeEach
    fun project() {
        write("settings.gradle.kts", "include(\"app\", \"shared\", \"kit\")\n")
        // Build output is ignored by git in most projects, and Tailwind honors .gitignore.
        write(".gitignore", "build/\n")
        projectDir.resolve(".git").mkdirs()
        write(
            "app/build.gradle.kts",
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
        write(
            "shared/build.gradle.kts",
            """
            plugins {
                java
                id("io.clroot.gradle-tailwind.sources")
            }
            dependencies {
                tailwindSources(project(":kit"))
            }
            """.trimIndent(),
        )
        write(
            "kit/build.gradle.kts",
            """
            plugins {
                java
                id("io.clroot.gradle-tailwind.sources")
            }
            tailwind {
                sources.from("src/main/web")
            }
            """.trimIndent(),
        )
        writeComponent("app", "Page", "flex")
        writeComponent("shared", "Card", "columns-2")
        writeComponent("kit", "Button", "italic")
        write("kit/src/main/web/button.js", "el.className = 'underline'")
    }

    @Test
    fun `scans the sources of tailwindSources dependencies, transitively`() {
        val result = runner(":app:processResources").build()

        assertThat(result.task(":shared:tailwindCollectSources")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(result.task(":kit:tailwindCollectSources")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(css).content().contains(".flex{", ".columns-2{", ".italic{", ".underline{")
        assertThat(projectDir.resolve("shared/build/tailwind/sources/src/main/java/example/Card.java")).isFile()
    }

    @Test
    fun `a change in another module recompiles the CSS and reuses the configuration cache`() {
        runner(":app:processResources").build()

        val unchanged = runner(":app:processResources").build()
        assertThat(unchanged.task(":app:tailwindCompile")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
        assertThat(unchanged.output).contains("Reusing configuration cache")

        writeComponent("shared", "Card", "columns-2 line-through")
        val changed = runner(":app:processResources").build()

        assertThat(changed.output).contains("Reusing configuration cache")
        assertThat(changed.task(":app:tailwindCompile")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(css).content().contains(".line-through{")
    }

    @Test
    fun `a sources module has no compile task`() {
        val result = runner(":shared:tasks", "--all").build()

        assertThat(result.output).contains("tailwindCollectSources").doesNotContain("tailwindCompile")
    }

    @Test
    fun `the dynamic class check covers the other modules`() {
        write(
            "shared/src/main/java/example/Badge.java",
            "package example;\nclass Badge {\n    String css(String tone) { return \"bg-\" + tone; }\n}\n",
        )

        val result = runner(":app:tailwindCompile").buildAndFail()

        assertThat(result.output).contains("shared/build/tailwind/sources/src/main/java/example/Badge.java:3: bg-\" +")
    }
}
