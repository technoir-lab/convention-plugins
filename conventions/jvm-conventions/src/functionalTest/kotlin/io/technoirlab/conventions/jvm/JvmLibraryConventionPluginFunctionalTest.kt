package io.technoirlab.conventions.jvm

import io.technoirlab.conventions.common.fixtures.POM_EXPECTED
import io.technoirlab.conventions.common.fixtures.PROJECT_METADATA
import io.technoirlab.conventions.common.fixtures.classFileJavaVersion
import io.technoirlab.conventions.common.fixtures.coverageReportClasses
import io.technoirlab.conventions.common.fixtures.createClass
import io.technoirlab.conventions.common.fixtures.createJavaClass
import io.technoirlab.conventions.common.fixtures.createRedactedClass
import io.technoirlab.conventions.common.fixtures.createRedactedTest
import io.technoirlab.conventions.common.fixtures.createSerializableClass
import io.technoirlab.conventions.common.fixtures.createTestFixture
import io.technoirlab.conventions.common.fixtures.javaClassFile
import io.technoirlab.conventions.common.fixtures.javaFile
import io.technoirlab.conventions.common.fixtures.kotlinClassFile
import io.technoirlab.gradle.test.kit.Generator
import io.technoirlab.gradle.test.kit.GradleRunnerExtension
import io.technoirlab.gradle.test.kit.appendBuildScript
import io.technoirlab.gradle.test.kit.buildDir
import io.technoirlab.gradle.test.kit.buildScript
import io.technoirlab.gradle.test.kit.generatedFile
import io.technoirlab.gradle.test.kit.jarEntries
import io.technoirlab.gradle.test.kit.kotlinFile
import io.technoirlab.gradle.test.kit.replaceText
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.div
import kotlin.io.path.writeText

class JvmLibraryConventionPluginFunctionalTest {
    @RegisterExtension
    private val gradleRunner = GradleRunnerExtension("jvm-project")

    @Test
    fun `builds successfully`() {
        gradleRunner.build(":jvm-library:build")
    }

    @Test
    fun `declaring common dependencies without versions`() {
        gradleRunner.root.project("jvm-library")
            .appendBuildScript(
                """
                dependencies {
                    implementation("org.jetbrains.kotlin:kotlin-reflect")
                    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
                    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core")
                }
                """.trimIndent(),
            )

        gradleRunner.build(":jvm-library:assemble")
    }

    @Test
    fun `generating documentation`() {
        gradleRunner.build(":jvm-library:dokkaGenerate")

        val project = gradleRunner.root.project("jvm-library")
        assertThat(project.buildDir / "dokka/html/index.html").exists()
        assertThat(project.buildDir / "dokka/html/jvm-library/com.example.jvm.library/index.html").exists()
        assertThat(project.buildDir / "dokka/html/jvm-library/com.example.jvm.library.internal").doesNotExist()
    }

