package io.clroot.gradle.tailwind

import com.sun.net.httpserver.HttpServer
import io.clroot.gradle.tailwind.download.TailwindDownloadService
import io.clroot.gradle.tailwind.platform.Platform
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runs `tailwindSetup` against a local server that serves a stand-in binary.
 */
class TailwindSetupFunctionalTest {
    @field:TempDir
    lateinit var projectDir: File

    private val binary = "#!/bin/sh\necho fake tailwind\n".toByteArray()
    private val assetName = Platform.current().assetName
    private val requests = AtomicInteger()
    private lateinit var server: HttpServer

    private val baseUrl get() = "http://127.0.0.1:${server.address.port}/download"
    private val binarySha256 by lazy {
        val file = File(projectDir, "stand-in").apply { writeBytes(binary) }
        TailwindDownloadService.sha256Of(file).also { file.delete() }
    }

    // The Gradle user home is shared, so each test installs a version of its own.
    private val version = "0.0.${System.nanoTime()}"
    private val cacheDir = File(testKitDir, "caches/io.clroot.gradle-tailwind")
    private val installed get() = File(cacheDir, "$version/$assetName")

    @BeforeEach
    fun startServer() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/download/") { exchange ->
            requests.incrementAndGet()
            exchange.sendResponseHeaders(200, binary.size.toLong())
            exchange.responseBody.use { it.write(binary) }
        }
        server.start()
    }

    @AfterEach
    fun stopServer() {
        server.stop(0)
        File(cacheDir, version).deleteRecursively()
        File(cacheDir, PINNED_VERSION).deleteRecursively()
    }

    private fun runner(
        dir: File,
        vararg args: String,
    ) = GradleRunner
        .create()
        .withProjectDir(dir)
        .withTestKitDir(testKitDir)
        .withPluginClasspath()
        .withArguments(*args, "--configuration-cache")
        .forwardOutput()

    private fun writeBuild(
        dir: File,
        configuration: String,
    ) {
        dir.mkdirs()
        dir.resolve("settings.gradle.kts").writeText("")
        dir.resolve("build.gradle.kts").writeText(
            """
            |plugins {
            |    id("io.clroot.gradle-tailwind")
            |}
            |tailwind {
            |    downloadBaseUrl = "$baseUrl"
            |${configuration.prependIndent("    ")}
            |}
            """.trimMargin(),
        )
    }

    @Test
    fun `downloads the CLI into the Gradle user home once`() {
        writeBuild(projectDir, "version = \"$version\"\nsha256 = \"$binarySha256\"")

        val first = runner(projectDir, "tailwindSetup").build()

        assertThat(first.task(":tailwindSetup")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(installed).isFile().hasBinaryContent(binary)
        assertThat(installed.canExecute()).isTrue()
        assertThat(installed.parentFile.list()).containsExactly(assetName)

        val second = runner(projectDir, "tailwindSetup").build()

        assertThat(second.task(":tailwindSetup")?.outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
        assertThat(second.output).contains("Reusing configuration cache")
        assertThat(requests.get()).isEqualTo(1)
    }

    @Test
    fun `another project reuses the downloaded CLI`() {
        val other = File(projectDir, "other")
        writeBuild(File(projectDir, "one"), "version = \"$version\"\nsha256 = \"$binarySha256\"")
        writeBuild(other, "version = \"$version\"\nsha256 = \"$binarySha256\"")

        runner(File(projectDir, "one"), "tailwindSetup").build()
        val result = runner(other, "tailwindSetup", "--info").build()

        assertThat(result.task(":tailwindSetup")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(result.output).contains("is already at")
        assertThat(requests.get()).isEqualTo(1)
    }

    @Test
    fun `a checksum mismatch fails and leaves nothing behind`() {
        writeBuild(projectDir, "version = \"$version\"\nsha256 = \"${"0".repeat(64)}\"")

        val result = runner(projectDir, "tailwindSetup").buildAndFail()

        assertThat(result.output).contains("Checksum mismatch").contains(binarySha256)
        assertThat(installed).doesNotExist()
        assertThat(installed.parentFile.list().orEmpty()).isEmpty()
    }

    @Test
    fun `the pinned checksum rejects a different binary`() {
        writeBuild(projectDir, "version = \"$PINNED_VERSION\"")

        val result = runner(projectDir, "tailwindSetup").buildAndFail()

        assertThat(result.output).contains("Checksum mismatch")
        assertThat(File(cacheDir, "$PINNED_VERSION/$assetName")).doesNotExist()
    }

    @Test
    fun `a version the plugin does not know fails with the supported versions`() {
        writeBuild(projectDir, "version = \"9.9.9\"")

        val result = runner(projectDir, "tailwindSetup").buildAndFail()

        assertThat(result.output)
            .contains("Tailwind CSS 9.9.9 is not known to this version of the plugin")
            .contains(PINNED_VERSION)
        assertThat(requests.get()).isZero()
    }

    @Test
    fun `an installed executable skips the download`() {
        val cli = File(projectDir, "tailwindcss").apply { writeBytes(binary) }
        writeBuild(projectDir, "version = \"$version\"\nexecutable = file(\"${cli.name}\")")

        val result = runner(projectDir, "tailwindSetup").build()

        assertThat(result.task(":tailwindSetup")?.outcome).isEqualTo(TaskOutcome.SKIPPED)
        assertThat(requests.get()).isZero()
    }

    @Test
    fun `offline mode fails when the CLI is not cached`() {
        writeBuild(projectDir, "version = \"$version\"\nsha256 = \"$binarySha256\"")

        val result = runner(projectDir, "tailwindSetup", "--offline").buildAndFail()

        assertThat(result.output).contains("offline mode")
        assertThat(requests.get()).isZero()
    }

    private companion object {
        /** Has a pinned checksum, and no other test downloads it for real. */
        const val PINNED_VERSION = "4.0.0"
    }
}
