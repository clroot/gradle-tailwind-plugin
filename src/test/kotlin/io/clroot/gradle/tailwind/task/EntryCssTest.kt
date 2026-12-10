package io.clroot.gradle.tailwind.task

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class EntryCssTest {
    @Test
    fun `turns automatic detection off and lists the user CSS and the sources`(
        @TempDir dir: File,
    ) {
        val userCss = File(dir, "tailwind.css")
        val kotlin = File(dir, "src/main/kotlin")
        val prefix = dir.absolutePath.replace('\\', '/')

        assertThat(EntryCss.render(userCss, listOf(kotlin))).isEqualTo(
            """
            @import "tailwindcss" source(none);
            @import "$prefix/tailwind.css";
            @source "$prefix/src/main/kotlin";

            """.trimIndent().replace("\n", System.lineSeparator()),
        )
    }

    @Test
    fun `works without user CSS`() {
        assertThat(EntryCss.render(null, emptyList()).trim()).isEqualTo("@import \"tailwindcss\" source(none);")
    }

    @Test
    fun `detects an import of the whole framework`() {
        assertThat(EntryCss.importsTailwind("@import \"tailwindcss\";")).isTrue()
        assertThat(EntryCss.importsTailwind("@import 'tailwindcss' source(none);")).isTrue()
        assertThat(EntryCss.importsTailwind("@import url(\"tailwindcss\");")).isTrue()
        assertThat(EntryCss.importsTailwind("@import\n  \"tailwindcss\";")).isTrue()
    }

    @Test
    fun `allows other imports and commented out ones`() {
        assertThat(EntryCss.importsTailwind("@import \"./buttons.css\";")).isFalse()
        assertThat(EntryCss.importsTailwind("@import \"tailwindcss/utilities\";")).isFalse()
        assertThat(EntryCss.importsTailwind("/* @import \"tailwindcss\"; */\n@theme { --color-brand: #f00; }")).isFalse()
    }
}
