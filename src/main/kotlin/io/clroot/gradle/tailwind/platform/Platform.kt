package io.clroot.gradle.tailwind.platform

import org.gradle.api.GradleException
import java.io.File

enum class Os(
    val classifier: String,
) {
    LINUX("linux"),
    MACOS("macos"),
    WINDOWS("windows"),
    ;

    companion object {
        fun from(osName: String): Os {
            val name = osName.lowercase()
            return when {
                "mac" in name || "darwin" in name -> MACOS
                "linux" in name -> LINUX
                "windows" in name -> WINDOWS
                else -> throw GradleException("Tailwind CSS has no standalone CLI for the operating system '$osName'.")
            }
        }
    }
}

enum class Arch(
    val classifier: String,
) {
    X64("x64"),
    ARM64("arm64"),
    ;

    companion object {
        fun from(archName: String): Arch =
            when (archName.lowercase()) {
                "amd64", "x86_64", "x64" -> X64
                "aarch64", "arm64" -> ARM64
                else -> throw GradleException("Tailwind CSS has no standalone CLI for the architecture '$archName'.")
            }
    }
}

/**
 * The machine the build runs on, as far as it decides which standalone CLI binary to use.
 *
 * @property musl whether the C library is musl (Alpine Linux). Only meaningful on Linux.
 */
data class Platform(
    val os: Os,
    val arch: Arch,
    val musl: Boolean = false,
) {
    /** Name of the binary in a Tailwind CSS release, for example `tailwindcss-linux-x64-musl`. */
    val assetName: String
        get() =
            when (os) {
                Os.LINUX -> "tailwindcss-linux-${arch.classifier}" + if (musl) "-musl" else ""
                Os.MACOS -> "tailwindcss-macos-${arch.classifier}"
                // There is no arm64 build for Windows. Windows on ARM runs the x64 binary under emulation.
                Os.WINDOWS -> "tailwindcss-windows-x64.exe"
            }

    companion object {
        fun of(
            osName: String,
            archName: String,
            musl: Boolean,
        ): Platform {
            val os = Os.from(osName)
            return Platform(os, Arch.from(archName), musl && os == Os.LINUX)
        }

        fun current(): Platform =
            of(
                osName = System.getProperty("os.name"),
                archName = System.getProperty("os.arch"),
                musl = hasMuslLoader(File("/lib")),
            )

        /** musl installs its dynamic loader as `/lib/ld-musl-<arch>.so.1`; glibc systems have no such file. */
        internal fun hasMuslLoader(libDir: File): Boolean = libDir.list()?.any { it.startsWith("ld-musl-") } ?: false
    }
}