    @Nested
    inner class JavaCompatibility {
        @Test
        fun `compiling for Java 21 by default`() {
            val project = gradleRunner.root.project("jvm-library")
                .createJavaClass()
                .createTestFixture()
                .createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(":jvm-library:classes", ":jvm-library:testFixturesClasses")

            assertThat(project.kotlinClassFile("com.example.jvm.library.JvmLibrary").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.javaClassFile("com.example.JavaClass").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.kotlinClassFile("com.example.TestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.javaClassFile("com.example.JavaTestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(21)
        }

        @Test
        fun `compiling for a custom minimum Java version`() {
            val project = gradleRunner.root.project("jvm-library")
                .appendBuildScript("jvmLibrary.minJavaVersion = 25")
                .createJavaClass()
                .createTestFixture()
                .createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(":jvm-library:classes", ":jvm-library:testFixturesClasses")

            assertThat(project.kotlinClassFile("com.example.jvm.library.JvmLibrary").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.javaClassFile("com.example.JavaClass").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.kotlinClassFile("com.example.TestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.javaClassFile("com.example.JavaTestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(25)
        }

        @Test
        fun `Java code follows a custom Kotlin JVM target`() {
            val project = gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    java {
                        sourceCompatibility = JavaVersion.VERSION_17
                        targetCompatibility = JavaVersion.VERSION_17
                    }

                    kotlin {
                        compilerOptions {
                            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
                        }
                    }
                    """.trimIndent(),
                )
            project.createJavaClass()
            project.createTestFixture()
            project.createJavaClass(className = "com.example.JavaTestFixture", variant = "testFixtures")
            project.createJavaClass(variant = "test")

            gradleRunner.build(":jvm-library:testFixturesClasses", ":jvm-library:testClasses")

            assertThat(project.kotlinClassFile("com.example.jvm.library.JvmLibrary").classFileJavaVersion()).isEqualTo(17)
            assertThat(project.javaClassFile("com.example.JavaClass").classFileJavaVersion()).isEqualTo(17)
            assertThat(project.kotlinClassFile("com.example.TestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(17)
            assertThat(project.javaClassFile("com.example.JavaTestFixture", variant = "testFixtures").classFileJavaVersion()).isEqualTo(17)
        }

        @Test
        fun `Java code can use internal JDK packages of the toolchain version`() {
            val project = gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    jvmLibrary.minJavaVersion = 25

                    tasks.compileJava {
                        options.compilerArgs.addAll(listOf("--add-exports", "java.base/sun.nio.ch=ALL-UNNAMED"))
                    }
                    """.trimIndent(),
                )
            project.createJavaClass()
            project.javaFile("com.example.JavaClass").replaceText("{}", "{ int eof = sun.nio.ch.IOStatus.EOF; }")

            gradleRunner.build(":jvm-library:classes")

            assertThat(project.javaClassFile("com.example.JavaClass").classFileJavaVersion()).isEqualTo(25)
        }

        @Test
        fun `JDK API is limited to the minimum Java version`() {
            val project = gradleRunner.root.project("jvm-library")
                .createTestFixture()
            project.kotlinFile("com.example.jvm.library.JvmLibrary")
                .appendText("\nval windows = java.util.stream.Gatherers.windowFixed<String>(2)\n")
            project.kotlinFile("com.example.TestFixture", variant = "testFixtures")
                .appendText("\nval fixtureWindows = java.util.stream.Gatherers.windowFixed<String>(2)\n")

            val mainBuildResult = gradleRunner.build(":jvm-library:compileKotlin", expectFailure = true)

            assertThat(mainBuildResult.task(":jvm-library:compileKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(mainBuildResult.output).containsIgnoringCase("unresolved reference 'Gatherers'")

            project.kotlinFile("com.example.jvm.library.JvmLibrary")
                .replaceText("\nval windows = java.util.stream.Gatherers.windowFixed<String>(2)\n", "")

            val fixturesBuildResult = gradleRunner.build(":jvm-library:compileTestFixturesKotlin", expectFailure = true)

            assertThat(fixturesBuildResult.task(":jvm-library:compileTestFixturesKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(fixturesBuildResult.output).containsIgnoringCase("unresolved reference 'Gatherers'")

            project.kotlinFile("com.example.jvm.library.JvmLibrary")
                .appendText("\nval windows = java.util.stream.Gatherers.windowFixed<String>(2)\n")
            project.appendBuildScript("jvmLibrary.minJavaVersion = 25")

            gradleRunner.build(":jvm-library:compileKotlin", ":jvm-library:compileTestFixturesKotlin")
        }

        @Test
        fun `consumer with a lower minimum Java version is rejected`() {
            gradleRunner.root.project("jvm-library")
                .appendBuildScript("jvmLibrary.minJavaVersion = 25")
            gradleRunner.root.project("jvm-application")
                .appendBuildScript(
                    """
                    dependencies {
                        implementation(project(":jvm-library"))
                    }
                    """.trimIndent(),
                )

            val buildResult = gradleRunner.build(":jvm-application:compileKotlin", expectFailure = true)

            assertThat(buildResult.output)
                .contains("declares a component, compatible with Java 25 and the consumer needed a component, compatible with Java 21")
        }

        @Test
        fun `test fixtures consumer with a lower minimum Java version is rejected`() {
            gradleRunner.root.project("jvm-library")
                .appendBuildScript("jvmLibrary.minJavaVersion = 25")
                .createTestFixture()
            val application = gradleRunner.root.project("jvm-application")
                .appendBuildScript(
                    """
                    dependencies {
                        testFixturesImplementation(project(":jvm-library"))
                    }
                    """.trimIndent(),
                )
                .createTestFixture()

            val libraryBuildResult = gradleRunner.build(":jvm-application:compileTestFixturesKotlin", expectFailure = true)

            assertThat(libraryBuildResult.output)
                .contains("declares a component, compatible with Java 25 and the consumer needed a component, compatible with Java 21")

            application.buildScript.replaceText(
                """testFixturesImplementation(project(":jvm-library"))""",
                """testFixturesImplementation(testFixtures(project(":jvm-library")))""",
            )

            val fixturesBuildResult = gradleRunner.build(":jvm-application:compileTestFixturesKotlin", expectFailure = true)

            assertThat(fixturesBuildResult.output)
                .contains("declares a component, compatible with Java 25 and the consumer needed a component, compatible with Java 21")
        }

        @Test
        fun `tests can use a library with a higher minimum Java version`() {
            gradleRunner.root.project("jvm-library")
                .appendBuildScript("jvmLibrary.minJavaVersion = 25")
                .createTestFixture()
            gradleRunner.root.project("jvm-application")
                .appendBuildScript(
                    """
                    dependencies {
                        testImplementation(project(":jvm-library"))
                        testImplementation(testFixtures(project(":jvm-library")))
                    }
                    """.trimIndent(),
                )

            val buildResult = gradleRunner.build(":jvm-application:test")

            assertThat(buildResult.task(":jvm-application:test")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        }
    }

    @Nested
    inner class CodeGeneration {
        @Test
        fun buildConfig() {
            val project = gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    jvmLibrary {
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

            gradleRunner.build(":jvm-library:classes")

            assertThat(project.generatedFile(Generator.BuildConfig, "com.example.jvm.library.BuildConfig"))
                .content()
                .contains("const val STRING_FIELD: String = \"string value\"")
                .contains("const val LAZY_STRING_FIELD: String = \"Project description\"")
                .contains("val NULLABLE_STRING_FIELD: String? = null")
                .contains("const val BOOLEAN_FIELD: Boolean = true")
                .contains("const val INT_FIELD: Int = 42")
                .doesNotContain("NONEXISTENT_STRING_FIELD")
                .doesNotContain("TEST_STRING_FIELD")

            gradleRunner.build(":jvm-library:testClasses")

            assertThat(project.generatedFile(Generator.BuildConfig, "com.example.jvm.library.TestBuildConfig", variant = "test"))
                .content()
                .contains("const val TEST_STRING_FIELD: String = \"test string value\"")
                .doesNotContain("INT_FIELD")
        }

        @Test
        fun serialization() {
            gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    jvmLibrary {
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

            gradleRunner.build(":jvm-library:classes")
        }

        @Test
        fun `toString() redaction`() {
            gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    jvmLibrary {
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

            gradleRunner.build(":jvm-library:test")
        }
    }

    @Nested
    inner class Testing {
        @Test
        fun `unit tests`() {
            val buildResult = gradleRunner.build(":jvm-library:test")

            assertThat(buildResult.task(":jvm-library:test")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        }

        @Test
        fun `code coverage`() {
            val project = gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    sourceSets.create("integrationTest")
                    """.trimIndent(),
                )
                .createTestFixture()
                .createClass("com.example.IntegrationTest", variant = "integrationTest")

            val buildResult = gradleRunner.build(":jvm-library:koverLog", ":jvm-library:koverXmlReport")

            assertThat(buildResult.output).contains("application line coverage: 100%")
            assertThat(project.coverageReportClasses())
                .contains("com/example/jvm/library/internal/JvmLibraryImpl")
                .doesNotContain("com/example/TestFixture", "com/example/IntegrationTest")
        }
    }

    @Nested
    inner class StaticAnalysis {
        @Test
        fun ktLint() {
            (gradleRunner.root.dir / ".editorconfig").writeText(
                """
                root = true

                [*.{kt,kts}]
                ktlint_technoirlab_forbidden-import_imports = java.util.Date
                """.trimIndent(),
            )
            val project = gradleRunner.root.project("jvm-library")
            val sourceFile = project.kotlinFile("com.example.jvm.library.JvmLibrary")
            sourceFile.replaceText("package com.example.jvm.library\n", "package com.example.jvm.library\n\nimport java.util.Date\n")
            sourceFile.appendText("\nval answer=42\n")

            val buildResult = gradleRunner.build(":jvm-library:ktlintCheck", expectFailure = true)

            assertThat(buildResult.task(":jvm-library:ktlintMainSourceSetCheck")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(project.buildDir / "reports/ktlint/ktlintMainSourceSetCheck/ktlintMainSourceSetCheck.txt").hasContent(
                """
                src/main/kotlin/com/example/jvm/library/JvmLibrary.kt:12:11: Missing spacing around '=' (standard:op-spacing)
                src/main/kotlin/com/example/jvm/library/JvmLibrary.kt:3:1: The import `java.util.Date` is forbidden. (technoirlab:forbidden-import)
                
                Summary of violations (descending on total) by by rule:
                  |------------------------------|---------------|----------------------|-------------------------|-------|
                  | Category                     | Autocorrected | Can be autocorrected | Cannot be autocorrected | Total |
                  |------------------------------|---------------|----------------------|-------------------------|-------|
                  | standard:op-spacing          |       0       |           1          |            0            |   1   |
                  | technoirlab:forbidden-import |       0       |           0          |            1            |   1   |
                  |------------------------------|---------------|----------------------|-------------------------|-------|
                  | Total                        |       0       |           1          |            1            |   2   |
                  |------------------------------|---------------|----------------------|-------------------------|-------|
                """.trimIndent(),
            )
        }

        @Test
        fun `ABI validation`() {
            val project = gradleRunner.root.project("jvm-library")
                .appendBuildScript(
                    """
                    jvmLibrary {
                        buildFeatures {
                            abiValidation = true
                        }
                    }
                    """.trimIndent(),
                )

            gradleRunner.build(":jvm-library:updateKotlinAbi")

            val abiDump = project.dir / "api/jvm-library.api"
            assertThat(abiDump)
                .content()
                .contains(
                    """
                    public abstract interface class com/example/jvm/library/JvmLibrary {
                    	public abstract fun hello (Ljava/lang/String;)V
                    }
                    """.trimIndent(),
                )

            (project.dir / "src/main/kotlin/com/example/jvm/library/internal/JvmLibraryImpl.kt")
                .replaceText("// function placeholder", "fun hello() = Unit")

            val buildResult = gradleRunner.build(":jvm-library:check", expectFailure = true)

            assertThat(buildResult.task(":jvm-library:checkKotlinAbi")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(buildResult.output).contains(
                """
                +	public final fun hello ()V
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

            gradleRunner.build(":jvm-library:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
            }

            val artifactDir = repoDir / "io/technoirlab/jvm-library/dev"
            assertThat(artifactDir)
                .isDirectoryContaining("glob:**jvm-library-dev.*")
                .isDirectoryContaining("glob:**jvm-library-dev-javadoc.*")
                .isDirectoryContaining("glob:**jvm-library-dev-sources.*")

            val pomFile = artifactDir / "jvm-library-dev.pom"
            assertThat(pomFile)
                .content()
                .contains("<name>jvm-library</name>")

            val sourcesJar = artifactDir / "jvm-library-dev-sources.jar"
            assertThat(sourcesJar).exists()
            assertThat(sourcesJar.jarEntries()).contains("com/example/jvm/library/JvmLibrary.kt")

            val javadocJar = artifactDir / "jvm-library-dev-javadoc.jar"
            assertThat(javadocJar).exists()
            assertThat(javadocJar.jarEntries()).contains("com/example/jvm/library/JvmLibrary.html")
        }

        @Test
        fun `custom metadata`() {
            val repoDir = gradleRunner.root.dir / "repo"
            repoDir.createDirectories()

            gradleRunner.root.project("jvm-library")
                .appendBuildScript("jvmLibrary {\n${PROJECT_METADATA.prependIndent("    ")}\n}")

            gradleRunner.build(":jvm-library:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
                environmentVariables += mapOf(
                    "GITHUB_SERVER_URL" to "https://github.com",
                    "GITHUB_REPOSITORY" to "example-org/example-project",
                )
            }

            val pomFile = repoDir / "io/technoirlab/jvm-library/dev/jvm-library-dev.pom"
            assertThat(pomFile)
                .content()
                .containsIgnoringNewLines(*POM_EXPECTED)
        }
    }
}
