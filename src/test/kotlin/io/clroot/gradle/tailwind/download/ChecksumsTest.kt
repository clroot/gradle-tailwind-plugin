package io.clroot.gradle.tailwind.download

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.gradle.api.GradleException
import org.junit.jupiter.api.Test

class ChecksumsTest {
    @Test
    fun `pins the checksums of a release`() {
        assertThat(Checksums.pinned.find("4.3.5", "tailwindcss-linux-x64"))
            .isEqualTo("e47695cee3f0d90623a91f3939b08bdee610eb5ad99340adff9d4145b284d6cc")
        assertThat(Checksums.pinned.find("4.3.5", "tailwindcss-windows-x64.exe"))
            .isEqualTo("2803583268c53f4713e89943e211081fddb186c0a4a7d07b5c342c6ae853ec95")
    }

    @Test
    fun `an unknown version fails with the supported versions`() {
        val checksums =
            Checksums.parse(
                listOf(
                    "# comment",
                    "4.3.4 tailwindcss-linux-x64 aaaa",
                    "4.3.5 tailwindcss-linux-x64 bbbb",
                ),
            )

        assertThat(checksums.require("4.3.5", "tailwindcss-linux-x64")).isEqualTo("bbbb")
        assertThatThrownBy { checksums.require("9.9.9", "tailwindcss-linux-x64") }
            .isInstanceOf(GradleException::class.java)
            .hasMessageContaining("Tailwind CSS 9.9.9 is not known")
            .hasMessageContaining("4.3.4, 4.3.5")
            .hasMessageContaining("tailwind.sha256")
    }

    @Test
    fun `a known version without a binary for the platform fails`() {
        val checksums = Checksums.parse(listOf("4.3.5 tailwindcss-linux-x64 bbbb"))

        assertThatThrownBy { checksums.require("4.3.5", "tailwindcss-linux-arm64-musl") }
            .isInstanceOf(GradleException::class.java)
            .hasMessageContaining("has no tailwindcss-linux-arm64-musl binary")
    }
}
