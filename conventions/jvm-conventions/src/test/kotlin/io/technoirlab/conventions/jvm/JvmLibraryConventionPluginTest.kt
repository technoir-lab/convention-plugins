package io.technoirlab.conventions.jvm

import io.technoirlab.conventions.common.fixtures.targetJvmVersion
import io.technoirlab.conventions.common.fixtures.toolchainVersion
import io.technoirlab.conventions.jvm.api.JvmLibraryExtension
import io.technoirlab.gradle.test.kit.createRootProject
import io.technoirlab.gradle.test.kit.evaluate
import io.technoirlab.gradle.test.kit.subProject
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.extra
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.the
import org.gradle.kotlin.dsl.withType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class JvmLibraryConventionPluginTest {
    private lateinit var project: Project

    @BeforeEach
    fun setUp() {
        val rootProject = createRootProject("jvm-library-fixture") {
            subProject("jvm-library")
        }
        project = rootProject.project(":jvm-library")
    }

    @Test
    fun `applies to a project successfully`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")
        project.configure<JvmLibraryExtension> {
            packageName.set("com.example.jvm.library")
        }

        project.evaluate()
    }

    @Test
    fun `targets Java 21 with the JDK 25 toolchain by default`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")

        project.evaluate()

        assertThat(project.toolchainVersion()).isEqualTo(25)
        assertThat(project.targetJvmVersion("apiElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("runtimeElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("compileClasspath")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesApiElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesRuntimeElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesCompileClasspath")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesRuntimeClasspath")).isEqualTo(21)
    }

    @Test
    fun `tests target the toolchain`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")

        project.evaluate()

        assertThat(project.targetJvmVersion("testCompileClasspath")).isEqualTo(25)
        assertThat(project.targetJvmVersion("testRuntimeClasspath")).isEqualTo(25)
    }

    @Test
    fun `minimum Java version above the default toolchain raises the toolchain`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")
        project.configure<JvmLibraryExtension> {
            minJavaVersion.set(26)
        }

        project.evaluate()

        assertThat(project.toolchainVersion()).isEqualTo(26)
        assertThat(project.targetJvmVersion("apiElements")).isEqualTo(26)
        assertThat(project.targetJvmVersion("testFixturesApiElements")).isEqualTo(26)
        assertThat(project.targetJvmVersion("testFixturesCompileClasspath")).isEqualTo(26)
    }

    @Test
    fun `Java release cannot be changed directly`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")
        val release = project.tasks.named<JavaCompile>("compileJava").get().options.release
        val testFixturesRelease = project.tasks.named<JavaCompile>("compileTestFixturesJava").get().options.release

        assertThatThrownBy { release.set(17) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("cannot be changed any further")
        assertThat(release.get()).isEqualTo(21)
        assertThatThrownBy { testFixturesRelease.set(17) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("cannot be changed any further")
        assertThat(testFixturesRelease.get()).isEqualTo(21)
    }

    @Test
    fun `minimum Java version applies when the common conventions are applied first`() {
        project.apply(plugin = "io.technoirlab.conventions.common")
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")
        project.configure<JvmLibraryExtension> {
            minJavaVersion.set(17)
        }

        project.evaluate()

        assertThat(project.toolchainVersion()).isEqualTo(25)
        assertThat(project.targetJvmVersion("apiElements")).isEqualTo(17)
        assertThat(project.targetJvmVersion("testFixturesApiElements")).isEqualTo(17)
        assertThat(project.targetJvmVersion("testFixturesCompileClasspath")).isEqualTo(17)
    }

    @Test
    fun `publications use custom Maven coordinates`() {
        project.extra["project.groupId"] = "com.example"
        project.extra["project.version"] = "v1"
        project.apply(plugin = "io.technoirlab.conventions.jvm-library")
        project.configure<JvmLibraryExtension> {
            packageName.set("com.example.jvm.library")
        }
        val publications = project.the<PublishingExtension>().publications.withType<MavenPublication>()

        project.evaluate()

        assertThat(publications.map { "${it.groupId}:${it.artifactId}:${it.version}" }).containsExactly("com.example:jvm-library:v1")
    }
}
