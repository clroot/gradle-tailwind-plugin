# gradle-tailwind-plugin

Gradle plugin that builds [Tailwind CSS](https://tailwindcss.com) v4 with the standalone CLI for
JVM server-rendered apps. No Node.js, npm or bun.

It is made for projects that render HTML on the server: Spring Boot, Ktor or Quarkus with
Thymeleaf, JTE, kotlinx.html or Compose HTML.

## Features

- Downloads the standalone CLI for your platform once per machine and verifies it against a
  SHA-256 checksum pinned in the plugin
- Compatible with the configuration cache, incremental builds (`UP-TO-DATE`) and the build cache
- The compiled CSS is a resource of the `main` source set, so a clean build always contains it
- Scans your Kotlin and Java sources and your templates without configuration
- Fails the build on class names assembled at runtime, which Tailwind cannot see
- Multi-module builds and Kotlin Multiplatform projects
- Linux (glibc and musl), macOS and Windows, x64 and arm64

## Requirements

- Gradle 8.2 or newer
- Java 17 or newer to run Gradle
- Tailwind CSS 4.0.0 to 4.3.5

## Quick start

```kotlin
// build.gradle.kts
plugins {
    java // or kotlin("jvm")
    id("io.clroot.gradle-tailwind") version "0.1.0"
}

tailwind {
    version = "4.3.5"
}
```

Link the stylesheet from your page:

```html
<link rel="stylesheet" href="/tailwind.css">
```

That is all. `./gradlew build` compiles the classes used in `src/main/java`, `src/main/kotlin`,
`src/main/resources/templates` and `src/main/jte` into `static/tailwind.css` in the resources,
which Spring Boot, Ktor and Quarkus serve from the root path.

To customize Tailwind, add a CSS file and point `input` at it:

```css
/* src/main/tailwind/tailwind.css */
@theme {
  --color-brand: #2f6f5e;
}
```

```kotlin
tailwind {
    version = "4.3.5"
    input = layout.projectDirectory.file("src/main/tailwind/tailwind.css")
}
```

Do not write `@import "tailwindcss"` in that file. The plugin generates the entry file that
imports Tailwind, your CSS and one `@source` per scanned directory, with Tailwind's automatic
source detection turned off. What Tailwind scans is therefore exactly what Gradle tracks as the
task's inputs.

## Configuration

```kotlin
tailwind {
    // Tailwind CSS version. Required unless executable is set.
    version = "4.3.5"

    // Your CSS: @theme, @layer, @utility, ... Optional.
    input = layout.projectDirectory.file("src/main/tailwind/tailwind.css")

    // Path of the compiled CSS below static/ in the resources. Default: "tailwind.css"
    outputPath = "css/app.css"

    // More directories to scan. from() adds to the defaults, setFrom() replaces them.
    sources.from("src/main/resources/static/js")

    // Default: true
    minify = false

    // Fail on class names assembled at runtime. Default: true
    checkDynamicClasses = false

    // Run an installed CLI instead of downloading one (Nix, air-gapped builds).
    executable = file("/opt/tailwind/tailwindcss")

    // Download from a mirror that has the layout of the GitHub releases.
    downloadBaseUrl = "https://mirror.example.com/tailwindcss/releases/download"

    // Checksum of the CLI for this platform, for a version the plugin does not know.
    sha256 = "e47695cee3f0d90623a91f3939b08bdee610eb5ad99340adff9d4145b284d6cc"

    // Kotlin Multiplatform only: the source set whose resources receive the CSS.
    resourceSourceSet = "jvmMain"
}
```

## Tasks

| Task | Description |
|-|-|
| `tailwindSetup` | Downloads the CLI into `caches/io.clroot.gradle-tailwind` of the Gradle user home and verifies it. Skipped when `executable` is set. |
| `tailwindCompile` | Checks for dynamic class names, writes the entry CSS and runs the CLI. Cacheable. |
| `tailwindCollectSources` | Collects a module's scanned directories for the projects that take them through `tailwindSources`. |

You rarely run them yourself: `processResources` depends on `tailwindCompile` through its output.

## What is scanned

| Project | Scanned by default |
|-|-|
| `java`, `kotlin("jvm")` | Java and Kotlin source directories of `main`, `templates/` in each resource root, `src/main/jte` |
| `kotlin("multiplatform")` | Kotlin source directories of every target's `main` compilation (`commonMain`, `jvmMain`, `jsMain`, ...), `templates/` in the resource roots of JVM targets |

Only `templates/` is taken from the resources, not the whole root. Otherwise the compiled CSS
would be its own input, and a change to `application.yml` would recompile it. Test sources are
not scanned.

## Dynamic class names

Tailwind reads your sources as text. A class name that is put together at runtime is never in
that text, so it is missing from the CSS and the element is silently unstyled:

```kotlin
classes("bg-$tone-500")        // not found
classes("bg-" + tone + "-500") // not found
```

`tailwindCompile` fails on these spellings and says where they are:

```
Class names assembled at runtime are missing from the CSS, because Tailwind only reads the source text:
  src/main/kotlin/example/Badge.kt:12: bg-$tone
```

Write the complete names instead:

```kotlin
val background = when (tone) {
    Tone.GOOD -> "bg-emerald-500"
    Tone.BAD -> "bg-rose-500"
}
```

The check knows the utilities whose values are commonly computed (colors, spacing, sizing,
grids) and looks at one line at a time. It is a guard, not a proof. Turn it off with
`checkDynamicClasses = false`.

## Multi-module builds

When components live in another module, that module offers its sources and the module that
compiles the CSS asks for them:

```kotlin
// shared/build.gradle.kts
plugins {
    kotlin("jvm")
    id("io.clroot.gradle-tailwind.sources") version "0.1.0"
}
```

```kotlin
// server/build.gradle.kts
plugins {
    kotlin("jvm")
    id("io.clroot.gradle-tailwind") version "0.1.0"
}

tailwind {
    version = "4.3.5"
}

dependencies {
    implementation(project(":shared"))
    tailwindSources(project(":shared"))
}
```

`io.clroot.gradle-tailwind.sources` registers no compile task and needs no `version`. Its
`tailwind { sources }` block works as above. `tailwindSources` is transitive: if `shared` declares
`tailwindSources(project(":kit"))`, the server scans `kit` as well.

For a module that cannot apply the plugin, add its directory by path:
`sources.from("../legacy/src/main/kotlin")`.

## Kotlin Multiplatform

Apply the plugin next to `kotlin("multiplatform")`. With exactly one JVM target, the CSS is added
to that target's resources (`jvmMain`). With none or several, name the source set:

```kotlin
kotlin {
    jvm("server")
    jvm("desktop")
}

tailwind {
    version = "4.3.5"
    resourceSourceSet = "serverMain"
}
```

For Compose HTML hydration, where `shared` is multiplatform and `server` is a JVM module, apply
`io.clroot.gradle-tailwind.sources` to `shared` and use `tailwindSources(project(":shared"))` in
`server`, as in [Multi-module builds](#multi-module-builds).

The plugin reads the Kotlin plugin's model, so both must be loaded by the same class loader.
Declare them in the same `plugins` block, or both in the root project with `apply false`.

The Kotlin Gradle Plugin has a minimum Gradle version of its own, which is newer than this
plugin's: version 2.4.21 needs Gradle 8.14.

## Development loop

There is no watch task, because Gradle's continuous build already does it:

```sh
./gradlew -t classes   # terminal 1: recompiles the CSS and the classes on every change
./gradlew bootRun      # terminal 2: with Spring Boot devtools, restarts on the new output
```

In the experiment this plugin grew out of, a CSS-only change was visible after 0.4 seconds and a
Kotlin change after 2.1 seconds.

## Compose HTML

Compose HTML's `classes(...)` takes one class per argument. A small helper lets you write
utilities the way Tailwind's documentation does. It is not part of the plugin; copy it into your
project:

```kotlin
/** Adds Tailwind utilities written as one space separated string, one class token each. */
fun AttrsScope<*>.tw(utilities: String) {
    classes(*utilities.split(' ').filter { it.isNotEmpty() }.toTypedArray())
}

Div(attrs = { tw("flex items-center gap-4 hover:bg-brand") }) { /* ... */ }
```

The utilities stay complete string literals, which is what the scanner needs. Tokens such as
`hover:bg-brand`, `grid-cols-[56px_minmax(0,1fr)]` and `[&_b]:text-ink` pass Compose HTML's strict
validation.

## Tailwind versions and checksums

The plugin ships the SHA-256 checksums of the CLI binaries of every stable release from 4.0.0 to
4.3.5 and refuses a download that does not match. Support for a new Tailwind release therefore
comes with a new plugin release.

To use a version the plugin does not know yet, either set `sha256` to the checksum of the binary
for your platform (from the release's `sha256sums.txt`), or point `executable` at a CLI you
installed yourself. Note that `sha256` is one value, so it only fits a team on a single platform.

Tailwind v3 and older are not supported. npm-packaged Tailwind plugins are not available in the
standalone CLI, apart from the ones it bundles.

## Examples

See [`examples/`](examples): Spring Boot with Thymeleaf, Spring Boot with Compose HTML, and
Compose HTML hydration with a multiplatform `shared` module.

## Contributing

`./gradlew ktlintFormat check` formats the code and runs the unit and functional tests. The
functional tests download the CLI once. Conventions for issues, commits and pull requests are in
[`AGENTS.md`](AGENTS.md).

## License

[MIT](LICENSE). The Compose HTML examples contain files under the Apache License 2.0, as noted in
[`examples/README.md`](examples/README.md).
