/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipInputStream

// Overdub publishes its betas as a Maven repository on GitHub Releases only. Use the same
// verified repository for the app, the standalone fork build and the compiler plugin.
val version = "0.1.0-beta.8"
val digest = "453a974a1f4be08debb2947df7c99328ec5a3dec9295bdd6d59664d49d1cfe24"
val repository = gradle.gradleUserHomeDir.resolve("caches/overdub/$digest")
if (!repository.isDirectory) {
    check(!gradle.startParameter.isOffline) { "Run Gradle online once to cache Overdub $version" }
    val url = URI("https://github.com/BierDav/overdub/releases/download/v$version/overdub-maven-$version.zip")
    val bytes = url.toURL().openStream().use { it.readBytes() }
    check(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString() == digest) { "Unexpected Overdub archive" }
    repository.parentFile.mkdirs()
    val staging = Files.createTempDirectory(repository.parentFile.toPath(), "staging").toFile()
    try {
        ZipInputStream(bytes.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.filterNot { it.isDirectory }.forEach { entry ->
                val output = staging.resolve(entry.name).normalize()
                check(output.startsWith(staging))
                output.parentFile.mkdirs()
                output.outputStream().use { zip.copyTo(it) }
            }
        }
        check(staging.renameTo(repository) || repository.isDirectory)
    } finally {
        staging.deleteRecursively()
    }
}
listOf(pluginManagement.repositories, dependencyResolutionManagement.repositories).forEach { repositories ->
    repositories.exclusiveContent {
        forRepository { repositories.maven { url = repository.toURI() } }
        filter { includeGroupByRegex("at[.]quickme[.]overdub([.].*)?") }
    }
}
