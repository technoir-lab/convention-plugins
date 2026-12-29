package io.technoirlab.conventions.common

import io.technoirlab.conventions.common.configuration.KOTLIN_TOOL_REPOSITORIES_EXTRA
import io.technoirlab.gradle.test.kit.createRootProject
import io.technoirlab.gradle.test.kit.evaluate
import io.technoirlab.gradle.test.kit.subProject
import org.assertj.core.api.Assertions.assertThat
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.extra
import org.gradle.kotlin.dsl.the
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.d8.D8EnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.d8.D8Plugin
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.wasmtime.WasmtimeEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.wasmtime.WasmtimePlugin
import org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnRootEnvSpec
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource

class CommonConventionPluginTest {
    private lateinit var project: Project

    @BeforeEach
    fun setUp() {
        project = createRootProject("common-fixture") {
            subProject("library1")
            subProject("library2")
        }
    }

    @Test
    fun `applies to a project successfully`() {
        project.apply(plugin = "io.technoirlab.conventions.common")

        project.evaluate()
    }

    @Test
    fun `assigns group and version from project properties`() {
        project.allprojects.forEach { it.setGradleProperties(groupId = "com.example", version = "1.0.0") }
        project.project(":library2").setGradleProperties(groupId = "com.example2", version = "2.0.0")
        project.allprojects.forEach { it.apply(plugin = "io.technoirlab.conventions.common") }

        project.allprojects.forEach { it.evaluate() }

        val coordinates = project.allprojects.associate { it.path to "${it.group}:${it.version}" }
        assertThat(coordinates).containsExactlyInAnyOrderEntriesOf(
            mapOf(
                ":" to "com.example.root:1.0.0",
                ":library1" to "com.example:1.0.0",
                ":library2" to "com.example2:2.0.0",
            ),
        )
    }

    @Test
    @OptIn(ExperimentalWasmDsl::class)
    fun `unsets downloadBaseUrl for JS and Wasm tool plugins when settings supplies tool repositories`() {
        project.extra[KOTLIN_TOOL_REPOSITORIES_EXTRA] = project.provider { true }
        project.apply(plugin = "io.technoirlab.conventions.common")

        project.apply<NodeJsPlugin>()
        project.apply<WasmNodeJsPlugin>()
        project.apply<YarnPlugin>()
        project.apply<WasmYarnPlugin>()
        project.apply<BinaryenPlugin>()
        project.apply<D8Plugin>()
        project.apply<WasmtimePlugin>()

        val specs = listOf(
            project.the<NodeJsEnvSpec>(),
            project.the<WasmNodeJsEnvSpec>(),
            project.the<YarnRootEnvSpec>(),
            project.the<WasmYarnRootEnvSpec>(),
            project.the<BinaryenEnvSpec>(),
            project.the<D8EnvSpec>(),
            project.the<WasmtimeEnvSpec>(),
        )
        assertThat(specs).allSatisfy { spec ->
            assertThat(spec.downloadBaseUrl.isPresent).isFalse()
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = [false])
    fun `keeps downloadBaseUrl when settings does not supply tool repositories`(hasSettingsToolRepositories: Boolean?) {
        if (hasSettingsToolRepositories != null) {
            project.extra[KOTLIN_TOOL_REPOSITORIES_EXTRA] = project.provider { hasSettingsToolRepositories }
        }
        project.apply(plugin = "io.technoirlab.conventions.common")

        project.apply<NodeJsPlugin>()

        val isPresent = project.the<NodeJsEnvSpec>().downloadBaseUrl.isPresent
        assertThat(isPresent).isTrue()
    }

    // Gradle exposes gradle.properties entries to each project as extra properties.
    private fun Project.setGradleProperties(groupId: String, version: String) {
        extra["project.groupId"] = groupId
        extra["project.version"] = version
    }
}
