package io.technoirlab.conventions.common.configuration

import com.android.Version
import io.technoirlab.conventions.common.BuildConfig
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.EnvSpec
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

internal fun Project.configureDependencyResolution() {
    configurations.configureEach {
        resolutionStrategy {
            failOnChangingVersions()
            failOnDynamicVersions()

            eachDependency {
                if (requested.version.isNullOrEmpty()) {
                    when (requested.group) {
                        BuildConfig.GROUP_ID -> useVersion(BuildConfig.VERSION)
                        "com.android.tools.lint" -> useVersion(Version.ANDROID_TOOLS_BASE_VERSION)
                    }
                }
            }
        }
    }

    configureKotlinToolRepositories()
}

// The Kotlin Gradle plugin adds Ivy repositories to projects when downloadBaseUrl is set, which FAIL_ON_PROJECT_REPOS rejects.
// Unset the default URLs so the setup tasks resolve from the repositories declared in the settings convention.
// Remove once https://youtrack.jetbrains.com/issue/KT-91886 is fixed.
private fun Project.configureKotlinToolRepositories() {
    disableKotlinToolRepository<NodeJsPlugin, NodeJsEnvSpec>()
    disableKotlinToolRepository<WasmNodeJsPlugin, WasmNodeJsEnvSpec>()
    disableKotlinToolRepository<YarnPlugin, YarnRootEnvSpec>()
    disableKotlinToolRepository<WasmYarnPlugin, WasmYarnRootEnvSpec>()
    disableKotlinToolRepository<BinaryenPlugin, BinaryenEnvSpec>()
    @OptIn(ExperimentalWasmDsl::class)
    disableKotlinToolRepository<D8Plugin, D8EnvSpec>()
    @OptIn(ExperimentalWasmDsl::class)
    disableKotlinToolRepository<WasmtimePlugin, WasmtimeEnvSpec>()
}

private inline fun <reified P : Plugin<*>, reified S : EnvSpec<*>> Project.disableKotlinToolRepository() {
    plugins.withType<P>().configureEach {
        extensions.configure<S> {
            downloadBaseUrl.unset()
            downloadBaseUrl.unsetConvention()
        }
    }
}
