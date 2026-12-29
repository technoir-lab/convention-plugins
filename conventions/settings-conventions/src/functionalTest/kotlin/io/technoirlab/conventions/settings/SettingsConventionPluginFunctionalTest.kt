package io.technoirlab.conventions.settings

import io.technoirlab.gradle.test.kit.GradleRunnerExtension
import io.technoirlab.gradle.test.kit.appendBuildScript
import io.technoirlab.gradle.test.kit.buildDir
import io.technoirlab.gradle.test.kit.buildScript
import io.technoirlab.gradle.test.kit.jarEntries
import io.technoirlab.gradle.test.kit.settingsScript
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createParentDirectories
import kotlin.io.path.div
import kotlin.io.path.writeText

class SettingsConventionPluginFunctionalTest {
    @RegisterExtension
    private val gradleRunner = GradleRunnerExtension("sample-project")

    @Test
    fun `dependency analysis`() {
        gradleRunner.build(":buildHealth")
    }

    @Nested
    inner class Repositories {
        @Test
        fun `per-project repositories are prohibited`() {
            gradleRunner.root.appendBuildScript(
                """
                repositories {
                    mavenCentral()
                }
                """.trimIndent(),
            )

            val buildResult = gradleRunner.build(":help", expectFailure = true)

            assertThat(buildResult.output).contains(
                "Build was configured to prefer settings repositories over project repositories but " +
                    "repository 'MavenRepo' was added by build file 'build.gradle.kts'",
            )
        }

        @Test
        fun `Kotlin tool repositories can be overridden with exclusiveContent`() {
            (gradleRunner.root.dir / "mirror/v1.0.0/node-v1.0.0.txt")
                .createParentDirectories()
                .writeText("mirrored-node")
            gradleRunner.root.settingsScript.appendText(
                """

                dependencyResolutionManagement {
                    repositories {
                        exclusiveContent {
                            forRepository {
                                ivy(file("mirror")) {
                                    patternLayout {
                                        artifact("v[revision]/[artifact]-v[revision].[ext]")
                                    }
                                    metadataSources {
                                        artifact()
                                    }
                                }
                            }
                            filter {
                                includeModule("org.nodejs", "node")
                            }
                        }
                    }
                }
                """.trimIndent(),
            )
            gradleRunner.root.project("jvm-library").appendBuildScript(
                """
                dependencies {
                    runtimeOnly("org.nodejs:node:1.0.0@txt")
                }
                tasks.register("resolveMirroredNode") {
                    val resolvedFiles = files(configurations.runtimeClasspath)
                    doLast {
                        println("Resolved: " + resolvedFiles.singleFile.readText())
                    }
                }
                """.trimIndent(),
            )

            val buildResult = gradleRunner.build(":jvm-library:resolveMirroredNode")

            assertThat(buildResult.output).contains("Resolved: mirrored-node")
        }

        @Test
        fun `tools for JS and Wasm targets are downloaded`() {
            val pluginVersion = checkNotNull(System.getProperty("gradle.test.kit.plugin.version"))
            gradleRunner.root.settingsScript.writeText(
                """
                pluginManagement {
                    plugins {
                        id("io.technoirlab.conventions.common") version "$pluginVersion"
                    }
                }
                
                plugins {
                    id("io.technoirlab.conventions.settings")
                    id("io.technoirlab.conventions.common") apply false
                    id("org.jetbrains.kotlin.multiplatform") apply false
                }
                
                globalSettings {
                    projectId = "sample-project"
                }
                
                include(":web-library")
                """.trimIndent(),
            )
            gradleRunner.root.buildScript.writeText(
                """
                plugins {
                    id("io.technoirlab.conventions.common")
                }
                """.trimIndent(),
            )
            gradleRunner.root.project("web-library").buildScript
                .createParentDirectories()
                .writeText(
                    """
                    @file:OptIn(ExperimentalWasmDsl::class)
                    
                    import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
                    
                    plugins {
                        id("io.technoirlab.conventions.common")
                        id("org.jetbrains.kotlin.multiplatform")
                    }
                    
                    kotlin {
                        js {
                            nodejs()
                        }
                        wasmJs {
                            d8()
                            nodejs()
                        }
                        wasmWasi {
                            wasmtime()
                        }
                    }
                    """.trimIndent(),
                )
            val setupTasks = arrayOf(
                ":kotlinYarnSetup",
                ":kotlinWasmYarnSetup",
                ":web-library:kotlinNodeJsSetup",
                ":web-library:kotlinWasmBinaryenSetup",
                ":web-library:kotlinWasmD8Setup",
                ":web-library:kotlinWasmNodeJsSetup",
                ":web-library:kotlinWasmWasmtimeSetup",
            )

            val buildResult = gradleRunner.build(*setupTasks) {
                // The Kotlin Gradle plugin configures the root project when it's applied to a subproject
                configurationOnDemand = false
                isolatedProjects = false
            }

            assertThat(setupTasks).allSatisfy { task ->
                assertThat(buildResult.task(task)?.outcome).isEqualTo(TaskOutcome.SUCCESS)
            }
        }
    }

