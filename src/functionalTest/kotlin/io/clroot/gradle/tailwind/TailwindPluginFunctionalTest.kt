package io.clroot.gradle.tailwind

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class TailwindPluginFunctionalTest {
    @field:TempDir
    lateinit var projectDir: File

    private fun runner(vararg args: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withTestKitDir(testKitDir)
            .withPluginClasspath()
            .withArguments(*args)
            .forwardOutput()

    @Test
    fun `applying the plugin registers the tailwind extension with its defaults`() {
        projectDir.resolve("settings.gradle.kts").writeText("")
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins {
                id("io.clroot.gradle-tailwind")
            }
            tailwind {
                version = "4.3.5"
            }
            tasks.register("printTailwind") {
                val version = tailwind.version
                val outputPath = tailwind.outputPath
                val minify = tailwind.minify
                val checkDynamicClasses = tailwind.checkDynamicClasses
                doLast {
                    println("version=${'$'}{version.get()}")
                    println("outputPath=${'$'}{outputPath.get()}")
                    println("minify=${'$'}{minify.get()}")
                    println("checkDynamicClasses=${'$'}{checkDynamicClasses.get()}")
                }
            }
            """.trimIndent(),
        )

        val result = runner("printTailwind", "--configuration-cache").build()

        assertThat(result.output)
            .contains("version=4.3.5")
            .contains("outputPath=tailwind.css")
            .contains("minify=true")
            .contains("checkDynamicClasses=true")
    }
}
