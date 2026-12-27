plugins {
    kotlin("multiplatform") version libs.versions.kotlin.get()
    alias(libs.plugins.compose.compiler)
    id("com.android.kotlin.multiplatform.library") version libs.versions.android.gradle.plugin.get()
    alias(libs.plugins.overdub)
}

group = "at.quickme"
version = "1"

overdub { release = providers.environmentVariable("NIGHTLY_CODE").orElse("local") }

// The CLI runs the aggregate task, which can miss the Android target in a standalone KMP build.
if (providers.gradleProperty("overdub.mode").orNull == "patch") {
    tasks.named("overdubUpdate") { dependsOn("overdubUpdateAndroid") }
}

kotlin {
    android {
        namespace = "at.quickme.element"
        compileSdk { version = release(37) { minorApiLevel = 1 } }
        minSdk = 24
    }
    sourceSets.androidMain.dependencies {
        implementation(project.dependencies.platform(libs.androidx.compose.bom))
        implementation("androidx.compose.foundation:foundation")
    }
}
