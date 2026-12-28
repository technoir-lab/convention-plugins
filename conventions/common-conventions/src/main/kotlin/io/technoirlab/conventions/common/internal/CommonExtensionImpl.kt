package io.technoirlab.conventions.common.internal

import io.technoirlab.conventions.common.api.CommonExtension
import io.technoirlab.conventions.common.configuration.DEFAULT_MIN_JAVA_VERSION
import org.gradle.api.Project
import org.gradle.api.tasks.Nested

abstract class CommonExtensionImpl(protected val project: Project) : CommonExtension {
    @get:Nested
    abstract override val buildFeatures: CommonBuildFeaturesImpl

    open fun initDefaults() {
        packageName.convention(project.name.replace('-', '.').replace('_', '.'))
        minJavaVersion.convention(DEFAULT_MIN_JAVA_VERSION)
        buildFeatures.initDefaults()
    }
}
