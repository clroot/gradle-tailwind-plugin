package io.clroot.gradle.tailwind

import io.clroot.gradle.tailwind.task.TailwindCollectSourcesTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.attributes.Usage
import org.gradle.api.tasks.SourceSet
import org.gradle.api.tasks.SourceSetContainer
import java.io.File

/**
 * Makes a project's scanned directories available to the projects that compile the CSS.
 *
 * Applied on its own to a module that only holds components. [TailwindPlugin] applies it too,
 * so sources travel through any chain of `tailwindSources` dependencies.
 */
class TailwindSourcesPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(EXTENSION_NAME, TailwindExtension::class.java)
        extension.outputPath.convention("tailwind.css")
        extension.minify.convention(true)
        extension.checkDynamicClasses.convention(true)
        extension.downloadBaseUrl.convention(DEFAULT_DOWNLOAD_BASE_URL)

        val usage = project.objects.named(Usage::class.java, SOURCES_USAGE)

        // Declares which projects to take sources from.
        val declared =
            project.configurations.create(SOURCES_CONFIGURATION_NAME) { configuration ->
                configuration.description = "Projects whose sources are scanned for Tailwind class names."
                configuration.isCanBeConsumed = false
                configuration.isCanBeResolved = false
            }

        // What tailwindCompile scans in addition to this project's own sources.
        project.configurations.create(SOURCES_PATH_CONFIGURATION_NAME) { configuration ->
            configuration.description = "Resolved sources of the tailwindSources dependencies."
            configuration.isCanBeConsumed = false
            configuration.isCanBeResolved = true
            configuration.extendsFrom(declared)
            configuration.attributes.attribute(Usage.USAGE_ATTRIBUTE, usage)
        }

        val collect =
            project.tasks.register(COLLECT_SOURCES_TASK_NAME, TailwindCollectSourcesTask::class.java) { task ->
                task.description = "Collects the directories scanned for Tailwind class names for other projects."
                task.sources.from(extension.sources)
                task.outputDirectory.set(project.layout.buildDirectory.dir("tailwind/sources"))
            }

        // What this project offers. It extends the declared dependencies, so sources are transitive.
        project.configurations.create(SOURCES_ELEMENTS_CONFIGURATION_NAME) { configuration ->
            configuration.description = "Sources of this project for the projects that compile Tailwind CSS."
            configuration.isCanBeConsumed = true
            configuration.isCanBeResolved = false
            configuration.extendsFrom(declared)
            configuration.attributes.attribute(Usage.USAGE_ATTRIBUTE, usage)
            configuration.outgoing.artifact(collect.flatMap { it.outputDirectory })
        }

        project.pluginManager.withPlugin("java") {
            scanMainSourceSet(project, extension)
        }
        KotlinMultiplatformSupport.whenApplied(project) {
            scanMainCompilations(project, extension)
        }
    }

    private fun scanMainSourceSet(
        project: Project,
        extension: TailwindExtension,
    ) {
        val main =
            project.extensions
                .getByType(SourceSetContainer::class.java)
                .getByName(SourceSet.MAIN_SOURCE_SET_NAME)
        val generated = generatedResources(project)

        // Java sources, plus Kotlin and Groovy sources when those plugins add them.
        extension.sources.from(main.allJava.sourceDirectories)
        // Only templates/ of each resource root: the whole root would include the compiled CSS,
        // and unrelated files such as application.yml would change the cache key. Read as plain
        // files, because the compiled CSS is a resource root built by tailwindCompile itself.
        extension.sources.from(
            project.provider {
                val generatedDir = generated.get().asFile
                main.resources.srcDirs
                    .filter { it != generatedDir }
                    .map { File(it, TEMPLATES_DIRECTORY) }
            },
        )
        extension.sources.from(project.layout.projectDirectory.dir(JTE_DIRECTORY))
    }

    companion object {
        const val EXTENSION_NAME = "tailwind"
        const val SOURCES_CONFIGURATION_NAME = "tailwindSources"
        const val SOURCES_PATH_CONFIGURATION_NAME = "tailwindSourcesPath"
        const val SOURCES_ELEMENTS_CONFIGURATION_NAME = "tailwindSourcesElements"
        const val COLLECT_SOURCES_TASK_NAME = "tailwindCollectSources"
        const val SOURCES_USAGE = "tailwind-sources"
        const val TEMPLATES_DIRECTORY = "templates"
        const val JTE_DIRECTORY = "src/main/jte"
        const val DEFAULT_DOWNLOAD_BASE_URL = "https://github.com/tailwindlabs/tailwindcss/releases/download"

        /** Where tailwindCompile writes. A resource root of the project that compiles. */
        internal fun generatedResources(project: Project) = project.layout.buildDirectory.dir("generated/tailwind/resources")

        internal fun sourcesPath(project: Project): Configuration = project.configurations.getByName(SOURCES_PATH_CONFIGURATION_NAME)
    }
}
