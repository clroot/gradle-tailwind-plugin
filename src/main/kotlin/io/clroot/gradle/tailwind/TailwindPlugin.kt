package io.clroot.gradle.tailwind

import org.gradle.api.Plugin
import org.gradle.api.Project

class TailwindPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(EXTENSION_NAME, TailwindExtension::class.java)

        extension.outputPath.convention("tailwind.css")
        extension.minify.convention(true)
        extension.checkDynamicClasses.convention(true)
        extension.downloadBaseUrl.convention(DEFAULT_DOWNLOAD_BASE_URL)
    }

    companion object {
        const val EXTENSION_NAME = "tailwind"
        const val DEFAULT_DOWNLOAD_BASE_URL = "https://github.com/tailwindlabs/tailwindcss/releases/download"
    }
}
