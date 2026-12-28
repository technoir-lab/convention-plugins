package io.technoirlab.conventions.android

import io.technoirlab.conventions.common.CommonConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply

/**
 * Common conventions for Android projects.
 */
class AndroidCommonConventionPlugin : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply(CommonConventionPlugin::class)
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    }
}
