/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

/**
 * This will generate the plugin "io.element.android-compose-library", used in android library with compose modules.
 */
import extension.androidLibraryConfig
import extension.commonDependencies
import extension.configureTestComponents
import extension.composeLibraryConfig
import extension.composeDependencies
import extension.setupKover
import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

val libs = the<LibrariesForLibs>()
plugins {
    id("io.element.android-common")
    id("com.android.library")
    id("com.autonomousapps.dependency-analysis")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    androidLibraryConfig(project)
    composeLibraryConfig()
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
}

androidComponents {
    beforeVariants { variantBuilder ->
        configureTestComponents(variantBuilder)
    }
}

kotlin {
    jvmToolchain {
        languageVersion = Versions.javaLanguageVersion
    }
}

setupKover()

dependencies {
    commonDependencies(libs)
    composeDependencies(libs)
    coreLibraryDesugaring(libs.android.desugar)
}

// In a preview the live compiler owns these sources. The regular Android build keeps its original module graph.
if (providers.gradleProperty("overdubLocalDev").orNull == "true" || providers.gradleProperty("quickmeDebug").orNull == "true" ||
    providers.gradleProperty("overdubApkServer").isPresent
) {
    val prefix = path.removePrefix(":").replace(':', '/') + "/src/main/kotlin/"
    val liveFiles = providers.fileContents(layout.settingsDirectory.file("fork/live-sources.txt")).asText.get()
        .lineSequence().filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.toList()
    if (liveFiles.isNotEmpty()) {
        dependencies.add("api", "at.quickme:element-fork:1")
        tasks.withType<KotlinCompile>().configureEach { exclude(liveFiles) }
    }
}
