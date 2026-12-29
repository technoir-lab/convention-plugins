package io.technoirlab.conventions.jvm

import io.technoirlab.conventions.common.fixtures.targetJvmVersion
import io.technoirlab.conventions.common.fixtures.toolchainVersion
import io.technoirlab.conventions.jvm.api.JvmApplicationExtension
import io.technoirlab.gradle.test.kit.createRootProject
import io.technoirlab.gradle.test.kit.evaluate
import org.assertj.core.api.Assertions.assertThat
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class JvmApplicationConventionPluginTest {
    private lateinit var project: Project

    @BeforeEach
    fun setUp() {
        project = createRootProject("jvm-application-fixture")
    }

    @Test
    fun `applies to a project successfully`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-application")
        project.configure<JvmApplicationExtension> {
            packageName.set("com.example.jvm.application")
            mainClass.set(".MainKt")
        }

        project.evaluate()
    }

    @Test
    fun `targets Java 21 with the JDK 25 toolchain by default`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-application")

        project.evaluate()

        assertThat(project.toolchainVersion()).isEqualTo(25)
        assertThat(project.targetJvmVersion("runtimeElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("compileClasspath")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesApiElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesRuntimeElements")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesCompileClasspath")).isEqualTo(21)
        assertThat(project.targetJvmVersion("testFixturesRuntimeClasspath")).isEqualTo(21)
    }

    @Test
    fun `tests target the toolchain`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-application")

        project.evaluate()

        assertThat(project.targetJvmVersion("testCompileClasspath")).isEqualTo(25)
        assertThat(project.targetJvmVersion("testRuntimeClasspath")).isEqualTo(25)
    }

    @Test
    fun `test fixtures respect a custom minimum Java version`() {
        project.apply(plugin = "io.technoirlab.conventions.jvm-application")
        project.configure<JvmApplicationExtension> {
            minJavaVersion.set(17)
        }

        project.evaluate()

        assertThat(project.toolchainVersion()).isEqualTo(25)
        assertThat(project.targetJvmVersion("testFixturesApiElements")).isEqualTo(17)
        assertThat(project.targetJvmVersion("testFixturesRuntimeElements")).isEqualTo(17)
        assertThat(project.targetJvmVersion("testFixturesCompileClasspath")).isEqualTo(17)
        assertThat(project.targetJvmVersion("testFixturesRuntimeClasspath")).isEqualTo(17)
    }
}
