package io.clroot.gradle.tailwind.check

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File

class DynamicClassCheckTest {
    private val dollar = "$"

    @ParameterizedTest
    @ValueSource(
        strings = [
            "classes(\"bg-#tone-500\")",
            "classes(\"bg-#{tone}-500\")",
            "val c = \"text-#{if (active) \"red\" else \"gray\"}-600\"",
            "val c = \"hover:bg-#tone-500\"",
            "val c = \"md:grid-cols-#columns\"",
            "val c = \"-mt-#n\"",
            "val c = \"p-#it flex\"",
            "val c = \"bg-red-#shade\"",
            "String c = \"bg-\" + tone + \"-500\";",
            "String c = \"w-\"+ width;",
            "<p th:class=\"'text-' + #{tone}\">",
            "<p class=\"gap-#{gap}\">",
            "el.className = `bg-#{tone}-500`",
        ],
    )
    fun `finds assembled class names`(line: String) {
        assertThat(DynamicClassCheck.scanLine(line.replace("#", dollar))).isNotEmpty()
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "classes(\"bg-red-500\", \"p-4\")",
            "val id = \"user-#id\"",
            "val url = \"/static/text-#name.css\"",
            "val key = \"user-bg-#tone\"",
            "val c = if (active) \"bg-red-500\" else \"bg-gray-500\"",
            "val message = \"moved to-#target\"",
            "val c = \"bg-red-500 \" + extra",
            "// classes(\"bg-#tone-500\") does not work",
            " * e.g. \"bg-#tone-500\"",
            "val range = \"a-#b\"",
        ],
    )
    fun `leaves complete class names and other strings alone`(line: String) {
        assertThat(DynamicClassCheck.scanLine(line.replace("#", dollar))).isEmpty()
    }

    @Test
    fun `reports the fragment that was matched`() {
        assertThat(DynamicClassCheck.scanLine("classes(\"flex\", \"hover:bg-${dollar}tone-500\")"))
            .containsExactly("hover:bg-${dollar}tone")
    }

    @Test
    fun `reports file and line and skips files that are not code or markup`(
        @TempDir dir: File,
    ) {
        val page = File(dir, "src/Page.kt").apply { parentFile.mkdirs() }
        page.writeText("val a = \"flex\"\n\nval b = \"bg-${dollar}tone-500\"\n")
        val data = File(dir, "src/data.json")
        data.writeText("{\"c\": \"bg-${dollar}tone-500\"}")

        val findings = DynamicClassCheck.scan(listOf(data, page))

        assertThat(findings).containsExactly(DynamicClassCheck.Finding(page, 3, "bg-${dollar}tone"))
        assertThat(DynamicClassCheck.message(findings, dir))
            .contains("  src/Page.kt:3: bg-${dollar}tone")
            .contains("tailwind.checkDynamicClasses = false")
    }
}
