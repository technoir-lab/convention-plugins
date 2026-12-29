plugins {
    id("io.technoirlab.conventions.gradle-plugin")
}

gradlePluginConfig {
    packageName = "io.technoirlab.conventions.common"

    buildFeatures {
        buildConfig {
            buildConfigField("GROUP_ID", provider { "$group" })
            buildConfigField("VERSION", provider { "$version" })
            buildConfigField("JUNIT_VERSION", libs.versions.junit)
            buildConfigField("KOTLIN_VERSION", libs.versions.kotlin)
            buildConfigField("KOTLINX_COROUTINES_VERSION", libs.versions.kotlinx.coroutines)
            buildConfigField("KOTLINX_SERIALIZATION_VERSION", libs.versions.kotlinx.serialization)
            buildConfigField("KTLINT_VERSION", libs.versions.ktlint.core)
        }
    }
}

dependencies {
    implementation(project(":libraries:core-utils"))
    implementation(project(":libraries:gradle-extensions"))
    implementation(libs.android.tools.common)
    implementation(libs.buildconfig.gradle.plugin)
    implementation(libs.dokka.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin.api)
    implementation(libs.kotlin.sam.with.receiver.gradle.plugin)
    implementation(libs.kover.gradle.plugin)
    implementation(libs.ktlint.gradle.plugin)
    implementation(libs.maven.artifact)

    functionalTestImplementation(project(":libraries:gradle-test-kit"))
    functionalTestImplementation(libs.assertj.core)

    testFixturesCompileOnly(gradleKotlinDsl())

    runtimeOnly(libs.kotlin.serialization.gradle.plugin)
    runtimeOnly(libs.ksp.gradle.plugin)
    runtimeOnly(libs.redacted.compiler.gradle.plugin)
    runtimeOnly(libs.sort.dependencies.gradle.plugin)

    testFixturesImplementation(project(":libraries:gradle-test-kit"))

    testImplementation(project(":libraries:gradle-test-kit"))
    testImplementation(libs.assertj.core)
}

gradlePlugin {
    plugins {
        register("commonConventions") {
            id = "io.technoirlab.conventions.common"
            implementationClass = "io.technoirlab.conventions.common.CommonConventionPlugin"
        }
    }
}
