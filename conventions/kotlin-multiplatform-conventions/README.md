Kotlin multiplatform conventions
================================

See [common conventions](../common-conventions/README.md#kotlin-compiler-options) for shared Kotlin compiler options.

## KMP Application

```kotlin
plugins {
    id("io.technoirlab.conventions.kotlin-multiplatform-application")
}

kotlinMultiplatformApplication {
    // The base package name
    packageName = "com.example.kmp.application"

    // The minimum supported Java version. Defaults to 21.
    minJavaVersion = 25

    // Optional build features
    buildFeatures {
        // Enable ABI validation. Disabled by default.
        abiValidation = true
        // Enable benchmarking. Disabled by default.
        benchmark = true
        // Enable Metro dependency injection. Disabled by default.
        metro = true
        // Enable `toString()` redaction. Disabled by default.
        redacted = true
        // Enable Kotlin serialization. Disabled by default.
        serialization = true
        // Enable C interop. Disabled by default.
        cinterop = true

        // Configuration of `BuildConfig` class generation
        buildConfig {
            // Add a String field
            buildConfigField("STRING_FIELD", "string value")
            // Add a variant-specific field
            buildConfigField("TEST_STRING_FIELD", "string value", variant = "test")
        }
    }
}

kotlin {
    // Define the targets
    jvm()
    ...
}
```

### Binaries

For the targets declared in `kotlin { ... }`, the plugin registers:

* Apple targets (macOS, iOS, tvOS, and watchOS): debug and release static frameworks with the `static` name prefix
  (`staticDebugFramework` and `staticReleaseFramework`). The framework base name is the project name.
* Desktop native targets (macOS, Linux, and Windows): debug and release executables
  (`debugExecutable` and `releaseExecutable`), with `runDebugExecutable` and `runReleaseExecutable` tasks for the host target.
  The entry point is `main` in the configured `packageName`.
* Android native targets: debug and release shared libraries (`debugShared` and `releaseShared`) for embedding in Android applications.
* Wasm/JS targets: executable binaries.
* Other targets: no additional production binaries.

## KMP Library

```kotlin
plugins {
    id("io.technoirlab.conventions.kotlin-multiplatform-library")
}

kotlinMultiplatformLibrary {
    // The base package name
    packageName = "com.example.kmp.library"

    // The minimum supported Java version. Defaults to 21.
    minJavaVersion = 25

    // Optional build features
    buildFeatures {
        // Enable ABI validation. Disabled by default.
        abiValidation = true
        // Enable benchmarking. Disabled by default.
        benchmark = true
        // Enable Metro dependency injection. Disabled by default.
        metro = true
        // Enable `toString()` redaction. Disabled by default.
        redacted = true
        // Enable Kotlin serialization. Disabled by default.
        serialization = true
        // Enable C interop. Disabled by default.
        cinterop = true

        // Configuration of `BuildConfig` class generation
        buildConfig {
            // Add a String field
            buildConfigField("STRING_FIELD", "string value")
            // Add a variant-specific field
            buildConfigField("TEST_STRING_FIELD", "string value", variant = "test")
        }
    }
}

kotlin {
    // Define the targets
    jvm()
    ...
}
```

### Publication

The convention publishes the common metadata and all native, JS, and Wasm targets as a single
[Kotlin Archive](https://kotl.in/kar) (`.kar.xz`) in the root publication. JVM and Android targets keep their own
publications. Kotlin Archive publication is experimental, and consumers need Kotlin 2.5.0 or later.

The archive includes every target, so the publish task must run on a host that can build all of them, such as macOS
for Apple targets. On other hosts, publishing fails with "Kotlin Archive publication is incomplete". To publish an
incomplete archive to a local repository for testing, set `kotlin.allowIncompleteKotlinArchivePublication=true`.

To publish each target separately instead, set the format in `gradle.properties`:

```properties
kotlin.publicationFormat=LEGACY_MULTIPLE_PUBLICATIONS
```

Setting `kotlin.publishing.publicationFormat` in the build script also overrides the convention.

### Java compatibility

JVM targets declare the Java version that they compile to in the `org.gradle.jvm.version` attribute, which the Kotlin
Gradle plugin [doesn't set](https://youtrack.jetbrains.com/issue/KT-36942). Gradle then rejects a library that needs a newer
Java version than its consumer targets, instead of letting it fail at runtime. The version follows `jvmTarget`, which
defaults to [`minJavaVersion`](../common-conventions/README.md#java-toolchain). It always describes the compiled bytecode, so a version
set in the target's `attributes` is ignored.

Java and Kotlin/JVM projects check the attribute by default. Kotlin Multiplatform projects check it only when they use these
conventions. Within a build, Android targets declare it too, so that Java projects don't match their variants when the version of the
JVM target is too new. Published Android variants don't declare it, and Android projects don't check it.

## Android target

Apply the Android Gradle Plugin's `com.android.kotlin.multiplatform.library` plugin alongside either convention to add an Android target:

```kotlin
plugins {
    id("io.technoirlab.conventions.kotlin-multiplatform-library")
    id("com.android.kotlin.multiplatform.library")
}

kotlin {
    android {}
}
```

The conventions set the target's `namespace` to `packageName`. Unless set explicitly, `compileSdk` and `minSdk` default to the same values as in the [Android conventions](../android-conventions/README.md) (37 and 26), and `lint.targetSdk` defaults to `compileSdk`. The target compiles to the bytecode of [`minJavaVersion`](../common-conventions/README.md#java-toolchain), which is Java 21 by default, and Android Lint needs Gradle running on that version or later. Benchmarks are not registered for the Android target.
