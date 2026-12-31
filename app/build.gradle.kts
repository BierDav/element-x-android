/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:Suppress("UnstableApiUsage")

import at.quickme.overdub.gradle.ApkExtension
import com.android.build.api.variant.BuildConfigField
import com.android.build.api.variant.FilterConfiguration.FilterType.ABI
import com.android.build.api.variant.HostTestBuilder
import com.android.build.gradle.internal.tasks.factory.dependsOn
import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import config.BuildTimeConfig
import extension.AssetCopyTask
import extension.GitBranchNameValueSource
import extension.GitRevisionValueSource
import extension.allEnterpriseImpl
import extension.allFeaturesImpl
import extension.allLibrariesImpl
import extension.allServicesImpl
import extension.buildConfigFieldStr
import extension.environmentOrGradleValue
import extension.setupDependencyInjection
import extension.testCommonDependencies
import java.util.Locale

plugins {
    id("io.element.android-compose-application")
    // When using precompiled plugins, we need to apply the firebase plugin like this
    id(libs.plugins.firebaseAppDistribution.get().pluginId)
    id("kotlin-parcelize")
    alias(libs.plugins.licensee)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.overdubApk) apply false
    // To be able to update the firebase.xml files, uncomment and build the project
    // alias(libs.plugins.gms.google.services)
}

val forkCode = providers.gradleProperty("forkCode").map(String::toInt).orNull
val quickmeDebug = providers.gradleProperty("quickmeDebug").map(String::toBooleanStrict).getOrElse(false)

// Main and all branches are nightlies with this code, so that Android installs each of them over the others.
// A phone that has it never takes a lower one again. Never change it, or the app has to be installed anew.
val nightlyVersionCode = 2_000_000_000

// Development APKs have their own feed. Without one, the nightly can switch between Main and branches.
val apkServer = providers.gradleProperty("overdubApkServer")
val apkPublicKey = providers.gradleProperty("overdubApkPublicKey")
if (quickmeDebug || apkServer.isPresent || apkPublicKey.isPresent) {
    pluginManager.apply(libs.plugins.overdubApk.get().pluginId)
    dependencies.add("debugImplementation", libs.overdub.dev.ui)
    android.buildTypes.named("debug") {
        val localDev = providers.gradleProperty("overdubLocalDev").orNull == "true"
        buildConfigField("boolean", "OVERDUB_LOCAL_DEV", localDev.toString())
    }
    extensions.configure<ApkExtension> {
        shizuku.set(true)
        if (quickmeDebug) {
            require(forkCode != null && !apkServer.isPresent && !apkPublicKey.isPresent) {
                "QuickMe development builds require forkCode and use their own signed feed"
            }
            server.set("https://overdub.quickme.at/element-x-android-debug")
            publicKey.set("BPYwvHLuFxJywlfMNh9F54uLXwpTGVxx3uUEKKgH1ythhZ1zG3ze7JXehdNDC9tSp910WC/H7fsGgELDD2ULyRY=")
        } else {
            require(apkServer.isPresent && apkPublicKey.isPresent) { "Set both overdubApkServer and overdubApkPublicKey" }
            server.set(apkServer)
            publicKey.set(apkPublicKey)
        }
    }
    android.sourceSets.named("debug") {
        kotlin.directories.addAll(listOf("src/overdubApk/kotlin", "src/overdubUi/kotlin"))
        res.directories.add("src/overdubUi/res")
    }
    android.sourceSets.named("testDebug") {
        kotlin.directories.addAll(listOf("src/overdubApk/test", "src/overdubUi/test"))
    }
    android.testOptions.unitTests.isIncludeAndroidResources = true
    dependencies.add("testDebugImplementation", libs.androidx.compose.ui.test.junit)
    androidComponents.beforeVariants(androidComponents.selector().withBuildType("debug")) {
        it.minSdk = maxOf(it.minSdk ?: 0, 26)
    }
} else {
    pluginManager.apply(libs.plugins.overdubApk.get().pluginId)
    extensions.configure<ApkExtension> {
        buildTypes.set(setOf("nightly"))
        shareVariant.set("fdroidNightly")
        server.set("https://overdub.quickme.at/element-x-android")
        publicKey.set("BMTiyS1K4vmrkiw/ws6efv6uusgI+7lrCbc+RFf7igL2hJhASurUP+tBHHm3HORuomEBDBCWwTSohgd/ykdkcYE=")
        // Of the server, which signs the builds of branches.
        trackKey.set("BFJ+fWzAhkIvVaYOvb4LQqIjUMKgFdNKlGZ/QJ0V3wCoj0l4xnkW/K8sjZmE4QDQizSZXMgvQygUiyMFFZpWgUE=")
        // What changes the data on the phone. A build that knows less than the phone has seen cannot be opened.
        listOf("features", "libraries").forEach {
            migrations.from(rootDir.resolve(it).let(::fileTree).matching { include("*/impl/src/main/sqldelight/migrations/*.sqm") })
        }
        val appMigrations = rootDir.resolve("features/migration/impl/src/main/kotlin/io/element/android/features/migration/impl/migrations")
        dataVersions.put("app", appMigrations.list().orEmpty().maxOf { it.filter(Char::isDigit).ifEmpty { "0" }.toLong() })
        // The SDK changes its own databases, and says nothing about it. Its version is a date.
        val sdk = libs.matrix.sdk.get().version.orEmpty().substringBefore('-').split('.').map(String::toLong)
        check(sdk.size == 3) { "The version of the Matrix SDK is not a date any more: $sdk" }
        dataVersions.put("matrix-sdk", sdk[0] * 10_000 + sdk[1] * 100 + sdk[2])
    }
    // The build type is registered further down.
    android.sourceSets.configureEach {
        if (name == "nightly") {
            kotlin.directories.add("src/overdubUi/kotlin")
            res.directories.add("src/overdubUi/res")
        } else if (name == "testNightly") {
            kotlin.directories.add("src/overdubUi/test")
        }
    }
    androidComponents.beforeVariants(androidComponents.selector().withBuildType("nightly")) {
        it.minSdk = maxOf(it.minSdk ?: 0, 26)
        // Only here are the page for the branches and its tests.
        it.hostTests.getValue(HostTestBuilder.UNIT_TEST_TYPE).enable = it.flavorName == "fdroid"
    }
    android.testOptions.unitTests.isIncludeAndroidResources = true
    dependencies.add("testImplementation", libs.androidx.compose.ui.test.junit)
}

