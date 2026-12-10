package io.clroot.gradle.tailwind

import io.clroot.gradle.tailwind.download.TailwindDownloadService
import io.clroot.gradle.tailwind.platform.Platform
import io.clroot.gradle.tailwind.task.TailwindCompileTask
import io.clroot.gradle.tailwind.task.TailwindSetupTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.SourceSet
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.TaskProvider
import java.io.File

class TailwindPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.apply(TailwindSourcesPlugin::class.java)
        val extension = project.extensions.getByType(TailwindExtension::class.java)

        val setup = registerSetup(project, extension)
        val compile = registerCompile(project, extension, setup)

        project.pluginManager.withPlugin("java") {
            addToMainResources(project, compile)
        }
        KotlinMultiplatformSupport.whenApplied(project) {
            addToJvmResources(project, extension, compile)
        }
    }

    private fun registerCompile(
        project: Project,
        extension: TailwindExtension,
        setup: TaskProvider<TailwindSetupTask>,
    ): TaskProvider<TailwindCompileTask> =
        project.tasks.register(COMPILE_TASK_NAME, TailwindCompileTask::class.java) { task ->
            task.group = TASK_GROUP
            task.description = "Compiles the CSS with the Tailwind CSS standalone CLI."
            task.input.set(extension.input)
            task.sources.from(extension.sources)
            task.sources.from(TailwindSourcesPlugin.sourcesPath(project))
            task.outputPath.set(extension.outputPath)
            task.minify.set(extension.minify)
            task.checkDynamicClasses.set(extension.checkDynamicClasses)
            task.customExecutable.set(extension.executable)
            // With a custom executable the version says nothing about what runs.
            task.cliVersion.set(extension.executable.map { "" }.orElse(extension.version))
            // The executable is not an input, so it carries no task dependency of its own.
            task.dependsOn(setup)
            task.executable.set(extension.executable.orElse(setup.flatMap { it.executableFile }))
            task.outputDirectory.set(TailwindSourcesPlugin.generatedResources(project))
        }

    /**
     * Registering the output directory as a resource root makes `processResources` depend on
     * the task through its output, so no `dependsOn` is needed.
     */
    private fun addToMainResources(
        project: Project,
        compile: TaskProvider<TailwindCompileTask>,
    ) {
        project.extensions
            .getByType(SourceSetContainer::class.java)
            .getByName(SourceSet.MAIN_SOURCE_SET_NAME)
            .resources
            .srcDir(compile.flatMap { it.outputDirectory })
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
            task.sha256.set(extension.sha256)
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
        const val TASK_GROUP = "tailwind"
        const val SETUP_TASK_NAME = "tailwindSetup"
        const val COMPILE_TASK_NAME = "tailwindCompile"

        /** Below the Gradle user home, so one download serves every project. */
        const val CACHE_PATH = "caches/io.clroot.gradle-tailwind"
    }
}
