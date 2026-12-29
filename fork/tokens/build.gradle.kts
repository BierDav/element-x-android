/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

group = "at.quickme"
version = "1"

// Overdub instrumentation pushes this generated constructor past the JVM's 64 KiB method limit.
// Keep only the data class here. The functions that choose the colours still run in the live module.
kotlin {
    android {
        namespace = "at.quickme.element.tokens"
        compileSdk { version = release(37) { minorApiLevel = 1 } }
        minSdk = 24
    }
    sourceSets.androidMain {
        kotlin.srcDir("../../libraries/compound/src/main/kotlin")
        kotlin.include("io/element/android/compound/tokens/generated/SemanticColors.kt")
        dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation("androidx.compose.ui:ui-graphics")
        }
    }
}
