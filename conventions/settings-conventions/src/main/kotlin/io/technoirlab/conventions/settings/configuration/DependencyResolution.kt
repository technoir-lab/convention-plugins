package io.technoirlab.conventions.settings.configuration

import io.technoirlab.gradle.Environment
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.artifacts.repositories.ArtifactRepository
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode
import org.gradle.api.initialization.resolve.RulesMode
import org.gradle.kotlin.dsl.extra

@Suppress("UnstableApiUsage")
internal fun Settings.configureDependencyResolution(environment: Environment) {
    dependencyResolutionManagement {
        repositoriesMode.convention(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
        rulesMode.convention(RulesMode.FAIL_ON_PROJECT_RULES)

        repositories {
            if (!environment.isCi) {
                mavenLocal { excludeKotlinTools() }
            }
            mavenCentral { excludeKotlinTools() }
            google { excludeKotlinTools() }
            gradlePluginPortal { excludeKotlinTools() }
            kotlinTools()
        }
    }

    val hasKotlinToolRepositories = dependencyResolutionManagement.repositoriesMode
        .map { it != RepositoriesMode.PREFER_PROJECT }
    gradle.lifecycle.beforeProject {
        extra[KOTLIN_TOOL_REPOSITORIES_EXTRA] = hasKotlinToolRepositories
    }
}

private fun ArtifactRepository.excludeKotlinTools() {
    content {
        KOTLIN_TOOL_REPOSITORIES.forEach { excludeModule(it.group, it.module) }
    }
}

/**
 * Declares the repositories from which the Kotlin Gradle plugin downloads tools for JS and Wasm targets.
 *
 * The common convention unsets `downloadBaseUrl` on the corresponding tool specs so the plugin resolves tools from these repositories
 * without adding per-project repositories. URLs, modules, and patterns must match those of the plugin's setup tasks.
 */
private fun RepositoryHandler.kotlinTools() {
    KOTLIN_TOOL_REPOSITORIES.forEach { tool ->
        ivy {
            name = tool.name
            setUrl(tool.url)
            patternLayout {
                artifact(tool.artifactPattern)
            }
            metadataSources {
                artifact()
            }
            content {
                includeModule(tool.group, tool.module)
            }
        }
    }
}

private data class KotlinToolRepository(
    val name: String,
    val url: String,
    val group: String,
    val module: String,
    val artifactPattern: String,
)

private const val KOTLIN_TOOL_REPOSITORIES_EXTRA = "io.technoirlab.conventions.settings.kotlinToolRepositories"

private val KOTLIN_TOOL_REPOSITORIES = listOf(
    KotlinToolRepository(
        name = "Node.js",
        url = "https://nodejs.org/dist",
        group = "org.nodejs",
        module = "node",
        artifactPattern = "v[revision]/[artifact](-v[revision]-[classifier]).[ext]",
    ),
    KotlinToolRepository(
        name = "Yarn",
        url = "https://github.com/yarnpkg/yarn/releases/download",
        group = "com.yarnpkg",
        module = "yarn",
        artifactPattern = "v[revision]/[artifact](-v[revision]).[ext]",
    ),
    KotlinToolRepository(
        name = "Binaryen",
        url = "https://github.com/WebAssembly/binaryen/releases/download",
        group = "com.github.webassembly",
        module = "binaryen",
        artifactPattern = "version_[revision]/binaryen-version_[revision]-[classifier].[ext]",
    ),
    KotlinToolRepository(
        name = "D8",
        url = "https://storage.googleapis.com/chromium-v8/official/canary",
        group = "google.d8",
        module = "v8",
        artifactPattern = "[artifact]-[revision].[ext]",
    ),
    KotlinToolRepository(
        name = "Wasmtime",
        url = "https://github.com/bytecodealliance/wasmtime/releases/download",
        group = "bytecodealliance.wasmtime",
        module = "wasmtime",
        artifactPattern = "v[revision]/[artifact]-v[revision]-[classifier].[ext]",
    ),
)
