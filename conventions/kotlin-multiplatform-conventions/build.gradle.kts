import io.technoirlab.conventions.gradle.plugin.apiOf

plugins {
    id("io.technoirlab.conventions.gradle-plugin")
}

gradlePluginConfig {
    packageName = "io.technoirlab.conventions.kotlin.multiplatform"

    buildFeatures {
        buildConfig {
            buildConfigField("KOTLINX_BENCHMARK_RUNTIME", libs.kotlinx.benchmark.runtime.map { it.toString() })
        }
    }
}

dependencies {
    apiApi(apiOf(project(":conventions:common-conventions")))

    implementation(apiOf(project(":conventions:android-conventions")))
    implementation(project(":conventions:common-conventions"))
    implementation(project(":libraries:core-utils"))
    implementation(project(":libraries:gradle-extensions"))
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin.api)
    implementation(libs.kotlinx.benchmark.gradle.plugin)

    functionalTestImplementation(testFixtures(project(":conventions:common-conventions")))
    functionalTestImplementation(project(":libraries:core-utils"))
    functionalTestImplementation(project(":libraries:gradle-test-kit"))
    functionalTestImplementation(libs.assertj.core)

    compileOnly(libs.android.gradle.api)

    runtimeOnly(libs.android.gradle.plugin)
    runtimeOnly(libs.metro.gradle.plugin)

    testImplementation(testFixtures(project(":conventions:common-conventions")))
    testImplementation(project(":libraries:gradle-test-kit"))
    testImplementation(libs.android.gradle.api)
    testImplementation(libs.assertj.core)

    functionalTestPublishOnly(project(":libraries:ktlint-rules"))
}

gradlePlugin {
    plugins {
        register("kotlinMultiplatformApplicationConventions") {
            id = "io.technoirlab.conventions.kotlin-multiplatform-application"
            implementationClass = "io.technoirlab.conventions.kotlin.multiplatform.KotlinMultiplatformApplicationConventionPlugin"
        }
        register("kotlinMultiplatformLibraryConventions") {
            id = "io.technoirlab.conventions.kotlin-multiplatform-library"
            implementationClass = "io.technoirlab.conventions.kotlin.multiplatform.KotlinMultiplatformLibraryConventionPlugin"
        }
    }
}
