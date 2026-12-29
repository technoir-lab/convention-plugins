Android conventions
===================

See [common conventions](../common-conventions/README.md#kotlin-compiler-options) for shared Kotlin compiler options.

## Android application

```kotlin
plugins {
    id("io.technoirlab.conventions.android-application")
}

androidApplication {
    packageName = "com.example.android.application"
    applicationId = "com.example.android.application"
    versionCode = 1
    versionName = "1.0"

    buildFeatures {
        parcelize = true
        serialization = true

        buildConfig {
            buildConfigField("API_URL", "https://example.com")
            buildConfigField("DEBUG_API_URL", "https://debug.example.com", variant = "debug")
        }
    }
}
```

`applicationId` is required. `versionName` defaults to `project.version` and `targetSdk` to `compileSdk`; the SDK and version defaults can be overridden through the convention extension.

## Android library

```kotlin
plugins {
    id("io.technoirlab.conventions.android-library")
}

androidLibrary {
    packageName = "com.example.android.library"

    buildFeatures {
        parcelize = true
        serialization = true
        testFixtures = true

        buildConfig {
            buildConfigField("LIBRARY_NAME", "example")
            buildConfigField("RELEASE_MODE", true, variant = "release")
        }
    }
}
```

Android libraries publish the release AAR with source and Dokka documentation artifacts. Android test fixtures are opt-in and are published with the release variant.

Lint checks libraries against `compileSdk` unless `android.lint.targetSdk` is set.

## Android test

```kotlin
plugins {
    id("io.technoirlab.conventions.android-test")
}

androidTest {
    packageName = "com.example.android.test"
    testApplicationId = "com.example.android.application.test"
    targetProjectPath = ":android-application"

    buildFeatures {
        parcelize = true
        serialization = true

        buildConfig {
            buildConfigField("API_URL", "https://example.com")
            buildConfigField("DEBUG_API_URL", "https://debug.example.com", variant = "debug")
        }
    }
}
```

`targetProjectPath` is required and names the application project under test. `testApplicationId` defaults to `packageName`, and `targetSdk` defaults to `compileSdk`.

Android test projects build an instrumentation APK from the `main` source set and have only the `debug` build type by default. Declare instrumented test dependencies, such as the AndroidX Test runner, in the project. AGP does not create local unit tests for test projects, so JUnit Jupiter and Kover are not configured.

## Shared behavior

Application and library local unit tests use JUnit Jupiter and include Kover coverage tasks. `kotlin-reflect` and `kotlinx-coroutines-core` are on the unit test runtime classpath, so `suspend` test functions run without extra dependencies. `packageName` defaults to the project name with hyphens and underscores replaced by dots.

Parcelize and serialization support are opt-in. Enabling Parcelize only applies the Kotlin Parcelize compiler plugin.

BuildConfig fields use Android's native Java generator and support strings, booleans, integers, longs, floats, and doubles. A variant name addresses an Android build type.

Java source and target compatibility follow `minJavaVersion`, so code compiles to [Java 21 bytecode by default](../common-conventions/README.md#java-toolchain). Set `minJavaVersion` to change it: the conventions overwrite `compileOptions`, and a different `jvmTarget` fails the build. Android Lint needs Gradle running on that version or later, and the Android Gradle Plugin limits how high it can be.

Android Multiplatform, ABI validation, Compose, product flavors, signing, baseline profiles, and executing instrumented tests are not configured by these plugins.
