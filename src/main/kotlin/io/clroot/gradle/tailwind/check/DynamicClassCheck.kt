package io.clroot.gradle.tailwind.check

import java.io.File

/**
 * Finds class names that are assembled at runtime, such as `"bg-$tone-500"` or `"bg-" + tone`.
 *
 * Tailwind reads the source text only, so such a name never reaches the CSS and the element
 * is silently unstyled. This is a guard for the common spellings, not a proof: it looks at
 * one line at a time and only knows the utilities below.
 */
internal object DynamicClassCheck {
    data class Finding(
        val file: File,
        val line: Int,
        val fragment: String,
    )

    /** Files that hold code or markup. Everything else under the scanned directories is skipped. */
    private val extensions =
        """
        kt kts java groovy scala
        html htm xhtml jte kte ftl ftlh mustache hbs peb pebble
        js jsx mjs ts tsx vue svelte
        """.words().toSet()

    /**
     * Utilities whose value is commonly computed: colors, spacing, sizing, grids.
     * Words that are just as common in ids and messages (`to`, `top`, `order`, `content`) are left out.
     */
    private val utilities =
        """
        bg text border ring outline fill stroke shadow decoration divide
        accent caret placeholder from via
        p px py pt pr pb pl ps pe
        m mx my mt mr mb ml ms me
        gap gap-x gap-y space-x space-y
        w h min-w max-w min-h max-h size basis
        grid-cols grid-rows col-span row-span col-start col-end row-start row-end
        z opacity rounded font leading tracking inset inset-x inset-y
        translate-x translate-y rotate scale duration delay columns line-clamp
        aspect flex justify items self
        """.words()

    private val pattern: Regex =
        run {
            val roots = utilities.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
            // Not in the middle of a word, path or selector.
            val boundary = "(?<![A-Za-z0-9_$./\\\\-])"
            // hover:, md:, [&_b]: and the like, then the important and negative markers.
            val variants = "(?:[a-z0-9\\[\\]&@()_=.>*-]+:)*!?-?"
            // The utility and any fixed parts of the value, ending in the dash before the computed part.
            val name = "(?:$roots)-(?:[a-z0-9./\\[\\]]+-)*"
            // String interpolation, or the literal closing in front of a concatenation.
            val computed = "(?:\\$(?:\\{|[A-Za-z_])[A-Za-z0-9_.{}]*|[\"']\\s*\\+)"
            Regex("$boundary$variants$name$computed")
        }

    fun scan(files: Iterable<File>): List<Finding> =
        files
            .filter { it.isFile && it.extension.lowercase() in extensions }
            .sortedBy { it.absolutePath }
            .flatMap(::scan)

    fun scan(file: File): List<Finding> =
        file.useLines { lines ->
            lines
                .flatMapIndexed { index, line -> scanLine(line).map { Finding(file, index + 1, it) } }
                .toList()
        }

    internal fun scanLine(line: String): List<String> {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
            return emptyList()
        }
        return pattern.findAll(line).map { it.value }.toList()
    }

    fun message(
        findings: List<Finding>,
        baseDir: File,
    ): String =
        buildString {
            appendLine("Class names assembled at runtime are missing from the CSS, because Tailwind only reads the source text:")
            findings.forEach { finding ->
                val path = finding.file.relativeToOrNull(baseDir)?.takeUnless { it.path.startsWith("..") } ?: finding.file
                appendLine("  ${path.invariantSeparatorsPath}:${finding.line}: ${finding.fragment}")
            }
            append(
                "Write the complete class names, for example as the branches of a when or the values of a map, " +
                    "or set tailwind.checkDynamicClasses = false.",
            )
        }

    private fun String.words(): List<String> = trim().split(Regex("\\s+"))
}
