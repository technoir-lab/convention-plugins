package io.technoirlab.conventions.android

import io.technoirlab.conventions.android.api.AndroidApplicationExtension
import io.technoirlab.conventions.android.configuration.configureAndroidApplication
import io.technoirlab.conventions.android.configuration.configureBuildConfig
import io.technoirlab.conventions.android.configuration.configureKotlinParcelize
import io.technoirlab.conventions.android.configuration.configureUnitTests
import io.technoirlab.conventions.android.internal.AndroidApplicationExtensionImpl
import io.technoirlab.conventions.common.configuration.configureKotlin
import io.technoirlab.conventions.common.configuration.configureKotlinSerialization
import io.technoirlab.conventions.common.configuration.configureRedacted
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.create

/**
 * Conventions for Android application projects.
 *
 * DSL: [AndroidApplicationExtension]
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        val config = extensions.create(
            publicType = AndroidApplicationExtension::class,
            name = AndroidApplicationExtension.NAME,
            instanceType = AndroidApplicationExtensionImpl::class,
            project,
        ) as AndroidApplicationExtensionImpl
        config.initDefaults()

        pluginManager.apply("com.android.application")
        pluginManager.apply(AndroidCommonConventionPlugin::class)
        pluginManager.apply("org.jetbrains.kotlinx.kover")

        configureKotlin(config.minJavaVersion)

        configureAndroidApplication(config) { androidExtension ->
            configureUnitTests(androidExtension)
            configureBuildConfig(androidExtension, config.buildFeatures.buildConfig)
            configureKotlinParcelize(config.buildFeatures.parcelize)
            configureKotlinSerialization(config.buildFeatures.serialization)
            configureRedacted(config.buildFeatures.redacted)
        }
    }
}
