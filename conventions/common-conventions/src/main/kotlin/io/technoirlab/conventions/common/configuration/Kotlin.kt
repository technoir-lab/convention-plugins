package io.technoirlab.conventions.common.configuration

import io.technoirlab.conventions.common.KotlinDiagnostics
import io.technoirlab.gradle.dependencies.implementation
import org.gradle.api.HasImplicitReceiver
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinCommonCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode
import org.jetbrains.kotlin.gradle.dsl.abi.BinariesSource
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.samWithReceiver.gradle.SamWithReceiverExtension

fun Project.configureKotlin(
    minJavaVersion: Provider<Int>,
    kotlinConfig: Provider<KotlinConfig> = provider { KotlinConfig.DEFAULT },
    enableAbiValidation: Provider<Boolean> = provider { false },
) {
    val kotlinExtension = extensions.getByType<KotlinProjectExtension>()

    // The compiler disables the checker by default for language versions below 2.5.
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    kotlinExtension.returnValueCheckerMode.convention(ReturnValueCheckerMode.Check)

    when (kotlinExtension) {
        is KotlinAndroidProjectExtension -> kotlinExtension.compilerOptions.configure(kotlinConfig, minJavaVersion)
        is KotlinJvmProjectExtension -> {
            kotlinExtension.compilerOptions.configure(kotlinConfig, minJavaVersion)
            kotlinExtension.target.compilations.configureEach {
                configureJavaCompatibility(compileJavaTaskProvider) { !isTestSourceSet(name) }
            }
        }
    }

    pluginManager.withPlugin("org.jetbrains.kotlin.plugin.sam.with.receiver") {
        configure<SamWithReceiverExtension> {
            annotation(checkNotNull(HasImplicitReceiver::class.qualifiedName))
        }
    }

    afterEvaluate {
        configure<KotlinProjectExtension> {
            coreLibrariesVersion = kotlinConfig.get().coreLibrariesVersion

            if (enableAbiValidation.get()) {
                @OptIn(ExperimentalAbiValidation::class)
                abiValidation {
                    binariesSource.set(BinariesSource.NON_TEST_COMPILATIONS)
                }
            }
        }
    }

    val kotlinLibraries = kotlinConfig.map { KotlinLibraries(it.coreLibrariesVersion) }
    dependencies {
        implementation(kotlinLibraries.map { platform(it.kotlinBom) })
        implementation(kotlinLibraries.map { platform(it.kotlinCoroutinesBom) })
        implementation(kotlinLibraries.map { platform(it.kotlinSerializationBom) })
    }

    configureTestFixtures(kotlinLibraries)
}

internal fun KotlinJvmCompilerOptions.configure(kotlinConfig: Provider<KotlinConfig>, minJavaVersion: Provider<Int>) {
    configure(kotlinConfig)
    configureJvm(minJavaVersion)
}

fun KotlinJvmCompilerOptions.configureJvm(minJavaVersion: Provider<Int>) {
    jvmDefault.set(JvmDefaultMode.NO_COMPATIBILITY)
    jvmTarget.set(minJavaVersion.map { it.toJvmTarget() })
}

/**
 * The Java version that the compiler targets, such as `21`.
 */
val KotlinJvmCompilerOptions.javaVersion: Provider<Int>
    get() = jvmTarget.map { JavaVersion.toVersion(it.target).majorVersion.toInt() }

internal fun Int.toJvmTarget(): JvmTarget = JvmTarget.fromTarget(JavaVersion.toVersion(this).toString())

fun KotlinCommonCompilerOptions.configure(kotlinConfig: Provider<KotlinConfig>) {
    apiVersion.set(kotlinConfig.map { it.apiVersion })
    languageVersion.set(kotlinConfig.map { it.languageVersion })
    extraWarnings.set(true)
    freeCompilerArgs.addAll(
        "-Xconsistent-data-class-copy-visibility",
        "-Xwarning-level=${KotlinDiagnostics.NOTHING_TO_INLINE}:disabled",
    )
}
