package io.clroot.gradle.tailwind

import io.clroot.gradle.tailwind.download.Checksums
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
        val extension = project.extensions.create(EXTENSION_NAME, TailwindExtension::class.java)

        extension.outputPath.convention("tailwind.css")
        extension.minify.convention(true)
        extension.checkDynamicClasses.convention(true)
        extension.downloadBaseUrl.convention(DEFAULT_DOWNLOAD_BASE_URL)

        val setup = registerSetup(project, extension)
        val compile = registerCompile(project, extension, setup)

        project.pluginManager.withPlugin("java") {
            configureJvmProject(project, extension, compile)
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
            task.outputPath.set(extension.outputPath)
            task.minify.set(extension.minify)
            task.checkDynamicClasses.set(extension.checkDynamicClasses)
            task.customExecutable.set(extension.executable)
            // With a custom executable the version says nothing about what runs.
            task.cliVersion.set(extension.executable.map { "" }.orElse(extension.version))
            // The executable is not an input, so it carries no task dependency of its own.
            task.dependsOn(setup)
            task.executable.set(extension.executable.orElse(setup.flatMap { it.executableFile }))
            task.outputDirectory.set(project.layout.buildDirectory.dir("generated/tailwind/resources"))
        }

    /**
     * Scans the `main` source set by default and adds the compiled CSS to its resources.
     *
     * Registering the output directory as a resource root makes `processResources` depend on
     * the task through its output, so no `dependsOn` is needed.
     */
    private fun configureJvmProject(
        project: Project,
        extension: TailwindExtension,
        compile: TaskProvider<TailwindCompileTask>,
    ) {
        val main =
            project.extensions
                .getByType(SourceSetContainer::class.java)
                .getByName(SourceSet.MAIN_SOURCE_SET_NAME)
        val outputDirectory = compile.flatMap { it.outputDirectory }

        // Java sources, plus Kotlin and Groovy sources when those plugins add them.
        extension.sources.from(main.allJava.sourceDirectories)
        // Only templates/ of each resource root: the whole root would include the compiled CSS,
        // and unrelated files such as application.yml would change the cache key. Read as plain
        // files, because the resource roots are built by the compile task itself.
        extension.sources.from(
            project.provider {
                val generated = outputDirectory.get().asFile
                main.resources.srcDirs
                    .filter { it != generated }
                    .map { File(it, TEMPLATES_DIRECTORY) }
            },
        )
        extension.sources.from(project.layout.projectDirectory.dir(JTE_DIRECTORY))

        main.resources.srcDir(outputDirectory)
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
        const val COMPILE_TASK_NAME = "tailwindCompile"
        const val TEMPLATES_DIRECTORY = "templates"
        const val JTE_DIRECTORY = "src/main/jte"
        const val DEFAULT_DOWNLOAD_BASE_URL = "https://github.com/tailwindlabs/tailwindcss/releases/download"

        /** Below the Gradle user home, so one download serves every project. */
        const val CACHE_PATH = "caches/io.clroot.gradle-tailwind"
    }
}
