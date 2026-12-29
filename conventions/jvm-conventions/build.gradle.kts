import io.technoirlab.conventions.gradle.plugin.apiOf

plugins {
    id("io.technoirlab.conventions.gradle-plugin")
}

gradlePluginConfig {
    packageName = "io.technoirlab.conventions.jvm"
}

dependencies {
    apiApi(apiOf(project(":conventions:common-conventions")))

    implementation(project(":conventions:common-conventions"))
    implementation(project(":libraries:gradle-extensions"))

    functionalTestImplementation(testFixtures(project(":conventions:common-conventions")))
    functionalTestImplementation(project(":libraries:gradle-test-kit"))
    functionalTestImplementation(libs.assertj.core)

    testImplementation(testFixtures(project(":conventions:common-conventions")))
    testImplementation(project(":libraries:gradle-test-kit"))
    testImplementation(libs.assertj.core)

    functionalTestPublishOnly(project(":libraries:ktlint-rules"))
}

gradlePlugin {
    plugins {
        register("jvmApplicationConventions") {
            id = "io.technoirlab.conventions.jvm-application"
            implementationClass = "io.technoirlab.conventions.jvm.JvmApplicationConventionPlugin"
        }
        register("jvmLibraryConventions") {
            id = "io.technoirlab.conventions.jvm-library"
            implementationClass = "io.technoirlab.conventions.jvm.JvmLibraryConventionPlugin"
        }
    }
}
