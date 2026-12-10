package io.clroot.gradle.tailwind.task

import io.clroot.gradle.tailwind.download.Checksums
import io.clroot.gradle.tailwind.download.TailwindDownloadService
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.services.ServiceReference
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Downloads the standalone CLI for the current platform into the Gradle user home and verifies it.
 */
@DisableCachingByDefault(because = "Downloads a binary that is already cached in the Gradle user home")
abstract class TailwindSetupTask : DefaultTask() {
    @get:Input
    abstract val version: Property<String>

    @get:Input
    abstract val assetName: Property<String>

    /**
     * Checksum given by the user, for a version the plugin has none for. The pinned checksum
     * is looked up when the task runs, so an unknown version fails this task and nothing else.
     */
    @get:Input
    @get:Optional
    abstract val sha256: Property<String>

    /** A mirror serves the same bytes, so the URL does not make the task out of date. */
    @get:Internal
    abstract val downloadBaseUrl: Property<String>

    @get:Internal
    abstract val offline: Property<Boolean>

    @get:OutputFile
    abstract val executableFile: RegularFileProperty

    @get:ServiceReference(TailwindDownloadService.NAME)
    abstract val downloads: Property<TailwindDownloadService>

    @TaskAction
    fun setup() {
        val url = "${downloadBaseUrl.get().trimEnd('/')}/v${version.get()}/${assetName.get()}"
        val target = executableFile.get().asFile
        val expected = sha256.orNull ?: Checksums.pinned.require(version.get(), assetName.get())
        val downloaded = downloads.get().ensure(url, expected, target, offline.get())
        if (downloaded) {
            logger.lifecycle("Downloaded Tailwind CSS ${version.get()} to ${target.absolutePath}")
        } else {
            logger.info("Tailwind CSS ${version.get()} is already at ${target.absolutePath}")
        }
    }
}
