@file:OptIn(ExperimentalKotlinGradlePluginApi::class)

package io.technoirlab.conventions.kotlin.multiplatform

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import io.technoirlab.conventions.android.api.AndroidCommonExtension.Companion.DEFAULT_COMPILE_SDK
import io.technoirlab.conventions.android.api.AndroidCommonExtension.Companion.DEFAULT_MIN_SDK
import io.technoirlab.conventions.kotlin.multiplatform.api.KotlinMultiplatformLibraryExtension
import io.technoirlab.gradle.test.kit.createRootProject
import io.technoirlab.gradle.test.kit.evaluate
import io.technoirlab.gradle.test.kit.subProject
import org.assertj.core.api.Assertions.assertThat
import org.gradle.api.Project
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.extra
import org.gradle.kotlin.dsl.the
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPublicationFormat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class KotlinMultiplatformLibraryConventionPluginTest {
    private lateinit var project: Project

    @BeforeEach
    fun setUp() {
        val rootProject = createRootProject("kmp-library-fixture") {
            subProject("kmp-library")
        }
        project = rootProject.project(":kmp-library")
    }

    @Test
    fun `applies to a project successfully`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.configure<KotlinMultiplatformLibraryExtension> {
            packageName.set("com.example.kmp.library")
        }

        project.evaluate()
    }

    @Test
    fun `Android target defaults`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.apply(plugin = "com.android.kotlin.multiplatform.library")
        project.configure<KotlinMultiplatformLibraryExtension> {
            packageName.set("com.example.kmp.library")
        }
        val androidTarget = project.androidTarget()

        project.evaluate()

        assertThat(androidTarget.namespace).isEqualTo("com.example.kmp.library")
        assertThat(androidTarget.compileSdk).isEqualTo(DEFAULT_COMPILE_SDK)
        assertThat(androidTarget.minSdk).isEqualTo(DEFAULT_MIN_SDK)
        assertThat(androidTarget.lint.targetSdk).isEqualTo(DEFAULT_COMPILE_SDK)
        assertThat(androidTarget.compilerOptions.jvmDefault.orNull).isEqualTo(JvmDefaultMode.NO_COMPATIBILITY)
    }

    @Test
    fun `explicit Android SDK levels are preserved`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.apply(plugin = "com.android.kotlin.multiplatform.library")
        val androidTarget = project.androidTarget().apply {
            compileSdk = 36
            minSdk = 30
            lint.targetSdk = 35
        }

        project.evaluate()

        assertThat(androidTarget.compileSdk).isEqualTo(36)
        assertThat(androidTarget.minSdk).isEqualTo(30)
        assertThat(androidTarget.lint.targetSdk).isEqualTo(35)
    }

    @Test
    fun `JVM target declares Java 21 by default`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().jvm()

        project.evaluate()

        assertThat(project.targetJvmVersion("jvmApiElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("jvmRuntimeElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("jvmCompileClasspath")).isEqualTo(21)
        assertThat(project.targetJvmVersion("jvmRuntimeClasspath")).isEqualTo(21)
    }

    @Test
    fun `JVM target declares a custom minimum Java version`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().jvm()
        project.configure<KotlinMultiplatformLibraryExtension> {
            minJavaVersion.set(25)
        }

        project.evaluate()

        assertThat(project.targetJvmVersion("jvmApiElements")).isEqualTo(25)
        assertThat(project.targetJvmVersion("jvmRuntimeClasspath")).isEqualTo(25)
    }

    @Test
    fun `JVM target declares the Java version of a custom bytecode target`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().jvm {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_25)
        }

        project.evaluate()

        assertThat(project.targetJvmVersion("jvmApiElements")).isEqualTo(25)
        assertThat(project.targetJvmVersion("jvmRuntimeElements")).isEqualTo(25)
    }

    @Test
    fun `JVM target declares the Java version of its bytecode regardless of target attributes`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().jvm {
            attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17)
        }

        project.evaluate()

        assertThat(project.targetJvmVersion("jvmApiElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("jvmRuntimeElements")).isEqualTo(21)
    }

    @Test
    fun `Android target declares the minimum Java version`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.apply(plugin = "com.android.kotlin.multiplatform.library")
        project.configure<KotlinMultiplatformLibraryExtension> {
            minJavaVersion.set(25)
        }

        project.evaluate()

        assertThat(project.targetJvmVersion("androidApiElements")).isEqualTo(25)
        assertThat(project.targetJvmVersion("androidRuntimeElements")).isEqualTo(25)
    }

    @Test
    fun `JVM compilations declare their own Java versions`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().jvm {
            compilations.named("main") {
                compileTaskProvider.configure {
                    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }

        project.evaluate()

        assertThat(project.targetJvmVersion("jvmRuntimeElements")).isEqualTo(17)
        assertThat(project.targetJvmVersion("jvmRuntimeClasspath")).isEqualTo(17)
        assertThat(project.targetJvmVersion("jvmTestRuntimeClasspath")).isEqualTo(25)
    }

    @Test
    fun `publications use custom Maven coordinates`() {
        project.extra["project.groupId"] = "com.example.kmp"
        project.extra["project.version"] = "v1"
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.configure<KotlinMultiplatformLibraryExtension> {
            packageName.set("com.example.kmp.library")
        }
        project.the<KotlinMultiplatformExtension>().jvm()
        val publications = project.the<PublishingExtension>().publications.withType<MavenPublication>()

        project.evaluate()

        assertThat(publications.map { "${it.groupId}:${it.artifactId}:${it.version}" }).containsExactlyInAnyOrder(
            "com.example.kmp:kmp-library:v1",
            "com.example.kmp:kmp-library-jvm:v1",
        )
    }

    @Test
    fun `native targets are published in a Kotlin archive`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().apply {
            jvm()
            linuxX64()
        }
        val publications = project.the<PublishingExtension>().publications.withType<MavenPublication>()

        project.evaluate()

        assertThat(project.publicationFormat()).isEqualTo(KotlinPublicationFormat.KOTLIN_ARCHIVE)
        assertThat(publications.map { it.artifactId }).containsExactlyInAnyOrder("kmp-library", "kmp-library-jvm")
    }

    @Test
    fun `publication format Gradle property takes precedence`() {
        project.extra["kotlin.publicationFormat"] = "LEGACY_MULTIPLE_PUBLICATIONS"
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")

        project.evaluate()

        assertThat(project.publicationFormat()).isEqualTo(KotlinPublicationFormat.LEGACY_MULTIPLE_PUBLICATIONS)
    }

    @Test
    fun `explicit publication format is preserved`() {
        project.apply(plugin = "io.technoirlab.conventions.kotlin-multiplatform-library")
        project.the<KotlinMultiplatformExtension>().publishing {
            publicationFormat.set(KotlinPublicationFormat.LEGACY_MULTIPLE_PUBLICATIONS)
        }

        project.evaluate()

        assertThat(project.publicationFormat()).isEqualTo(KotlinPublicationFormat.LEGACY_MULTIPLE_PUBLICATIONS)
    }

    private fun Project.publicationFormat(): KotlinPublicationFormat =
        the<KotlinMultiplatformExtension>().publishing.publicationFormat.get()

    private fun Project.targetJvmVersion(configurationName: String): Int? =
        configurations.getByName(configurationName).attributes.getAttribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE)

    private fun Project.androidTarget(): KotlinMultiplatformAndroidLibraryTarget =
        the<KotlinMultiplatformExtension>().targets.withType<KotlinMultiplatformAndroidLibraryTarget>().single()
}
