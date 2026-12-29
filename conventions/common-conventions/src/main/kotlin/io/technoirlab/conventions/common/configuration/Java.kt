package io.technoirlab.conventions.common.configuration

import io.technoirlab.gradle.setDisallowChanges
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.compile.CompileOptions
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.the
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

internal fun Project.configureJava(minJavaVersion: Provider<Int>) {
    pluginManager.withPlugin("java-base") {
        configure<JavaPluginExtension> {
            toolchain {
                languageVersion.set(minJavaVersion.map { JavaLanguageVersion.of(maxOf(it, JDK_VERSION)) })
            }
        }
    }
}

/**
 * Compiles Kotlin and Java code of this compilation for the same Java version, and makes only the JDK API of that version available.
 *
 * Production code and test fixtures target the project's minimum Java version. Other code, such as tests, targets the version of the
 * toolchain, which also runs it, so that it can use libraries that need a newer Java version. A `jvmTarget` set for the compilation or
 * its task takes precedence.
 *
 * @param targetsMinJavaVersion whether the compilation targets the project's minimum Java version rather than the toolchain. Called when
 * the Kotlin compile task is configured, because a test suite creates its source set before it's registered.
 * @return the targeted Java version
 */
fun KotlinCompilation<*>.configureJavaCompatibility(
    compileJavaTaskProvider: TaskProvider<out JavaCompile>?,
    targetsMinJavaVersion: () -> Boolean,
): Provider<Int> {
    val toolchainVersion = project.the<JavaPluginExtension>().toolchain.languageVersion.map { it.asInt() }

    compileTaskProvider.configure {
        val options = (this as KotlinJvmCompile).compilerOptions
        if (!targetsMinJavaVersion()) {
            options.jvmTarget.convention(toolchainVersion.map { it.toJvmTarget() })
        }
        // Otherwise, code could use newer JDK API from the toolchain and fail at runtime.
        options.freeCompilerArgs.add(options.jvmTarget.map { "-Xjdk-release=${it.target}" })
    }

    val javaVersion = compileTaskProvider.flatMap { (it as KotlinJvmCompile).compilerOptions.javaVersion }
    compileJavaTaskProvider?.configure {
        // The release option prevents code from using JDK internals with options such as --add-exports. It can be omitted
        // if the toolchain has the same version, because the compiler targets that version by default.
        val release = javaVersion.zip(toolchainVersion) { version, toolchain ->
            version.takeUnless { it == toolchain && options.usesJdkInternals }
        }
        options.release.setDisallowChanges(release)
    }
    return javaVersion
}

private val CompileOptions.usesJdkInternals: Boolean
    get() = compilerArgs.any { it.startsWith("--add-exports") || it.startsWith("--add-reads") }

internal const val DEFAULT_MIN_JAVA_VERSION = 21
internal const val JDK_VERSION = 25
