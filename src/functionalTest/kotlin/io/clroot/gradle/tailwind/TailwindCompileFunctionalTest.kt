package io.clroot.gradle.tailwind

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Runs the real CLI. It is downloaded once into the Gradle user home the functional tests share.
 */
class TailwindCompileFunctionalTest {
    @field:TempDir
    lateinit var projectDir: File

    private val page get() = projectDir.resolve("src/main/java/example/Page.java")
    private val processedCss get() = projectDir.resolve("build/resources/main/static/tailwind.css")

    private fun runner(vararg args: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withTestKitDir(testKitDir)
            .withPluginClasspath()
            .withArguments(*args, "--configuration-cache", "--build-cache")
            .forwardOutput()

    private fun write(
        path: String,
        content: String,
    ) = projectDir.resolve(path).apply {
        parentFile.mkdirs()
        writeText(content)
    }

    private fun writeBuild(
        plugins: String = "java",
        configuration: String = "",
    ) {
        write(
            "build.gradle.kts",
            """
            |plugins {
            |    $plugins
            |    id("io.clroot.gradle-tailwind")
            |}
            |repositories {
            |    mavenCentral()
            |}
            |tailwind {
            |    version = "4.3.5"
            |${configuration.prependIndent("    ")}
            |}
            """.trimMargin(),
        )
    }

    private fun writePage(classes: String) =
        write("src/main/java/example/Page.java", "package example;\nclass Page { String html = \"<p class='$classes'>\"; }\n")

    @BeforeEach
    fun settings() {
        // A build cache of its own, so FROM-CACHE results come from this test only.
        write(
            "settings.gradle.kts",
            """
            buildCache {
                local {
                    directory = file("build-cache")
                }
            }
            """.trimIndent(),
        )
    }

    @Test
    fun `a clean build puts the CSS into the resources`() {
        writeBuild()
        writePage("flex text-red-500")
        write("src/main/resources/templates/index.html", "<a class=\"underline\">")
        write("src/main/resources/application.properties", "greeting=line-through")

        val result = runner("clean", "processResources").build()

        assertThat(result.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(processedCss)
            .content()
            .contains(".flex{", ".text-red-500{", ".underline{")
            .doesNotContain("line-through", "grid")
    }

    @Test
    fun `is up to date, reruns on a source change and comes from the cache when reverted`() {
        writeBuild()
        writePage("flex")

        assertThat(runner("tailwindCompile").build().task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.SUCCESS)

        val second = runner("tailwindCompile").build()
        assertThat(second.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
        assertThat(second.output).contains("Reusing configuration cache")

        writePage("flex grid")
        val changed = runner("processResources").build()
        assertThat(changed.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(processedCss).content().contains(".grid{")

        writePage("flex")
        val reverted = runner("processResources").build()
        assertThat(reverted.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.FROM_CACHE)
        assertThat(processedCss).content().doesNotContain(".grid{")
    }

    @Test
    fun `changing an unrelated resource does not rerun the compilation`() {
        writeBuild()
        writePage("flex")
        write("src/main/resources/application.properties", "a=1")
        runner("processResources").build()

        write("src/main/resources/application.properties", "a=2")
        val result = runner("processResources").build()

        assertThat(result.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
    }

    @Test
    fun `applies the user CSS and the output options`() {
        writeBuild(
            configuration =
                """
                input = layout.projectDirectory.file("src/main/tailwind/tailwind.css")
                outputPath = "css/app.css"
                minify = false
                sources.from("src/main/web")
                """.trimIndent(),
        )
        write("src/main/tailwind/tailwind.css", "@theme {\n  --color-brand: #123456;\n}\n")
        writePage("bg-brand")
        write("src/main/web/app.js", "el.className = 'italic'")

        runner("processResources").build()

        assertThat(projectDir.resolve("build/resources/main/static/css/app.css"))
            .content()
            .contains("--color-brand: #123456;", ".bg-brand {", ".italic {")
        assertThat(processedCss).doesNotExist()
    }

    @Test
    fun `setFrom replaces the default sources`() {
        writeBuild(configuration = "sources.setFrom(\"src/main/web\")")
        writePage("flex")
        write("src/main/web/app.js", "el.className = 'italic'")

        runner("processResources").build()

        assertThat(processedCss).content().contains(".italic{").doesNotContain(".flex{")
    }

    @Test
    fun `scans Kotlin sources of a Kotlin JVM project`() {
        writeBuild(plugins = "kotlin(\"jvm\") version \"2.4.21\"")
        write("src/main/kotlin/example/Page.kt", "package example\n\nval html = \"<p class='columns-3'>\"\n")
        write("src/main/jte/page.jte", "<p class=\"italic\">")

        runner("tailwindCompile").build()

        assertThat(projectDir.resolve("build/generated/tailwind/resources/static/tailwind.css"))
            .content()
            .contains(".columns-3{", ".italic{")
    }

    @Test
    fun `user CSS that imports tailwindcss fails`() {
        writeBuild(configuration = "input = layout.projectDirectory.file(\"tailwind.css\")")
        write("tailwind.css", "@import \"tailwindcss\";\n")
        writePage("flex")

        val result = runner("tailwindCompile").buildAndFail()

        assertThat(result.output).contains("imports \"tailwindcss\". Remove that import")
    }

    @Test
    fun `a CLI failure fails the build with its output`() {
        writeBuild(configuration = "input = layout.projectDirectory.file(\"tailwind.css\")")
        write("tailwind.css", ".broken { @apply no-such-utility; }\n")
        writePage("flex")

        val result = runner("tailwindCompile").buildAndFail()

        assertThat(result.output).contains("Tailwind CSS failed with exit code", "no-such-utility")
    }

    @Test
    fun `a class name assembled at runtime fails the build with file and line`() {
        writeBuild()
        write(
            "src/main/java/example/Badge.java",
            "package example;\nclass Badge {\n    String css(String tone) { return \"bg-\" + tone + \"-500\"; }\n}\n",
        )

        val result = runner("tailwindCompile").buildAndFail()

        assertThat(result.output)
            .contains("Class names assembled at runtime are missing from the CSS")
            .contains("src/main/java/example/Badge.java:3: bg-\" +")
    }

    @Test
    fun `the dynamic class check can be turned off`() {
        writeBuild(configuration = "checkDynamicClasses = false")
        write(
            "src/main/java/example/Badge.java",
            "package example;\nclass Badge {\n    String css(String tone) { return \"bg-\" + tone + \"-500 flex\"; }\n}\n",
        )

        val result = runner("tailwindCompile").build()

        assertThat(result.task(":tailwindCompile")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    }
}
