package io.technoirlab.conventions.gradle.plugin

import io.technoirlab.conventions.common.fixtures.POM_EXPECTED
import io.technoirlab.conventions.common.fixtures.PROJECT_METADATA
import io.technoirlab.conventions.common.fixtures.classFileJavaVersion
import io.technoirlab.conventions.common.fixtures.coverageReportClasses
import io.technoirlab.conventions.common.fixtures.createClass
import io.technoirlab.conventions.common.fixtures.createJavaClass
import io.technoirlab.conventions.common.fixtures.createRedactedClass
import io.technoirlab.conventions.common.fixtures.createRedactedTest
import io.technoirlab.conventions.common.fixtures.createSerializableClass
import io.technoirlab.conventions.common.fixtures.createTest
import io.technoirlab.conventions.common.fixtures.javaClassFile
import io.technoirlab.conventions.common.fixtures.kotlinClassFile
import io.technoirlab.gradle.test.kit.Generator
import io.technoirlab.gradle.test.kit.GradleRunnerExtension
import io.technoirlab.gradle.test.kit.appendBuildScript
import io.technoirlab.gradle.test.kit.buildDir
import io.technoirlab.gradle.test.kit.generatedFile
import io.technoirlab.gradle.test.kit.jarEntries
import io.technoirlab.gradle.test.kit.kotlinFile
import io.technoirlab.gradle.test.kit.replaceText
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.TaskOutcome
import org.gradle.util.GradleVersion
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.createParentDirectories
import kotlin.io.path.div
import kotlin.io.path.writeText

class GradlePluginConventionPluginFunctionalTest {
    @RegisterExtension
    private val gradleRunner = GradleRunnerExtension("gradle-plugin-project")

    @Test
    fun `builds successfully`() {
        val buildResult = gradleRunner.build(":example-plugin:build")

        assertThat(buildResult.task(":example-plugin:functionalTest")).isNotNull()
    }

    @Test
    fun `generating documentation`() {
        gradleRunner.build(":example-plugin:dokkaGenerate")

        val project = gradleRunner.root.project("example-plugin")
        assertThat(project.buildDir / "dokka/html/index.html").exists()
        assertThat(project.buildDir / "dokka/html/example-plugin/com.example.plugin/index.html").exists()
        assertThat(project.buildDir / "dokka/html/example-plugin/com.example.plugin.api/index.html").exists()
        assertThat(project.buildDir / "dokka/html/example-plugin/com.example.plugin.internal").doesNotExist()
    }

