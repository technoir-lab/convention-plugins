package io.technoirlab.conventions.android

import io.technoirlab.conventions.common.fixtures.POM_EXPECTED
import io.technoirlab.conventions.common.fixtures.PROJECT_METADATA
import io.technoirlab.conventions.common.fixtures.aarClassJavaVersion
import io.technoirlab.conventions.common.fixtures.coverageReportClasses
import io.technoirlab.conventions.common.fixtures.createJavaClass
import io.technoirlab.conventions.common.fixtures.createParcelableClass
import io.technoirlab.conventions.common.fixtures.createRedactedClass
import io.technoirlab.conventions.common.fixtures.createRedactedTest
import io.technoirlab.conventions.common.fixtures.createSerializableClass
import io.technoirlab.conventions.common.fixtures.createTest
import io.technoirlab.conventions.common.fixtures.createTestFixture
import io.technoirlab.gradle.test.kit.GradleProject
import io.technoirlab.gradle.test.kit.GradleRunnerExtension
import io.technoirlab.gradle.test.kit.appendBuildScript
import io.technoirlab.gradle.test.kit.buildDir
import io.technoirlab.gradle.test.kit.jarEntries
import io.technoirlab.gradle.test.kit.kotlinFile
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.createParentDirectories
import kotlin.io.path.div
import kotlin.io.path.writeText

class AndroidLibraryConventionPluginFunctionalTest {
    @RegisterExtension
    private val gradleRunner = GradleRunnerExtension("android-project")

    @Test
    fun `builds successfully`() {
        gradleRunner.build(":android-library:build")
    }

    @Test
    fun `declaring common dependencies without versions`() {
        gradleRunner.root.project("android-library")
            .appendBuildScript(
                """
                dependencies {
                    implementation("org.jetbrains.kotlin:kotlin-reflect")
                    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
                    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core")
                }
                """.trimIndent(),
            )

        gradleRunner.build(":android-library:assemble")
    }

    @Test
    fun `generating documentation`() {
        val project = gradleRunner.root.project("android-library")
        project.kotlinFile("com.example.android.library.ReleaseOnly", variant = "release")
            .createParentDirectories()
            .writeText("package com.example.android.library\n\nclass ReleaseOnly\n")
        project.kotlinFile("com.example.android.library.DebugOnly", variant = "debug")
            .createParentDirectories()
            .writeText("package com.example.android.library\n\nclass DebugOnly\n")

        gradleRunner.build(":android-library:dokkaGenerate")

        val packageDir = project.buildDir / "dokka/html/android-library/com.example.android.library"
        assertThat(project.buildDir / "dokka/html/index.html").exists()
        assertThat(packageDir / "index.html").exists()
        assertThat(packageDir / "-release-only/index.html").exists()
        assertThat(packageDir / "-debug-only").doesNotExist()
        assertThat(project.buildDir / "dokka/html/android-library/com.example.android.library.internal").doesNotExist()
    }

