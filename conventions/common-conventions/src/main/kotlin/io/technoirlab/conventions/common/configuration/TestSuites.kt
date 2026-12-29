@file:Suppress("UnstableApiUsage")

package io.technoirlab.conventions.common.configuration

import io.technoirlab.conventions.common.BuildConfig
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.plugins.jvm.JvmTestSuite
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.the
import org.gradle.kotlin.dsl.withType
import org.gradle.testing.base.TestingExtension

internal fun Project.configureTestSuites() {
    pluginManager.withPlugin("jvm-test-suite") {
        configure<TestingExtension> {
            suites.named { it == DEFAULT_TEST_SUITE }.withType<JvmTestSuite>().configureEach {
                configureTestSuite {}
            }
        }
    }
}

fun JvmTestSuite.configureTestSuite(testTaskConfiguration: Action<Test>) {
    useJUnitJupiter(BuildConfig.JUNIT_VERSION)

    dependencies {
        runtimeOnly.add("org.jetbrains.kotlin:kotlin-reflect")
        runtimeOnly.add("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    }

    targets.configureEach {
        testTask.configure(testTaskConfiguration)
    }
}

/**
 * Whether the source set belongs to a test suite.
 */
internal fun Project.isTestSuite(name: String): Boolean = name in the<TestingExtension>().suites.names

private const val DEFAULT_TEST_SUITE = "test"
