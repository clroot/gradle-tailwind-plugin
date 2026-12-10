package io.clroot.gradle.tailwind.platform

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.gradle.api.GradleException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.File

class PlatformTest {
    @ParameterizedTest
    @CsvSource(
        "Linux, amd64, false, tailwindcss-linux-x64",
        "Linux, aarch64, false, tailwindcss-linux-arm64",
        "Linux, amd64, true, tailwindcss-linux-x64-musl",
        "Linux, aarch64, true, tailwindcss-linux-arm64-musl",
        "Mac OS X, x86_64, false, tailwindcss-macos-x64",
        "Mac OS X, aarch64, false, tailwindcss-macos-arm64",
        "Windows 11, amd64, false, tailwindcss-windows-x64.exe",
        "Windows 11, aarch64, false, tailwindcss-windows-x64.exe",
    )
    fun `maps the platform to the release asset name`(
        osName: String,
        archName: String,
        musl: Boolean,
        assetName: String,
    ) {
        assertThat(Platform.of(osName, archName, musl).assetName).isEqualTo(assetName)
    }

    @Test
    fun `ignores musl outside Linux`() {
        assertThat(Platform.of("Mac OS X", "aarch64", musl = true).musl).isFalse()
    }

    @Test
    fun `names an unsupported operating system`() {
        assertThatThrownBy { Platform.of("FreeBSD", "amd64", musl = false) }
            .isInstanceOf(GradleException::class.java)
            .hasMessageContaining("FreeBSD")
    }

    @Test
    fun `names an unsupported architecture`() {
        assertThatThrownBy { Platform.of("Linux", "riscv64", musl = false) }
            .isInstanceOf(GradleException::class.java)
            .hasMessageContaining("riscv64")
    }

    @Test
    fun `detects musl by its dynamic loader`(
        @TempDir libDir: File,
    ) {
        assertThat(Platform.hasMuslLoader(libDir)).isFalse()

        libDir.resolve("ld-musl-x86_64.so.1").writeText("")

        assertThat(Platform.hasMuslLoader(libDir)).isTrue()
        assertThat(Platform.hasMuslLoader(libDir.resolve("missing"))).isFalse()
    }

    @Test
    fun `detects the current platform`() {
        assertThat(Platform.current().assetName).startsWith("tailwindcss-")
    }
}
