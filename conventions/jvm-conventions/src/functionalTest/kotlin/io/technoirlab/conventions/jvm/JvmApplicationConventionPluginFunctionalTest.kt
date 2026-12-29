package io.technoirlab.conventions.jvm

import io.technoirlab.conventions.common.fixtures.classFileJavaVersion
import io.technoirlab.conventions.common.fixtures.coverageReportClasses
import io.technoirlab.conventions.common.fixtures.createJavaClass
import io.technoirlab.conventions.common.fixtures.createRedactedClass
import io.technoirlab.conventions.common.fixtures.createRedactedTest
import io.technoirlab.conventions.common.fixtures.createSerializableClass
import io.technoirlab.conventions.common.fixtures.createTestFixture
import io.technoirlab.conventions.common.fixtures.javaClassFile
import io.technoirlab.conventions.common.fixtures.kotlinClassFile
import io.technoirlab.gradle.test.kit.Generator
import io.technoirlab.gradle.test.kit.GradleRunnerExtension
import io.technoirlab.gradle.test.kit.appendBuildScript
import io.technoirlab.gradle.test.kit.buildDir
import io.technoirlab.gradle.test.kit.generatedFile
import io.technoirlab.gradle.test.kit.kotlinFile
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import kotlin.io.path.appendText
import kotlin.io.path.div
import kotlin.io.path.writeText

class JvmApplicationConventionPluginFunctionalTest {
    @RegisterExtension
    private val gradleRunner = GradleRunnerExtension("jvm-project")

    @Test
    fun `builds successfully`() {
        gradleRunner.build(":jvm-application:build")
    }

    @Test
    fun running() {
        val buildResult = gradleRunner.build(":jvm-application:run")

        assertThat(buildResult.output).contains("Hello, world!")
    }

    @Test
    fun `declaring common dependencies without versions`() {
        gradleRunner.root.project("jvm-application").appendBuildScript(
            """
            dependencies {
                implementation("org.jetbrains.kotlin:kotlin-reflect")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-core")
            }
            """.trimIndent(),
        )

        gradleRunner.build(":jvm-application:assemble")
    }

    @Nested
    inner class JavaCompatibility {
        @Test
        fun `compiling for Java 21 by default`() {
            val project = gradleRunner.root.project("jvm-application")
                .createJavaClass()
                .createTestFixture()
                .createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(":jvm-application:classes", ":jvm-application:testFixturesClasses")

            assertThat(project.kotlinClassFile("com.example.jvm.application.MainKt").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.javaClassFile("com.example.JavaClass").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.kotlinClassFile("com.example.TestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.javaClassFile("com.example.JavaTestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(21)
        }

        @Test
        fun `compiling for a custom minimum Java version`() {
            val project = gradleRunner.root.project("jvm-application")
                .appendBuildScript("jvmApplication.minJavaVersion = 25")
                .createJavaClass()
                .createTestFixture()
                .createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(":jvm-application:classes", ":jvm-application:testFixturesClasses")

            assertThat(project.kotlinClassFile("com.example.jvm.application.MainKt").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.javaClassFile("com.example.JavaClass").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.kotlinClassFile("com.example.TestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.javaClassFile("com.example.JavaTestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(25)
        }
    }

    @Nested
    inner class CodeGeneration {
        @Test
        fun buildConfig() {
            val project = gradleRunner.root.project("jvm-application")
                .appendBuildScript(
                    """
                    jvmApplication {
                        buildFeatures {
                            buildConfig {
                                buildConfigField("STRING_FIELD", "string value")
                                buildConfigField("LAZY_STRING_FIELD", provider { project.description })
                                buildConfigField("NONEXISTENT_STRING_FIELD", provider<String> { null })
                                buildConfigField("NULLABLE_STRING_FIELD", null as String?)
                                buildConfigField("BOOLEAN_FIELD", true)
                                buildConfigField("INT_FIELD", 42)
                                buildConfigField("TEST_STRING_FIELD", "test string value", variant = "test")
                            }
                        }
                    }
                    description = "Project description"
                    """.trimIndent(),
                )

            gradleRunner.build(":jvm-application:classes")

            assertThat(project.generatedFile(Generator.BuildConfig, "com.example.jvm.application.BuildConfig"))
                .content()
                .contains("const val STRING_FIELD: String = \"string value\"")
                .contains("const val LAZY_STRING_FIELD: String = \"Project description\"")
                .contains("val NULLABLE_STRING_FIELD: String? = null")
                .contains("const val BOOLEAN_FIELD: Boolean = true")
                .contains("const val INT_FIELD: Int = 42")
                .doesNotContain("NONEXISTENT_STRING_FIELD")
                .doesNotContain("TEST_STRING_FIELD")

            gradleRunner.build(":jvm-application:testClasses")

            assertThat(project.generatedFile(Generator.BuildConfig, "com.example.jvm.application.TestBuildConfig", variant = "test"))
                .content()
                .contains("const val TEST_STRING_FIELD: String = \"test string value\"")
                .doesNotContain("INT_FIELD")
        }

        @Test
        fun serialization() {
            gradleRunner.root.project("jvm-application")
                .appendBuildScript(
                    """
                    jvmApplication {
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

            gradleRunner.build(":jvm-application:classes")
        }

        @Test
        fun `toString() redaction`() {
            gradleRunner.root.project("jvm-application")
                .appendBuildScript(
                    """
                    jvmApplication {
                        buildFeatures {
                            redacted = true
                        }
                    }
                    
                    dependencies {
                        testImplementation(kotlin("test"))
                    }
                    """.trimIndent(),
                )
                .createRedactedClass()
                .createRedactedTest()

            gradleRunner.build(":jvm-application:test")
        }
    }

    @Nested
    inner class Testing {
        @Test
        fun `unit tests`() {
            val buildResult = gradleRunner.build(":jvm-application:test")

            assertThat(buildResult.task(":jvm-application:test")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        }

        @Test
        fun `code coverage`() {
            val project = gradleRunner.root.project("jvm-application")
                .createTestFixture()

            val buildResult = gradleRunner.build(":jvm-application:koverLog", ":jvm-application:koverXmlReport")

            assertThat(buildResult.output).contains("application line coverage: 100%")
            assertThat(project.coverageReportClasses())
                .contains("com/example/jvm/application/MainKt")
                .doesNotContain("com/example/TestFixture")
        }
    }

    @Nested
    inner class StaticAnalysis {
        @Test
        fun ktLint() {
            val project = gradleRunner.root.project("jvm-application")
            project.kotlinFile("com.example.jvm.application.Main").appendText("\nval answer=42\n")

            val buildResult = gradleRunner.build(":jvm-application:ktlintCheck", expectFailure = true)

            assertThat(buildResult.task(":jvm-application:ktlintMainSourceSetCheck")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(project.buildDir / "reports/ktlint/ktlintMainSourceSetCheck/ktlintMainSourceSetCheck.txt").hasContent(
                """
                src/main/kotlin/com/example/jvm/application/Main.kt:7:11: Missing spacing around '=' (standard:op-spacing)
                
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
}
