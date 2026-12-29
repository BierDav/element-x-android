/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.x

import android.content.res.Resources
import android.text.Spanned
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.bierdav.schmaeh.Catalog
import io.github.bierdav.schmaeh.EntryKind
import io.github.bierdav.schmaeh.SchmaehClient
import io.github.bierdav.schmaeh.SchmaehConfig
import io.github.bierdav.schmaeh.Translations
import io.github.bierdav.schmaeh.defaultStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

// The XML bundles use region tags. Removing the script keeps region-specific messages ahead of generic zh.
internal fun Locale.catalogLocale(): String = when {
    language == "zh" && (script == "Hant" || (script.isEmpty() && country in setOf("TW", "HK", "MO"))) -> "zh-TW"
    language == "zh" && country == "CN" -> "zh-CN"
    else -> stripExtensions().toLanguageTag()
}

/** Replace the resource snapshot only when the verified translations or the Android configuration change. */
@Composable
internal fun liveResources(): Resources {
    val context = LocalContext.current.applicationContext
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0].catalogLocale()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val strings by produceState<Translations?>(null, lifecycle, locale) {
        value = null
        withContext(Dispatchers.IO) {
            val catalog = context.assets.open("schmaeh/catalog.json").bufferedReader().use { Catalog.parse(it.readText()) }
            HttpClient(OkHttp).use { http ->
                val client = SchmaehClient(
                    config = SchmaehConfig("https://schmaeh.quickme.at", "element-x-android", "stable", catalog),
                    http = http,
                    storage = defaultStorage(context),
                )
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    client.setLocale(locale)
                    client.start(this)
                    client.translations.collect { value = it }
                }
            }
        }
    }
    return remember(resources, configuration, strings) {
        val current = strings
        if (current == null || current.locale != locale || current.layers.isEmpty()) resources else LiveResources(resources, current)
    }
}

// Android getString/getQuantityString format the result of getText/getQuantityText with the caller's arguments.
// Keep those arguments on the device and preserve the original resource for missing keys and styled text.
@Suppress("DEPRECATION")
internal class LiveResources(private val bundled: Resources, private val strings: Translations) :
    Resources(bundled.assets, bundled.displayMetrics, bundled.configuration) {
    override fun getText(id: Int): CharSequence {
        val original = bundled.getText(id)
        if (original is Spanned) return original
        return strings.androidPattern("string." + bundled.getResourceEntryName(id)) ?: original
    }

    override fun getQuantityText(id: Int, quantity: Int): CharSequence {
        val original = bundled.getQuantityText(id, quantity)
        if (original is Spanned) return original
        return strings.androidPattern("plurals." + bundled.getResourceEntryName(id), quantity) ?: original
    }
}

private val slot = Regex("""\{\{\s*arg(\d+)_([sd])\s*\}\}""")
private val unsafePercent = Regex("""%(?!%)""")

internal fun Translations.androidPattern(key: String, quantity: Int? = null): String? {
    val entry = source.entries[key] ?: return null
    val text = when (entry.kind) {
        EntryKind.Icu -> {
            val args = entry.args.associate { arg -> arg.name to "{{${arg.name}}}" }
            formatOrNull(key, args + ("quantity" to (quantity ?: return null))) ?: return null
        }
        EntryKind.Template, EntryKind.Text -> lookup(key)?.first ?: return null
        EntryKind.Local -> return null
    }
    // A translated value cannot introduce printf directives. Only catalogued slots become arguments.
    if (unsafePercent.containsMatchIn(text.replace("%%", ""))) return null
    return slot.replace(text) { match -> "%${match.groupValues[1]}\$${match.groupValues[2]}" }
}