    @Nested
    inner class Publishing {
        @Test
        fun `Maven Central publishing`() {
            val buildResult = gradleRunner.build(":nmcpZipAggregation")

            assertThat(buildResult.task(":nmcpZipAggregation")?.outcome).isEqualTo(TaskOutcome.SUCCESS)

            val entries = (gradleRunner.root.buildDir / "nmcp/zip/aggregation.zip").jarEntries()
            assertThat(entries.filter { it.endsWith(".md5") }).isNotEmpty
            assertThat(entries.filter { it.endsWith(".sha1") }).isNotEmpty
            // Optional checksums get filtered-out
            assertThat(entries.filter { it.endsWith(".sha256") }).isEmpty()
            assertThat(entries.filter { it.endsWith(".sha512") }).isEmpty()
        }

        @Test
        fun `Maven Central publishing reads credentials from the environment`() {
            val buildResult = gradleRunner.build(":publishAggregationToCentralPortal") {
                dryRun = true
                environmentVariables += centralPortalEnvironment(password = "password")
            }

            assertThat(buildResult.output).contains(":nmcpPublishAggregationToCentralPortal SKIPPED")
        }

        @Test
        fun `Maven Central publishing requires credentials`() {
            val buildResult = gradleRunner.build(":publishAggregationToCentralPortal", expectFailure = true) {
                dryRun = true
                environmentVariables += mapOf("GITHUB_ACTIONS" to "true")
            }

            assertThat(buildResult.output).contains("Nmcp: Central Portal 'username' is missing")
        }

        @Test
        fun `Maven Central credential changes reuse the configuration cache`() {
            gradleRunner.build(":help") {
                environmentVariables += centralPortalEnvironment(password = "password1")
            }

            val buildResult = gradleRunner.build(":help") {
                environmentVariables += centralPortalEnvironment(password = "password2")
            }

            assertThat(buildResult.output).contains("Reusing configuration cache.")
        }

        private fun centralPortalEnvironment(password: String): Map<String, String> = mapOf(
            "CENTRAL_PORTAL_USER" to "user",
            "CENTRAL_PORTAL_PASSWORD" to password,
        )
    }

    @Nested
    inner class BuildCache {
        private val credentialsFile: Path
            get() = gradleRunner.root.dir / "credentials.json"

        @BeforeEach
        fun setUp() {
            credentialsFile.writeText("example-credentials")
            gradleRunner.root.settingsScript.appendText(
                $$"""

                gradle.settingsEvaluated {
                    val remote = buildCache.remote as androidx.build.gradle.gcpbuildcache.GcpBuildCache?
                    val remoteDescription = remote?.run {
                        val credentials = (credentials as androidx.build.gradle.gcpbuildcache.ExportedKeyGcpCredentials).credentials()
                        "$projectId/$bucketName, push=$isPush, credentials=$credentials"
                    }
                    println("Build cache: local=${buildCache.local.isEnabled}, remote=${remoteDescription ?: "none"}")
                }
                """.trimIndent(),
            )
        }

        @Test
        fun `uses only the local cache without remote cache settings`() {
            val buildResult = gradleRunner.build(":help") {
                environmentVariables += mapOf("GITHUB_ACTIONS" to "true")
            }

            assertThat(buildResult.output).contains("Build cache: local=true, remote=none")
        }

        @ParameterizedTest
        @ValueSource(strings = ["GCP_BUILD_CACHE_PROJECT_ID", "GCP_BUILD_CACHE_BUCKET_NAME", "GCP_BUILD_CACHE_CREDENTIALS"])
        fun `uses only the local cache when a remote cache setting is missing`(missingVariable: String) {
            val environment = remoteCacheEnvironment(push = "true") - missingVariable

            val buildResult = gradleRunner.build(":help") {
                environmentVariables += environment
            }

            assertThat(buildResult.output).contains("Build cache: local=true, remote=none")
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = ["false", "yes"])
        fun `reads the remote cache alongside the local cache without push`(push: String?) {
            val buildResult = gradleRunner.build(":help") {
                environmentVariables += remoteCacheEnvironment(push)
            }

            assertThat(buildResult.output).contains(
                "Build cache: local=true, remote=example-project/example-bucket, push=false, credentials=example-credentials",
            )
        }

        @ParameterizedTest
        @ValueSource(strings = ["true", "TRUE"])
        fun `pushes to the remote cache instead of the local cache`(push: String) {
            val buildResult = gradleRunner.build(":help") {
                environmentVariables += remoteCacheEnvironment(push)
            }

            assertThat(buildResult.output).contains(
                "Build cache: local=false, remote=example-project/example-bucket, push=true, credentials=example-credentials",
            )
        }

        @Test
        fun `keeps the local cache disabled when it is disabled before the convention applies`() {
            val initScript = (gradleRunner.root.dir / "disable-local-cache.init.gradle.kts").apply {
                writeText(
                    """
                    beforeSettings {
                        buildCache {
                            local {
                                isEnabled = false
                            }
                        }
                    }
                    """.trimIndent(),
                )
            }

            val buildResult = gradleRunner.build(":help") {
                environmentVariables += remoteCacheEnvironment()
                initScripts.add(initScript)
            }

            assertThat(buildResult.output).contains(
                "Build cache: local=false, remote=example-project/example-bucket, push=false, credentials=example-credentials",
            )
        }

        @Test
        fun `reuses the remote cache configuration from the configuration cache`() {
            gradleRunner.build(":help") {
                environmentVariables += remoteCacheEnvironment(push = "true")
            }

            val buildResult = gradleRunner.build(":help") {
                environmentVariables += remoteCacheEnvironment(push = "true")
            }

            assertThat(buildResult.output).contains("Reusing configuration cache.")
        }

        private fun remoteCacheEnvironment(push: String? = null): Map<String, Any> = buildMap {
            put("GCP_BUILD_CACHE_PROJECT_ID", "example-project")
            put("GCP_BUILD_CACHE_BUCKET_NAME", "example-bucket")
            put("GCP_BUILD_CACHE_CREDENTIALS", credentialsFile)
            if (push != null) {
                put("GCP_BUILD_CACHE_PUSH", push)
            }
        }
    }
}
