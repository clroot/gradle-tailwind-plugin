package io.clroot.gradle.tailwind

import io.clroot.gradle.tailwind.download.Checksums
import io.clroot.gradle.tailwind.download.TailwindDownloadService
import io.clroot.gradle.tailwind.platform.Platform
import io.clroot.gradle.tailwind.task.TailwindSetupTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import java.io.File

class TailwindPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(EXTENSION_NAME, TailwindExtension::class.java)

        extension.outputPath.convention("tailwind.css")
        extension.minify.convention(true)
        extension.checkDynamicClasses.convention(true)
        extension.downloadBaseUrl.convention(DEFAULT_DOWNLOAD_BASE_URL)

        registerSetup(project, extension)
    }

    private fun registerSetup(
        project: Project,
        extension: TailwindExtension,
    ): TaskProvider<TailwindSetupTask> {
        project.gradle.sharedServices.registerIfAbsent(
            TailwindDownloadService.NAME,
            TailwindDownloadService::class.java,
        ) { spec ->
            spec.maxParallelUsages.set(1)
        }

        val assetName = project.providers.provider { Platform.current().assetName }
        val cacheDir = File(project.gradle.gradleUserHomeDir, CACHE_PATH)
        val offline = project.gradle.startParameter.isOffline

        return project.tasks.register(SETUP_TASK_NAME, TailwindSetupTask::class.java) { task ->
            task.group = TASK_GROUP
            task.description = "Downloads and verifies the Tailwind CSS standalone CLI."
            task.version.set(extension.version)
            task.assetName.set(assetName)
            task.sha256.set(
                extension.sha256.orElse(
                    extension.version.zip(assetName) { version, asset -> Checksums.pinned.require(version, asset) },
                ),
            )
            task.downloadBaseUrl.set(extension.downloadBaseUrl)
            task.offline.set(offline)
            task.executableFile.set(
                project.layout.file(
                    extension.version.zip(assetName) { version, asset -> File(cacheDir, "$version/$asset") },
                ),
            )
            val customExecutable = extension.executable
            task.onlyIf("tailwind.executable is not set") { !customExecutable.isPresent }
        }
    }

    companion object {
        const val EXTENSION_NAME = "tailwind"
        const val TASK_GROUP = "tailwind"
        const val SETUP_TASK_NAME = "tailwindSetup"
        const val DEFAULT_DOWNLOAD_BASE_URL = "https://github.com/tailwindlabs/tailwindcss/releases/download"

        /** Below the Gradle user home, so one download serves every project. */
        const val CACHE_PATH = "caches/io.clroot.gradle-tailwind"

        /** The CLI to run: `tailwind.executable` if set, otherwise the binary `tailwindSetup` provides. */
        internal fun executableOf(
            extension: TailwindExtension,
            setup: TaskProvider<TailwindSetupTask>,
        ): Provider<RegularFile> = extension.executable.orElse(setup.flatMap { it.executableFile })
    }
}
