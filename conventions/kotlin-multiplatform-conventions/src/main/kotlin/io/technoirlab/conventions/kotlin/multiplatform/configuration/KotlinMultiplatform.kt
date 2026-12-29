package io.technoirlab.conventions.kotlin.multiplatform.configuration

import io.technoirlab.conventions.common.configuration.KotlinConfig
import io.technoirlab.conventions.common.configuration.KotlinLibraries
import io.technoirlab.conventions.common.configuration.configure
import io.technoirlab.conventions.common.configuration.configureJavaCompatibility
import io.technoirlab.conventions.common.configuration.configureJvm
import io.technoirlab.conventions.kotlin.multiplatform.api.KotlinMultiplatformExtension
import io.technoirlab.core.capitalized
import org.gradle.api.Project
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.invoke
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinNativeTargetConfigurator.Companion.RUN_GROUP
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.targets.js.dsl.KotlinWasmJsTargetDsl
import org.jetbrains.kotlin.gradle.targets.jvm.KotlinJvmTarget
import org.jetbrains.kotlin.konan.target.Family
import org.jetbrains.kotlin.konan.target.HostManager
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension as KmpExtension

internal fun Project.configureKotlinMultiplatform(
    config: KotlinMultiplatformExtension,
    kotlinConfig: Provider<KotlinConfig> = provider { KotlinConfig.DEFAULT },
    executable: Boolean = false,
) {
    configure<KmpExtension> {
        applyDefaultHierarchyTemplate()

        // The compiler disables the checker by default for language versions below 2.5.
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        returnValueCheckerMode.convention(ReturnValueCheckerMode.Check)

        compilerOptions {
            configure(kotlinConfig)
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }

        targets.configureEach {
            when (this) {
                is KotlinJvmTarget -> configureJvmTarget(config.minJavaVersion)
                is KotlinNativeTarget -> configureNativeTarget(executable)
                is KotlinWasmJsTargetDsl -> configureJsTarget(executable)
            }
        }

        sourceSets {
            commonMain.dependencies {
                val kotlinLibraries = kotlinConfig.map { KotlinLibraries(it.coreLibrariesVersion) }
                implementation(kotlinLibraries.map { dependencies.platform(it.kotlinBom) })
                implementation(kotlinLibraries.map { dependencies.platform(it.kotlinCoroutinesBom) })
                implementation(kotlinLibraries.map { dependencies.platform(it.kotlinSerializationBom) })
            }
        }
    }

    pluginManager.withPlugin("com.android.kotlin.multiplatform.library") {
        configureAndroidTarget(config.packageName, config.minJavaVersion)
    }

    afterEvaluate {
        configure<KmpExtension> {
            coreLibrariesVersion = kotlinConfig.get().coreLibrariesVersion

            targets.withType<KotlinNativeTarget>().configureEach {
                configureNativeTargetAfterEvaluate(config.packageName, config.buildFeatures.cinterop)
            }

            if (config.buildFeatures.abiValidation.get()) {
                @OptIn(ExperimentalAbiValidation::class)
                abiValidation()
            }
        }
    }
}

private fun KotlinJvmTarget.configureJvmTarget(minJavaVersion: Provider<Int>) {
    compilerOptions.configureJvm(minJavaVersion)

    compilations.configureEach {
        val javaVersion = configureJavaCompatibility(compileJavaTaskProvider) { name == KotlinCompilation.MAIN_COMPILATION_NAME }
        // The Kotlin Gradle plugin doesn't declare the version (https://youtrack.jetbrains.com/issue/KT-36942), so consumers on an older
        // Java version would resolve the library and fail with UnsupportedClassVersionError at runtime.
        attributes.attributeProvider(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, javaVersion)
    }
}

private fun KotlinNativeTarget.configureNativeTarget(executable: Boolean) {
    if (executable) {
        registerApplicationBinaries()
    }

    binaries.configureEach {
        if (buildType == NativeBuildType.DEBUG) {
            linkTaskProvider.configure {
                toolOptions.freeCompilerArgs.add("-ea")
            }
        }
        if (konanTarget.family == Family.ANDROID) {
            linkerOpts("-Wl,-z,max-page-size=16384", "-Wl,-z,common-page-size=16384")
        }
        if (this is Executable && HostManager.hostOrNull == konanTarget) {
            val executableName = name
            project.tasks.register("run${executableName.capitalized()}") {
                group = RUN_GROUP
                description = "Executes Kotlin/Native executable $executableName for target ${target.name}"
                dependsOn(runTaskName!!)
            }
        }
    }
}

private fun KotlinNativeTarget.configureNativeTargetAfterEvaluate(packageName: Provider<String>, enableCInterop: Property<Boolean>) {
    if (enableCInterop.get()) {
        compilations.named(KotlinCompilation.MAIN_COMPILATION_NAME) {
            cinterops.register(project.name) {
                packageName(packageName.get())
                includeDirs(project.layout.projectDirectory.dir("src/nativeInterop/cinterop"))
            }
        }
    }

    if (konanTarget.family.isDesktop) {
        for (buildType in listOf(NativeBuildType.DEBUG, NativeBuildType.RELEASE)) {
            binaries.findExecutable(buildType)?.apply {
                if (entryPoint == null && packageName.isPresent) {
                    entryPoint = "${packageName.get()}.main"
                }
            }
        }
    }
}

private fun KotlinNativeTarget.registerApplicationBinaries() {
    if (konanTarget.family == Family.ANDROID) {
        binaries.sharedLib()
    }
    if (konanTarget.family.isAppleFamily) {
        // Static framework for embedding
        binaries.framework(namePrefix = "static") {
            isStatic = true
            baseName = project.name
        }
    }
    if (konanTarget.family.isDesktop) {
        binaries.executable()
    }
}

private val Family.isDesktop: Boolean
    get() = this == Family.LINUX || this == Family.OSX || this == Family.MINGW

private fun KotlinWasmJsTargetDsl.configureJsTarget(executable: Boolean) {
    if (executable) {
        binaries.executable()
    }
}