android {
    namespace = "io.element.android.x"

    defaultConfig {
        applicationId = BuildTimeConfig.APPLICATION_ID
        targetSdk = Versions.TARGET_SDK
        versionCode = Versions.VERSION_CODE
        versionName = Versions.VERSION_NAME

        // Used by the activity-alias ".ElementLinksActivity" in AndroidManifest.xml
        manifestPlaceholders["elementLinksEnabled"] = BuildTimeConfig.ELEMENT_LINKS_ENABLED.toString()
        val elementMobileLinkPath = BuildTimeConfig.ELEMENT_MOBILE_LINK_PATH
        // The value is used with android:path, which is an exact match, so ensure it is a valid exact path.
        require(elementMobileLinkPath.startsWith("/") && elementMobileLinkPath.none { it == '*' || it.isWhitespace() }) {
            "BuildTimeConfig.ELEMENT_MOBILE_LINK_PATH must be an exact path starting with '/' and without wildcard, got '$elementMobileLinkPath'"
        }
        manifestPlaceholders["elementMobileLinkPath"] = elementMobileLinkPath

        // QuickMe targets modern 64-bit ARM phones (Galaxy S24, Pixel 9).
        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        // Ref: https://developer.android.com/studio/build/configure-apk-splits.html#configure-abi-split
        splits {
            // Configures multiple APKs based on ABI.
            abi {
                val buildingAppBundle = gradle.startParameter.taskNames.any { it.contains("bundle") }

                // Enables building multiple APKs per ABI. This should be disabled when building an AAB.
                isEnable = !buildingAppBundle && forkCode == null

                // Only 64-bit ARM is supported by QuickMe (Galaxy S24, Pixel 9).
                // Resets the list of ABIs that Gradle should create APKs for to none.
                reset()

                if (!buildingAppBundle) {
                    // Specifies a list of ABIs that Gradle should create APKs for.
                    include("arm64-v8a")
                    // Generate a universal APK that includes the supported ABIs.
                    isUniversalApk = true
                }
            }
        }

        androidResources {
            // QuickMe only ships English and German resources.
            localeFilters += setOf("en", "de")
            // Element Call bundles development source maps (~14 MB uncompressed); never ship them.
            ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~:!*.map"
        }
    }

    signingConfigs {
        getByName("debug") {
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            storeFile = file("./signature/debug.keystore")
            storePassword = "android"
        }
        register("nightly") {
            keyAlias = environmentOrGradleValue("ELEMENT_ANDROID_NIGHTLY_KEYID", "signing.element.nightly.keyId")
            keyPassword = environmentOrGradleValue("ELEMENT_ANDROID_NIGHTLY_KEYPASSWORD", "signing.element.nightly.keyPassword")
            storeFile = file(
                environmentOrGradleValue("ELEMENT_ANDROID_NIGHTLY_STOREFILE", "signing.element.nightly.storeFile")
                    ?.ifBlank { null }
                    ?: "./signature/nightly.keystore"
            )
            storePassword = environmentOrGradleValue("ELEMENT_ANDROID_NIGHTLY_STOREPASSWORD", "signing.element.nightly.storePassword")
        }
    }

    val baseAppName = BuildTimeConfig.APPLICATION_NAME
    val buildType = if (isEnterpriseBuild) "Enterprise" else "FOSS"
    logger.warnInBox("Building ${defaultConfig.applicationId} ($baseAppName) [$buildType]")

    buildTypes {
        val oAuthRedirectSchemeBase = BuildTimeConfig.METADATA_HOST_REVERSED ?: "io.element.android"
        getByName("debug") {
            resValue("string", "app_name", "$baseAppName dbg")
            resValue(
                "string",
                "login_redirect_scheme",
                "$oAuthRedirectSchemeBase.debug",
            )
            applicationIdSuffix = ".debug"
            if (quickmeDebug) {
                // People install this build, so it looks like Element X. It has to stay debuggable:
                // the installed one refuses an update that is not.
                resValue("string", "app_name", baseAppName)
                // Only the isolated publishing job has the permanent development signing key.
                signingConfig = null
                versionNameSuffix = "-dev.$forkCode"
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
        }

        getByName("release") {
            resValue("string", "app_name", baseAppName)
            resValue(
                "string",
                "login_redirect_scheme",
                oAuthRedirectSchemeBase,
            )
            signingConfig = signingConfigs.getByName("debug")

            optimization {
                enable = true
                keepRules {
                    // Equivalent of adding `getDefaultProguardFile("proguard-android-optimize.txt")` (this is the default value).
                    includeDefault = true
                }
                // Our custom keep rules are registered as `keepRules` source folders in the `androidComponents` block below,
                // as the former `keepRules.files` DSL is deprecated since AGP 9.
            }
        }

        register("nightly") {
            val release = getByName("release")
            initWith(release)
            applicationIdSuffix = ".nightly"
            versionNameSuffix = forkCode?.let { "-nightly.$it" } ?: "-nightly"
            resValue("string", "app_name", baseAppName)
            resValue(
                "string",
                "login_redirect_scheme",
                "$oAuthRedirectSchemeBase.nightly",
            )
            matchingFallbacks += listOf("release")
            // CI signs the single universal APK in a separate job that never executes Gradle.
            signingConfig = null
            // Shrink and optimize the nightly APK too; the F-Droid flavor keeps stack traces deobfuscated.
            optimization.enable = true

            firebaseAppDistribution {
                artifactType = "APK"
                // We upload the universal APK to fix this error:
                // "App Distribution found more than 1 output file for this variant.
                // Please contact firebase-support@google.com for help using APK splits with App Distribution."
                artifactPath = "$rootDir/app/build/outputs/apk/gplay/nightly/app-gplay-universal-nightly.apk"
                // artifactType = "AAB"
                // artifactPath = "$rootDir/app/build/outputs/bundle/nightly/app-nightly.aab"
                releaseNotesFile = "tools/release/ReleaseNotesNightly.md"
                groups = if (isEnterpriseBuild) {
                    "enterprise-testers"
                } else {
                    "external-testers"
                }
                // This should not be required, but if I do not add the appId, I get this error:
                // "App Distribution halted because it had a problem uploading the APK: [404] Requested entity was not found."
                appId = if (isEnterpriseBuild) {
                    "1:912726360885:android:3f7e1fe644d99d5a00427c"
                } else {
                    "1:912726360885:android:e17435e0beb0303000427c"
                }
            }
        }
    }

    buildFeatures {
        buildConfig = true
        resValues = true
    }
    flavorDimensions += "store"
    productFlavors {
        create("gplay") {
            dimension = "store"
            isDefault = true
            buildConfigFieldStr("SHORT_FLAVOR_DESCRIPTION", "G")
            buildConfigFieldStr("FLAVOR_DESCRIPTION", "GooglePlay")
        }
        create("fdroid") {
            dimension = "store"
            buildConfigFieldStr("SHORT_FLAVOR_DESCRIPTION", "F")
            buildConfigFieldStr("FLAVOR_DESCRIPTION", "FDroid")
        }
    }

    packaging {
        resources.pickFirsts += setOf(
            "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
        )

        jniLibs {
            useLegacyPackaging = project.findProperty("useLegacyPackaging")?.toString()?.toBoolean()
        }
    }
}

androidComponents {
    // map for the version codes last digit
    // x86 must have greater values than arm
    // 64 bits have greater value than 32 bits
    val abiVersionCodes = mapOf(
        "armeabi-v7a" to 1,
        "arm64-v8a" to 2,
        "x86" to 3,
        "x86_64" to 4,
    )

    // Keep the git info lazy: these providers are only evaluated when the BuildConfig task runs, so they're task inputs
    // and not configuration cache inputs. Calling `.get()` at configuration time would invalidate the configuration cache
    // on every commit or branch switch.
    val gitRevision = providers.of(GitRevisionValueSource::class.java) {}
    val gitBranchName = providers.of(GitBranchNameValueSource::class.java) {}

    onVariants { variant ->
        variant.buildConfigFields?.put("GIT_REVISION", gitRevision.map { BuildConfigField("String", "\"$it\"", null) })
        variant.buildConfigFields?.put("GIT_BRANCH_NAME", gitBranchName.map { BuildConfigField("String", "\"$it\"", null) })

        // Register the R8 keep rules source folders for optimized build types (release, nightly).
        // Replaces the deprecated `optimization.keepRules.files` DSL (AGP 9+).
        if (variant.buildType != "debug") {
            variant.sources.keepRules?.let { keepRules ->
                // Common rules, always applied.
                keepRules.addStaticSourceDirectory("proguard/common")

                // F-Droid builds are not obfuscated. GPlay builds are obfuscated, as required by Google Play.
                if (variant.flavorName == "fdroid") {
                    keepRules.addStaticSourceDirectory("proguard/fdroid")
                }
            }
        }

        if (variant.buildType == "nightly") {
            // Compressed libraries make each download a third smaller. Main and branches need the same,
            // because the upload of a branch leaves out what Main has already.
            variant.packaging.jniLibs.useLegacyPackaging.set(true)
        }

        // Assigns a different version code for each output APK
        // other than the universal APK.
        variant.outputs.forEach { output ->
            val name = output.filters.find { it.filterType == ABI }?.identifier

            // Stores the value of abiCodes that is associated with the ABI for this variant.
            val abiCode = abiVersionCodes[name] ?: 0
            // Assigns the new version code to output.versionCode, which changes the version code
            // for only the output APK, not for the variant itself.
            val fixedCode = if (variant.buildType == "nightly") nightlyVersionCode else forkCode
            output.versionCode.set(fixedCode ?: ((output.versionCode.orNull ?: 0) * 10 + abiCode))
        }
    }

    val reportingExtension: ReportingExtension = project.extensions.getByType(ReportingExtension::class.java)
    configureLicensesTasks(reportingExtension)
}

setupDependencyInjection(generateNodeFactories = false)

dependencies {
    implementation("at.quickme:element-fork:1")
    implementation(libs.overdub.runtime)
    "nightlyImplementation"(libs.overdub.dev.ui)
    implementation("io.github.bierdav.schmaeh:runtime:0.1.1-nightly.20261223")
    implementation("io.ktor:ktor-client-okhttp:3.6.2")
    allLibrariesImpl()
    allServicesImpl(project)
    if (isEnterpriseBuild) {
        allEnterpriseImpl(project)
        implementation(projects.appicon.enterprise)
    } else {
        implementation(projects.features.enterprise.implFoss)
        implementation(projects.appicon.element)
    }
    allFeaturesImpl(project)
    implementation(projects.features.migration.api)
    implementation(projects.appnav)
    implementation(projects.appconfig)
    implementation(projects.services.analytics.compose)

    if (ModulesConfig.pushProvidersConfig.includeFirebase) {
        "gplayImplementation"(projects.libraries.pushproviders.firebase)
    }
    if (ModulesConfig.pushProvidersConfig.includeUnifiedPush) {
        implementation(projects.libraries.pushproviders.unifiedpush)
    }

    implementation(libs.sentry)

    // Google Play Services fused location backend. Discovered at runtime via ServiceLoader by the
    // location feature.
    "gplayImplementation"(libs.maplibre.compose.location.runtime.gms)

    implementation(libs.appyx.core)
    implementation(libs.androidx.splash)
    implementation(libs.androidx.core)
    implementation(libs.androidx.corektx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.startup)
    implementation(libs.androidx.preference)

    implementation(platform(libs.network.okhttp.bom))
    implementation(libs.network.okhttp.logging)

    testCommonDependencies(libs)
    testImplementation(projects.libraries.matrix.test)
    testImplementation(projects.libraries.uiStrings)
    testImplementation(projects.services.toolbox.test)
}

licensee {
    allow("Apache-2.0")
    allow("MIT")
    allow("BSD-2-Clause")
    allow("BSD-3-Clause")
    allow("EPL-1.0")
    allowUrl("https://opensource.org/license/bsd-3-clause")
    allowUrl("https://opensource.org/license/bsd-2-clause")
    allowUrl("https://opensource.org/licenses/MIT")
    allowUrl("https://opensource.org/license/mit") // SLF4J
    allowUrl("https://golang.org/LICENSE") // RE2/J, BSD-3-Clause
    allowUrl("https://github.com/RikkaApps/Shizuku-API/blob/master/LICENSE") // MIT
    allowUrl("https://developer.android.com/studio/terms.html")
    allowUrl("https://www.zetetic.net/sqlcipher/license/")
    allowUrl("https://jsoup.org/license")
    allowUrl("https://asm.ow2.io/license.html")
    allowUrl("https://www.gnu.org/licenses/agpl-3.0.txt")
    allowUrl("https://github.com/mhssn95/compose-color-picker/blob/main/LICENSE")
    ignoreDependencies("com.github.matrix-org", "matrix-analytics-events")
    // Ignore dependency that are not third-party licenses to us.
    ignoreDependencies(groupId = "io.element.android")
    // The rustls-platform-verifier dependency does not provide a license file in their maven repo, but there are MIT and Apache licenses in
    // the source code repo: see https://github.com/rustls/rustls-platform-verifier
    ignoreDependencies(groupId = "org.rustls", artifactId = "rustls-platform-verifier")
}

fun Project.configureLicensesTasks(reportingExtension: ReportingExtension) {
    androidComponents {
        onVariants { variant ->
            val capitalizedVariantName = variant.name.replaceFirstChar {
                if (it.isLowerCase()) {
                    it.titlecase(Locale.getDefault())
                } else {
                    it.toString()
                }
            }
            val artifactsFile = reportingExtension.baseDirectory.file("licensee/android$capitalizedVariantName/artifacts.json")

            val copyArtifactsTask =
                project.tasks.register<AssetCopyTask>("copy${capitalizedVariantName}LicenseeReportToAssets") {
                    inputFile.set(artifactsFile)
                    targetFileName.set("licensee-artifacts.json")
                }
            variant.sources.assets?.addGeneratedSourceDirectory(
                copyArtifactsTask,
                AssetCopyTask::outputDirectory,
            )
            copyArtifactsTask.dependsOn("licenseeAndroid$capitalizedVariantName")
        }
    }
}

configurations.all {
    resolutionStrategy {
        dependencySubstitution {
            val tink = libs.google.tink.get()
            substitute(module("com.google.crypto.tink:tink")).using(module("${tink.group}:${tink.name}:${tink.version}"))
        }
    }
}