    @ParameterizedTest
    @CsvSource(
        "9.9,9.9.0,2.4.21,1.11.0,1.13.0",
        "9.8,9.8.2,2.4.10,1.11.0,1.13.0",
        "9.7,9.7.1,2.4.0,1.11.0,1.11.0",
        "9.6,9.6.1,2.3.21,1.11.0,1.11.0",
    )
    fun `Gradle compatibility`(
        minGradleVersion: String,
        testedGradleVersion: String,
        kotlinStdlibVersion: String,
        kotlinCoroutinesVersion: String,
        kotlinSerializationVersion: String,
    ) {
        val repoDir = gradleRunner.root.dir / "repo"

        val project = gradleRunner.root.project("example-plugin")
        project.appendBuildScript(
            """
            gradlePluginConfig {
                minGradleVersion = "$minGradleVersion"
            }
            
            """.trimIndent(),
        )

        val libraryCheck = if (GradleVersion.version(minGradleVersion) >= GradleVersion.version("9.7")) {
            "\n        check(listOf(1, 2, 3).isSorted())"
        } else {
            ""
        }

        // Context parameters require Kotlin 2.4; isSorted requires the Kotlin 2.4 standard library.
        project.kotlinFile("com.example.plugin.ExamplePlugin").apply {
            replaceText("// body placeholder", "with(project) { verifyCompatibility() }$libraryCheck")
            replaceText(
                "// function placeholder",
                //language=kotlin
                """
                context(project: Project)
                private fun verifyCompatibility() {
                    project.logger.lifecycle($$"multi-dollar string")
                }
                """.trimIndent().prependIndent("    ").trimStart(),
            )
        }

        gradleRunner.build(":example-plugin:build", ":example-plugin:publishAllPublicationsToLocalRepository") {
            gradleVersion = testedGradleVersion
            gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
        }

        val pomFile = repoDir / "io/technoirlab/example-plugin/dev/example-plugin-dev.pom"
        assertThat(pomFile)
            .content()
            .containsIgnoringNewLines(
                """
                |    <dependency>
                |      <groupId>org.jetbrains.kotlin</groupId>
                |      <artifactId>kotlin-stdlib</artifactId>
                |      <version>$kotlinStdlibVersion</version>
                |      <scope>compile</scope>
                |    </dependency>
                """.trimMargin(),
            )
            .containsIgnoringNewLines(
                """
                |      <dependency>
                |        <groupId>org.jetbrains.kotlinx</groupId>
                |        <artifactId>kotlinx-coroutines-bom</artifactId>
                |        <version>$kotlinCoroutinesVersion</version>
                |        <type>pom</type>
                |        <scope>import</scope>
                |      </dependency>
                """.trimMargin(),
            )
            .containsIgnoringNewLines(
                """
                |      <dependency>
                |        <groupId>org.jetbrains.kotlinx</groupId>
                |        <artifactId>kotlinx-serialization-bom</artifactId>
                |        <version>$kotlinSerializationVersion</version>
                |        <type>pom</type>
                |        <scope>import</scope>
                |      </dependency>
                """.trimMargin(),
            )
    }

