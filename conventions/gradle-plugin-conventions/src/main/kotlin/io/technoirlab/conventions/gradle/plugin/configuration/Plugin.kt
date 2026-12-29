package io.technoirlab.conventions.gradle.plugin.configuration

import io.technoirlab.conventions.common.configuration.KotlinConfig
import io.technoirlab.conventions.common.configuration.configureTestSuite
import io.technoirlab.conventions.gradle.plugin.api.GradlePluginExtension
import io.technoirlab.conventions.gradle.plugin.apiOf
import io.technoirlab.gradle.Environment
import io.technoirlab.gradle.dependencies.api
import io.technoirlab.gradle.dependencies.compileOnly
import io.technoirlab.gradle.dependencies.testFixturesCompileOnly
import io.technoirlab.gradle.dependencies.testImplementation
import io.technoirlab.gradle.setDisallowChanges
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.plugins.JavaPlugin
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.plugins.jvm.JvmTestSuite
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.gradleKotlinDsl
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.project
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.the
import org.gradle.kotlin.dsl.withType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.gradle.plugin.devel.GradlePluginDevelopmentExtension
import org.gradle.plugin.devel.tasks.ValidatePlugins
import org.gradle.process.CommandLineArgumentProvider
import org.gradle.testing.base.TestingExtension
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.tasks.BaseKotlinCompile

@Suppress("UnstableApiUsage")
internal fun Project.configurePlugin(config: GradlePluginExtension, environment: Environment, apiKotlinConfig: Provider<KotlinConfig>) {
    configurations.dependencyScope("${FUNCTIONAL_TEST_VARIANT_NAME}PublishOnly")

    configureApiVariant(API_VARIANT_NAME, apiKotlinConfig)

    val projectVersion = provider { version.toString() }
    tasks.named<Jar>(JavaPlugin.JAR_TASK_NAME) {
        manifest.attributes(mapOf("Implementation-Version" to projectVersion))
    }

    configure<TestingExtension> {
        val functionalTestSuite = suites.register<JvmTestSuite>(FUNCTIONAL_TEST_VARIANT_NAME) {
            configureTestSuite {
                configureFunctionalTestTask(config)
            }
            dependencies {
                implementation.add(project())
                implementation.add(gradleTestKit())
            }
        }

        tasks.named(LifecycleBasePlugin.BUILD_TASK_NAME).configure {
            dependsOn(functionalTestSuite)
        }

        configure<GradlePluginDevelopmentExtension> {
            website.setDisallowChanges(config.metadata.url)
            vcsUrl.setDisallowChanges(environment.vcsUrl)

            plugins.configureEach {
                displayName = config.metadata.name.orNull
                description = config.metadata.description.orNull
            }

            testSourceSet(functionalTestSuite.get().sources)
        }
    }

    configure<KotlinJvmExtension> {
        val mainCompilation = target.compilations.named(KotlinCompilation.MAIN_COMPILATION_NAME)
        target.compilations.named(FUNCTIONAL_TEST_VARIANT_NAME) {
            compileTaskProvider.configure {
                (this as BaseKotlinCompile).friendPaths.from(mainCompilation.map { it.output.classesDirs })
            }
        }
    }

    // Functional tests run the published plugin in separate builds, so instrumenting their own JVM measures none of it,
    // and coverage reports would otherwise run them like every other instrumented test task.
    configure<KoverProjectExtension> {
        currentProject {
            instrumentation {
                disabledForTestTasks.add(FUNCTIONAL_TEST_VARIANT_NAME)
            }
        }
    }

    tasks.withType<ValidatePlugins>().configureEach {
        enableStricterValidation.set(true)
    }

    dependencies {
        compileOnly(gradleKotlinDsl())
        testFixturesCompileOnly(gradleKotlinDsl())
        testImplementation(gradleKotlinDsl())
    }
}

private fun Project.configureApiVariant(variantName: String, kotlinConfig: Provider<KotlinConfig>) {
    configure<JavaPluginExtension> {
        val apiSourceSet = sourceSets.create(variantName)

        registerFeature(variantName) {
            withSourcesJar()
            usingSourceSet(apiSourceSet)
        }

        if (pluginManager.hasPlugin("org.jetbrains.dokka")) {
            configure<DokkaExtension> {
                dokkaSourceSets.named("main") {
                    sourceRoots.from(apiSourceSet.allSource.sourceDirectories)
                    classpath.from(apiSourceSet.compileClasspath)
                }
            }
        }
    }

    configure<KotlinJvmExtension> {
        target.compilations.named(variantName) {
            compileTaskProvider.configure {
                compilerOptions {
                    apiVersion.set(kotlinConfig.map { it.apiVersion })
                    languageVersion.set(kotlinConfig.map { it.languageVersion })
                }
            }
        }
    }

    // The feature is shipped alongside main, so coverage reports measure it too.
    configure<KoverProjectExtension> {
        currentProject {
            sources {
                includedSourceSets.add(variantName)
            }
        }
    }

    dependencies {
        "${variantName}Implementation"(gradleApi())
        api(apiOf(project(path, configuration = null)))
    }
}

private fun Test.configureFunctionalTestTask(config: GradlePluginExtension) {
    val plugins = project.the<GradlePluginDevelopmentExtension>().plugins
    jvmArgumentProviders.add(
        GradleTestKitPropertiesArgumentProvider(
            pluginIds = project.provider { plugins.map { it.id } },
            pluginVersion = project.provider { "${project.version}" },
            minGradleVersion = config.minGradleVersion,
        ),
    )
    dependsOn(project.tasks.named("publishToMavenLocal"))

    DEPENDENCY_CONFIGURATIONS.forEach { configurationName ->
        project.configurations.named(configurationName).configure {
            dependencies.withType<ProjectDependency>().configureEach {
                dependsOn("$path:publishToMavenLocal")
            }
        }
    }
}

private class GradleTestKitPropertiesArgumentProvider(
    @get:Input val pluginIds: Provider<List<String>>,
    @get:Input val pluginVersion: Provider<String>,
    @get:Input val minGradleVersion: Provider<String>,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf(
        "-D${GradleTestKitProperties.PLUGIN_IDS}=${pluginIds.get().joinToString(",")}",
        "-D${GradleTestKitProperties.PLUGIN_VERSION}=${pluginVersion.get()}",
        "-D${GradleTestKitProperties.MIN_GRADLE_VERSION}=${minGradleVersion.get()}",
    )
}

internal const val API_VARIANT_NAME = "api"
private const val FUNCTIONAL_TEST_VARIANT_NAME = "functionalTest"
private val DEPENDENCY_CONFIGURATIONS = listOf(
    "implementation",
    "api",
    "runtimeOnly",
    "${API_VARIANT_NAME}Api",
    "${API_VARIANT_NAME}Implementation",
    "${FUNCTIONAL_TEST_VARIANT_NAME}PublishOnly",
)
