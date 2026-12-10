package io.clroot.gradle.tailwind.task

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.ProjectLayout
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File
import javax.inject.Inject

/**
 * Copies a project's scanned directories into one directory that other projects can scan.
 *
 * A single directory built by a task is the one shape of "the sources of that project" that
 * crosses project boundaries with its task dependency and without reading the other
 * project's model. Each directory keeps its path below the project, so a file is still
 * recognizable in a message.
 */
@DisableCachingByDefault(because = "Copying files is not worth caching")
abstract class TailwindCollectSourcesTask : DefaultTask() {
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Inject
    protected abstract val fileSystemOperations: FileSystemOperations

    @get:Inject
    protected abstract val projectLayout: ProjectLayout

    @TaskAction
    fun collect() {
        val projectDir = projectLayout.projectDirectory.asFile
        fileSystemOperations.delete { it.delete(outputDirectory) }
        outputDirectory.get().asFile.mkdirs()

        sources.files
            .filter { it.exists() }
            .sortedBy { it.absolutePath }
            .forEachIndexed { index, source ->
                val target = targetPath(source, projectDir, index)
                fileSystemOperations.copy { spec ->
                    spec.from(source)
                    spec.into(outputDirectory.dir(if (source.isDirectory) target else File(target).parent ?: "."))
                }
            }
    }

    private fun targetPath(
        source: File,
        projectDir: File,
        index: Int,
    ): String {
        val relative = source.relativeToOrNull(projectDir)?.invariantSeparatorsPath
        return if (relative != null && relative.isNotEmpty() && !relative.startsWith("..")) {
            relative
        } else {
            "external/$index/${source.name}"
        }
    }
}