    @Test
    fun `API and implementation reject Kotlin features newer than their supported levels`() {
        val project = gradleRunner.root.project("example-plugin")
            .appendBuildScript(
                //language=kotlin
                """
                gradlePluginConfig {
                    minGradleVersion = "9.6"
                }
                
                dependencies {
                    implementation(kotlin("stdlib", "2.4.10"))
                }
                """.trimIndent(),
            )
        project.kotlinFile("com.example.plugin.ExamplePlugin")
            .replaceText("// body placeholder", "check(listOf(1, 2, 3).isSorted())")

        val implementationBuildResult = gradleRunner.build(":example-plugin:compileKotlin", expectFailure = true) {
            gradleVersion = "9.8.0"
        }

        assertThat(implementationBuildResult.task(":example-plugin:compileKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
        assertThat(implementationBuildResult.output).contains("Unresolved reference 'isSorted'")

        val apiKotlinFile = project.kotlinFile("com.example.plugin.api.KotlinCompatibility", variant = "api")
        apiKotlinFile.writeText(
            //language=kotlin
            """
            package com.example.plugin.api
            
            class KotlinCompatibility {
                typealias Names = List<String>
            }
            """.trimIndent(),
        )

        val apiLanguageBuildResult = gradleRunner.build(":example-plugin:compileApiKotlin", expectFailure = true) {
            gradleVersion = "9.8.0"
        }

        assertThat(apiLanguageBuildResult.task(":example-plugin:compileApiKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
        assertThat(apiLanguageBuildResult.output)
            .contains("The feature \"nested type aliases\" is only available since language version 2.3")

        apiKotlinFile.writeText(
            //language=kotlin
            """
            package com.example.plugin.api
            
            fun sorted(): Boolean = listOf(1, 2, 3).isSorted()
            """.trimIndent(),
        )

        val apiLibraryBuildResult = gradleRunner.build(":example-plugin:compileApiKotlin", expectFailure = true) {
            gradleVersion = "9.8.0"
        }

        assertThat(apiLibraryBuildResult.task(":example-plugin:compileApiKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
        assertThat(apiLibraryBuildResult.output).contains("Unresolved reference 'isSorted'")
    }

    @Test
    fun `dependent plugin can consume feature variants`() {
        gradleRunner.build(":dependent-plugin:build")
    }

    @Nested
    inner class JavaCompatibility {
        @Test
        fun `compiling for Java 21 by default`() {
            val project = gradleRunner.root.project("example-plugin")
                .createJavaClass(className = "com.example.plugin.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(":example-plugin:classes", ":example-plugin:apiClasses", ":example-plugin:testFixturesClasses")

            assertThat(project.kotlinClassFile("com.example.plugin.ExamplePlugin").classFileJavaVersion()).isEqualTo(21)
            assertThat(project.kotlinClassFile("com.example.plugin.api.ExampleExtension", variant = "api").classFileJavaVersion())
                .isEqualTo(21)
            assertThat(project.kotlinClassFile("com.example.plugin.ExamplePluginFixture", variant = "testFixtures").classFileJavaVersion())
                .isEqualTo(21)
            assertThat(project.javaClassFile("com.example.plugin.JavaTestFixture", variant = "testFixtures").classFileJavaVersion())
                .isEqualTo(21)
        }

        @Test
        fun `compiling for a custom minimum Java version`() {
            val project = gradleRunner.root.project("example-plugin")
                .appendBuildScript("gradlePluginConfig.minJavaVersion = 25")
                .createJavaClass(className = "com.example.plugin.JavaTestFixture", variant = "testFixtures")

            gradleRunner.build(":example-plugin:classes", ":example-plugin:apiClasses", ":example-plugin:testFixturesClasses")

            assertThat(project.kotlinClassFile("com.example.plugin.ExamplePlugin").classFileJavaVersion()).isEqualTo(25)
            assertThat(project.kotlinClassFile("com.example.plugin.api.ExampleExtension", variant = "api").classFileJavaVersion())
                .isEqualTo(25)
            assertThat(project.kotlinClassFile("com.example.plugin.ExamplePluginFixture", variant = "testFixtures").classFileJavaVersion())
                .isEqualTo(25)
            assertThat(project.javaClassFile("com.example.plugin.JavaTestFixture", variant = "testFixtures").classFileJavaVersion())
                .isEqualTo(25)
        }

        @Test
        fun `JDK API in test fixtures is limited to the minimum Java version`() {
            val project = gradleRunner.root.project("example-plugin")
            project.kotlinFile("com.example.plugin.ExamplePluginFixture", variant = "testFixtures")
                .appendText("\nval windows = java.util.stream.Gatherers.windowFixed<String>(2)\n")

            val buildResult = gradleRunner.build(":example-plugin:compileTestFixturesKotlin", expectFailure = true)

            assertThat(buildResult.task(":example-plugin:compileTestFixturesKotlin")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(buildResult.output).containsIgnoringCase("unresolved reference 'Gatherers'")

            project.appendBuildScript("gradlePluginConfig.minJavaVersion = 25")

            gradleRunner.build(":example-plugin:compileTestFixturesKotlin")
        }
    }

    @Nested
    inner class CodeGeneration {
        @Test
        fun buildConfig() {
            val project = gradleRunner.root.project("example-plugin")
                .appendBuildScript(
                    """
                    gradlePluginConfig {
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

            gradleRunner.build(":example-plugin:classes")

            assertThat(project.generatedFile(Generator.BuildConfig, "com.example.plugin.BuildConfig"))
                .content()
                .contains("const val STRING_FIELD: String = \"string value\"")
                .contains("const val LAZY_STRING_FIELD: String = \"Project description\"")
                .contains("val NULLABLE_STRING_FIELD: String? = null")
                .contains("const val BOOLEAN_FIELD: Boolean = true")
                .contains("const val INT_FIELD: Int = 42")
                .doesNotContain("NONEXISTENT_STRING_FIELD")
                .doesNotContain("TEST_STRING_FIELD")

            gradleRunner.build(":example-plugin:testClasses")

            assertThat(project.generatedFile(Generator.BuildConfig, "com.example.plugin.TestBuildConfig", variant = "test"))
                .content()
                .contains("const val TEST_STRING_FIELD: String = \"test string value\"")
                .doesNotContain("INT_FIELD")
        }

        @Test
        fun serialization() {
            gradleRunner.root.project("example-plugin")
                .appendBuildScript(
                    """
                    gradlePluginConfig {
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

            gradleRunner.build(":example-plugin:classes")
        }

        @Test
        fun `toString() redaction`() {
            gradleRunner.root.project("example-plugin")
                .appendBuildScript(
                    """
                    gradlePluginConfig {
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

            gradleRunner.build(":example-plugin:test")
        }
    }

    @Nested
    inner class Testing {
        @Test
        fun `unit tests`() {
            val buildResult = gradleRunner.build(":example-plugin:test")

            assertThat(buildResult.task(":example-plugin:test")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        }

        @Test
        fun `functional tests can call internal symbols from main`() {
            val project = gradleRunner.root.project("example-plugin")
            project.kotlinFile("com.example.plugin.internal.ExampleExtensionImplFunctionalTest", variant = "functionalTest")
                .createParentDirectories()
                .writeText(
                    //language=kotlin
                    """
                    package com.example.plugin.internal
                    
                    import org.junit.jupiter.api.Assertions.assertNotNull
                    import org.junit.jupiter.api.Test
                    
                    class ExampleExtensionImplFunctionalTest {
                        @Test
                        fun `functional tests can call internal symbols from main`() {
                            assertNotNull(ExampleExtensionImpl::class)
                        }
                    }
                    """.trimIndent(),
                )

            gradleRunner.build(":example-plugin:functionalTest")
        }

        @Test
        fun `code coverage`() {
            val project = gradleRunner.root.project("example-plugin")
                .createClass("com.example.plugin.api.ExampleDefaults", variant = "api")
                .createClass("com.example.plugin.ExamplePluginFunctionalTest", variant = "functionalTest")
                .createTest("com.example.plugin.api.ExampleDefaults()")

            val buildResult = gradleRunner.build(":example-plugin:koverLog", ":example-plugin:koverXmlReport")

            assertThat(buildResult.output).contains("application line coverage: 100%")
            assertThat(project.coverageReportClasses())
                .contains("com/example/plugin/ExamplePlugin", "com/example/plugin/api/ExampleDefaults")
                .doesNotContain("com/example/plugin/ExamplePluginFixture", "com/example/plugin/ExamplePluginFunctionalTest")
        }
    }

    @Nested
    inner class StaticAnalysis {
        @Test
        fun ktLint() {
            val project = gradleRunner.root.project("example-plugin")
            project.kotlinFile("com.example.plugin.ExamplePlugin").appendText("\nval answer=42\n")

            val buildResult = gradleRunner.build(":example-plugin:ktlintCheck", expectFailure = true)

            assertThat(buildResult.task(":example-plugin:ktlintMainSourceSetCheck")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(project.buildDir / "reports/ktlint/ktlintMainSourceSetCheck/ktlintMainSourceSetCheck.txt").hasContent(
                """
                src/main/kotlin/com/example/plugin/ExamplePlugin.kt:21:11: Missing spacing around '=' (standard:op-spacing)
                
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

        @Test
        fun `ABI validation`() {
            val project = gradleRunner.root.project("example-plugin")
                .appendBuildScript(
                    """
                    gradlePluginConfig {
                        buildFeatures {
                            abiValidation = true
                        }
                    }
                    """.trimIndent(),
                )

            gradleRunner.build(":example-plugin:updateKotlinAbi")

            val abiDump = project.dir / "api/example-plugin.api"
            assertThat(abiDump)
                .content()
                .contains(
                    """
                    public final class com/example/plugin/ExamplePlugin : org/gradle/api/Plugin {
                    	public fun <init> ()V
                    	public synthetic fun apply (Ljava/lang/Object;)V
                    	public fun apply (Lorg/gradle/api/Project;)V
                    }
                    """.trimIndent(),
                )
                // Defined in API compilation
                .contains(
                    $$"""
                    public abstract interface class com/example/plugin/api/ExampleExtension {
                    	public static final field Companion Lcom/example/plugin/api/ExampleExtension$Companion;
                    	public static final field NAME Ljava/lang/String;
                    }
                    """.trimIndent(),
                )

            (project.dir / "src/main/kotlin/com/example/plugin/ExamplePlugin.kt")
                .replaceText("// function placeholder", "fun hello() = Unit")

            val buildResult = gradleRunner.build(":example-plugin:check", expectFailure = true)

            assertThat(buildResult.task(":example-plugin:checkKotlinAbi")?.outcome).isEqualTo(TaskOutcome.FAILED)
            assertThat(buildResult.output).contains(
                """
                |   	public fun apply (Lorg/gradle/api/Project;)V
                |  +	public final fun hello ()V
                """.trimMargin(),
            )
        }
    }

    @Nested
    inner class Publishing {
        @Test
        fun artifacts() {
            val repoDir = gradleRunner.root.dir / "repo"
            repoDir.createDirectories()

            gradleRunner.build(":example-plugin:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
            }

            val artifactDir = repoDir / "io/technoirlab/example-plugin/dev"
            assertThat(artifactDir)
                .isDirectoryContaining("glob:**example-plugin-dev.*")
                .isDirectoryContaining("glob:**example-plugin-dev-sources.*")
                .isDirectoryContaining("glob:**example-plugin-dev-javadoc.*")
                .isDirectoryContaining("glob:**example-plugin-dev-api.*")
                .isDirectoryContaining("glob:**example-plugin-dev-api-sources.*")
                .isDirectoryNotContaining("glob:**example-plugin-dev-test-fixtures*")

            val moduleFile = artifactDir / "example-plugin-dev.module"
            assertThat(moduleFile)
                .content()
                .doesNotContain("testFixturesApiElements", "testFixturesRuntimeElements", "test-fixtures")

            val pomFile = artifactDir / "example-plugin-dev.pom"
            assertThat(pomFile)
                .content()
                .contains("<name>example-plugin</name>")

            val sourcesJar = artifactDir / "example-plugin-dev-sources.jar"
            assertThat(sourcesJar).exists()
            assertThat(sourcesJar.jarEntries()).contains("com/example/plugin/ExamplePlugin.kt")

            val javadocJar = artifactDir / "example-plugin-dev-javadoc.jar"
            assertThat(javadocJar).exists()
            assertThat(javadocJar.jarEntries()).contains("com/example/plugin/ExamplePlugin.html")
            assertThat(javadocJar.jarEntries()).contains("com/example/plugin/api/ExampleExtension.html")

            val apiSourcesJar = artifactDir / "example-plugin-dev-api-sources.jar"
            assertThat(apiSourcesJar).exists()
            assertThat(apiSourcesJar.jarEntries()).contains("com/example/plugin/api/ExampleExtension.kt")
        }

        @Test
        fun `custom metadata`() {
            val repoDir = gradleRunner.root.dir / "repo"
            repoDir.createDirectories()

            gradleRunner.root.project("example-plugin")
                .appendBuildScript("gradlePluginConfig {\n${PROJECT_METADATA.prependIndent("    ")}\n}")

            gradleRunner.build(":example-plugin:publishAllPublicationsToLocalRepository") {
                gradleProperties += mapOf("publish.local.url" to repoDir.toUri())
                environmentVariables += mapOf(
                    "GITHUB_SERVER_URL" to "https://github.com",
                    "GITHUB_REPOSITORY" to "example-org/example-project",
                )
            }

            val pomFile = repoDir / "io/technoirlab/example-plugin/dev/example-plugin-dev.pom"
            assertThat(pomFile)
                .content()
                .containsIgnoringNewLines(*POM_EXPECTED)
        }
    }
}
