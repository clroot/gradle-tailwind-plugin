# Examples

Each directory is a Gradle build of its own that uses the plugin from this repository
through `includeBuild("../..")`. Run one from the repository root with the root wrapper:

```sh
./gradlew -p examples/spring-thymeleaf bootRun
```

Then open <http://localhost:8080>. For the development loop, keep `./gradlew -p <example> -t classes`
running in a second terminal: Spring Boot devtools restarts the application when the classes or the
CSS change.

| Example | Shows |
|-|-|
| [`spring-thymeleaf`](spring-thymeleaf) | Spring Boot and Thymeleaf. Classes are found in `templates/` and in the Java sources. |
| [`spring-compose-html`](spring-compose-html) | Spring Boot and Compose HTML in one Kotlin module. Classes are written in Kotlin with a small `tw(...)` helper. |
| [`compose-html-hydration`](compose-html-hydration) | Compose HTML hydration: a multiplatform `shared` module offers its sources with `io.clroot.gradle-tailwind.sources`, and `server` compiles the CSS with `tailwindSources(project(":shared"))`. |

`compose-html-hydration` builds a Wasm bundle, for which the Kotlin plugin downloads Node.js. The
Tailwind plugin itself never needs it.

## Origin of the Compose HTML examples

`spring-compose-html` and `compose-html-hydration` are based on the `ssr-todo` and
`hydration-counter` examples of [sdeleuze/spring-compose-html](https://github.com/sdeleuze/spring-compose-html)
(commit `441fda2`), changed to style the pages with Tailwind CSS utilities instead of Compose HTML
stylesheets. The files under `org/springframework/experimental/compose/servlet` are that project's
Spring MVC integration, copied unchanged because it is not published to a Maven repository. Those
files keep their Apache License 2.0 headers; the rest of this repository is under the MIT license.

Compose HTML is an EAP release, so these two examples may stop building when its artifacts change.
