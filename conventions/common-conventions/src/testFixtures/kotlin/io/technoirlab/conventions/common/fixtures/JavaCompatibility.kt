package io.technoirlab.conventions.common.fixtures

import org.gradle.api.Project
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.the

/**
 * Returns the Java toolchain version configured on this project.
 */
fun Project.toolchainVersion(): Int = the<JavaPluginExtension>().toolchain.languageVersion.get().asInt()

/**
 * Returns the target JVM version declared by the named configuration, or `null` if it does not declare one.
 */
fun Project.targetJvmVersion(configurationName: String): Int? =
    configurations.getByName(configurationName).attributes.getAttribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE)
