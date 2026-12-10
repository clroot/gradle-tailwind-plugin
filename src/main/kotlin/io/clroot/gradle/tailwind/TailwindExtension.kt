package io.clroot.gradle.tailwind

import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property

/**
 * Configuration of the `tailwind { }` block.
 */
abstract class TailwindExtension {
    /** Tailwind CSS version to run, for example `4.3.5`. Required. */
    abstract val version: Property<String>

    /** User CSS (`@theme`, `@layer`, ...). It must not import `tailwindcss` itself. */
    abstract val input: RegularFileProperty

    /** Path of the compiled CSS below `static/` in the main resources. */
    abstract val outputPath: Property<String>

    /** Directories scanned for class names. `from` adds to the defaults, `setFrom` replaces them. */
    abstract val sources: ConfigurableFileCollection

    /**
     * Kotlin Multiplatform only: the Kotlin source set whose resources receive the compiled CSS,
     * for example `jvmMain`. Required unless the project has exactly one JVM target.
     */
    abstract val resourceSourceSet: Property<String>

    /** Whether the compiled CSS is minified. */
    abstract val minify: Property<Boolean>

    /** Whether a class name assembled at runtime fails the build. */
    abstract val checkDynamicClasses: Property<Boolean>

    /** An installed CLI to run instead of a downloaded one. */
    abstract val executable: RegularFileProperty

    /** Base URL of the release downloads, for mirrors. */
    abstract val downloadBaseUrl: Property<String>

    /** SHA-256 of the CLI for the current platform, for versions the plugin has no checksum for. */
    abstract val sha256: Property<String>
}
