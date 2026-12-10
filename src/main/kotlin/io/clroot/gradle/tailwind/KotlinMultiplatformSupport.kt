package io.clroot.gradle.tailwind

import io.clroot.gradle.tailwind.task.TailwindCompileTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import java.io.File

/**
 * Everything that touches the Kotlin Gradle Plugin's types.
 *
 * The Kotlin plugin is a compile-only dependency, so this object must only be loaded once
 * `org.jetbrains.kotlin.multiplatform` has been applied. Use [whenApplied].
 */
internal object KotlinMultiplatformSupport {
    private const val PLUGIN_ID = "org.jetbrains.kotlin.multiplatform"

    fun whenApplied(
        project: Project,
        action: KotlinMultiplatformSupport.() -> Unit,
    ) {
        project.pluginManager.withPlugin(PLUGIN_ID) {
            try {
                action(KotlinMultiplatformSupport)
            } catch (e: NoClassDefFoundError) {
                throw GradleException(
                    "The Tailwind plugin cannot see the Kotlin Gradle Plugin's classes. Declare both plugins in the " +
                        "same plugins block, or both in the root project with 'apply false'.",
                    e,
                )
            }
        }
    }

    /**
     * Scans the Kotlin sources of every target's `main` compilation, `commonMain` included, and
     * `templates/` of the resource roots that end up in a JVM target.
     *
     * Client-only source sets are scanned too: scanning more costs little, and a class that is
     * left out is missing without any error.
     */
    fun scanMainCompilations(
        project: Project,
        extension: TailwindExtension,
    ) {
        val kotlin = project.extensions.getByType(KotlinMultiplatformExtension::class.java)
        val generated = TailwindSourcesPlugin.generatedResources(project)

        extension.sources.from(
            project.provider {
                mainSourceSets(kotlin.targets).map { it.kotlin.sourceDirectories }
            },
        )
        extension.sources.from(
            project.provider {
                val generatedDir = generated.get().asFile
                mainSourceSets(kotlin.targets.filter(::isJvm))
                    .flatMap { it.resources.srcDirs }
                    .filter { it != generatedDir }
                    .map { File(it, TailwindSourcesPlugin.TEMPLATES_DIRECTORY) }
            },
        )
    }

    /**
     * Adds the compiled CSS to the resources of the JVM target, which is where a server finds it.
     *
     * Targets are declared after the plugins are applied, so the choice is made once the
     * project is evaluated.
     */
    fun addToJvmResources(
        project: Project,
        extension: TailwindExtension,
        compile: TaskProvider<TailwindCompileTask>,
    ) {
        val kotlin = project.extensions.getByType(KotlinMultiplatformExtension::class.java)
        project.afterEvaluate {
            val sourceSetName = extension.resourceSourceSet.orNull ?: singleJvmMainSourceSet(kotlin.targets)
            val sourceSet =
                kotlin.sourceSets.findByName(sourceSetName)
                    ?: throw GradleException(
                        "tailwind.resourceSourceSet is \"$sourceSetName\", but the project has no such Kotlin source set. " +
                            "It has: ${kotlin.sourceSets.names.joinToString(", ")}.",
                    )
            sourceSet.resources.srcDir(compile.flatMap { it.outputDirectory })
        }
    }

    private fun singleJvmMainSourceSet(targets: Iterable<KotlinTarget>): String {
        val jvmTargets = targets.filter(::isJvm)
        if (jvmTargets.size != 1) {
            val found =
                if (jvmTargets.isEmpty()) {
                    "no JVM target"
                } else {
                    "${jvmTargets.size} JVM targets (${jvmTargets.joinToString(", ") { it.name }})"
                }
            throw GradleException(
                "The project has $found, so the Tailwind plugin cannot tell which resources should receive the " +
                    "compiled CSS. Set tailwind.resourceSourceSet to a Kotlin source set, for example \"jvmMain\".",
            )
        }
        return jvmTargets
            .single()
            .compilations
            .getByName(KotlinCompilation.MAIN_COMPILATION_NAME)
            .defaultSourceSet
            .name
    }

    private fun isJvm(target: KotlinTarget): Boolean = target.platformType == KotlinPlatformType.jvm

    private fun mainSourceSets(targets: Iterable<KotlinTarget>): Set<KotlinSourceSet> =
        targets
            .mapNotNull { it.compilations.findByName(KotlinCompilation.MAIN_COMPILATION_NAME) }
            .flatMap { it.allKotlinSourceSets }
            .toSet()
}
