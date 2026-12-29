/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest

// The Kotlin SDK ships as a static Maven repository on GitHub Releases.
val version = "0.1.1-nightly.20261223"
val digest = "d1450c4aca2e17db115f5c2b1bc8342260d383c80b390a58b974aea752e51905"
val repository = gradle.gradleUserHomeDir.resolve("caches/schmaeh/$digest")
if (!repository.isDirectory) {
    check(!gradle.startParameter.isOffline) { "Run Gradle online once to cache Schmäh $version" }
    val url = URI("https://github.com/BierDav/schmaeh/releases/download/v$version/schmaeh-kotlin-maven.tgz")
    val bytes = url.toURL().openStream().use { it.readBytes() }
    check(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString() == digest) { "Unexpected Schmäh archive" }
    repository.parentFile.mkdirs()
    val staging = Files.createTempDirectory(repository.parentFile.toPath(), "staging").toFile()
    try {
        staging.resolve("repo.tgz").writeBytes(bytes)
        // Another way to start it would fail the first build on a computer, because of the configuration cache.
        providers.exec { commandLine("tar", "-xzf", staging.resolve("repo.tgz").path, "-C", staging.path) }.result.get().assertNormalExitValue()
        staging.resolve("repo.tgz").delete()
        check(staging.renameTo(repository) || repository.isDirectory)
    } finally {
        staging.deleteRecursively()
    }
}
dependencyResolutionManagement.repositories.exclusiveContent {
    forRepository { dependencyResolutionManagement.repositories.maven { url = repository.toURI() } }
    filter { includeGroup("io.github.bierdav.schmaeh") }
}