    @Nested
    inner class JavaCompatibility {
        @Test
        fun `compiling for Java 21 by default`() {
            val project = gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            testFixtures = true
                        }
                    }
                    """.trimIndent(),
                )
                .createJavaClass()
                .createTestFixture()
                .createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(
                ":android-library:assembleDebug",
                ":android-library:assembleRelease",
                ":android-library:assembleDebugTestFixtures",
                ":android-library:assembleReleaseTestFixtures",
            )

            for (variant in listOf("debug", "release")) {
                assertThat(project.classJavaVersion("com.example.android.library.AndroidLibrary", variant)).isEqualTo(21)
                assertThat(project.classJavaVersion("com.example.JavaClass", variant)).isEqualTo(21)
                assertThat(project.testFixturesClassJavaVersion("com.example.TestFixture", variant)).isEqualTo(21)
                assertThat(project.testFixturesClassJavaVersion("com.example.JavaTestFixture", variant)).isEqualTo(21)
            }
        }

        @Test
        fun `compiling for a custom minimum Java version`() {
            val project = gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        minJavaVersion = 25
                        
                        buildFeatures {
                            testFixtures = true
                        }
                    }
                    """.trimIndent(),
                )
                .createJavaClass()
                .createTestFixture()
                .createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(
                ":android-library:assembleDebug",
                ":android-library:assembleRelease",
                ":android-library:assembleDebugTestFixtures",
                ":android-library:assembleReleaseTestFixtures",
            )

            for (variant in listOf("debug", "release")) {
                assertThat(project.classJavaVersion("com.example.android.library.AndroidLibrary", variant)).isEqualTo(25)
                assertThat(project.classJavaVersion("com.example.JavaClass", variant)).isEqualTo(25)
                assertThat(project.testFixturesClassJavaVersion("com.example.TestFixture", variant)).isEqualTo(25)
                assertThat(project.testFixturesClassJavaVersion("com.example.JavaTestFixture", variant)).isEqualTo(25)
            }
        }

        private fun GradleProject.classJavaVersion(className: String, variant: String): Int =
            (buildDir / "outputs/aar/android-library-$variant.aar").aarClassJavaVersion(className)

        private fun GradleProject.testFixturesClassJavaVersion(className: String, variant: String): Int =
            (buildDir / "outputs/aar/android-library-$variant-testFixtures.aar").aarClassJavaVersion(className)
    }

    @Nested
    inner class CodeGeneration {
        @Test
        fun buildConfig() {
            val project = gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            buildConfig {
                                buildConfigField("STRING_FIELD", "string value")
                                buildConfigField("ESCAPED_STRING_FIELD", "\"quoted\" \\ value\n")
                                buildConfigField("LAZY_STRING_FIELD", provider { project.description })
                                buildConfigField("NONEXISTENT_STRING_FIELD", provider<String> { null })
                                buildConfigField("NULLABLE_STRING_FIELD", null as String?)
                                buildConfigField("BOOLEAN_FIELD", true)
                                buildConfigField("INT_FIELD", 42)
                                buildConfigField("LONG_FIELD", 42L)
                                buildConfigField("FLOAT_FIELD", 4.2f)
                                buildConfigField("DOUBLE_FIELD", 4.2)
                                buildConfigField("RELEASE_STRING_FIELD", "release string value", variant = "release")
                            }
                        }
                    }
                    description = "Project description"
                    """.trimIndent(),
                )
            val buildConfigDir = project.buildDir / "generated/source/buildConfig"

            gradleRunner.build(":android-library:compileDebugSources")

            assertThat(buildConfigDir / "debug/com/example/android/library/BuildConfig.java")
                .content()
                .contains("public static final String STRING_FIELD = \"string value\";")
                .contains("""public static final String ESCAPED_STRING_FIELD = "\"quoted\" \\ value\n";""")
                .contains("public static final String LAZY_STRING_FIELD = \"Project description\";")
                .contains("public static final String NULLABLE_STRING_FIELD = null;")
                .contains("public static final boolean BOOLEAN_FIELD = true;")
                .contains("public static final int INT_FIELD = 42;")
                .contains("public static final long LONG_FIELD = 42L;")
                .contains("public static final float FLOAT_FIELD = 4.2f;")
                .contains("public static final double DOUBLE_FIELD = 4.2;")
                .doesNotContain("NONEXISTENT_STRING_FIELD")
                .doesNotContain("RELEASE_STRING_FIELD")

            gradleRunner.build(":android-library:compileReleaseSources")

            assertThat(buildConfigDir / "release/com/example/android/library/BuildConfig.java")
                .content()
                .contains("public static final String STRING_FIELD = \"string value\";")
                .contains("public static final String RELEASE_STRING_FIELD = \"release string value\";")
        }

        @Test
        fun serialization() {
            gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            serialization = true
                        }
                    }
                    
                    dependencies {
                        implementation(libs.kotlinx.serialization.core)
                    }
                    """.trimIndent(),
                )
                .createSerializableClass()

            gradleRunner.build(":android-library:compileDebugSources")
        }

        @Test
        fun parcelize() {
            gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            parcelize = true
                        }
                    }
                    """.trimIndent(),
                )
                .createParcelableClass()

            gradleRunner.build(":android-library:compileDebugSources")
        }

        @Test
        fun `toString() redaction`() {
            gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            redacted = true
                        }
                    }
                    
                    dependencies {
                        testImplementation(kotlin("test-junit5"))
                    }
                    """.trimIndent(),
                )
                .createRedactedClass()
                .createRedactedTest()

            gradleRunner.build(":android-library:testDebugUnitTest")
        }
    }

    @Nested
    inner class Testing {
        @Test
        fun `unit tests`() {
            val buildResult = gradleRunner.build(":android-library:testDebugUnitTest")

            assertThat(buildResult.task(":android-library:testDebugUnitTest")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        }

        @Test
        fun `code coverage`() {
            val project = gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            buildConfig {
                                buildConfigField("LIBRARY_NAME", "example")
                            }
                            testFixtures = true
                        }
                    }
                    """.trimIndent(),
                )
                .createTestFixture()

            val buildResult = gradleRunner.build(":android-library:koverLog", ":android-library:koverXmlReport")

            assertThat(buildResult.output).contains("application line coverage: 100%")
            assertThat(project.coverageReportClasses())
                .contains("com/example/android/library/internal/AndroidLibraryImpl")
                .doesNotContain("com/example/android/library/BuildConfig")
                .doesNotContain("com/example/TestFixture")
        }

        @Test
        fun `test fixtures`() {
            gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            testFixtures = true
                        }
                    }
                    """.trimIndent(),
                )
                .createTestFixture()
                .createTest("""check(TestFixture("fixture").name == "fixture")""")

            val buildResult = gradleRunner.build(":android-library:testDebugUnitTest")

            assertThat(buildResult.task(":android-library:testDebugUnitTest")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        }
    }

    @Nested
    inner class StaticAnalysis {
        @Test
        fun ktLint() {
            val project = gradleRunner.root.project("android-library")
            project.kotlinFile("com.example.android.library.AndroidLibrary").appendText("\nval answer=42\n")

            val buildResult = gradleRunner.build(":android-library:ktlintCheck", expectFailure = true)

            assertThat(buildResult.task(":android-library:ktlintMainSourceSetCheck")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(project.buildDir / "reports/ktlint/ktlintMainSourceSetCheck/ktlintMainSourceSetCheck.txt").hasContent(
                """
                src/main/kotlin/com/example/android/library/AndroidLibrary.kt:10:11: Missing spacing around '=' (standard:op-spacing)
                
                Summary of violations (descending on total) by by rule:
                  |---------------------|---------------|----------------------|-------------------------|-------|
                  | Category            | Autocorrected | Can be autocorrected | Cannot be autocorrected | Total |
                  |---------------------|---------------|----------------------|-------------------------|-------|
                  | standard:op-spacing |       0       |           1          |            0            |   1   |
                  |---------------------|---------------|----------------------|-------------------------|-------|
                  | Total               |       0       |           1          |            0            |   1   |
                  |---------------------|---------------|----------------------|-------------------------|-------|
                """.trimIndent(),
            )
        }
    }

    @Nested
    inner class Publishing {
        @Test
        fun artifacts() {
            val repoDir = gradleRunner.root.dir / "repo"
            repoDir.createDirectories()

            gradleRunner.build(":android-library:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
            }

            val artifactDir = repoDir / "io/technoirlab/android-library/dev"
            assertThat(artifactDir)
                .isDirectoryContaining("glob:**android-library-dev.aar")
                .isDirectoryContaining("glob:**android-library-dev-javadoc.*")
                .isDirectoryContaining("glob:**android-library-dev-sources.*")
                .isDirectoryNotContaining("glob:**android-library-dev-test-fixtures.*")

            val pomFile = artifactDir / "android-library-dev.pom"
            assertThat(pomFile)
                .content()
                .contains("<name>android-library</name>")

            val sourcesJar = artifactDir / "android-library-dev-sources.jar"
            assertThat(sourcesJar).exists()
            assertThat(sourcesJar.jarEntries()).contains("com/example/android/library/AndroidLibrary.kt")

            val javadocJar = artifactDir / "android-library-dev-javadoc.jar"
            assertThat(javadocJar).exists()
            assertThat(javadocJar.jarEntries()).contains("com/example/android/library/AndroidLibrary.html")
        }

        @Test
        fun `custom metadata`() {
            val repoDir = gradleRunner.root.dir / "repo"
            repoDir.createDirectories()

            gradleRunner.root.project("android-library")
                .appendBuildScript("androidLibrary {\n${PROJECT_METADATA.prependIndent("    ")}\n}")

            gradleRunner.build(":android-library:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
                environmentVariables += mapOf(
                    "ANDROID_HOME" to System.getenv("ANDROID_HOME"),
                    "GITHUB_SERVER_URL" to "https://github.com",
                    "GITHUB_REPOSITORY" to "example-org/example-project",
                )
            }

            val pomFile = repoDir / "io/technoirlab/android-library/dev/android-library-dev.pom"
            assertThat(pomFile)
                .content()
                .containsIgnoringNewLines(*POM_EXPECTED)
        }

        @Test
        fun `test fixtures`() {
            val repoDir = gradleRunner.root.dir / "repo"
            repoDir.createDirectories()

            gradleRunner.root.project("android-library")
                .appendBuildScript(
                    """
                    androidLibrary {
                        buildFeatures {
                            testFixtures = true
                        }
                    }
                    """.trimIndent(),
                )
                .createTestFixture()

            gradleRunner.build(":android-library:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
            }

            val artifactDir = repoDir / "io/technoirlab/android-library/dev"
            assertThat(artifactDir).isDirectoryContaining("glob:**android-library-dev-test-fixtures.aar")
        }
    }
}
