import at.quickme.overdub.gradle.GenerateOverdubSources

plugins {
    kotlin("multiplatform") version libs.versions.kotlin.get()
    alias(libs.plugins.compose.compiler)
    id("com.android.kotlin.multiplatform.library") version libs.versions.android.gradle.plugin.get()
    alias(libs.plugins.overdub)
}

group = "at.quickme"
version = "1"

val localDev = providers.gradleProperty("overdubLocalDev").orNull == "true"
val previewHost = localDev || providers.gradleProperty("quickmeDebug").orNull == "true" ||
    providers.gradleProperty("overdubApkServer").isPresent || providers.gradleProperty("overdub.mode").orNull == "dev"

overdub {
    release = providers.environmentVariable("NIGHTLY_CODE").orElse("local")
    if (previewHost) embedInventory = true
}

// Keep the same native libraries for local and distributed previews, but never trust a CI computer.
if (!localDev) {
    tasks.withType<GenerateOverdubSources>().configureEach { devServer.unset() }
}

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
        if (previewHost) {
            implementation("at.quickme.overdub:overdub-dev:${libs.versions.overdub.get()}")
        }
    }
}
