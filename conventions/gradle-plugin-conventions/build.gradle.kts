import io.technoirlab.conventions.gradle.plugin.apiOf

plugins {
    id("io.technoirlab.conventions.gradle-plugin")
}

dependencies {
    apiApi(apiOf(project(":conventions:common-conventions")))

    implementation(project(":conventions:common-conventions"))
    implementation(project(":libraries:gradle-extensions"))
    implementation(libs.dokka.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin.api)
    implementation(libs.kover.gradle.plugin)

    functionalTestImplementation(testFixtures(project(":conventions:common-conventions")))
    functionalTestImplementation(project(":libraries:gradle-test-kit"))
    functionalTestImplementation(libs.assertj.core)

    compileOnly(libs.dependency.analysis.gradle.plugin)

    testImplementation(testFixtures(project(":conventions:common-conventions")))
    testImplementation(project(":libraries:gradle-test-kit"))
    testImplementation(libs.assertj.core)

    testRuntimeOnly(libs.dependency.analysis.gradle.plugin)

    functionalTestPublishOnly(project(":libraries:ktlint-rules"))
}

gradlePlugin {
    plugins {
        register("gradlePluginConventions") {
            id = "io.technoirlab.conventions.gradle-plugin"
            implementationClass = "io.technoirlab.conventions.gradle.plugin.GradlePluginConventionPlugin"
        }
    }
}
