package io.technoirlab.conventions.kotlin.multiplatform.configuration

import io.technoirlab.gradle.localGradleProperty
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.KotlinPublicationFormat
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension as KmpExtension

private const val PUBLICATION_FORMAT_PROPERTY = "kotlin.publicationFormat"

/**
 * Publishes platform artifacts, except JVM and Android ones, as a single Kotlin Archive (`.kar`).
 * The Kotlin Gradle plugin derives its default from the `kotlin.publicationFormat` property, so an explicit value is kept.
 */
@OptIn(ExperimentalKotlinGradlePluginApi::class)
internal fun Project.configureKotlinArchivePublication() {
    if (localGradleProperty(PUBLICATION_FORMAT_PROPERTY).isPresent) return

    configure<KmpExtension> {
        publishing.publicationFormat.convention(KotlinPublicationFormat.KOTLIN_ARCHIVE)
    }
}
