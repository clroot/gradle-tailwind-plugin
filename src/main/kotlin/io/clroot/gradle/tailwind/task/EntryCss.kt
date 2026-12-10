package io.clroot.gradle.tailwind.task

import java.io.File

/**
 * The CSS file handed to the CLI. The build writes it, so the scanned directories are
 * exactly the task's inputs and Tailwind's automatic source detection stays off.
 */
internal object EntryCss {
    private val comment = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
    private val tailwindImport = Regex("@import\\s+(?:url\\(\\s*)?[\"']tailwindcss[\"']")

    fun render(
        userCss: File?,
        sources: Collection<File>,
    ): String =
        buildString {
            appendLine("@import \"tailwindcss\" source(none);")
            userCss?.let { appendLine("@import \"${cssPath(it)}\";") }
            sources.forEach { appendLine("@source \"${cssPath(it)}\";") }
        }

    /** Whether [css] imports the whole framework, which would turn automatic source detection back on. */
    fun importsTailwind(css: String): Boolean = tailwindImport.containsMatchIn(css.replace(comment, ""))

    /** Absolute, with forward slashes on every platform, and safe inside a double-quoted CSS string. */
    private fun cssPath(file: File): String =
        file.absolutePath
            .replace('\\', '/')
            .replace("\"", "\\\"")
}
