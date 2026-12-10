package io.clroot.gradle.tailwind

import org.gradle.testkit.runner.GradleRunner
import java.io.File

/** The Gradle user home of every functional test. The build passes its location. */
val testKitDir: File = File(System.getProperty("tailwind.testKitDir"))

/**
 * A runner with the plugin under test, on the Gradle version given with `-PtestGradleVersion`
 * or else on the version that builds the plugin.
 */
fun testRunner(projectDir: File): GradleRunner {
    val runner =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withTestKitDir(testKitDir)
            .withPluginClasspath()
            .forwardOutput()
    val gradleVersion = System.getProperty("tailwind.testGradleVersion").orEmpty()
    return if (gradleVersion.isEmpty()) runner else runner.withGradleVersion(gradleVersion)
}
