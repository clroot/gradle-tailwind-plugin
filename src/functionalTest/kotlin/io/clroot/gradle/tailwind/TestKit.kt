package io.clroot.gradle.tailwind

import org.gradle.testkit.runner.GradleRunner
import org.gradle.util.GradleVersion
import org.junit.jupiter.api.Assumptions.assumeTrue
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
    return if (testedGradleVersion.isEmpty()) runner else runner.withGradleVersion(testedGradleVersion)
}

/**
 * Skips a test that applies the Kotlin Gradle Plugin when the Gradle version under test is
 * older than that plugin supports. The Tailwind plugin itself runs on older versions.
 */
fun assumeKotlinPluginRuns() {
    val tested = if (testedGradleVersion.isEmpty()) GradleVersion.current() else GradleVersion.version(testedGradleVersion)
    assumeTrue(
        tested >= GradleVersion.version(KOTLIN_PLUGIN_MINIMUM_GRADLE),
        "The Kotlin Gradle Plugin of these tests needs Gradle $KOTLIN_PLUGIN_MINIMUM_GRADLE",
    )
}

private const val KOTLIN_PLUGIN_MINIMUM_GRADLE = "8.14"

private val testedGradleVersion: String = System.getProperty("tailwind.testGradleVersion").orEmpty()
