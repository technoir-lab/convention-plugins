Common conventions
==================

## Kotlin compiler options

Configures the following compiler options:

- Kotlin language and API versions follow the convention's Kotlin compatibility settings.
- Extra compiler warnings are enabled (`extraWarnings = true`).
- Data-class `copy()` visibility follows the constructor's visibility (`-Xconsistent-data-class-copy-visibility`).
- The unused return value checker is enabled in `check` mode (`returnValueCheckerMode = Check`). It reports warnings for ignored
  results from marked APIs, including Kotlin standard-library functions. Consumers of compiled libraries can leave it disabled.
- `NOTHING_TO_INLINE` warnings are disabled (`-Xwarning-level=NOTHING_TO_INLINE:disabled`).
- JVM targets use `JvmDefaultMode.NO_COMPATIBILITY`.

## Java toolchain

Java and Kotlin JVM compilations use a JDK 25 toolchain and compile to Java 21 bytecode. This includes Android projects
and Kotlin Multiplatform Android targets. Set `minJavaVersion` in the convention extension to target another Java version.
Except on Android, code (including test fixtures) can only use the JDK API of that version, and tests compile for the
toolchain's version instead.

## Code coverage

Kover reports measure only shipped code. In JVM projects and in the JVM target of Kotlin Multiplatform projects, that is
the `main` compilation. Tests, test fixtures, benchmarks, and any other source sets are left out of the measured code, while
their test tasks still contribute to the coverage of `main`. Add a source set that the project also ships:

```kotlin
kover {
    currentProject {
        sources {
            includedSourceSets.add("extra")
        }
    }
}
```

Kover matches these names against Kotlin compilations, so a Kotlin Multiplatform project names a compilation of its JVM
target. Android projects need no such list: Kover measures the code of each build variant, which excludes test fixtures.

The `check` task generates the HTML report.

## Tests

JVM test suites use JUnit Jupiter. `kotlin-reflect` and `kotlinx-coroutines-core` are on the test runtime classpath, so
`suspend` test functions run without extra dependencies.

## Usage

```kotlin
    ...

    metadata {
        // The project's name.
        name = "Example project"
        // The project's description.
        description = "Example project description"
        // The project's URL.
        url = "https://example.org/example-project"

        // The project's developers.
        developer(id = "developer-1", name = "Developer 1", email = "developer-1@example.org")

        // The project's licenses.
        license(name = "MIT License", url = "http://opensource.org/licenses/MIT", distribution = "repo")
    }
```
