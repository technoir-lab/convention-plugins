package io.technoirlab.conventions.kotlin.multiplatform.configuration

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import io.technoirlab.conventions.android.api.AndroidCommonExtension.Companion.DEFAULT_COMPILE_SDK
import io.technoirlab.conventions.android.api.AndroidCommonExtension.Companion.DEFAULT_MIN_SDK
import io.technoirlab.conventions.common.configuration.configureJvm
import io.technoirlab.conventions.common.configuration.javaVersion
import org.gradle.api.Project
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal fun Project.configureAndroidTarget(packageName: Provider<String>, minJavaVersion: Provider<Int>) {
    configure<KotlinMultiplatformExtension> {
        targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
            compilerOptions.configureJvm(minJavaVersion)
            declareTargetJvmVersion()
        }
    }

    configure<KotlinMultiplatformAndroidComponentsExtension> {
        finalizeDsl { android ->
            android.namespace = packageName.get()
            android.applySdkDefaults()
        }
    }
}

/**
 * Declares the Java version of the Android variants. Otherwise, if a Java project targets an older version than the library, Gradle
 * rejects the JVM variants, but then fails to choose between the Android ones instead of reporting the incompatible version.
 *
 * The Android Gradle Plugin doesn't copy attributes of compilations to these configurations.
 */
private fun KotlinMultiplatformAndroidLibraryTarget.declareTargetJvmVersion() {
    val outgoingConfigurations = setOf(apiElementsConfigurationName, runtimeElementsConfigurationName)
    project.configurations.named { it in outgoingConfigurations }.configureEach {
        attributes.attributeProvider(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, compilerOptions.javaVersion)
    }
}

private fun KotlinMultiplatformAndroidLibraryExtension.applySdkDefaults() {
    if (compileSdk == null && compileSdkPreview == null) {
        compileSdk = DEFAULT_COMPILE_SDK
    }
    if (minSdk == null && minSdkPreview == null) {
        minSdk = DEFAULT_MIN_SDK
    }
    if (lint.targetSdk == null && lint.targetSdkPreview == null) {
        lint.targetSdk = compileSdk
    }
}
