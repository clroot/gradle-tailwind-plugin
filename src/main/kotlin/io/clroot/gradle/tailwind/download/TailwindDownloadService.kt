package io.clroot.gradle.tailwind.download

import org.gradle.api.GradleException
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import java.io.File
import java.net.ProxySelector
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.util.UUID

/**
 * Downloads CLI binaries into the Gradle user home.
 *
 * Registered with one parallel usage, so projects of one build that need the same binary
 * download it once: the second task finds the verified file in place.
 */
abstract class TailwindDownloadService : BuildService<BuildServiceParameters.None> {
    /**
     * Makes sure [target] holds the binary with checksum [sha256], downloading it from [url] if not.
     *
     * @return whether a download happened
     */
    fun ensure(
        url: String,
        sha256: String,
        target: File,
        offline: Boolean,
    ): Boolean {
        if (target.isFile && sha256Of(target).equals(sha256, ignoreCase = true)) {
            makeExecutable(target)
            return false
        }
        if (offline) {
            throw GradleException(
                "Cannot download $url in offline mode, and ${target.absolutePath} is missing or does not match its checksum.",
            )
        }

        Files.createDirectories(target.parentFile.toPath())
        val part = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.part")
        try {
            download(url, part)
            val actual = sha256Of(part)
            if (!actual.equals(sha256, ignoreCase = true)) {
                throw GradleException("Checksum mismatch for $url: expected $sha256 but the download has $actual.")
            }
            makeExecutable(part)
            try {
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            part.delete()
        }
        return true
    }

    private fun download(
        url: String,
        destination: File,
    ) {
        val client =
            HttpClient
                .newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .proxy(ProxySelector.getDefault())
                .connectTimeout(Duration.ofSeconds(30))
                .build()
        val request = HttpRequest.newBuilder(URI.create(url)).GET().build()
        val response =
            try {
                client.send(request, HttpResponse.BodyHandlers.ofFile(destination.toPath()))
            } catch (e: java.io.IOException) {
                throw GradleException("Failed to download $url: ${e.message}", e)
            }
        if (response.statusCode() != 200) {
            throw GradleException("Failed to download $url: HTTP ${response.statusCode()}.")
        }
    }

    private fun makeExecutable(file: File) {
        if (!file.canExecute()) {
            file.setExecutable(true, false)
        }
    }

    companion object {
        const val NAME = "tailwindDownload"

        fun sha256Of(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
