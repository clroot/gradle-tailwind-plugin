package io.clroot.gradle.tailwind

import java.io.File

/** The Gradle user home of every functional test. The build passes its location. */
val testKitDir: File = File(System.getProperty("tailwind.testKitDir"))
