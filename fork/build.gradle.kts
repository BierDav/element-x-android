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
// The nightly keeps the shared UI in its own modules, so only this one is live there. See tools/fork/share.sh.
val isForNightly = providers.gradleProperty("forkNightly").orNull == "true"
val previewHost = localDev || providers.gradleProperty("quickmeDebug").orNull == "true" ||
    providers.gradleProperty("overdubApkServer").isPresent || providers.gradleProperty("overdub.mode").orNull == "dev" && !isForNightly

overdub {
    release = providers.environmentVariable("NIGHTLY_CODE").orElse("local")
    // For live previews, which the nightly shows as well.
    embedInventory = true
}

// Keep the same native libraries for local and distributed previews, but never trust a CI computer.
val localFeed = providers.gradleProperty("overdubApkServer").orNull
tasks.withType<GenerateOverdubSources>().configureEach {
    if (!localDev) {
        devServer.unset()
    } else if (localFeed?.startsWith("overdub://dev/") == true) {
        // A separate build host needs only the public link of the development server.
        devServer.set(localFeed.removePrefix("overdub://dev/"))
    }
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
    if (previewHost) {
        // Use the original files, so an edit in a feature is visible to the dev compiler.
        val paths = providers.fileContents(layout.projectDirectory.file("live-sources.txt")).asText.get().lines().filter(String::isNotBlank)
        val liveMain = sourceSets.create("liveMain") {
            kotlin.srcDir("..")
            kotlin.include(paths.filterNot { it.endsWith("/SemanticColors.kt") })
            dependsOn(sourceSets.commonMain.get())
        }
        sourceSets.androidMain.get().dependsOn(liveMain)
    }
    sourceSets.androidMain.dependencies {
        implementation(project.dependencies.platform(libs.androidx.compose.bom))
        implementation("androidx.compose.foundation:foundation")
        implementation("at.quickme.overdub:overdub-dev:${libs.versions.overdub.get()}")
        if (previewHost) {
            api(project(":tokens"))
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.compose.material3)
            implementation(libs.androidx.compose.material3.adaptive)
            implementation(libs.androidx.compose.material3.windowsizeclass)
            implementation(libs.androidx.compose.ui.tooling.preview)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.kotlinx.collections.immutable)
        }
    }
}
