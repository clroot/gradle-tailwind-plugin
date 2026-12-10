package io.clroot.gradle.tailwind.task

import io.clroot.gradle.tailwind.check.DynamicClassCheck
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.ProjectLayout
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

/**
 * Compiles the CSS with the standalone CLI.
 *
 * The output directory is laid out as a resource root: the CSS is at `static/<outputPath>` in it.
 */
@CacheableTask
abstract class TailwindCompileTask : DefaultTask() {
    /** User CSS imported after the framework. */
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val input: RegularFileProperty

    /** Directories scanned for class names. */
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input
    abstract val outputPath: Property<String>

    @get:Input
    abstract val minify: Property<Boolean>

    /** Whether a class name assembled at runtime fails the task. */
    @get:Input
    abstract val checkDynamicClasses: Property<Boolean>

    /** Identifies a downloaded CLI. Not set when [customExecutable] is. */
    @get:Input
    @get:Optional
    abstract val cliVersion: Property<String>

    /** A CLI the user installed. Its content is an input, since nothing else tells its version. */
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val customExecutable: RegularFileProperty

    /** The CLI that runs: [customExecutable] or the downloaded binary. */
    @get:Internal
    abstract val executable: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Inject
    protected abstract val execOperations: ExecOperations

    @get:Inject
    protected abstract val fileSystemOperations: FileSystemOperations

    @get:Inject
    protected abstract val projectLayout: ProjectLayout

    @TaskAction
    fun compile() {
        val userCss = input.orNull?.asFile
        if (userCss != null && EntryCss.importsTailwind(userCss.readText())) {
            throw GradleException(
                "${userCss.absolutePath} imports \"tailwindcss\". Remove that import: the plugin adds it, " +
                    "with automatic source detection turned off so that only tailwind.sources is scanned.",
            )
        }

        if (checkDynamicClasses.get()) {
            val findings = DynamicClassCheck.scan(sources.asFileTree.files)
            if (findings.isNotEmpty()) {
                throw GradleException(DynamicClassCheck.message(findings, projectLayout.projectDirectory.asFile))
            }
        }

        val entry = File(temporaryDir, "entry.css")
        entry.writeText(EntryCss.render(userCss, sources.files.filter { it.exists() }.sortedBy { it.absolutePath }))

        fileSystemOperations.delete { it.delete(outputDirectory) }
        val output = outputDirectory.get().file("$STATIC_DIRECTORY/${outputPath.get()}").asFile
        output.parentFile.mkdirs()

        val arguments = mutableListOf("--input", entry.absolutePath, "--output", output.absolutePath)
        if (minify.get()) {
            arguments += "--minify"
        }

        val cliOutput = ByteArrayOutputStream()
        val result =
            execOperations.exec { spec ->
                spec.executable = executable.get().asFile.absolutePath
                spec.args = arguments
                spec.workingDir = temporaryDir
                spec.standardOutput = cliOutput
                spec.errorOutput = cliOutput
                spec.isIgnoreExitValue = true
            }
        val text = cliOutput.toString(Charsets.UTF_8).trim()
        if (result.exitValue != 0) {
            throw GradleException("Tailwind CSS failed with exit code ${result.exitValue}.\n$text")
        }
        if (!output.isFile) {
            throw GradleException("Tailwind CSS exited normally but did not write ${output.absolutePath}.\n$text")
        }
        if (text.isNotEmpty()) {
            logger.info(text)
        }
    }

    companion object {
        /** Spring Boot, Ktor and Quarkus all serve this directory of the resources. */
        const val STATIC_DIRECTORY = "static"
    }
}
